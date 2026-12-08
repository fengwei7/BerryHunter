package com.fullstack.backend.modules.system.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fullstack.backend.modules.system.entity.SysPermission;
import com.fullstack.backend.modules.system.mapper.SysPermissionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 权限仓储
 */
@Repository
@RequiredArgsConstructor
public class SysPermissionRepository {

    private final SysPermissionMapper mapper;

    public SysPermission findByCode(String code) {
        return mapper.selectOne(
                Wrappers.<SysPermission>lambdaQuery()
                        .eq(SysPermission::getCode, code)
        );
    }

    public List<SysPermission> findByStatusAndDeleted(Integer status, Integer deleted) {
        return mapper.selectList(
                Wrappers.<SysPermission>lambdaQuery()
                        .eq(SysPermission::getStatus, status)
                        .eq(SysPermission::getDeleted, deleted)
        );
    }

    /** 含软删记录：编码一经占用永不复用 */
    public long countByCode(String code) {
        return mapper.selectCount(
                Wrappers.<SysPermission>query()
                        .eq("code", code)
        );
    }

    public SysPermission findById(Long id) {
        return mapper.selectById(id);
    }

    public List<SysPermission> findAllByIds(List<Long> ids) {
        return mapper.selectBatchIds(ids);
    }

    public List<SysPermission> findAll() {
        return mapper.selectList(null);
    }

    public void save(SysPermission entity) {
        if (entity.getId() == null) {
            mapper.insert(entity);
        } else {
            mapper.updateById(entity);
        }
    }

    public void deleteById(Long id) {
        mapper.deleteById(id);
    }

    public void deleteAll() {
        mapper.delete(null);
    }
}
