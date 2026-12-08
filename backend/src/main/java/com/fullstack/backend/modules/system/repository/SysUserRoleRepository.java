package com.fullstack.backend.modules.system.repository;

import com.fullstack.backend.modules.system.entity.SysUserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SysUserRoleRepository extends JpaRepository<SysUserRole, Long> {

    List<SysUserRole> findByUserId(Long userId);

    List<SysUserRole> findByRoleId(Long roleId);

    void deleteByUserIdAndRoleId(Long userId, Long roleId);

    /** 批量删除立即执行 SQL，避免派生删除延迟 flush 与后续 IDENTITY 插入撞唯一约束 */
    @Modifying
    @Query("delete from SysUserRole ur where ur.userId = :userId")
    int deleteByUserId(@Param("userId") Long userId);

    boolean existsByUserIdAndRoleId(Long userId, Long roleId);

    /** 角色编码变更时同步冗余字段 */
    @Modifying
    @Query("update SysUserRole ur set ur.roleCode = :roleCode where ur.roleId = :roleId")
    int updateRoleCodeByRoleId(@Param("roleId") Long roleId, @Param("roleCode") String roleCode);
}
