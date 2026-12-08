package com.berry.backend.modules.system.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.berry.backend.modules.system.entity.SysRole;
import com.berry.backend.modules.system.enums.SysStatus;
import com.berry.backend.modules.system.mapper.SysRoleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 角色仓储
 */
@Repository
@RequiredArgsConstructor
public class SysRoleRepository {

    private final SysRoleMapper mapper;

    public SysRole findByCode(String code) {
        return mapper.selectOne(
                Wrappers.<SysRole>lambdaQuery()
                        .eq(SysRole::getCode, code)
        );
    }

    public List<SysRole> findByStatusAndDeleted(SysStatus status, Integer deleted) {
        return mapper.selectList(
                Wrappers.<SysRole>lambdaQuery()
                        .eq(SysRole::getStatus, status)
                        .eq(SysRole::getDeleted, deleted)
        );
    }

    /** 含软删记录：编码一经占用永不复用 */
    public long countByCode(String code) {
        return mapper.selectCount(
                Wrappers.<SysRole>query()
                        .eq("code", code)
        );
    }

    public SysRole findById(Long id) {
        return mapper.selectById(id);
    }

    public List<SysRole> findAllByIds(List<Long> ids) {
        return mapper.selectBatchIds(ids);
    }

    public List<SysRole> findAll() {
        return mapper.selectList(null);
    }

    public void save(SysRole entity) {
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
