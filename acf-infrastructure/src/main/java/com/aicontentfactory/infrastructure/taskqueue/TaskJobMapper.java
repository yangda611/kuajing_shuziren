package com.aicontentfactory.infrastructure.taskqueue;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TaskJobMapper extends BaseMapper<TaskJobDO> {
}
