package com.fullstack.backend.modules.system.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.fullstack.backend.common.cache.UserAuthCache;
import com.fullstack.backend.common.constants.CommonConstants;
import com.fullstack.backend.common.exception.BusinessException;
import com.fullstack.backend.common.util.CodeGenerator;
import com.fullstack.backend.common.util.PasswordUtils;
import com.fullstack.backend.modules.system.convert.SysUserConvert;
import com.fullstack.backend.modules.system.dto.ChangePasswordDTO;
import com.fullstack.backend.modules.system.dto.LoginDTO;
import com.fullstack.backend.modules.system.dto.RegisterDTO;
import com.fullstack.backend.modules.system.dto.UserDTO;
import com.fullstack.backend.modules.system.entity.SysRole;
import com.fullstack.backend.modules.system.entity.SysRolePermission;
import com.fullstack.backend.modules.system.entity.SysUser;
import com.fullstack.backend.modules.system.entity.SysUserRole;
import com.fullstack.backend.modules.system.repository.SysPermissionRepository;
import com.fullstack.backend.modules.system.repository.SysRolePermissionRepository;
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

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SysUserServiceImpl implements SysUserService {

    /** 用户不存在时用于对齐 BCrypt 耗时的占位哈希，防止时序侧信道枚举用户名 */
    private static final String DUMMY_HASH = PasswordUtils.encode(CommonConstants.DUMMY_HASH);

    private final SysUserRepository sysUserRepository;
    private final SysUserConvert sysUserConvert;
    private final CodeGenerator codeGenerator;
    private final SysUserRoleRepository sysUserRoleRepository;
    private final SysRoleRepository sysRoleRepository;
    private final SysRolePermissionRepository sysRolePermissionRepository;
    private final SysPermissionRepository sysPermissionRepository;
    private final UserAuthCache userAuthCache;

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
        // version 默认非空使 save 走 merge，必须用返回的托管实例才能拿到回填的 ID
        user = sysUserRepository.save(user);

        // 分配默认 user 角色
        assignDefaultRole(user);

        log.info("User registered: {}, code: {}", user.getUsername(), user.getCode());
        return toUserVO(user);
    }

    @Override
    public String login(LoginDTO dto) {
        String username = dto.getUsername();
        SysUser user = sysUserRepository.findByUsername(username).orElse(null);
        // 用户不存在时也执行一次 BCrypt，保证两条路径耗时一致
        boolean matched = PasswordUtils.matches(dto.getPassword(),
                user != null ? user.getPassword() : DUMMY_HASH);
        if (user == null || !matched) {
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
        return toUserVO(getUser(userId));
    }

    @Override
    public UserVO findByCode(String code) {
        SysUser user = sysUserRepository.findByCode(code)
                .orElseThrow(() -> new BusinessException("用户不存在"));
        return toUserVO(user);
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
    public UserVO update(String code, UserDTO dto) {
        SysUser user = sysUserRepository.findByCode(code)
                .orElseThrow(() -> new BusinessException("用户不存在"));
        dto.setEmail(emptyToNull(dto.getEmail()));
        dto.setPhone(emptyToNull(dto.getPhone()));
        validateUniquenessForUpdate(user.getId(), dto);

        sysUserConvert.updateEntity(dto, user);
        if (dto.getStatus() != null) {
            user.setStatus(dto.getStatus());
            if (CommonConstants.STATUS_DISABLED.equals(dto.getStatus())) {
                StpUtil.kickout(user.getId());
            }
        }
        sysUserRepository.save(user);
        return toUserVO(user);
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
        return toUserVO(user);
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
    public void delete(String code) {
        SysUser user = sysUserRepository.findByCode(code)
                .orElseThrow(() -> new BusinessException("用户不存在"));
        if (StpUtil.getLoginIdAsLong() == user.getId()) {
            throw new BusinessException("不能删除当前登录账号");
        }
        user.setDeleted(CommonConstants.DELETED_YES);
        sysUserRepository.save(user);
        StpUtil.logout(user.getId());
        userAuthCache.evict(user.getId());
        log.info("User deleted: {}", user.getUsername());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignRoles(String userCode, List<String> roleCodes) {
        SysUser user = sysUserRepository.findByCode(userCode)
                .orElseThrow(() -> new BusinessException("用户不存在"));
        if (roleCodes == null || roleCodes.isEmpty()) {
            throw new BusinessException("角色编码列表不能为空");
        }
        // 校验角色都存在
        List<SysRole> roles = roleCodes.stream()
                .map(code -> sysRoleRepository.findByCode(code)
                        .orElseThrow(() -> new BusinessException("角色不存在: " + code)))
                .collect(Collectors.toList());

        // 先删除旧关联，再添加新关联
        sysUserRoleRepository.deleteByUserId(user.getId());
        for (SysRole role : roles) {
            SysUserRole relation = new SysUserRole();
            relation.setUserId(user.getId());
            relation.setRoleId(role.getId());
            relation.setUserCode(user.getCode());
            relation.setUsername(user.getUsername());
            relation.setRoleCode(role.getCode());
            sysUserRoleRepository.save(relation);
        }
        userAuthCache.evict(user.getId());
        log.info("User roles assigned: {} -> {}", user.getUsername(), roleCodes);
    }

    @Override
    public List<RoleVO> getUserRoles(String userCode) {
        SysUser user = sysUserRepository.findByCode(userCode)
                .orElseThrow(() -> new BusinessException("用户不存在"));
        List<Long> roleIds = sysUserRoleRepository.findByUserId(user.getId())
                .stream()
                .map(SysUserRole::getRoleId)
                .collect(Collectors.toList());
        if (roleIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<SysRole> roles = sysRoleRepository.findAllById(roleIds);
        return roles.stream()
                .map(role -> {
                    RoleVO vo = new RoleVO();
                    vo.setCode(role.getCode());
                    vo.setName(role.getName());
                    vo.setStatus(role.getStatus());
                    vo.setRemark(role.getRemark());
                    return vo;
                })
                .collect(Collectors.toList());
    }

    private void assignDefaultRole(SysUser user) {
        sysRoleRepository.findByCode("user").ifPresent(role -> {
            SysUserRole relation = new SysUserRole();
            relation.setUserId(user.getId());
            relation.setRoleId(role.getId());
            relation.setUserCode(user.getCode());
            relation.setUsername(user.getUsername());
            relation.setRoleCode(role.getCode());
            sysUserRoleRepository.save(relation);
            log.info("Default role 'user' assigned to: {}", user.getUsername());
        });
    }

    private UserVO toUserVO(SysUser user) {
        UserVO vo = sysUserConvert.toVO(user);
        vo.setRoles(getUserRoleCodes(user.getId()));
        vo.setPermissions(getUserPermissionCodes(user.getId()));
        return vo;
    }

    private List<String> getUserRoleCodes(Long userId) {
        List<Long> roleIds = sysUserRoleRepository.findByUserId(userId)
                .stream()
                .map(SysUserRole::getRoleId)
                .collect(Collectors.toList());
        if (roleIds.isEmpty()) {
            return Collections.emptyList();
        }
        return sysRoleRepository.findAllById(roleIds)
                .stream()
                .filter(role -> CommonConstants.STATUS_ENABLED.equals(role.getStatus()))
                .map(SysRole::getCode)
                .collect(Collectors.toList());
    }

    private List<String> getUserPermissionCodes(Long userId) {
        List<Long> roleIds = sysUserRoleRepository.findByUserId(userId)
                .stream()
                .map(SysUserRole::getRoleId)
                .collect(Collectors.toList());
        if (roleIds.isEmpty()) {
            return Collections.emptyList();
        }
        // 与鉴权链路口径一致：禁用角色的权限不生效
        List<Long> activeRoleIds = sysRoleRepository.findAllById(roleIds)
                .stream()
                .filter(role -> CommonConstants.STATUS_ENABLED.equals(role.getStatus()))
                .map(SysRole::getId)
                .collect(Collectors.toList());
        List<Long> permissionIds = sysRolePermissionRepository.findAll().stream()
                .filter(rp -> activeRoleIds.contains(rp.getRoleId()))
                .map(SysRolePermission::getPermissionId)
                .distinct()
                .collect(Collectors.toList());
        if (permissionIds.isEmpty()) {
            return Collections.emptyList();
        }
        return sysPermissionRepository.findAllById(permissionIds)
                .stream()
                .filter(permission -> CommonConstants.STATUS_ENABLED.equals(permission.getStatus()))
                .map(permission -> permission.getCode())
                .distinct()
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
