package com.yuan.mallsearch;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
@RestController
public class SearchController {
 private final ProductSearchService service;
 public SearchController(ProductSearchService s){service=s;}
 @GetMapping("/products/search") public Object search(@ModelAttribute ProductQuery query){return service.search(query);}
 @GetMapping("/products/facets") public Object facets(@ModelAttribute ProductQuery query){return service.aggregate(query);}
 @RestControllerAdvice(assignableTypes=SearchController.class)
 public static class Errors {
  @ExceptionHandler(Exception.class) public ResponseEntity<?> error(Exception e,HttpServletRequest request){
   boolean bad=e instanceof IllegalArgumentException||e instanceof org.springframework.validation.BindException;
   for(Throwable cause=e.getCause();cause!=null&&cause!=e;cause=cause.getCause()){
    if(cause instanceof IllegalArgumentException){bad=true;break;}
    if(cause==cause.getCause())break;
   }
   return ResponseEntity.status(bad?400:503).body(Map.of("code",bad?400:503,"message",bad?"搜索参数无效":"搜索暂不可用","traceId",String.valueOf(request.getAttribute("searchTrace"))));
  }
 }
}

