package com.yuan.malladmin.mapper;

import com.yuan.malladmin.model.OutboxEvent;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface OutboxMapper {
    String searchWriteMode();
    int insert(OutboxEvent event);
}
