package com.yuan.malladmin.mapper;

import com.yuan.malladmin.export.*;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ExportDao {
    int lockAdmission();
    long liveCount(@Param("owner") Long owner);
    long upperProductId();
    int insert(@Param("id") String id, @Param("owner") long owner,
            @Param("query") String query, @Param("trace") String trace, @Param("ttl") int ttl,
            @Param("upper") long upper);
    ExportJob find(@Param("id") String id);
    ExportJob findOwned(@Param("id") String id, @Param("owner") long owner);
    ExportJob selectClaim(@Param("maxAttempts") int maxAttempts);
    int claim(@Param("id") String id, @Param("token") String token,
            @Param("lease") int lease, @Param("timeout") int timeout);
    int releaseRejected(@Param("id") String id, @Param("token") String token);
    int heartbeat(@Param("id") String id, @Param("token") String token, @Param("lease") int lease);
    int progress(@Param("id") String id, @Param("token") String token,
            @Param("last") long last, @Param("rows") long rows, @Param("lease") int lease);
    int complete(@Param("id") String id, @Param("token") String token,
            @Param("name") String name, @Param("size") long size, @Param("sha") String sha);
    int stop(@Param("id") String id, @Param("token") String token,
            @Param("state") String state, @Param("error") String error);
    int cancel(@Param("id") String id, @Param("owner") long owner);
    int expireAndExhaust(@Param("maxAttempts") int maxAttempts);
    int keepFile(@Param("id") String id, @Param("token") String token, @Param("name") String name);
    List<ExportRow> page(@Param("query") ExportQuery query, @Param("after") long after,
            @Param("upper") long upper, @Param("limit") int limit);
    String upperJobId();
    List<String> cleanupIds(@Param("after") String after, @Param("upper") String upper);
}
