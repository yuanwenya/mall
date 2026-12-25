package com.yuan.malladmin.mapper;

import com.yuan.malladmin.dto.ProductQueryParam;
import com.yuan.malladmin.dto.ProductUpdateCommand;
import com.yuan.malladmin.model.Product;

import java.math.BigDecimal;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ProductMapper {
    long count(@Param("query") ProductQueryParam query);

    List<Product> selectPage(
            @Param("query") ProductQueryParam query,
            @Param("offset") long offset,
            @Param("limit") int limit);

    Product selectById(@Param("id") Long id);
    // 内部记录失效事件使用：包含逻辑删除行，不能用于公开详情查询。
    Long selectVersionById(@Param("id") Long id);

    int insert(Product product);
    int updateMinPrice(@Param("productId") Long productId);

    int updatePublishStatus(
            @Param("id") Long id,
            @Param("version") Long version,
            @Param("publishStatus") Integer publishStatus);
    int logicalDelete(
            @Param("id") Long id,
            @Param("version") Long version);
    String selectBrandName(@Param("id") Long id);
    Product selectByIdForUpdate(@Param("id") Long id);

    int updateForEdit(
            @Param("id") Long id,
            @Param("command") ProductUpdateCommand command,
            @Param("minPrice") BigDecimal minPrice);

    int updateMinPriceWithVersion(
            @Param("id") Long id,
            @Param("version") Long version,
            @Param("minPrice") BigDecimal minPrice);
}
