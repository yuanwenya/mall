package com.yuan.malladmin.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuan.malladmin.mapper.OutboxMapper;
import com.yuan.malladmin.model.OutboxEvent;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OutboxWriter {
    private final OutboxMapper outboxMapper;
    private final ObjectMapper objectMapper;

    public OutboxWriter(OutboxMapper outboxMapper, ObjectMapper objectMapper) {
        this.outboxMapper = outboxMapper;
        this.objectMapper = objectMapper;
    }

    // 必须加入商品写事务，不允许单独提交一条脱离业务变更的事件。
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public String appendProductInvalidation(Long productId, long productVersion) {
        if (productId == null || productId <= 0 || productVersion < 0) {
            throw new IllegalArgumentException("缓存失效事件的商品id或版本无效");
        }
        if(!"OPEN".equals(outboxMapper.searchWriteMode()))throw new IllegalStateException("商品索引维护中，商品写入已回滚");
        String eventId = UUID.randomUUID().toString().replace("-", "");
        String payload;
        try {
            payload = objectMapper.writeValueAsString(Map.of(
                    "schemaVersion", 1,
                    "eventId", eventId,
                    "aggregateId", productId,
                    "aggregateVersion", productVersion,
                    "occurredAt", Instant.now().toString()));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("缓存失效事件序列化失败", ex);
        }
        OutboxEvent event = new OutboxEvent(eventId, "mall-admin", "PRODUCT",
                productId, productVersion, "CACHE_INVALIDATE", payload);
        if (outboxMapper.insert(event) != 1) {
            throw new IllegalStateException("缓存失效事件写入失败");
        }
        String changedId=UUID.randomUUID().toString().replace("-","");
        String changedPayload;
        try{changedPayload=objectMapper.writeValueAsString(Map.of("schemaVersion",1,"eventId",changedId,"productId",productId,"version",productVersion));}
        catch(JsonProcessingException ex){throw new IllegalStateException("商品搜索事件序列化失败",ex);}
        if(outboxMapper.insert(new OutboxEvent(changedId,"mall-admin","PRODUCT",productId,productVersion,"PRODUCT_CHANGED",changedPayload))!=1)
            throw new IllegalStateException("商品搜索事件写入失败");
        return eventId;
    }
}
