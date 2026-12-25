package com.yuan.mallsearch;
import com.fasterxml.jackson.databind.*;import com.fasterxml.jackson.core.JsonParser;
import org.springframework.context.annotation.*;import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;import org.slf4j.*;
@Configuration(proxyBeanMethods=false)
public class SearchConfiguration {
 @Bean public ElasticTransport elasticTransport(@Value("${mall.search.es-url}")String url,@Value("${mall.search.es-api-key:}")String key,ObjectMapper mapper){return new ElasticTransport(url,key,mapper);}
 @Bean public ProductIndexRepository productIndexRepository(ElasticTransport es){return new ProductIndexRepository(es);}
 @Bean public ProductSearchService productSearchService(ProductIndexRepository r,ObjectMapper j){return new ProductSearchService(r,j);}
 @Bean public IndexRebuildService indexRebuildService(SearchWorkDao w,ProductProjectionDao d,ProductIndexRepository r){return new IndexRebuildService(w,d,r);}
 @Bean public ApplicationRunner searchMaintenance(IndexRebuildService rebuild,SearchWorkDao work,
  @Value("${mall.search.rebuild-target:}")String target,@Value("${mall.search.replay-product:0}")long replay,
  @Value("${mall.search.release-maintenance:}")String release,@Value("${mall.search.replay-outbox:0}")long outbox,org.springframework.context.ConfigurableApplicationContext context){
  return args->{if(!target.isEmpty()){long count=rebuild.rebuildAndSwitch(target);LoggerFactory.getLogger(getClass()).info("searchRebuild target={} documents={}",target,count);context.close();}
   else if(replay>0){work.replay(replay);context.close();}
   else if(outbox>0){work.replayPublication(outbox);context.close();}
   else if(!release.isEmpty()){work.release(release);context.close();}};
 }
}

