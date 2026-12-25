package com.yuan.mallportal.member.web;

/** Public input has no address ID or member ID. */
public record MemberAddressAddCommand(String name, String phoneNumber, Integer defaultStatus,
                                      String postCode, String province, String city,
                                      String region, String detailAddress) {
    public MemberAddressAddCommand {
        name = required(name, 64, "收货人");
        phoneNumber = required(phoneNumber, 32, "电话");
        province = required(province, 64, "省份");
        city = required(city, 64, "城市");
        region = required(region, 64, "区县");
        detailAddress = required(detailAddress, 255, "详细地址");
        postCode = postCode == null ? "" : postCode.trim();
        if (postCode.length() > 12 || defaultStatus == null || (defaultStatus != 0 && defaultStatus != 1)) {
            throw new IllegalArgumentException("邮编或默认状态无效");
        }
    }

    private static String required(String value, int max, String label) {
        if (value == null) throw new IllegalArgumentException(label + "不能为空");
        String normalized = value.trim();
        if (normalized.isBlank() || normalized.length() > max) throw new IllegalArgumentException(label + "无效");
        return normalized;
    }
}
