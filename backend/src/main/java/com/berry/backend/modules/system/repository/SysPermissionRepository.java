package com.berry.backend.modules.system.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.berry.backend.common.repository.BaseRepository;
import com.berry.backend.modules.system.entity.SysPermission;
import com.berry.backend.modules.system.enums.SysStatus;
import com.berry.backend.modules.system.mapper.SysPermissionMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 权限仓储
 */
@Repository
public class SysPermissionRepository extends BaseRepository<SysPermissionMapper, SysPermission> {

    public SysPermissionRepository(SysPermissionMapper mapper) {
        super(mapper);
    }

    public List<SysPermission> findByStatusAndDeleted(SysStatus status, Integer deleted) {
        return mapper.selectList(
                Wrappers.<SysPermission>lambdaQuery()
                        .eq(SysPermission::getStatus, status)
                        .eq(SysPermission::getDeleted, deleted)
        );
    }

    public long countByCode(String code) {
        return mapper.countByCode(code);
    }
}
