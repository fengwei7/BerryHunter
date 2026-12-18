package com.berry.backend.modules.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.berry.backend.modules.system.entity.SysUser;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface SysUserMapper extends BaseMapper<SysUser> {

    @Select("SELECT COUNT(*) FROM t_sys_user WHERE username = #{username}")
    long countByUsername(@Param("username") String username);

    @Select("SELECT COUNT(*) FROM t_sys_user WHERE email = #{email}")
    long countByEmail(@Param("email") String email);

    @Select("SELECT COUNT(*) FROM t_sys_user WHERE phone = #{phone}")
    long countByPhone(@Param("phone") String phone);

    @Select("SELECT COUNT(*) FROM t_sys_user WHERE code = #{code}")
    long countByCode(@Param("code") String code);

    @Select("SELECT COUNT(*) FROM t_sys_user WHERE email = #{email} AND id != #{id}")
    long countByEmailAndIdNot(@Param("email") String email, @Param("id") Long id);

    @Select("SELECT COUNT(*) FROM t_sys_user WHERE phone = #{phone} AND id != #{id}")
    long countByPhoneAndIdNot(@Param("phone") String phone, @Param("id") Long id);
}
