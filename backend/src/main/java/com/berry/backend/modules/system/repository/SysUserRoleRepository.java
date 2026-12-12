package com.berry.backend.modules.system.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.berry.backend.modules.system.entity.SysUserRole;
import com.berry.backend.modules.system.mapper.SysUserRoleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.List;

/**
 * 用户角色关联仓储
 */
@Repository
@RequiredArgsConstructor
public class SysUserRoleRepository {

    private final SysUserRoleMapper mapper;

    public List<SysUserRole> findByUserId(Long userId) {
        return mapper.selectList(
                Wrappers.<SysUserRole>lambdaQuery()
                        .eq(SysUserRole::getUserId, userId)
        );
    }

    /** 批量查用户角色关联（列表页填充 roles 用，避免 N+1） */
    public List<SysUserRole> findByUserIds(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyList();
        }
        return mapper.selectList(
                Wrappers.<SysUserRole>lambdaQuery()
                        .in(SysUserRole::getUserId, userIds)
        );
    }

    public List<SysUserRole> findByRoleId(Long roleId) {
        return mapper.selectList(
                Wrappers.<SysUserRole>lambdaQuery()
                        .eq(SysUserRole::getRoleId, roleId)
        );
    }

    public void deleteByUserIdAndRoleId(Long userId, Long roleId) {
        mapper.delete(
                Wrappers.<SysUserRole>lambdaQuery()
                        .eq(SysUserRole::getUserId, userId)
                        .eq(SysUserRole::getRoleId, roleId)
        );
    }

    public void deleteByUserId(Long userId) {
        mapper.delete(
                Wrappers.<SysUserRole>lambdaQuery()
                        .eq(SysUserRole::getUserId, userId)
        );
    }

    public boolean existsByUserIdAndRoleId(Long userId, Long roleId) {
        return mapper.selectCount(
                Wrappers.<SysUserRole>lambdaQuery()
                        .eq(SysUserRole::getUserId, userId)
                        .eq(SysUserRole::getRoleId, roleId)
        ) > 0;
    }

    public void updateRoleCodeByRoleId(Long roleId, String roleCode) {
        SysUserRole entity = new SysUserRole();
        entity.setRoleCode(roleCode);
        mapper.update(entity,
                Wrappers.<SysUserRole>lambdaQuery()
                        .eq(SysUserRole::getRoleId, roleId)
        );
    }

    public void save(SysUserRole entity) {
        if (entity.getId() == null) {
            mapper.insert(entity);
        } else {
            mapper.updateById(entity);
        }
    }

    public List<SysUserRole> findAll() {
        return mapper.selectList(null);
    }

    public void deleteAll() {
        mapper.delete(null);
    }
}
