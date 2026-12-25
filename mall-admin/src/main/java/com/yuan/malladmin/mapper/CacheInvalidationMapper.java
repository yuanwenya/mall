package com.yuan.malladmin.mapper;

import com.yuan.malladmin.model.CacheInvalidationTask;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CacheInvalidationMapper {
    CacheInvalidationTask selectDueForUpdate();
    int claim(@Param("id") Long id, @Param("owner") String owner,
            @Param("leaseSeconds") int leaseSeconds);
    int markExhausted(@Param("id") Long id);
    int markDone(@Param("id") Long id, @Param("owner") String owner);
    int markFailed(@Param("id") Long id, @Param("owner") String owner,
            @Param("state") String state, @Param("delaySeconds") long delaySeconds,
            @Param("error") String error);
}
