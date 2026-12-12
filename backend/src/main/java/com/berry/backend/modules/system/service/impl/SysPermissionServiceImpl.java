package com.berry.backend.modules.system.service.impl;

import com.berry.backend.common.cache.UserAuthCache;
import com.berry.backend.common.constants.CommonConstants;
import com.berry.backend.common.exception.BusinessException;
import com.berry.backend.modules.system.convert.SysPermissionConvert;
import com.berry.backend.modules.system.dto.PermissionDTO;
import com.berry.backend.modules.system.entity.SysPermission;
import com.berry.backend.modules.system.enums.SysStatus;
import com.berry.backend.modules.system.exception.SystemErrorCode;
import com.berry.backend.modules.system.repository.SysPermissionRepository;
import com.berry.backend.modules.system.repository.SysRolePermissionRepository;
import com.berry.backend.modules.system.service.SysPermissionService;
import com.berry.backend.modules.system.vo.PermissionVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
            throw new BusinessException(SystemErrorCode.PERMISSION_CODE_EXISTS);
        }
        SysPermission permission = sysPermissionConvert.toEntity(dto);
        permission.setParentId(resolveParentId(dto.getParentCode(), permission.getCode()));
        permission.setStatus(permission.getStatus() != null ? permission.getStatus() : SysStatus.ENABLED);
        permission.setDeleted(CommonConstants.DELETED_NO);
        sysPermissionRepository.save(permission);
        log.info("Permission created: {}", permission.getCode());
        return toVOWithParentCode(permission);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PermissionVO update(String code, PermissionDTO dto) {
        SysPermission permission = sysPermissionRepository.findByCode(code);
        if (permission == null) {
            throw new BusinessException(SystemErrorCode.PERMISSION_NOT_FOUND);
        }
        if (!permission.getCode().equals(dto.getCode()) && sysPermissionRepository.countByCode(dto.getCode()) > 0) {
            throw new BusinessException(SystemErrorCode.PERMISSION_CODE_EXISTS);
        }
        String oldCode = permission.getCode();
        sysPermissionConvert.updateEntity(dto, permission);
        // parentCode 显式处理：null=不变，空串=置空，非空=解析为父权限 id
        if (dto.getParentCode() != null) {
            permission.setParentId(resolveParentId(dto.getParentCode(), permission.getCode()));
        }
        sysPermissionRepository.save(permission);

        // 权限编码变更时同步关联表冗余字段
        if (!permission.getCode().equals(oldCode)) {
            sysRolePermissionRepository.updatePermissionCodeByPermissionId(permission.getId(), permission.getCode());
        }
        // 权限变更（含禁用/改码）后立即失效全部鉴权缓存，缓存无 TTL 必须主动清理
        userAuthCache.clear();
        return toVOWithParentCode(permission);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(String code) {
        SysPermission permission = sysPermissionRepository.findByCode(code);
        if (permission == null) {
            throw new BusinessException(SystemErrorCode.PERMISSION_NOT_FOUND);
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
            throw new BusinessException(SystemErrorCode.PERMISSION_NOT_FOUND);
        }
        return toVOWithParentCode(permission);
    }

    @Override
    public List<PermissionVO> listAll() {
        List<SysPermission> list = sysPermissionRepository.findByStatusAndDeleted(SysStatus.ENABLED, CommonConstants.DELETED_NO);
        Map<Long, String> idToCode = new HashMap<>();
        for (SysPermission p : list) {
            idToCode.put(p.getId(), p.getCode());
        }
        List<PermissionVO> voList = sysPermissionConvert.toVOList(list);
        for (int i = 0; i < list.size(); i++) {
            Long parentId = list.get(i).getParentId();
            if (parentId != null) {
                voList.get(i).setParentCode(idToCode.get(parentId));
            }
        }
        return voList;
    }

    /** 对外仅暴露 parentCode：按 parentId 反查父权限编码 */
    private PermissionVO toVOWithParentCode(SysPermission permission) {
        PermissionVO vo = sysPermissionConvert.toVO(permission);
        if (permission.getParentId() != null) {
            SysPermission parent = sysPermissionRepository.findById(permission.getParentId());
            if (parent != null) {
                vo.setParentCode(parent.getCode());
            }
        }
        return vo;
    }

    /** parentCode → parentId（空/null 返回 null；父不存在或指向自身时报错） */
    private Long resolveParentId(String parentCode, String selfCode) {
        if (parentCode == null || parentCode.trim().isEmpty()) {
            return null;
        }
        if (parentCode.equals(selfCode)) {
            throw new BusinessException(SystemErrorCode.PERMISSION_PARENT_SELF);
        }
        SysPermission parent = sysPermissionRepository.findByCode(parentCode);
        if (parent == null) {
            throw new BusinessException(SystemErrorCode.PERMISSION_PARENT_NOT_FOUND, parentCode);
        }
        return parent.getId();
    }
}
