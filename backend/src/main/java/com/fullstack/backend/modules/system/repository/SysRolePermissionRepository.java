package com.fullstack.backend.modules.system.repository;

import com.fullstack.backend.modules.system.entity.SysRolePermission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SysRolePermissionRepository extends JpaRepository<SysRolePermission, Long> {

    List<SysRolePermission> findByRoleId(Long roleId);

    /** 批量删除立即执行 SQL，避免派生删除延迟 flush 与后续 IDENTITY 插入撞唯一约束 */
    @Modifying
    @Query("delete from SysRolePermission rp where rp.roleId = :roleId")
    int deleteByRoleId(@Param("roleId") Long roleId);

    void deleteByRoleIdAndPermissionId(Long roleId, Long permissionId);

    /** 权限删除时清理全部角色关联 */
    @Modifying
    @Query("delete from SysRolePermission rp where rp.permissionId = :permissionId")
    int deleteByPermissionId(@Param("permissionId") Long permissionId);

    boolean existsByRoleIdAndPermissionId(Long roleId, Long permissionId);

    /** 角色编码变更时同步冗余字段 */
    @Modifying
    @Query("update SysRolePermission rp set rp.roleCode = :roleCode where rp.roleId = :roleId")
    int updateRoleCodeByRoleId(@Param("roleId") Long roleId, @Param("roleCode") String roleCode);

    /** 权限编码变更时同步冗余字段 */
    @Modifying
    @Query("update SysRolePermission rp set rp.permissionCode = :permissionCode where rp.permissionId = :permissionId")
    int updatePermissionCodeByPermissionId(@Param("permissionId") Long permissionId, @Param("permissionCode") String permissionCode);
}
