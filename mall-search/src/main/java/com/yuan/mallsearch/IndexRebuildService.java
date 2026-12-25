package com.yuan.mallsearch;
import java.util.*;
public class IndexRebuildService {
 private final SearchWorkDao work;private final ProductProjectionDao products;private final ProductIndexRepository index;
 public IndexRebuildService(SearchWorkDao w,ProductProjectionDao p,ProductIndexRepository i){work=w;products=p;index=i;}
 public long rebuildAndSwitch(String target){
  ProductIndexRepository.validTarget(target);if(ProductIndexRepository.ALIAS.equals(target))throw new IllegalArgumentException("New physical index required");
  String owner=work.maintenance();boolean safeToRelease=true;Set<String> previous=null;
  try{
   var old=index.targets();previous=old;if(old.contains(target))throw new IllegalArgumentException("Use a new physical index name");
   if(!old.isEmpty()&&work.outstanding()!=0)throw new SearchFailure("Drain pending projection work before rebuild");
   index.create(target);long upper=products.upper(),cursor=0,count=0;var samples=new ArrayList<EsProductDocument>();EsProductDocument last=null;
   while(true){var ids=products.page(cursor,upper,100);if(ids.isEmpty())break;
    for(long id:ids){var doc=products.loadCurrent(id);index.put(target,doc);if(samples.size()<3)samples.add(doc);last=doc;cursor=id;count++;}
   }
   index.refresh(target);
   if(index.count(target)!=count)throw new SearchFailure("Rebuild count mismatch");
   if(last!=null)samples.add(last);for(var sample:samples)index.verifySample(target,sample);
   // The new index is built from current immutable-window DB state, including tombstones.
   safeToRelease=false;index.switchAlias(old,target);safeToRelease=true;return count;
  }catch(RuntimeException failure){
   // Failed HTTP alias mutation may have succeeded remotely; keep the durable gate closed on unknown state.
   // A GET still showing the old alias cannot prove a timed-out mutation will not execute later.
   // Once alias mutation starts, every exception keeps the gate closed for explicit recovery.
   throw failure;
  }finally{if(safeToRelease)work.release(owner);}
 }
}

