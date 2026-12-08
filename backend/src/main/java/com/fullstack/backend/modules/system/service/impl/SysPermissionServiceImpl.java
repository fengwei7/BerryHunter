package com.fullstack.backend.modules.system.service.impl;

import com.fullstack.backend.common.cache.UserAuthCache;
import com.fullstack.backend.common.constants.CommonConstants;
import com.fullstack.backend.common.exception.BusinessException;
import com.fullstack.backend.modules.system.convert.SysPermissionConvert;
import com.fullstack.backend.modules.system.dto.PermissionDTO;
import com.fullstack.backend.modules.system.entity.SysPermission;
import com.fullstack.backend.modules.system.repository.SysPermissionRepository;
import com.fullstack.backend.modules.system.repository.SysRolePermissionRepository;
import com.fullstack.backend.modules.system.service.SysPermissionService;
import com.fullstack.backend.modules.system.vo.PermissionVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SysPermissionServiceImpl implements SysPermissionService {

    private final SysPermissionRepository sysPermissionRepository;
    private final SysPermissionConvert sysPermissionConvert;
    private final SysRolePermissionRepository sysRolePermissionRepository;
    private final UserAuthCache userAuthCache;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PermissionVO create(PermissionDTO dto) {
        if (sysPermissionRepository.countByCode(dto.getCode()) > 0) {
            throw new BusinessException("权限编码已存在");
        }
        SysPermission permission = sysPermissionConvert.toEntity(dto);
        permission.setStatus(permission.getStatus() != null ? permission.getStatus() : CommonConstants.STATUS_ENABLED);
        permission.setDeleted(CommonConstants.DELETED_NO);
        sysPermissionRepository.save(permission);
        log.info("Permission created: {}", permission.getCode());
        return sysPermissionConvert.toVO(permission);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PermissionVO update(String code, PermissionDTO dto) {
        SysPermission permission = sysPermissionRepository.findByCode(code);
        if (permission == null) {
            throw new BusinessException("权限不存在");
        }
        if (!permission.getCode().equals(dto.getCode()) && sysPermissionRepository.countByCode(dto.getCode()) > 0) {
            throw new BusinessException("权限编码已存在");
        }
        String oldCode = permission.getCode();
        sysPermissionConvert.updateEntity(dto, permission);
        sysPermissionRepository.save(permission);

        // 权限编码变更时同步关联表冗余字段
        if (!permission.getCode().equals(oldCode)) {
            sysRolePermissionRepository.updatePermissionCodeByPermissionId(permission.getId(), permission.getCode());
        }
        // 权限变更（含禁用/改码）后立即失效全部鉴权缓存，缓存无 TTL 必须主动清理
        userAuthCache.clear();
        return sysPermissionConvert.toVO(permission);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(String code) {
        SysPermission permission = sysPermissionRepository.findByCode(code);
        if (permission == null) {
            throw new BusinessException("权限不存在");
        }
        permission.setDeleted(1);
        sysPermissionRepository.save(permission);
        // 清理角色关联并失效鉴权缓存，避免已删除权限在缓存中永久有效
        sysRolePermissionRepository.deleteByPermissionId(permission.getId());
        userAuthCache.clear();
        log.info("Permission deleted: {}", permission.getCode());
    }

    @Override
    public PermissionVO findByCode(String code) {
        SysPermission permission = sysPermissionRepository.findByCode(code);
        if (permission == null) {
            throw new BusinessException("权限不存在");
        }
        return sysPermissionConvert.toVO(permission);
    }

    @Override
    public List<PermissionVO> listAll() {
        List<SysPermission> list = sysPermissionRepository.findByStatusAndDeleted(CommonConstants.STATUS_ENABLED, CommonConstants.DELETED_NO);
        return sysPermissionConvert.toVOList(list);
    }
}
