package com.yuan.malladmin.controller;

import com.yuan.malladmin.common.ApiResponse;
import com.yuan.malladmin.model.ProductAttribute;
import com.yuan.malladmin.service.ProductAttributeService;
import com.yuan.malladmin.service.AdminPermissionService;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/product-categories/{categoryId}/attributes")
public class ProductAttributeController {
    private final ProductAttributeService attributeService;
    private final AdminPermissionService permissionService;

    public ProductAttributeController(ProductAttributeService attributeService, AdminPermissionService permissionService) {
        this.attributeService = attributeService;
        this.permissionService = permissionService;
    }

    @GetMapping
    public ApiResponse<List<ProductAttribute>> list(
            @PathVariable("categoryId") @Min(value = 1, message = "分类id必须大于0") Long categoryId) {
        permissionService.require("product:read");
        return new ApiResponse<>(200, "操作成功", attributeService.listByCategoryId(categoryId));
    }
}
