package com.yuan.mallcartwriteapi;

import cn.dev33.satoken.dao.SaTokenDao;
import cn.dev33.satoken.dao.SaTokenDaoForRedisTemplate;
import cn.dev33.satoken.stp.StpLogic;
import com.yuan.mallportal.member.session.MemberSessionReader;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class MemberSessionConfiguration {
    @Bean
    public StpLogic cartMemberStpLogic() {
        return new StpLogic("member");
    }

    @Bean
    public MemberSessionReader cartMemberSessionReader(
            @Qualifier("cartMemberStpLogic") StpLogic logic) {
        return new MemberSessionReader(logic);
    }

    @Bean
    public ApplicationRunner verifyCartRedisSessionStore(SaTokenDao dao) {
        return args -> {
            if (!(dao instanceof SaTokenDaoForRedisTemplate)) {
                throw new IllegalStateException("购物车会员会话必须使用Redis存储");
            }
        };
    }
}
