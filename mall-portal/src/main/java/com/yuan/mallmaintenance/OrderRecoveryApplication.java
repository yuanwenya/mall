package com.yuan.mallmaintenance;

import com.yuan.mallportal.messaging.MessagingDao;
import com.yuan.mallportal.messaging.OutboxClaimService;
import java.time.Clock;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.mapper.MapperFactoryBean;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.*;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/** No HTTP, consumers, schedulers or automatic replay. Operator reviews exactly one SENT row. */
public final class OrderRecoveryApplication {
    public static void main(String[] args) {
        var parsed=new org.springframework.boot.DefaultApplicationArguments(args);
        var ids=parsed.getOptionValues("outbox.id");
        var confirms=parsed.getOptionValues("broker-loss-confirmed");
        if(ids==null||ids.size()!=1||!ids.get(0).matches("[1-9][0-9]{0,17}")
                ||confirms==null||confirms.size()!=1||!"true".equals(confirms.get(0))) {
            throw new IllegalArgumentException("Review one outbox.id and explicitly confirm broker loss");
        }
        new SpringApplicationBuilder(RecoveryConfiguration.class).web(WebApplicationType.NONE)
                .properties("spring.main.web-application-type=none").run(args).close();
    }
    @Configuration(proxyBeanMethods=false)
    @EnableAutoConfiguration
    @EnableTransactionManagement
    public static class RecoveryConfiguration {
        @Bean public Clock recoveryClock(){return Clock.systemUTC();}
        @Bean public MapperFactoryBean<MessagingDao> messagingDao(SqlSessionFactory factory){
            var bean=new MapperFactoryBean<>(MessagingDao.class);bean.setSqlSessionFactory(factory);return bean;
        }
        @Bean public OutboxClaimService claims(MessagingDao dao,Clock clock){return new OutboxClaimService(dao,clock);}
        @Bean public ApplicationRunner replayOne(OutboxClaimService claims){
            return args->{long id=Long.parseLong(args.getOptionValues("outbox.id").get(0));
                if(!claims.replayConfirmed(id))throw new IllegalStateException("No eligible SENT order event; nothing replayed");
                org.slf4j.LoggerFactory.getLogger(getClass()).warn("operatorRecoveryReplay outboxId={} originalEventIdPreserved=true",id);
            };
        }
    }
}
