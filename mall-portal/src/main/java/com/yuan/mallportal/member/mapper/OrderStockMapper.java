package com.yuan.mallportal.member.mapper;

import org.apache.ibatis.annotations.Param;

/** Called only as part of a complete order transaction. */
public interface OrderStockMapper {
    int reserveSellable(@Param("skuId") long skuId, @Param("quantity") int quantity);
}
