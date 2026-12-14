package com.berry.backend.modules.system.service.impl;

import com.berry.backend.common.cache.UserAuthCache;
import com.berry.backend.common.constants.CommonConstants;
import com.berry.backend.common.exception.BusinessException;
import com.berry.backend.modules.system.convert.SysRoleConvert;
import com.berry.backend.modules.system.dto.RoleDTO;
import com.berry.backend.modules.system.entity.SysPermission;
import com.berry.backend.modules.system.entity.SysRole;
import com.berry.backend.modules.system.entity.SysRolePermission;
import com.berry.backend.modules.system.entity.SysUserRole;
import com.berry.backend.modules.system.enums.SysStatus;
import com.berry.backend.modules.system.exception.SystemErrorCode;
import com.berry.backend.modules.system.repository.SysPermissionRepository;
import com.berry.backend.modules.system.repository.SysRolePermissionRepository;
import com.berry.backend.modules.system.repository.SysRoleRepository;
import com.berry.backend.modules.system.repository.SysUserRoleRepository;
import com.berry.backend.modules.system.service.SysRoleService;
import com.berry.backend.modules.system.vo.RoleVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SysRoleServiceImpl implements SysRoleService {

    private final SysRoleRepository sysRoleRepository;
    private final SysRoleConvert sysRoleConvert;
    private final SysRolePermissionRepository sysRolePermissionRepository;
    private final SysPermissionRepository sysPermissionRepository;
    private final SysUserRoleRepository sysUserRoleRepository;
    private final UserAuthCache userAuthCache;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoleVO create(RoleDTO dto) {
        if (sysRoleRepository.countByCode(dto.getCode()) > 0) {
            throw new BusinessException(SystemErrorCode.ROLE_CODE_EXISTS);
        }
        SysRole role = sysRoleConvert.toEntity(dto);
        role.setStatus(role.getStatus() != null ? role.getStatus() : SysStatus.ENABLED);
        role.setDeleted(CommonConstants.DELETED_NO);
        sysRoleRepository.save(role);

        // 绑定权限
        bindPermissions(role, dto.getPermissionCodes());

        log.info("Role created: {}", role.getCode());
        return fillPermissions(sysRoleConvert.toVO(role));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoleVO update(String code, RoleDTO dto) {
        SysRole role = sysRoleRepository.findByCode(code);
        if (role == null) {
            throw new BusinessException(SystemErrorCode.ROLE_NOT_FOUND);
        }
        if (!role.getCode().equals(dto.getCode()) && sysRoleRepository.countByCode(dto.getCode()) > 0) {
            throw new BusinessException(SystemErrorCode.ROLE_CODE_EXISTS);
        }
        String oldCode = role.getCode();
        sysRoleConvert.updateEntity(dto, role);
        sysRoleRepository.save(role);

        // 角色编码变更时同步关联表冗余字段
        if (!role.getCode().equals(oldCode)) {
            sysUserRoleRepository.updateRoleCodeByRoleId(role.getId(), role.getCode());
            sysRolePermissionRepository.updateRoleCodeByRoleId(role.getId(), role.getCode());
        }

        // 重新绑定权限
        bindPermissions(role, dto.getPermissionCodes());

        // 清除拥有该角色的所有用户缓存
        clearUserCacheByRoleId(role.getId());

        return fillPermissions(sysRoleConvert.toVO(role));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(String code) {
        // 内置角色不可删除，否则重启时 DataInitializer 重建会撞唯一编码
        if ("admin".equals(code) || "user".equals(code)) {
            throw new BusinessException(SystemErrorCode.BUILTIN_ROLE_PROTECTED);
        }
        SysRole role = sysRoleRepository.findByCode(code);
        if (role == null) {
            throw new BusinessException(SystemErrorCode.ROLE_NOT_FOUND);
        }

        // 清除拥有该角色的所有用户缓存
        clearUserCacheByRoleId(role.getId());

        // 清理角色权限关联
        sysRolePermissionRepository.deleteByRoleId(role.getId());

        role.setDeleted(1);
        sysRoleRepository.save(role);
        log.info("Role deleted: {}", role.getCode());
    }

    @Override
    public RoleVO findByCode(String code) {
        SysRole role = sysRoleRepository.findByCode(code);
        if (role == null) {
            throw new BusinessException(SystemErrorCode.ROLE_NOT_FOUND);
        }
        return fillPermissions(sysRoleConvert.toVO(role));
    }

    @Override
    public List<RoleVO> listAll() {
        List<SysRole> list = sysRoleRepository.findByStatusAndDeleted(SysStatus.ENABLED, CommonConstants.DELETED_NO);
        if (list.isEmpty()) {
            return Collections.emptyList();
        }
        List<RoleVO> voList = sysRoleConvert.toVOList(list);
        // 批量填充权限：先查所有关联，再按 roleId 分组，避免 N+1
        List<Long> roleIds = list.stream().map(SysRole::getId).collect(Collectors.toList());
        Map<Long, List<Long>> permissionIdsByRole = sysRolePermissionRepository.findByRoleIds(roleIds).stream()
                .collect(Collectors.groupingBy(SysRolePermission::getRoleId,
                        Collectors.mapping(SysRolePermission::getPermissionId, Collectors.toList())));
        List<Long> allPermissionIds = permissionIdsByRole.values().stream()
                .flatMap(List::stream).distinct().collect(Collectors.toList());
        Map<Long, String> permissionCodeById = sysPermissionRepository.findAllByIds(allPermissionIds).stream()
                .collect(Collectors.toMap(SysPermission::getId, SysPermission::getCode));
        for (int i = 0; i < list.size(); i++) {
            Long roleId = list.get(i).getId();
            List<Long> pIds = permissionIdsByRole.getOrDefault(roleId, Collections.emptyList());
            List<String> codes = pIds.stream()
                    .map(permissionCodeById::get)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());
            voList.get(i).setPermissions(codes);
        }
        return voList;
    }

    private void bindPermissions(SysRole role, List<String> permissionCodes) {
        if (permissionCodes == null) {
            return;
        }
        // 删除旧关联
        sysRolePermissionRepository.deleteByRoleId(role.getId());
        if (permissionCodes.isEmpty()) {
            return;
        }
        // 校验权限都存在，并填充冗余编码
        for (String permissionCode : permissionCodes) {
            SysPermission permission = sysPermissionRepository.findByCode(permissionCode);
            if (permission == null) {
                throw new BusinessException(SystemErrorCode.PERMISSION_CODE_NOT_FOUND, permissionCode);
            }
            SysRolePermission relation = new SysRolePermission();
            relation.setRoleId(role.getId());
            relation.setPermissionId(permission.getId());
            relation.setRoleCode(role.getCode());
            relation.setPermissionCode(permission.getCode());
            sysRolePermissionRepository.save(relation);
        }
    }

    private RoleVO fillPermissions(RoleVO vo) {
        SysRole role = sysRoleRepository.findByCode(vo.getCode());
        if (role == null) {
            vo.setPermissions(Collections.emptyList());
            return vo;
        }
        List<Long> permissionIds = sysRolePermissionRepository.findByRoleId(role.getId())
                .stream()
                .map(SysRolePermission::getPermissionId)
                .collect(Collectors.toList());
        if (permissionIds.isEmpty()) {
            vo.setPermissions(Collections.emptyList());
            return vo;
        }
        List<String> permissionCodes = sysPermissionRepository.findAllByIds(permissionIds)
                .stream()
                .map(SysPermission::getCode)
                .collect(Collectors.toList());
        vo.setPermissions(permissionCodes);
        return vo;
    }

    private void clearUserCacheByRoleId(Long roleId) {
        List<SysUserRole> userRoles = sysUserRoleRepository.findByRoleId(roleId);
        if (!CollectionUtils.isEmpty(userRoles)) {
            for (SysUserRole userRole : userRoles) {
                userAuthCache.evict(userRole.getUserId());
            }
        }
    }
}
