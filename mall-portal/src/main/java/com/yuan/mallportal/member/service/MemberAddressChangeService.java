package com.yuan.mallportal.member.service;

import com.yuan.mallportal.member.exception.MemberAccessRejectedException;
import com.yuan.mallportal.member.exception.MemberAddressNotFoundException;
import com.yuan.mallportal.member.mapper.MemberAddressChangeMapper;
import com.yuan.mallportal.member.model.MemberIdentity;
import com.yuan.mallportal.member.model.MemberReceiveAddress;
import com.yuan.mallportal.member.web.MemberAddressAddCommand;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MemberAddressChangeService {
    private final MemberAddressChangeMapper mapper;

    public MemberAddressChangeService(MemberAddressChangeMapper mapper) { this.mapper = mapper; }

    @Transactional(rollbackFor = Exception.class)
    public int update(MemberIdentity identity, long id, MemberAddressAddCommand command) {
        if (id <= 0 || command == null) throw new IllegalArgumentException("地址编号或内容无效");
        lockMember(identity);
        var old = requireOwned(identity.id(), id);
        var expected = new MemberReceiveAddress(id, identity.id(), command.name(), command.phoneNumber(),
                command.defaultStatus(), command.postCode(), command.province(), command.city(),
                command.region(), command.detailAddress());
        if (command.defaultStatus() == 1 && mapper.clearOtherDefaults(identity.id(), id) < 0) {
            throw new IllegalStateException("默认地址更新行数异常");
        }
        if (!expected.equals(old) && mapper.updateOwned(identity.id(), id, command) != 1) {
            throw new IllegalStateException("地址更新行数异常");
        }
        if (!expected.equals(mapper.selectOwnedForUpdate(identity.id(), id))) {
            throw new IllegalStateException("地址更新结果异常");
        }
        return 1;
    }

    @Transactional(rollbackFor = Exception.class)
    public int delete(MemberIdentity identity, long id) {
        if (id <= 0) throw new IllegalArgumentException("地址编号无效");
        lockMember(identity);
        requireOwned(identity.id(), id);
        if (mapper.deleteOwned(identity.id(), id) != 1) throw new IllegalStateException("地址删除行数异常");
        return 1;
    }

    private void lockMember(MemberIdentity identity) {
        if (identity == null || identity.id() <= 0 || identity.authVersion() < 0 || !"member".equals(identity.loginType())) {
            throw new MemberAccessRejectedException();
        }
        Long id = mapper.lockActiveMember(identity.id(), identity.authVersion());
        if (id == null) throw new MemberAccessRejectedException();
        if (id.longValue() != identity.id()) throw new IllegalStateException("会员锁定结果异常");
    }

    private MemberReceiveAddress requireOwned(long memberId, long id) {
        var row = mapper.selectOwnedForUpdate(memberId, id);
        if (row == null) throw new MemberAddressNotFoundException();
        if (row.id() != id || row.memberId() != memberId) throw new IllegalStateException("地址归属异常");
        return row;
    }
}
