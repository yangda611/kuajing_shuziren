package com.aicontentfactory.infrastructure.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * 用户表 MyBatis-Plus Mapper。
 * 继承 BaseMapper 获得 CRUD 基本能力，复杂查询通过 XML 或 LambdaQueryWrapper。
 * 通过 AcfApplication 上的 @MapperScan 扫描注册，无需这里单独加 @Mapper。
 */
public interface UserMapper extends BaseMapper<UserDO> {
}
