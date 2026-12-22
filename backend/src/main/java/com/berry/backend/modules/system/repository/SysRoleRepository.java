package com.berry.backend.modules.system.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.berry.backend.common.repository.BaseRepository;
import com.berry.backend.modules.system.entity.SysRole;
import com.berry.backend.modules.system.enums.SysStatus;
import com.berry.backend.modules.system.mapper.SysRoleMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 角色仓储
 */
@Repository
public class SysRoleRepository extends BaseRepository<SysRoleMapper, SysRole> {

    public SysRoleRepository(SysRoleMapper mapper) {
        super(mapper);
    }

    public List<SysRole> findByStatusAndDeleted(SysStatus status, Integer deleted) {
        return mapper.selectList(
                Wrappers.<SysRole>lambdaQuery()
                        .eq(SysRole::getStatus, status)
                        .eq(SysRole::getDeleted, deleted)
        );
    }

    public long countByCode(String code) {
        return mapper.countByCode(code);
    }
}
