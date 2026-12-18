package com.berry.backend.modules.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.berry.backend.modules.system.entity.SysPermission;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface SysPermissionMapper extends BaseMapper<SysPermission> {

    @Select("SELECT COUNT(*) FROM t_sys_permission WHERE code = #{code}")
    long countByCode(@Param("code") String code);
}
