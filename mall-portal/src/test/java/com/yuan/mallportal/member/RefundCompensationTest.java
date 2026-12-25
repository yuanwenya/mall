package com.yuan.mallportal.member;

import com.yuan.mallportal.lifecycle.*;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static org.junit.jupiter.api.Assertions.*;

/** Lease ownership and worker failure paths with an in-memory mapper; no resource connections. */
class RefundCompensationTest {
    static final Clock CLOCK=Clock.fixed(Instant.parse("2026-12-07T00:00:00Z"),ZoneOffset.UTC);
    static class Fixture {
        int attempts, calls, finishes;
        String state="PENDING", token, error;
        LocalDateTime lease, next;
        boolean due=true, providerFails;
        final List<String> keys=new ArrayList<>();
        final OrderLifecycleMapper mapper=(OrderLifecycleMapper)Proxy.newProxyInstance(
            getClass().getClassLoader(),new Class[]{OrderLifecycleMapper.class},(p,m,a)->switch(m.getName()) {
                case "dueRefund" -> due ? new RefundTask(1,42,"payment_0001",new BigDecimal("100.00"),attempts,token):null;
                case "claimRefund" -> { token=(String)a[1];lease=(LocalDateTime)a[3];state="PROCESSING";attempts++;due=false;yield 1; }
                case "finishRefund" -> {
                    if(!"PROCESSING".equals(state)||!Objects.equals(token,a[1]))yield 0;
                    state=(String)a[2];next=(LocalDateTime)a[3];error=(String)a[4];finishes++;yield 1;
                }
                case "deadRefund" -> {state="DEAD";due=false;yield 1;}
                default -> throw new AssertionError(m.getName());
            });
        final RefundCompensationTxService tx=new RefundCompensationTxService(mapper,CLOCK);
        final PaymentAdapter adapter=new PaymentAdapter() {
            public void acceptVerified(PaymentFact f){}
            public PaymentFact query(String sn){return null;}
            public void refund(String key,String payment,BigDecimal amount){
                assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
                calls++;keys.add(key);if(providerFails)throw new IllegalStateException("simulated unknown");
            }
        };
        final RefundCompensationService worker=new RefundCompensationService(tx,adapter);
    }
    @Test void claimAssignsNewTokenAndBoundedLease(){var f=new Fixture();var task=f.tx.claim();assertNotNull(task.claimToken());assertEquals(1,task.attempts());assertEquals(LocalDateTime.ofInstant(CLOCK.instant(),ZoneOffset.UTC).plusSeconds(60),f.lease);assertEquals("PROCESSING",f.state);}
    @Test void successCompletesAndDoesNotRepeatDoneTask(){var f=new Fixture();assertEquals(1,f.worker.runBatch());assertEquals("DONE",f.state);assertEquals(0,f.worker.runBatch());assertEquals(1,f.calls);}
    @Test void unknownRefundRetriesWithStableProviderKey(){var f=new Fixture();f.providerFails=true;assertEquals(1,f.worker.runBatch());assertEquals("RETRY",f.state);assertEquals("IllegalStateException",f.error);assertEquals(LocalDateTime.ofInstant(CLOCK.instant(),ZoneOffset.UTC).plusSeconds(30),f.next);f.providerFails=false;f.due=true;f.worker.runBatch();assertEquals("DONE",f.state);assertEquals(List.of("refund_payment_0001","refund_payment_0001"),f.keys);}
    @Test void reclaimedLeaseRejectsOldCompletion(){var f=new Fixture();var old=f.tx.claim();f.due=true;var newer=f.tx.claim();assertNotEquals(old.claimToken(),newer.claimToken());assertFalse(f.tx.finish(old,true,null));assertEquals("PROCESSING",f.state);assertTrue(f.tx.finish(newer,true,null));}
    @Test void tenthFailureBecomesDead(){var f=new Fixture();f.attempts=9;f.providerFails=true;f.worker.runBatch();assertEquals("DEAD",f.state);assertEquals(10,f.attempts);}
    @Test void crashedTenthAttemptIsNotCalledAnEleventhTime(){var f=new Fixture();f.attempts=10;assertNull(f.tx.claim());assertEquals("DEAD",f.state);assertEquals(0,f.calls);}
}
