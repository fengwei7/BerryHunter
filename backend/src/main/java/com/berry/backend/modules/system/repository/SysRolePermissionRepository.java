package com.berry.backend.modules.system.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.berry.backend.modules.system.entity.SysRolePermission;
import com.berry.backend.modules.system.mapper.SysRolePermissionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 角色权限关联仓储
 */
@Repository
@RequiredArgsConstructor
public class SysRolePermissionRepository {

    private final SysRolePermissionMapper mapper;

    public List<SysRolePermission> findByRoleId(Long roleId) {
        return mapper.selectList(
                Wrappers.<SysRolePermission>lambdaQuery()
                        .eq(SysRolePermission::getRoleId, roleId)
        );
    }

    public List<SysRolePermission> findByRoleIds(List<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        return mapper.selectList(
                Wrappers.<SysRolePermission>lambdaQuery()
                        .in(SysRolePermission::getRoleId, roleIds)
        );
    }

    public void deleteByRoleId(Long roleId) {
        mapper.delete(
                Wrappers.<SysRolePermission>lambdaQuery()
                        .eq(SysRolePermission::getRoleId, roleId)
        );
    }

    public void deleteByRoleIdAndPermissionId(Long roleId, Long permissionId) {
        mapper.delete(
                Wrappers.<SysRolePermission>lambdaQuery()
                        .eq(SysRolePermission::getRoleId, roleId)
                        .eq(SysRolePermission::getPermissionId, permissionId)
        );
    }

    public void deleteByPermissionId(Long permissionId) {
        mapper.delete(
                Wrappers.<SysRolePermission>lambdaQuery()
                        .eq(SysRolePermission::getPermissionId, permissionId)
        );
    }

    public boolean existsByRoleIdAndPermissionId(Long roleId, Long permissionId) {
        return mapper.selectCount(
                Wrappers.<SysRolePermission>lambdaQuery()
                        .eq(SysRolePermission::getRoleId, roleId)
                        .eq(SysRolePermission::getPermissionId, permissionId)
        ) > 0;
    }

    public void updateRoleCodeByRoleId(Long roleId, String roleCode) {
        SysRolePermission entity = new SysRolePermission();
        entity.setRoleCode(roleCode);
        mapper.update(entity,
                Wrappers.<SysRolePermission>lambdaQuery()
                        .eq(SysRolePermission::getRoleId, roleId)
        );
    }

    public void updatePermissionCodeByPermissionId(Long permissionId, String permissionCode) {
        SysRolePermission entity = new SysRolePermission();
        entity.setPermissionCode(permissionCode);
        mapper.update(entity,
                Wrappers.<SysRolePermission>lambdaQuery()
                        .eq(SysRolePermission::getPermissionId, permissionId)
        );
    }

    public void save(SysRolePermission entity) {
        if (entity.getId() == null) {
            mapper.insert(entity);
        } else {
            mapper.updateById(entity);
        }
    }

    public List<SysRolePermission> findAll() {
        return mapper.selectList(null);
    }

    public void deleteAll() {
        mapper.delete(null);
    }
}
