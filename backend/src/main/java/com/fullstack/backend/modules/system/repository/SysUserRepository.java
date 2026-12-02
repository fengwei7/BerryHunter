package com.fullstack.backend.modules.system.repository;

import com.fullstack.backend.modules.system.entity.SysUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SysUserRepository extends JpaRepository<SysUser, Long> {

    Optional<SysUser> findByUsername(String username);

    Optional<SysUser> findOneById(Long id);

    // native COUNT 查询故意包含软删除记录：用户名/邮箱/手机号/编码一经占用永不复用
    // 不用 SELECT EXISTS：SQLite 返回 Integer 无法映射为 boolean

    @Query(value = "SELECT COUNT(1) FROM sys_user WHERE username = :username", nativeQuery = true)
    long countByUsername(@Param("username") String username);

    @Query(value = "SELECT COUNT(1) FROM sys_user WHERE email = :email", nativeQuery = true)
    long countByEmail(@Param("email") String email);

    @Query(value = "SELECT COUNT(1) FROM sys_user WHERE phone = :phone", nativeQuery = true)
    long countByPhone(@Param("phone") String phone);

    @Query(value = "SELECT COUNT(1) FROM sys_user WHERE code = :code", nativeQuery = true)
    long countByCode(@Param("code") String code);

    @Query(value = "SELECT COUNT(1) FROM sys_user WHERE email = :email AND id <> :id", nativeQuery = true)
    long countByEmailAndIdNot(@Param("email") String email, @Param("id") Long id);

    @Query(value = "SELECT COUNT(1) FROM sys_user WHERE phone = :phone AND id <> :id", nativeQuery = true)
    long countByPhoneAndIdNot(@Param("phone") String phone, @Param("id") Long id);

    @Query(value = "SELECT COUNT(1) FROM sys_user WHERE role = 'admin' AND deleted = 0", nativeQuery = true)
    long countActiveAdmin();
}