package com.yuan.malladmin.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.malladmin.common.PageResult;
import com.yuan.malladmin.dto.*;
import com.yuan.malladmin.exception.ConflictException;
import com.yuan.malladmin.exception.InvalidRequestException;
import com.yuan.malladmin.exception.ResourceNotFoundException;
import com.yuan.malladmin.mapper.ProductCategoryMapper;
import com.yuan.malladmin.mapper.ProductMapper;
import com.yuan.malladmin.mapper.SkuStockMapper;
import com.yuan.malladmin.model.Product;
import com.yuan.malladmin.model.ProductAttribute;
import com.yuan.malladmin.model.ProductAttributeValue;

import java.math.BigDecimal;
import java.util.*;

import com.yuan.malladmin.model.ProductCategory;
import com.yuan.malladmin.model.SkuStock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {
    private final ProductMapper productMapper;
    private final SkuStockMapper skuStockMapper;
    private final ProductCategoryMapper categoryMapper;
    private final ObjectMapper objectMapper;
    private final ProductAttributeService attributeService;
    private final ProductParameterService parameterService;
    private final OutboxWriter outboxWriter;

    public ProductService(
            ProductMapper productMapper,
            SkuStockMapper skuStockMapper,
            ProductCategoryMapper categoryMapper,
            ObjectMapper objectMapper,
            ProductAttributeService attributeService,
            ProductParameterService parameterService,
            OutboxWriter outboxWriter) {
        this.productMapper = productMapper;
        this.skuStockMapper = skuStockMapper;
        this.categoryMapper = categoryMapper;
        this.objectMapper = objectMapper;
        this.attributeService = attributeService;
        this.parameterService = parameterService;
        this.outboxWriter = outboxWriter;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(ProductCreateCommand command) {
        ProductCategory category = categoryMapper.selectById(command.getCategoryId());
        if (category == null) {
            throw new InvalidRequestException("分类不存在");
        }
        if (!categoryMapper.selectByParentId(category.getId()).isEmpty()) {
            throw new InvalidRequestException("只能在末级分类创建商品");
        }

        List<ProductAttribute> definitions = attributeService.salesAttributes(category.getId());
        List<ProductAttributeValue> parameters =
                parameterService.prepareValues(category.getId(), command.getParameters());
        Set<String> codes = new HashSet<>();
        Set<String> combinations = new HashSet<>();
        List<SkuStock> preparedSkus = new ArrayList<>();

        for (SkuCreateCommand input : command.getSkus()) {
            String code = input.getSkuCode().trim().toUpperCase(Locale.ROOT);
            if (!code.matches("[A-Z0-9][A-Z0-9_-]{0,63}")) {
                throw new InvalidRequestException("SKU编码只能包含英文字母、数字、下划线和短横线，且首位为字母或数字");
            }
            if (!codes.add(code)) {
                throw new InvalidRequestException("请求内SKU编码重复");
            }

            String specJson = normalizeSpecs(attributeService.validateSpecs(definitions, input.getSpecs()));
            if (!combinations.add(specJson)) {
                throw new InvalidRequestException("请求内SKU规格组合重复");
            }

            SkuStock sku = new SkuStock();
            sku.setSkuCode(code);
            sku.setSpecJson(specJson);
            sku.setPrice(input.getPrice());
            sku.setStock(input.getStock());
            preparedSkus.add(sku);
        }

        Product product = new Product();
        product.setName(command.getName().trim());
        product.setCategoryId(category.getId());
        validateBrand(command.getBrandId());
        product.setBrandId(command.getBrandId());

        if (productMapper.insert(product) != 1 || product.getId() == null) {
            throw new IllegalStateException("商品插入结果异常");
        }

        for (SkuStock sku : preparedSkus) {
            sku.setProductId(product.getId());
            if (skuStockMapper.insert(sku) != 1 || sku.getId() == null) {
                throw new IllegalStateException("SKU插入结果异常");
            }
        }

        parameterService.replaceValues(product.getId(), parameters);

        if (productMapper.updateMinPrice(product.getId()) != 1) {
            throw new IllegalStateException("商品最低价更新失败");
        }

        recordProductInvalidation(product.getId());
        return product.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public Long addSku(Long productId, SkuAddCommand command) {
        Product product = requireEditableProduct(productId, command.getProductVersion());

        SkuCreateCommand input = command.getSku();
        String code = input.getSkuCode().trim().toUpperCase(Locale.ROOT);
        if (!code.matches("[A-Z0-9][A-Z0-9_-]{0,63}")) {
            throw new InvalidRequestException("SKU编码格式不正确");
        }
        List<ProductAttribute> definitions = attributeService.salesAttributes(product.getCategoryId());
        String specJson = normalizeSpecs(attributeService.validateSpecs(definitions, input.getSpecs()));

        List<SkuStock> existingSkus = skuStockMapper.selectByProductId(productId);
        if (existingSkus.size() >= 100) {
            throw new InvalidRequestException("单个商品最多保留100个SKU");
        }
        for (SkuStock existing : existingSkus) {
            if (code.equals(existing.getSkuCode().trim().toUpperCase(Locale.ROOT))) {
                throw new ConflictException("SKU编码已存在");
            }
            if (sameSpecs(existing.getSpecJson(), specJson)) {
                throw new ConflictException("该规格组合已存在，请使用已有SKU");
            }
        }

        SkuStock sku = new SkuStock();
        sku.setProductId(productId);
        sku.setSkuCode(code);
        sku.setSpecJson(specJson);
        sku.setPrice(input.getPrice());
        sku.setStock(input.getStock());
        if (skuStockMapper.insert(sku) != 1 || sku.getId() == null) {
            throw new IllegalStateException("SKU插入结果异常");
        }

        refreshProductPrice(productId, command.getProductVersion());
        recordProductInvalidation(productId);
        return sku.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeSkuStatus(Long productId, Long skuId, SkuStatusCommand command) {
        Product product = requireEditableProduct(productId, command.getProductVersion());

        SkuStock sku = skuStockMapper.selectByProductId(productId).stream()
                .filter(item -> skuId.equals(item.getId()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("当前商品下不存在该SKU"));
        if (!Objects.equals(sku.getVersion(), command.getSkuVersion())) {
            throw new ConflictException("SKU已被修改，请刷新后重试");
        }
        if (Integer.valueOf(1).equals(command.getStatus())) {
            attributeService.validateStoredSpecs(
                    attributeService.salesAttributes(product.getCategoryId()), sku.getSpecJson());
        }
        if (skuStockMapper.updateStatus(
                skuId, productId, command.getSkuVersion(), command.getStatus()) != 1) {
            throw new ConflictException("SKU状态发生变化，请刷新后重试");
        }

        refreshProductPrice(productId, command.getProductVersion());
        recordProductInvalidation(productId);
    }

    private Product requireEditableProduct(Long productId, Long productVersion) {
        Product product = productMapper.selectByIdForUpdate(productId);
        if (product == null) {
            throw new ResourceNotFoundException("商品不存在");
        }
        if (!Objects.equals(product.getVersion(), productVersion)) {
            throw new ConflictException("商品已被修改，请刷新后重试");
        }
        if (!Integer.valueOf(0).equals(product.getPublishStatus())) {
            throw new InvalidRequestException("请先下架商品再操作SKU");
        }
        return product;
    }

    private boolean sameSpecs(String left, String right) {
        try {
            return objectMapper.readTree(left).equals(objectMapper.readTree(right));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("SKU规格解析失败", ex);
        }
    }

    private void refreshProductPrice(Long productId, Long productVersion) {
        BigDecimal minPrice = skuStockMapper.selectMinEnabledPrice(productId);
        if (minPrice == null) {
            throw new InvalidRequestException("必须至少保留一个启用的SKU");
        }
        if (productMapper.updateMinPriceWithVersion(productId, productVersion, minPrice) != 1) {
            throw new ConflictException("商品状态发生变化，请刷新后重试");
        }
    }

    private String normalizeSpecs(Map<String, String> input) {
        Map<String, String> normalized = new TreeMap<>();
        for (Map.Entry<String, String> entry : input.entrySet()) {
            String key = entry.getKey().trim();
            String value = entry.getValue().trim();
            if (normalized.putIfAbsent(key, value) != null) {
                throw new InvalidRequestException("SKU规格名称规范化后重复");
            }
        }
        try {
            return objectMapper.writeValueAsString(normalized);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("SKU规格序列化失败", ex);
        }
    }
    public ProductDetail detail(Long id) {
        Product product = productMapper.selectById(id);
        if (product == null) {
            throw new ResourceNotFoundException("商品不存在");
        }

        List<SkuStock> skuList = skuStockMapper.selectByProductId(id);
        return new ProductDetail(product, skuList, parameterService.listByProductId(id));
    }
    public PageResult<Product> list(ProductQueryParam query) {
        if (query.getMinPrice() != null && query.getMaxPrice() != null
                && query.getMinPrice().compareTo(query.getMaxPrice()) > 0) {
            throw new InvalidRequestException("最低价格不能大于最高价格");
        }

        int pageNum = query.getPageNum();
        int pageSize = query.getPageSize();
        long offset = (long) (pageNum - 1) * pageSize;
        long total = productMapper.count(query);
        List<Product> products = productMapper.selectPage(query, offset, pageSize);
        return new PageResult<>(total, pageNum, pageSize, products);
    }

    @Transactional(rollbackFor = Exception.class)
    public void changePublishStatus(Long id, ProductPublishCommand command) {
        Product product = productMapper.selectById(id);
        if (product == null) {
            throw new ResourceNotFoundException("商品不存在");
        }

        if (!Objects.equals(product.getVersion(), command.getVersion())) {
            throw new ConflictException("商品已被修改，请刷新后重试");
        }

        if (command.getPublishStatus() == 1) {
            boolean hasEnabledSku = skuStockMapper.selectByProductId(id).stream()
                    .anyMatch(sku -> Integer.valueOf(1).equals(sku.getStatus()));
            if (!hasEnabledSku) {
                throw new InvalidRequestException("没有启用的SKU，不能上架");
            }
        }

        int affected = productMapper.updatePublishStatus(
                id, command.getVersion(), command.getPublishStatus());
        if (affected != 1) {
            throw new ConflictException("商品状态发生变化，请刷新后重试");
        }
        recordProductInvalidation(id);
    }
    @Transactional(rollbackFor = Exception.class)
    public void logicalDelete(Long id, Long version) {
        Product product = productMapper.selectById(id);
        if (product == null) {
            throw new ResourceNotFoundException("商品不存在");
        }

        if (!Objects.equals(product.getVersion(), version)) {
            throw new ConflictException("商品已被修改，请刷新后重试");
        }

        if (!Integer.valueOf(0).equals(product.getPublishStatus())) {
            throw new InvalidRequestException("请先下架商品");
        }

        if (productMapper.logicalDelete(id, version) != 1) {
            throw new ConflictException("商品状态发生变化，请刷新后重试");
        }
        recordProductInvalidation(id);
    }
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, ProductUpdateCommand command) {
        Product product = productMapper.selectByIdForUpdate(id);
        if (product == null) {
            throw new ResourceNotFoundException("商品不存在");
        }
        if (!Objects.equals(product.getVersion(), command.getVersion())) {
            throw new ConflictException("商品已被修改，请刷新后重试");
        }
        if (!Integer.valueOf(0).equals(product.getPublishStatus())) {
            throw new InvalidRequestException("请先下架商品再编辑");
        }

        ProductCategory category = categoryMapper.selectById(command.getCategoryId());
        if (category == null) {
            throw new InvalidRequestException("分类不存在");
        }
        if (!categoryMapper.selectByParentId(category.getId()).isEmpty()) {
            throw new InvalidRequestException("只能选择末级分类");
        }

        if(command.isBrandProvided())validateBrand(command.getBrandId());
        List<ProductAttributeValue> parameters = prepareParametersForUpdate(id, command);

        Map<Long, SkuStock> currentSkus = new HashMap<>();
        for (SkuStock sku : skuStockMapper.selectByProductId(id)) {
            currentSkus.put(sku.getId(), sku);
        }

        if (!Objects.equals(product.getCategoryId(), command.getCategoryId())) {
            List<ProductAttribute> definitions = attributeService.salesAttributes(command.getCategoryId());
            for (SkuStock sku : currentSkus.values()) {
                attributeService.validateStoredSpecs(definitions, sku.getSpecJson());
            }
        }

        Set<Long> seenIds = new HashSet<>();
        List<SkuUpdateCommand> updates = new ArrayList<>(command.getSkuUpdates());
        for (SkuUpdateCommand input : updates) {
            if (!seenIds.add(input.getId())) {
                throw new InvalidRequestException("请求内SKU id重复");
            }

            SkuStock current = currentSkus.get(input.getId());
            if (current == null) {
                throw new InvalidRequestException("SKU不属于当前商品或不存在");
            }
            if (!Objects.equals(current.getVersion(), input.getVersion())) {
                throw new ConflictException("SKU已被修改，请刷新后重试");
            }
            if (input.getStock() < current.getLockStock()) {
                throw new InvalidRequestException("SKU总库存不能小于锁定库存");
            }
        }

        updates.sort(Comparator.comparing(SkuUpdateCommand::getId));
        for (SkuUpdateCommand input : updates) {
            if (skuStockMapper.updateForEdit(id, input) != 1) {
                throw new ConflictException("SKU状态发生变化，请刷新后重试");
            }
        }

        BigDecimal minPrice = skuStockMapper.selectMinEnabledPrice(id);
        if (minPrice == null) {
            throw new InvalidRequestException("商品必须至少有一个启用的SKU");
        }

        if (command.isParametersProvided()) {
            parameterService.replaceValues(id, parameters);
        }

        command.setName(command.getName().trim());
        if (productMapper.updateForEdit(id, command, minPrice) != 1) {
            throw new ConflictException("商品状态发生变化，请刷新后重试");
        }
        recordProductInvalidation(id);
    }

    private void validateBrand(Long id){if(id!=null&&(id<=0||productMapper.selectBrandName(id)==null))throw new InvalidRequestException("品牌不存在");}

    private void recordProductInvalidation(Long productId) {
        // 读取本事务修改后的权威版本，逻辑删除后也必须能读取。
        Long version = productMapper.selectVersionById(productId);
        if (version == null || version < 0) {
            throw new IllegalStateException("商品修改后的版本读取失败");
        }
        outboxWriter.appendProductInvalidation(productId, version);
    }

    private List<ProductAttributeValue> prepareParametersForUpdate(
            Long productId, ProductUpdateCommand command) {
        if (command.isParametersProvided()) {
            // 显式null会被prepareValues拒绝；[]表示清空，仍须满足必填规则。
            return parameterService.prepareValues(command.getCategoryId(), command.getParameters());
        }
        List<ProductParameterCommand> preserved = new ArrayList<>();
        for (ProductAttributeValue value : parameterService.listByProductId(productId)) {
            ProductParameterCommand input = new ProductParameterCommand();
            input.setAttributeId(value.getAttributeId());
            input.setValue(value.getValue());
            preserved.add(input);
        }
        // 未提交时保留原值，但仍按目标分类校验，防止切分类遗留无效参数。
        return parameterService.prepareValues(command.getCategoryId(), preserved);
    }
}
