package com.yuan.mallportal.member.service;

import com.yuan.mallportal.member.exception.CartProductUnavailableException;
import com.yuan.mallportal.member.mapper.CartProductMapper;
import com.yuan.mallportal.member.model.CartProductView;
import com.yuan.mallportal.member.model.MemberIdentity;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CartProductService {
    private final MemberAccountService accounts;
    private final CartProductMapper mapper;

    public CartProductService(MemberAccountService accounts, CartProductMapper mapper) {
        this.accounts = accounts;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public CartProductView getCartProduct(MemberIdentity identity, long productId) {
        if (productId <= 0) throw new IllegalArgumentException("商品编号必须为正整数");
        accounts.requireActiveAccount(identity);
        var product = mapper.selectSellableProduct(productId);
        if (product == null) throw new CartProductUnavailableException();
        if (product.id() != productId) throw new IllegalStateException("商品查询结果不匹配");
        var definitions = mapper.selectSalesAttributes(product.categoryId());
        var options = mapper.selectSalesOptions(product.categoryId());
        var skus = mapper.selectEnabledSkus(productId);
        if (definitions == null || options == null || skus == null) {
            throw new IllegalStateException("商品规格查询结果异常");
        }
        var values = new LinkedHashMap<Long, List<String>>();
        for (var definition : definitions) {
            if (values.putIfAbsent(definition.id(), new ArrayList<>()) != null) {
                throw new IllegalStateException("销售属性重复");
            }
        }
        for (var option : options) {
            var list = values.get(option.attributeId());
            if (list == null) throw new IllegalStateException("规格选项归属异常");
            list.add(option.value());
        }
        var attributes = definitions.stream().map(row -> new CartProductView.Attribute(
                row.id(), row.name(), row.required(), row.inputType(), values.get(row.id()))).toList();
        for (var sku : skus) {
            if (sku.productId() != productId || sku.stock() < 0 || sku.lockStock() < 0
                    || sku.lockStock() > sku.stock() || sku.availableStock() != sku.stock() - sku.lockStock()) {
                throw new IllegalStateException("SKU归属或库存数据异常");
            }
        }
        return new CartProductView(product.id(), product.name(), attributes, skus);
    }
}
