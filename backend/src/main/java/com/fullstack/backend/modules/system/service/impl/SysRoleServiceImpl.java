package com.fullstack.backend.modules.system.service.impl;

import com.fullstack.backend.common.exception.BusinessException;
import com.fullstack.backend.modules.system.convert.SysRoleConvert;
import com.fullstack.backend.modules.system.dto.RoleDTO;
import com.fullstack.backend.modules.system.entity.SysRole;
import com.fullstack.backend.modules.system.repository.SysRoleRepository;
import com.fullstack.backend.modules.system.service.SysRoleService;
import com.fullstack.backend.modules.system.vo.RoleVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SysRoleServiceImpl implements SysRoleService {

    private final SysRoleRepository sysRoleRepository;
    private final SysRoleConvert sysRoleConvert;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoleVO create(RoleDTO dto) {
        if (sysRoleRepository.existsByCode(dto.getCode())) {
            throw new BusinessException("角色编码已存在");
        }
        SysRole role = sysRoleConvert.toEntity(dto);
        role.setStatus(role.getStatus() != null ? role.getStatus() : 1);
        role.setDeleted(0);
        sysRoleRepository.save(role);
        return sysRoleConvert.toVO(role);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoleVO update(Long id, RoleDTO dto) {
        SysRole role = sysRoleRepository.findById(id)
                .orElseThrow(() -> new BusinessException("角色不存在"));
        if (!role.getCode().equals(dto.getCode()) && sysRoleRepository.existsByCode(dto.getCode())) {
            throw new BusinessException("角色编码已存在");
        }
        sysRoleConvert.updateEntity(dto, role);
        sysRoleRepository.save(role);
        return sysRoleConvert.toVO(role);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        SysRole role = sysRoleRepository.findById(id)
                .orElseThrow(() -> new BusinessException("角色不存在"));
        role.setDeleted(1);
        sysRoleRepository.save(role);
        log.info("Role deleted: {}", role.getCode());
    }

    @Override
    public RoleVO findById(Long id) {
        SysRole role = sysRoleRepository.findById(id)
                .orElseThrow(() -> new BusinessException("角色不存在"));
        return sysRoleConvert.toVO(role);
    }

    @Override
    public List<RoleVO> listAll() {
        List<SysRole> list = sysRoleRepository.findByStatusAndDeleted(1, 0);
        return sysRoleConvert.toVOList(list);
    }
}
