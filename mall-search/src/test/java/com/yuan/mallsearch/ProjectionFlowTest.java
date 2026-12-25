package com.yuan.mallsearch;
import org.junit.jupiter.api.Test;import java.util.*;import static org.junit.jupiter.api.Assertions.*;
class ProjectionFlowTest {
 static class Work extends SearchWorkDao {
  boolean open=true,released;long pending;Task task;Long applied;RuntimeException error;final List<Long> offered=new ArrayList<>();
  Work(){super(null,null);}
  @Override public boolean open(){return open;}
  @Override public void reconcile(long id,long version){offered.add(id);}
  @Override public String maintenance(){open=false;return "owner";}
  @Override public void release(String o){released=true;open=true;}
  @Override public long outstanding(){return pending;}
  @Override public Task claim(){var t=task;task=null;return t;}
  @Override public boolean finish(Task t,Long version,RuntimeException e){applied=version;error=e;return true;}
 }
 static class Products extends ProductProjectionDao {
  Products(){super(null,IndexRepositoryTest.JSON);}
  @Override public long upper(){return 2;}
  @Override public List<Long> page(long after,long upper,int size){return after==0?List.of(1L,2L):List.of();}
  @Override public EsProductDocument loadCurrent(long id){return id==1?IndexRepositoryTest.doc():EsProductDocument.tombstone(2,5);}
 }
 static class Index extends ProductIndexRepository {
  Set<String> current=Set.of();int writes,samples,switches;boolean badCount,writeFailure,unknownSwitch;
  Index(){super(null);}
  @Override public Set<String> targets(){return current;}
  @Override public void create(String t){}
  @Override public void put(String t,EsProductDocument d){if(writeFailure)throw new SearchFailure("offline ES");writes++;}
  @Override public void refresh(String t){}
  @Override public long count(String t){return badCount?0:2;}
  @Override public void verifySample(String t,EsProductDocument d){samples++;}
  @Override public void switchAlias(Set<String> old,String target){switches++;current=Set.of(target);if(unknownSwitch)throw new SearchFailure("response lost");}
 }
 @Test void rebuildCreatesAllRowsVerifiesThenSwitches(){var w=new Work();var i=new Index();assertEquals(2,new IndexRebuildService(w,new Products(),i).rebuildAndSwitch("mall-products-v20261210"));assertEquals(2,i.writes);assertTrue(i.samples>=2);assertEquals(1,i.switches);assertTrue(w.released);}
 @Test void countMismatchPreservesAliasAndReleasesKnownSafeGate(){var w=new Work();var i=new Index();i.current=Set.of("mall-products-v20261209");i.badCount=true;assertThrows(SearchFailure.class,()->new IndexRebuildService(w,new Products(),i).rebuildAndSwitch("mall-products-v20261210"));assertEquals(0,i.switches);assertTrue(w.released);assertEquals(Set.of("mall-products-v20261209"),i.current);}
 @Test void nonBootstrapRequiresPendingTasksToBeDrained(){var w=new Work();w.pending=1;var i=new Index();i.current=Set.of("mall-products-v20261209");assertThrows(SearchFailure.class,()->new IndexRebuildService(w,new Products(),i).rebuildAndSwitch("mall-products-v20261210"));assertEquals(0,i.writes);assertTrue(w.released);}
 @Test void bootstrapCanRebuildBeforeFirstAliasExists(){var w=new Work();w.pending=10;var i=new Index();assertEquals(2,new IndexRebuildService(w,new Products(),i).rebuildAndSwitch("mall-products-v20261210"));}
 @Test void lostAliasResponseRetainsGateForManualInspection(){var w=new Work();var i=new Index();i.unknownSwitch=true;assertThrows(SearchFailure.class,()->new IndexRebuildService(w,new Products(),i).rebuildAndSwitch("mall-products-v20261210"));assertFalse(w.released);assertFalse(w.open);}
 @Test void oldAliasObservationCannotProveTimedOutMutationWillNeverExecute(){var w=new Work();var i=new Index(){@Override public void switchAlias(Set<String> old,String target){throw new SearchFailure("request may still be in flight");}};assertThrows(SearchFailure.class,()->new IndexRebuildService(w,new Products(),i).rebuildAndSwitch("mall-products-v20261210"));assertTrue(i.current.isEmpty());assertFalse(w.released);}
 @Test void workerFailureIsRetainedRatherThanMarkedApplied(){var w=new Work();w.task=new SearchWorkDao.Task(1,4,"token",1);var i=new Index();i.writeFailure=true;new ProductIndexSyncService(w,new Products(),i).runBatch();assertNull(w.applied);assertNotNull(w.error);}
 @Test void workerReadsCurrentVersionRatherThanEventSnapshot(){var w=new Work();w.task=new SearchWorkDao.Task(1,1,"token",1);new ProductIndexSyncService(w,new Products(),new Index()).runBatch();assertEquals(4L,w.applied);assertNull(w.error);}
 @Test void maintenancePreventsWorkerClaims(){var w=new Work();w.open=false;w.task=new SearchWorkDao.Task(1,1,"token",1);new ProductIndexSyncService(w,new Products(),new Index()).runBatch();assertNotNull(w.task);}
 @Test void reconciliationUsesOneFiniteWatermarkAcrossPages(){var w=new Work();int[] upperCalls={0};var p=new Products(){@Override public long upper(){return ++upperCalls[0]==1?101:201;}@Override public List<Long> page(long after,long upper,int size){return java.util.stream.LongStream.rangeClosed(1,201).filter(id->id>after&&id<=upper).limit(size).boxed().toList();}@Override public EsProductDocument loadCurrent(long id){return EsProductDocument.tombstone(id,1);}};var service=new ProductIndexSyncService(w,p,new Index());service.reconcilePage();service.reconcilePage();assertEquals(1,upperCalls[0]);assertEquals(101,w.offered.size());service.reconcilePage();assertEquals(2,upperCalls[0]);assertEquals(1L,w.offered.get(101));}
}

