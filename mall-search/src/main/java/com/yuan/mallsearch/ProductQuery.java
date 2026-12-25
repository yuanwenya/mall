package com.yuan.mallsearch;
import java.math.BigDecimal;
import java.util.*;
/** Repeated attribute filters: attributes=45:5.8&attributes=46:4G. */
public record ProductQuery(String keyword,Long brandId,Long categoryId,BigDecimal minPrice,BigDecimal maxPrice,
 String sort,Integer pageNum,Integer pageSize,List<String> attributes) {
 public ProductQuery {
  keyword=keyword==null?"":keyword.trim();sort=sort==null?"relevance":sort;
  pageNum=pageNum==null?1:pageNum;pageSize=pageSize==null?20:pageSize;
  attributes=attributes==null?List.of():List.copyOf(attributes);
  if(keyword.length()>100||(brandId!=null&&brandId<=0)||(categoryId!=null&&categoryId<=0)
   ||pageNum<1||pageSize<1||pageSize>100||(long)pageNum*pageSize>10000||attributes.size()>20
   ||!Set.of("relevance","priceAsc","priceDesc","newest").contains(sort))throw new IllegalArgumentException("Invalid search query");
  for(BigDecimal p:Arrays.asList(minPrice,maxPrice))if(p!=null&&(p.signum()<0||p.scale()>2||p.precision()>18))throw new IllegalArgumentException("Invalid price");
  if(minPrice!=null&&maxPrice!=null&&minPrice.compareTo(maxPrice)>0)throw new IllegalArgumentException("Invalid price range");
  for(String a:attributes)if(a==null||!a.matches("[1-9][0-9]{0,17}:.{1,200}"))throw new IllegalArgumentException("Invalid attribute filter");
 }
}

