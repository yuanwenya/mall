package com.yuan.mallportal.member.mapper;
import com.yuan.mallportal.member.model.*;
import java.util.List;
import org.apache.ibatis.annotations.Param;
/** Only a future complete order transaction may compose these writes. Not yet wired into the public API. */
public interface OrderWriteMapper {
    int insertOrder(@Param("row") OrderInsert row);
    int insertItems(@Param("orderId") long orderId, @Param("items") List<OrderItemDraft> items);
}
