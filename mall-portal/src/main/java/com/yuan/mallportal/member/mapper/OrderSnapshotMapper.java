package com.yuan.mallportal.member.mapper;
import com.yuan.mallportal.member.model.OrderSkuSnapshot;
import java.util.List;
import org.apache.ibatis.annotations.Param;
public interface OrderSnapshotMapper {
    List<OrderSkuSnapshot> selectSellable(@Param("skuIds") List<Long> skuIds);
    List<OrderSkuSnapshot> lockSellable(@Param("skuIds") List<Long> skuIds);
}
