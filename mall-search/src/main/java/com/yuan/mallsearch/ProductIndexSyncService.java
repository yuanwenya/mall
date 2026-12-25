package com.yuan.mallsearch;
import org.slf4j.*;import org.springframework.scheduling.annotation.Scheduled;
public class ProductIndexSyncService {
 private static final Logger log=LoggerFactory.getLogger(ProductIndexSyncService.class);
 private final SearchWorkDao work;private final ProductProjectionDao products;private final ProductIndexRepository index;
 private long reconcileCursor,reconcileUpper=-1;
 public ProductIndexSyncService(SearchWorkDao w,ProductProjectionDao p,ProductIndexRepository i){work=w;products=p;index=i;}
 @Scheduled(fixedDelayString="${mall.search.sync-delay-ms:3000}",initialDelay=10000)
 public void runBatch(){
  if(!work.open())return;
  for(int n=0;n<20;n++){if(!work.open())return;var task=work.claim();if(task==null)return;Long applied=null;RuntimeException error=null;
   try{var doc=products.loadCurrent(task.id());if(doc.version()<task.requested())throw new SearchFailure("Projection behind event");index.put(ProductIndexRepository.ALIAS,doc);applied=doc.version();}
   catch(RuntimeException e){error=e;log.warn("searchSync product={} attempt={} type={}",task.id(),task.attempts(),e.getClass().getSimpleName());}
   if(!work.finish(task,applied,error))log.warn("searchSync staleClaim product={}",task.id());
   if(error!=null&&task.attempts()>=10)log.error("searchSync DEAD product={}",task.id());
  }
 }
 @Scheduled(fixedDelayString="${mall.search.reconcile-delay-ms:30000}",initialDelay=10000)
 public void reconcilePage(){
  if(!work.open())return;
  if(reconcileUpper<0)reconcileUpper=products.upper();
  var ids=products.page(reconcileCursor,reconcileUpper,100);
  for(long id:ids){var doc=products.loadCurrent(id);work.reconcile(id,doc.version());reconcileCursor=id;}
  if(ids.size()<100||reconcileCursor>=reconcileUpper){reconcileCursor=0;reconcileUpper=-1;}
 }
}

