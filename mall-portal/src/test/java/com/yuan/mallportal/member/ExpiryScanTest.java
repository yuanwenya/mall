package com.yuan.mallportal.member;

import com.yuan.mallportal.lifecycle.*;
import java.lang.reflect.Proxy;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import static org.junit.jupiter.api.Assertions.*;

class ExpiryScanTest {
    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-10T00:00:00Z"), ZoneOffset.UTC);
    static final LocalDateTime NOW = LocalDateTime.ofInstant(CLOCK.instant(), ZoneOffset.UTC);
    static class Fixture {
        final TreeMap<Long,ExpiredOrderCandidate> rows = new TreeMap<>();
        final Set<Long> pending = new HashSet<>(), failures = new HashSet<>(), missing = new HashSet<>();
        final Map<Long,String> outcomes = new HashMap<>();
        final List<Long> attempted = new ArrayList<>();
        final List<LocalDateTime> cutoffs = new ArrayList<>();
        int maxCalls, pageCalls; boolean failPage, forcePage, nullResult;
        List<ExpiredOrderCandidate> forced;
        Runnable afterWatermark = () -> {};
        Consumer<Integer> beforePage = n -> {};
        final OrderLifecycleMapper mapper = (OrderLifecycleMapper)Proxy.newProxyInstance(
            getClass().getClassLoader(),new Class[]{OrderLifecycleMapper.class},(p,m,a)->switch(m.getName()) {
                case "maxOrderId" -> {maxCalls++;long max=rows.isEmpty()?0:rows.lastKey();afterWatermark.run();yield max;}
                case "expiredPage" -> {
                    pageCalls++;beforePage.accept(pageCalls);
                    if(failPage)throw new IllegalStateException("offline page failure");
                    cutoffs.add((LocalDateTime)a[0]);
                    if(forcePage)yield forced;
                    yield select((LocalDateTime)a[0],(long)a[1],(LocalDateTime)a[2],(long)a[3]).stream().limit((int)a[4]).toList();
                }
                case "hasExpiredAfter" -> !select((LocalDateTime)a[0],(long)a[1],(LocalDateTime)a[2],(long)a[3]).isEmpty();
                default -> throw new AssertionError(m.getName());
            });
        final OrderCancelTxService cancel = new OrderCancelTxService(null,null,null,CLOCK) {
            @Override public LifecycleResult cancelExpired(long id) {
                assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
                attempted.add(id);
                if(missing.contains(id))throw new OrderNotFoundException();
                if(failures.contains(id))throw new IllegalStateException("offline order failure");
                if(nullResult)return null;
                String result=outcomes.getOrDefault(id,"CANCELLED");
                if(!"NOT_DUE".equals(result))pending.remove(id);
                return new LifecycleResult(id,"CANCELLED".equals(result)?4:1,result);
            }
        };
        void add(long id,LocalDateTime expiry){rows.put(id,new ExpiredOrderCandidate(id,expiry));pending.add(id);}
        List<ExpiredOrderCandidate> select(LocalDateTime cutoff,long upper,LocalDateTime after,long id) {
            return rows.values().stream().filter(r->pending.contains(r.id())&&r.id()<=upper&&!r.expireAt().isAfter(cutoff))
                .filter(r->after==null||r.expireAt().isAfter(after)||r.expireAt().equals(after)&&r.id()>id)
                .sorted(Comparator.comparing(ExpiredOrderCandidate::expireAt).thenComparingLong(ExpiredOrderCandidate::id)).toList();
        }
        OrderExpiryService scanner(int size,int pages){return new OrderExpiryService(mapper,cancel,CLOCK,new ExpiryScanSettings(size,pages,"offline-A"));}
    }
    @Test void emptyDatabaseReportsZero(){var f=new Fixture();var r=f.scanner(2,2).scanWindow();assertEquals(0,r.examined());assertFalse(r.more());assertFalse(r.aborted());}
    @Test void pagesUseExpiryThenIdAndContinueAfterRowsDisappear(){var f=new Fixture();f.add(9,NOW.minusMinutes(2));f.add(1,NOW.minusMinutes(1));f.add(2,NOW.minusMinutes(1));var r=f.scanner(2,3).scanWindow();assertEquals(List.of(9L,1L,2L),f.attempted);assertEquals(3,r.cancelled());assertEquals(2,r.pages());assertFalse(r.more());}
    @Test void futureOrdersAreNotSelected(){var f=new Fixture();f.add(1,NOW.plusSeconds(1));assertEquals(0,f.scanner(2,2).scanWindow().examined());assertTrue(f.pending.contains(1L));}
    @Test void exactCutoffIsEligible(){var f=new Fixture();f.add(1,NOW);assertEquals(1,f.scanner(2,2).scanWindow().cancelled());}
    @Test void fixedWatermarkExcludesNewIdsUntilNextRun(){var f=new Fixture();f.add(1,NOW);f.afterWatermark=()->f.add(2,NOW);var s=f.scanner(2,2);var first=s.scanWindow();assertEquals(1,first.upperId());assertEquals(List.of(1L),f.attempted);f.afterWatermark=()->{};assertEquals(1,s.scanWindow().cancelled());assertEquals(List.of(1L,2L),f.attempted);}
    @Test void failedPrefixCannotStarveLaterPagesOrRuns(){var f=new Fixture();for(long id=1;id<=5;id++)f.add(id,NOW);f.failures.addAll(Set.of(1L,2L));var s=f.scanner(2,1);var a=s.scanWindow();assertEquals(2,a.failed());assertTrue(a.more());assertEquals(2,s.scanWindow().cancelled());assertEquals(1,s.scanWindow().cancelled());assertEquals(2,s.scanWindow().failed());assertEquals(List.of(1L,2L,3L,4L,5L,1L,2L),f.attempted);}
    @Test void oneFailedOrderDoesNotRollBackOtherOrders(){var f=new Fixture();f.add(1,NOW);f.add(2,NOW);f.failures.add(1L);var r=f.scanner(2,1).scanWindow();assertEquals(1,r.failed());assertEquals(1,r.cancelled());assertTrue(f.pending.contains(1L));assertFalse(f.pending.contains(2L));}
    @Test void continuingArrivalsDoNotExtendTheFrozenPassAndStarveOldFailures(){var f=new Fixture();for(long id=1;id<=5;id++)f.add(id,NOW);f.failures.add(1L);f.beforePage=n->f.add(100L+n,NOW);var s=f.scanner(2,1);s.scanWindow();s.scanWindow();var end=s.scanWindow();assertFalse(end.more());assertEquals(List.of(1L,2L,3L,4L,5L),f.attempted);assertEquals(1,f.maxCalls);assertEquals(1,s.scanWindow().failed());assertEquals(1L,f.attempted.get(5));}
    @Test void countsDifferentOutcomesRatherThanAllAsCancelled(){var f=new Fixture();for(long id=1;id<=6;id++)f.add(id,NOW);f.outcomes.put(2L,"ALREADY_CANCELLED");f.outcomes.put(3L,"SKIPPED");f.outcomes.put(4L,"NOT_DUE");f.missing.add(5L);f.failures.add(6L);var r=f.scanner(6,1).scanWindow();assertEquals(6,r.examined());assertEquals(1,r.cancelled());assertEquals(1,r.alreadyCancelled());assertEquals(1,r.skipped());assertEquals(1,r.notDue());assertEquals(1,r.missing());assertEquals(1,r.failed());}
    @Test void queryFailureAbortsRunAndReleasesLocalGate(){var f=new Fixture();f.add(1,NOW);var s=f.scanner(2,1);f.failPage=true;assertTrue(s.scanWindow().aborted());f.failPage=false;var r=s.scanWindow();assertFalse(r.overlapping());assertEquals(1,r.cancelled());}
    @Test void restartLosesOnlyCursorNotDatabaseWork(){var f=new Fixture();f.add(1,NOW);f.add(2,NOW);f.failures.add(1L);f.scanner(1,1).scanWindow();f.failures.clear();assertEquals(2,f.scanner(2,2).scanWindow().cancelled());}
    @Test void outerTransactionIsRejected(){var f=new Fixture();TransactionSynchronizationManager.setActualTransactionActive(true);try{assertThrows(IllegalStateException.class,()->f.scanner(2,1).scanWindow());assertEquals(0,f.maxCalls);}finally{TransactionSynchronizationManager.clear();}}
    @Test void malformedAndNonAdvancingPagesAbortWithoutCancelling(){for(var page:Arrays.<List<ExpiredOrderCandidate>>asList(null,List.of(new ExpiredOrderCandidate(1,NOW.plusSeconds(1))),List.of(new ExpiredOrderCandidate(2,NOW),new ExpiredOrderCandidate(1,NOW)))){var f=new Fixture();f.add(1,NOW);f.add(2,NOW);f.forcePage=true;f.forced=page;assertTrue(f.scanner(2,2).scanWindow().aborted());assertTrue(f.attempted.isEmpty());}}
    @Test void repeatedBadResultIsReportedFailed(){var f=new Fixture();f.add(1,NOW);f.nullResult=true;assertEquals(1,f.scanner(2,1).scanWindow().failed());}
    @Test void compatibilityCountMeansActualCancellation(){var f=new Fixture();f.add(1,NOW);f.add(2,NOW);f.outcomes.put(2L,"SKIPPED");assertEquals(1,f.scanner(2,1).scan());}
    @Test void lastReportPublishesImmutableSnapshot(){var f=new Fixture();f.add(1,NOW);var s=f.scanner(2,1);var report=s.scanWindow();assertSame(report,s.lastReport());assertEquals("offline-A",report.instanceId());assertNotNull(report.runId());assertEquals(NOW,report.cutoff());}
    @Test void disabledJobNeverQueriesAndEnabledJobDelegates(){var f=new Fixture();var service=f.scanner(2,1);new ExpiredOrderScanJob(service,false).scanPage();assertEquals(0,f.maxCalls);new ExpiredOrderScanJob(service,true).scanPage();assertEquals(1,f.maxCalls);}
    @Test void settingsAreBounded(){assertThrows(IllegalArgumentException.class,()->new ExpiryScanSettings(0,1,"A"));assertThrows(IllegalArgumentException.class,()->new ExpiryScanSettings(101,1,"A"));assertThrows(IllegalArgumentException.class,()->new ExpiryScanSettings(1,21,"A"));assertThrows(IllegalArgumentException.class,()->new ExpiryScanSettings(1,1,"bad id"));assertEquals(20,ExpiryScanSettings.defaults().pageSize());}
    @Test void localOverlappingCallReturnsWithoutStealingWork()throws Exception{
        var f=new Fixture();f.add(1,NOW);var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
        f.beforePage=n->{entered.countDown();try{assertTrue(release.await(3,TimeUnit.SECONDS));}catch(InterruptedException e){throw new RuntimeException(e);}};
        var s=f.scanner(2,1);var pool=Executors.newSingleThreadExecutor();
        try{var first=pool.submit(s::scanWindow);assertTrue(entered.await(3,TimeUnit.SECONDS));var other=s.scanWindow();assertTrue(other.overlapping());assertEquals(0,other.examined());release.countDown();assertEquals(1,first.get(3,TimeUnit.SECONDS).cancelled());assertEquals(List.of(1L),f.attempted);}
        finally{release.countDown();pool.shutdownNow();}
    }
    @Test void mapperUsesKeysetNoOffsetNoOuterRowLocks()throws Exception{
        var c=new Configuration();try(var in=getClass().getClassLoader().getResourceAsStream("mapper/OrderLifecycleMapper.xml")){new XMLMapperBuilder(in,c,"lifecycle",c.getSqlFragments()).parse();}
        var args=new HashMap<String,Object>();args.put("cutoff",NOW);args.put("upper",20L);args.put("afterExpiry",null);args.put("afterId",0L);args.put("limit",2);
        String p="com.yuan.mallportal.lifecycle.OrderLifecycleMapper.";
        var first=c.getMappedStatement(p+"expiredPage").getBoundSql(args).getSql().replaceAll("\\s+"," ");
        assertTrue(first.contains("status=0 AND expire_at<=? AND id<=?"));assertTrue(first.contains("ORDER BY expire_at,id LIMIT ?"));assertFalse(first.contains("OFFSET"));assertFalse(first.contains("FOR UPDATE"));
        args.put("afterExpiry",NOW.minusMinutes(1));args.put("afterId",9L);
        var next=c.getMappedStatement(p+"expiredPage").getBoundSql(args).getSql();assertTrue(next.contains("expire_at>? OR (expire_at=? AND id>?)"));
        assertTrue(c.getMappedStatement(p+"hasExpiredAfter").getBoundSql(args).getSql().contains("EXISTS"));
    }
}

