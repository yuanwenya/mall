package com.yuan.malladmin.export;

import com.yuan.malladmin.common.ApiResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/exports")
@ConditionalOnProperty(name="mall.export.enabled",havingValue="true")
public class ExportController {
    private final ExportJobService service;
    public ExportController(ExportJobService service) { this.service=service; }
    @PostMapping("/products")
    public ResponseEntity<ApiResponse<String>> create(@RequestBody ExportQuery query) {
        return ResponseEntity.accepted().body(new ApiResponse<>(200,"导出任务已接收",service.create(query)));
    }
    @GetMapping("/{id}")
    public ApiResponse<ExportJobService.Status> status(@PathVariable String id) {
        return new ApiResponse<>(200,"操作成功",service.status(id));
    }
    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<ExportJobService.Status>> cancel(@PathVariable String id) {
        return ResponseEntity.accepted().body(new ApiResponse<>(200,"已请求取消",service.cancel(id)));
    }
    @GetMapping("/{id}/file")
    public ResponseEntity<InputStreamResource> download(@PathVariable String id,
            jakarta.servlet.http.HttpServletRequest request) {
        if ("HEAD".equals(request.getMethod())) throw new ExportException(405,"下载请使用GET请求");
        var file=service.download(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(file.name()).build().toString())
                .header(HttpHeaders.CACHE_CONTROL,"no-store")
                .header("X-Content-Type-Options","nosniff")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .contentLength(file.size()).body(new InputStreamResource(file.input()));
    }
    @GetMapping("/metrics")
    public ApiResponse<java.util.Map<String,Long>> metrics() {
        return new ApiResponse<>(200,"操作成功",service.metrics());
    }
    @RestControllerAdvice(assignableTypes=ExportController.class)
    @Order(Ordered.HIGHEST_PRECEDENCE)
    public static class Errors {
        @ExceptionHandler(ExportException.class)
        public ResponseEntity<ApiResponse<Void>> error(ExportException exception) {
            return ResponseEntity.status(exception.status())
                    .body(new ApiResponse<>(exception.status(),exception.getMessage(),null));
        }
    }
}
