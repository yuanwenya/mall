package com.yuan.mallportal.member.mapper;

import com.yuan.mallportal.member.model.CouponTemplateRow;
import com.yuan.mallportal.pricing.MemberCoupon;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MemberCouponMapper {
    MemberCoupon selectOwnedCoupon(@Param("id") long id, @Param("memberId") long memberId);
    CouponTemplateRow selectTemplate(@Param("couponId") long couponId);
    List<Long> selectSkuIds(@Param("couponId") long couponId);
}
