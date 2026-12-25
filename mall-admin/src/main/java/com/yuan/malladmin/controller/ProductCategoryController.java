package com.yuan.malladmin.controller;

import com.yuan.malladmin.common.ApiResponse;
import com.yuan.malladmin.exception.InvalidRequestException;
import com.yuan.malladmin.model.ProductCategory;
import com.yuan.malladmin.service.ProductCategoryService;
import com.yuan.malladmin.service.AdminPermissionService;
import java.util.List;

import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/product-categories")
public class ProductCategoryController {
    private final ProductCategoryService categoryService;
    private final AdminPermissionService permissionService;

    public ProductCategoryController(ProductCategoryService categoryService, AdminPermissionService permissionService) {
        this.categoryService = categoryService;
        this.permissionService = permissionService;
    }

    @GetMapping
    public ApiResponse<List<ProductCategory>> list(
            @RequestParam(name = "parentId", defaultValue = "0")
            @Min(value = 0, message = "parentId必须大于或等于0")
            Long parentId) {

        permissionService.require("product:read");

        List<ProductCategory> categories =
                categoryService.listByParentId(parentId);

        return new ApiResponse<>(200, "操作成功", categories);
    }
}
