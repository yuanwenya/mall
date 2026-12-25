package com.yuan.mallauth.service;

import cn.dev33.satoken.exception.NotLoginException;
import com.yuan.mallauth.client.MemberCouponQueryClient;
import com.yuan.mallauth.common.ApiResponse;
import com.yuan.mallauth.dto.*;
import com.yuan.mallauth.exception.AuthUnavailableException;
import com.yuan.mallauth.exception.CouponQueryRejectedException;
import feign.FeignException;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class MemberCouponQueryService {
    private final MemberSessionGateway sessions;
    private final MemberCouponQueryClient client;
    public MemberCouponQueryService(MemberSessionGateway sessions, MemberCouponQueryClient client) {
        this.sessions = sessions;
        this.client = client;
    }

    public MemberCouponPageView list(MemberCouponListQuery query) {
        var identity = sessions.currentSnapshot();
        if (identity == null || identity.id() == null || identity.id() <= 0 || !"member".equals(identity.loginType())
                || identity.authVersion() == null || identity.authVersion() < 0) throw expired();
        if (query == null) throw new CouponQueryRejectedException();
        int page = query.pageNum() == null ? 1 : query.pageNum();
        int size = query.pageSize() == null ? 20 : query.pageSize();
        if (page < 1 || size < 1 || size > 100) throw new CouponQueryRejectedException();
        ApiResponse<MemberCouponPageView> response;
        try {
            response = client.list(new MemberInternalCouponListCommand(identity, page, size));
        } catch (FeignException ex) {
            if (ex.status() == 401) throw expired();
            if (ex.status() == 400) throw new CouponQueryRejectedException();
            throw new AuthUnavailableException();
        }
        if (response != null && response.getCode() == 401) throw expired();
        if (response != null && response.getCode() == 400) throw new CouponQueryRejectedException();
        var data = response == null ? null : response.getData();
        if (response == null || response.getCode() != 200 || data == null || data.total() == null || data.total() < 0
                || !Integer.valueOf(page).equals(data.pageNum()) || !Integer.valueOf(size).equals(data.pageSize())
                || data.items() == null || data.items().size() > size || data.items().stream().anyMatch(java.util.Objects::isNull)) {
            throw new AuthUnavailableException();
        }
        return new MemberCouponPageView(List.copyOf(data.items()), data.total(), page, size);
    }

    private NotLoginException expired() {
        return NotLoginException.newInstance("member", NotLoginException.INVALID_TOKEN, "会员身份已失效，请重新登录", null);
    }
}
