package com.fullstack.backend.modules.system.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.fullstack.backend.common.cache.UserRoleCache;
import com.fullstack.backend.common.constants.CommonConstants;
import com.fullstack.backend.common.constants.SaTokenConstants;
import com.fullstack.backend.common.exception.BusinessException;
import com.fullstack.backend.common.util.CodeGenerator;
import com.fullstack.backend.common.util.PasswordUtils;
import com.fullstack.backend.modules.system.convert.SysUserConvert;
import com.fullstack.backend.modules.system.dto.ChangePasswordDTO;
import com.fullstack.backend.modules.system.dto.LoginDTO;
import com.fullstack.backend.modules.system.dto.RegisterDTO;
import com.fullstack.backend.modules.system.dto.UserDTO;
import com.fullstack.backend.modules.system.entity.SysRole;
import com.fullstack.backend.modules.system.entity.SysUser;
import com.fullstack.backend.modules.system.entity.SysUserRole;
import com.fullstack.backend.modules.system.repository.SysRoleRepository;
import com.fullstack.backend.modules.system.repository.SysUserRepository;
import com.fullstack.backend.modules.system.repository.SysUserRoleRepository;
import com.fullstack.backend.modules.system.service.SysUserService;
import com.fullstack.backend.modules.system.vo.RoleVO;
import com.fullstack.backend.modules.system.vo.UserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SysUserServiceImpl implements SysUserService {

    private final SysUserRepository sysUserRepository;
    private final SysUserConvert sysUserConvert;
    private final CodeGenerator codeGenerator;
    private final SysUserRoleRepository sysUserRoleRepository;
    private final SysRoleRepository sysRoleRepository;
    private final UserRoleCache userRoleCache;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserVO register(RegisterDTO dto) {
        dto.setEmail(emptyToNull(dto.getEmail()));
        dto.setPhone(emptyToNull(dto.getPhone()));
        if (!StringUtils.hasText(dto.getNickname())) {
            dto.setNickname(dto.getUsername());
        }
        validateRegistration(dto);

        SysUser user = sysUserConvert.toEntity(dto);
        user.setPassword(PasswordUtils.encode(dto.getPassword()));
        user.setCode(codeGenerator.get());
        user.setStatus(CommonConstants.STATUS_ENABLED);
        user.setDeleted(CommonConstants.DELETED_NO);
        sysUserRepository.save(user);

        log.info("User registered: {}, code: {}", user.getUsername(), user.getCode());
        return sysUserConvert.toVO(user);
    }

    @Override
    public String login(LoginDTO dto) {
        SysUser user = sysUserRepository.findByUsername(dto.getUsername())
                .orElseThrow(() -> new BusinessException(401, "用户名或密码错误"));

        if (!PasswordUtils.matches(dto.getPassword(), user.getPassword())) {
            throw new BusinessException(401, "用户名或密码错误");
        }

        if (CommonConstants.STATUS_DISABLED.equals(user.getStatus())) {
            throw new BusinessException(403, "账号已被禁用");
        }

        StpUtil.login(user.getId());

        log.info("User login: {}, code: {}", user.getUsername(), user.getCode());
        return StpUtil.getTokenValue();
    }

    @Override
    public UserVO getCurrentUser() {
        long userId = StpUtil.getLoginIdAsLong();
        return findById(userId);
    }

    @Override
    public UserVO findById(Long id) {
        SysUser user = getUser(id);
        return sysUserConvert.toVO(user);
    }

    @Override
    public Page<UserVO> list(int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        PageRequest pageRequest = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "id"));
        return sysUserRepository.findAll(pageRequest).map(sysUserConvert::toVO);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserVO update(Long id, UserDTO dto) {
        SysUser user = getUser(id);
        dto.setEmail(emptyToNull(dto.getEmail()));
        dto.setPhone(emptyToNull(dto.getPhone()));
        validateUniquenessForUpdate(id, dto);

        sysUserConvert.updateEntity(dto, user);
        if (dto.getStatus() != null) {
            user.setStatus(dto.getStatus());
            if (CommonConstants.STATUS_DISABLED.equals(dto.getStatus())) {
                StpUtil.kickout(id);
            }
        }
        sysUserRepository.save(user);
        return sysUserConvert.toVO(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserVO updateProfile(UserDTO dto) {
        long userId = StpUtil.getLoginIdAsLong();
        SysUser user = getUser(userId);
        dto.setEmail(emptyToNull(dto.getEmail()));
        dto.setPhone(emptyToNull(dto.getPhone()));
        validateUniquenessForUpdate(userId, dto);

        sysUserConvert.updateEntity(dto, user);
        sysUserRepository.save(user);
        return sysUserConvert.toVO(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changePassword(ChangePasswordDTO dto) {
        long userId = StpUtil.getLoginIdAsLong();
        SysUser user = getUser(userId);
        if (!PasswordUtils.matches(dto.getOldPassword(), user.getPassword())) {
            throw new BusinessException("原密码错误");
        }
        user.setPassword(PasswordUtils.encode(dto.getNewPassword()));
        sysUserRepository.save(user);
        StpUtil.logout(userId);
        log.info("User password changed: {}", user.getUsername());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (StpUtil.getLoginIdAsLong() == id) {
            throw new BusinessException("不能删除当前登录账号");
        }
        SysUser user = getUser(id);
        user.setDeleted(CommonConstants.DELETED_YES);
        sysUserRepository.save(user);
        StpUtil.logout(id);
        userRoleCache.evict(id);
        log.info("User deleted: {}", user.getUsername());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignRoles(Long userId, List<Long> roleIds) {
        SysUser user = getUser(userId);
        if (roleIds == null || roleIds.isEmpty()) {
            throw new BusinessException("角色列表不能为空");
        }
        // 校验角色都存在
        for (Long roleId : roleIds) {
            if (!sysRoleRepository.existsById(roleId)) {
                throw new BusinessException("角色不存在: " + roleId);
            }
        }
        // 先删除旧关联，再添加新关联
        sysUserRoleRepository.deleteByUserId(userId);
        for (Long roleId : roleIds) {
            SysUserRole relation = new SysUserRole();
            relation.setUserId(userId);
            relation.setRoleId(roleId);
            sysUserRoleRepository.save(relation);
        }
        userRoleCache.evict(userId);
        log.info("User roles assigned: {} -> {}", user.getUsername(), roleIds);
    }

    @Override
    public List<RoleVO> getUserRoles(Long userId) {
        List<Long> roleIds = sysUserRoleRepository.findByUserId(userId)
                .stream()
                .map(SysUserRole::getRoleId)
                .collect(Collectors.toList());
        if (roleIds.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        List<SysRole> roles = sysRoleRepository.findAllById(roleIds);
        return roles.stream()
                .map(role -> {
                    RoleVO vo = new RoleVO();
                    vo.setId(role.getId());
                    vo.setCode(role.getCode());
                    vo.setName(role.getName());
                    vo.setStatus(role.getStatus());
                    vo.setRemark(role.getRemark());
                    return vo;
                })
                .collect(Collectors.toList());
    }

    private SysUser getUser(Long id) {
        return sysUserRepository.findOneById(id)
                .orElseThrow(() -> new BusinessException("用户不存在"));
    }

    private void validateRegistration(RegisterDTO dto) {
        if (sysUserRepository.countByUsername(dto.getUsername()) > 0) {
            throw new BusinessException("用户名已存在");
        }
        if (StringUtils.hasText(dto.getEmail()) && sysUserRepository.countByEmail(dto.getEmail()) > 0) {
            throw new BusinessException("邮箱已存在");
        }
        if (StringUtils.hasText(dto.getPhone()) && sysUserRepository.countByPhone(dto.getPhone()) > 0) {
            throw new BusinessException("手机号已存在");
        }
    }

    private void validateUniquenessForUpdate(Long id, UserDTO dto) {
        if (StringUtils.hasText(dto.getEmail()) && sysUserRepository.countByEmailAndIdNot(dto.getEmail(), id) > 0) {
            throw new BusinessException("邮箱已被占用");
        }
        if (StringUtils.hasText(dto.getPhone()) && sysUserRepository.countByPhoneAndIdNot(dto.getPhone(), id) > 0) {
            throw new BusinessException("手机号已被占用");
        }
    }

    private String emptyToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
