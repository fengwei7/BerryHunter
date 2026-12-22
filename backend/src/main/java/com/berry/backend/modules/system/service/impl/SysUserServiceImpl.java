package com.berry.backend.modules.system.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.berry.backend.common.cache.UserAuthCache;
import com.berry.backend.common.constants.CommonConstants;
import com.berry.backend.common.event.UserSessionRevokedEvent;
import com.berry.backend.common.exception.BusinessException;
import com.berry.backend.common.util.CodeGenerator;
import com.berry.backend.common.util.PasswordUtils;
import com.berry.backend.modules.system.constant.SystemConstants;
import com.berry.backend.modules.system.convert.SysUserConvert;
import com.berry.backend.modules.system.domain.Role;
import com.berry.backend.modules.system.domain.User;
import com.berry.backend.modules.system.domain.assembler.UserDomainAssembler;
import com.berry.backend.modules.system.dto.ChangePasswordDTO;
import com.berry.backend.modules.system.dto.LoginDTO;
import com.berry.backend.modules.system.dto.RegisterDTO;
import com.berry.backend.modules.system.dto.UserDTO;
import com.berry.backend.modules.system.entity.*;
import com.berry.backend.modules.system.enums.SysStatus;
import com.berry.backend.modules.system.exception.SystemErrorCode;
import com.berry.backend.modules.system.repository.*;
import com.berry.backend.modules.system.service.SysUserService;
import com.berry.backend.modules.system.vo.RoleVO;
import com.berry.backend.modules.system.vo.UserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SysUserServiceImpl implements SysUserService {

    /** 用户不存在时用于对齐 BCrypt 耗时的占位哈希，防止时序侧信道枚举用户名 */
    private static final String DUMMY_HASH = PasswordUtils.encode(SystemConstants.DUMMY_HASH);

    private final SysUserRepository sysUserRepository;
    private final SysUserConvert sysUserConvert;
    private final SysUserRoleRepository sysUserRoleRepository;
    private final SysRoleRepository sysRoleRepository;
    private final SysRolePermissionRepository sysRolePermissionRepository;
    private final SysPermissionRepository sysPermissionRepository;
    private final UserAuthCache userAuthCache;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserVO register(RegisterDTO dto) {
        dto.setEmail(emptyToNull(dto.getEmail()));
        dto.setPhone(emptyToNull(dto.getPhone()));
        if (!StringUtils.hasText(dto.getNickname())) {
            dto.setNickname(dto.getUsername());
        }
        validateRegistration(dto);

        SysUser userDO = sysUserConvert.toEntity(dto);
        userDO.setPassword(PasswordUtils.encode(dto.getPassword()));
        userDO.setCode(CodeGenerator.get());
        userDO.setStatus(SysStatus.ENABLED);
        userDO.setDeleted(CommonConstants.DELETED_NO);
        sysUserRepository.save(userDO);

        // 分配默认 user 角色
        assignDefaultRole(userDO);

        log.info("User registered: {}, code: {}", userDO.getUsername(), userDO.getCode());
        return toUserVO(userDO);
    }

    @Override
    public String login(LoginDTO dto) {
        String username = dto.getUsername();
        SysUser userDO = sysUserRepository.findByUsername(username);

        // 用户不存在时也执行一次 BCrypt，保证两条路径耗时一致
        boolean matched = PasswordUtils.matches(dto.getPassword(),
                userDO != null ? userDO.getPassword() : DUMMY_HASH);

        // 转为领域模型进行业务规则校验
        User user = UserDomainAssembler.toUser(userDO);
        if (user == null || !matched) {
            throw new BusinessException(SystemErrorCode.LOGIN_FAILED);
        }
        if (!user.canLogin()) {
            throw new BusinessException(SystemErrorCode.USER_DISABLED);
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
        SysUser userDO = sysUserRepository.findByCode(code);
        if (userDO == null) {
            throw new BusinessException(SystemErrorCode.USER_NOT_FOUND);
        }
        return toUserVO(userDO);
    }

    @Override
    public Page<UserVO> list(int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Page<SysUser> result = sysUserRepository.findPage(safePage, safeSize);
        List<UserVO> voList = result.getRecords().stream()
                .map(sysUserConvert::toVO)
                .collect(Collectors.toList());
        fillRoles(voList, result.getRecords());
        Page<UserVO> voPage = new Page<>(result.getCurrent(), result.getSize(), result.getTotal());
        voPage.setRecords(voList);
        return voPage;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserVO update(String code, UserDTO dto) {
        SysUser userDO = sysUserRepository.findByCode(code);
        if (userDO == null) {
            throw new BusinessException(SystemErrorCode.USER_NOT_FOUND);
        }
        dto.setEmail(emptyToNull(dto.getEmail()));
        dto.setPhone(emptyToNull(dto.getPhone()));
        validateUniquenessForUpdate(userDO.getId(), dto);

        sysUserConvert.updateEntity(dto, userDO);
        SysStatus newStatus = SysStatus.of(dto.getStatus());
        if (newStatus != null) {
            // 转为领域模型进行状态变更
            User user = UserDomainAssembler.toUser(userDO);
            if (SysStatus.DISABLED == newStatus) {
                user.disable();
                StpUtil.kickout(user.getId());
                eventPublisher.publishEvent(new UserSessionRevokedEvent(user.getId(), "账号已被禁用"));
            } else {
                user.enable();
            }
            userDO.setStatus(user.getStatus());
        }
        sysUserRepository.save(userDO);
        return toUserVO(userDO);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserVO updateProfile(UserDTO dto) {
        long userId = StpUtil.getLoginIdAsLong();
        SysUser userDO = getUser(userId);
        dto.setEmail(emptyToNull(dto.getEmail()));
        dto.setPhone(emptyToNull(dto.getPhone()));
        validateUniquenessForUpdate(userId, dto);

        sysUserConvert.updateEntity(dto, userDO);
        sysUserRepository.save(userDO);
        return toUserVO(userDO);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changePassword(ChangePasswordDTO dto) {
        long userId = StpUtil.getLoginIdAsLong();
        SysUser userDO = getUser(userId);

        // 使用领域模型封装密码修改业务规则
        User user = UserDomainAssembler.toUser(userDO);
        if (!PasswordUtils.matches(dto.getOldPassword(), user.getPassword())) {
            throw new BusinessException(SystemErrorCode.OLD_PASSWORD_ERROR);
        }
        user.changePassword(PasswordUtils.encode(dto.getNewPassword()));

        // 同步回 DO 持久化
        userDO.setPassword(user.getPassword());
        sysUserRepository.save(userDO);
        StpUtil.logout(userId);
        eventPublisher.publishEvent(new UserSessionRevokedEvent(userId, "密码已修改，请重新登录"));
        log.info("User password changed: {}", user.getUsername());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(String code) {
        SysUser userDO = sysUserRepository.findByCode(code);
        if (userDO == null) {
            throw new BusinessException(SystemErrorCode.USER_NOT_FOUND);
        }

        // 使用领域模型进行删除校验与操作
        User user = UserDomainAssembler.toUser(userDO);
        if (StpUtil.getLoginIdAsLong() == user.getId()) {
            throw new BusinessException(SystemErrorCode.CANNOT_DELETE_SELF);
        }
        user.remove();

        // 同步回 DO 持久化
        userDO.setDeleted(user.getDeleted());
        sysUserRepository.save(userDO);
        StpUtil.logout(user.getId());
        eventPublisher.publishEvent(new UserSessionRevokedEvent(user.getId(), "账号已被删除"));
        userAuthCache.evict(user.getId());
        log.info("User deleted: {}", user.getUsername());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignRoles(String userCode, List<String> roleCodes) {
        SysUser userDO = sysUserRepository.findByCode(userCode);
        if (userDO == null) {
            throw new BusinessException(SystemErrorCode.USER_NOT_FOUND);
        }
        if (roleCodes == null || roleCodes.isEmpty()) {
            throw new BusinessException(SystemErrorCode.ROLE_LIST_EMPTY);
        }

        // 转为领域模型，利用充血方法管理角色分配
        User user = UserDomainAssembler.toUser(userDO);

        // 校验角色都存在并组装领域角色
        for (String code : roleCodes) {
            SysRole roleDO = sysRoleRepository.findByCode(code);
            if (roleDO == null) {
                throw new BusinessException(SystemErrorCode.ROLE_NOT_FOUND);
            }
            Role role = UserDomainAssembler.toRole(roleDO);
            user.assignRole(role);
        }

        // 先删除旧关联，再添加新关联
        sysUserRoleRepository.deleteByUserId(user.getId());
        for (Role role : user.getRoles()) {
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
        SysUser userDO = sysUserRepository.findByCode(userCode);
        if (userDO == null) {
            throw new BusinessException(SystemErrorCode.USER_NOT_FOUND);
        }
        List<Long> roleIds = sysUserRoleRepository.findByUserId(userDO.getId())
                .stream()
                .map(SysUserRole::getRoleId)
                .collect(Collectors.toList());
        if (roleIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<SysRole> roles = sysRoleRepository.findByIds(roleIds);
        return roles.stream()
                .map(role -> {
                    RoleVO vo = new RoleVO();
                    vo.setCode(role.getCode());
                    vo.setName(role.getName());
                    vo.setStatus(role.getStatus() != null ? role.getStatus().getValue() : null);
                    vo.setRemark(role.getRemark());
                    return vo;
                })
                .collect(Collectors.toList());
    }

    private void assignDefaultRole(SysUser userDO) {
        SysRole roleDO = sysRoleRepository.findByCode("user");
        if (roleDO != null) {
            SysUserRole relation = new SysUserRole();
            relation.setUserId(userDO.getId());
            relation.setRoleId(roleDO.getId());
            relation.setUserCode(userDO.getCode());
            relation.setUsername(userDO.getUsername());
            relation.setRoleCode(roleDO.getCode());
            sysUserRoleRepository.save(relation);
            log.info("Default role 'user' assigned to: {}", userDO.getUsername());
        }
    }

    private UserVO toUserVO(SysUser userDO) {
        UserVO vo = sysUserConvert.toVO(userDO);
        vo.setRoles(getUserRoleCodes(userDO.getId()));
        vo.setPermissions(getUserPermissionCodes(userDO.getId()));
        return vo;
    }

    private List<String> getUserRoleCodes(Long userId) {
        // 优先读缓存（与 StpInterfaceImpl 共用同一份内存缓存）
        List<String> cached = userAuthCache.getRoles(userId);
        if (cached != null) {
            return cached;
        }

        List<Long> roleIds = sysUserRoleRepository.findByUserId(userId)
                .stream()
                .map(SysUserRole::getRoleId)
                .collect(Collectors.toList());
        if (roleIds.isEmpty()) {
            userAuthCache.putRoles(userId, Collections.emptyList());
            return Collections.emptyList();
        }
        List<String> roleCodes = sysRoleRepository.findByIds(roleIds)
                .stream()
                .filter(role -> SysStatus.ENABLED == role.getStatus())
                .map(SysRole::getCode)
                .collect(Collectors.toList());

        userAuthCache.putRoles(userId, roleCodes);
        return roleCodes;
    }

    /** 列表页批量填充角色编码（单查询，避免 N+1）；权限明细仅个人中心接口下发 */
    private void fillRoles(List<UserVO> vos, List<SysUser> users) {
        if (vos.isEmpty()) {
            return;
        }
        List<Long> userIds = users.stream().map(SysUser::getId).collect(Collectors.toList());
        Map<Long, List<String>> roleCodesByUser = sysUserRoleRepository.findByUserIds(userIds).stream()
                .collect(Collectors.groupingBy(SysUserRole::getUserId,
                        Collectors.mapping(SysUserRole::getRoleCode, Collectors.toList())));
        for (int i = 0; i < users.size(); i++) {
            UserVO vo = vos.get(i);
            vo.setRoles(roleCodesByUser.getOrDefault(users.get(i).getId(), Collections.emptyList()));
            vo.setPermissions(Collections.emptyList());
        }
    }

    private List<String> getUserPermissionCodes(Long userId) {
        // 优先读缓存（与 StpInterfaceImpl 共用同一份内存缓存）
        List<String> cached = userAuthCache.getPermissions(userId);
        if (cached != null) {
            return cached;
        }

        List<Long> roleIds = sysUserRoleRepository.findByUserId(userId)
                .stream()
                .map(SysUserRole::getRoleId)
                .collect(Collectors.toList());
        if (roleIds.isEmpty()) {
            userAuthCache.putPermissions(userId, Collections.emptyList());
            return Collections.emptyList();
        }
        // 与鉴权链路口径一致：禁用角色的权限不生效
        List<Long> activeRoleIds = sysRoleRepository.findByIds(roleIds)
                .stream()
                .filter(role -> SysStatus.ENABLED == role.getStatus())
                .map(SysRole::getId)
                .collect(Collectors.toList());
        if (activeRoleIds.isEmpty()) {
            userAuthCache.putPermissions(userId, Collections.emptyList());
            return Collections.emptyList();
        }
        List<Long> permissionIds = sysRolePermissionRepository.findByRoleIds(activeRoleIds).stream()
                .map(SysRolePermission::getPermissionId)
                .distinct()
                .collect(Collectors.toList());
        if (permissionIds.isEmpty()) {
            userAuthCache.putPermissions(userId, Collections.emptyList());
            return Collections.emptyList();
        }
        List<String> permissionCodes = sysPermissionRepository.findByIds(permissionIds)
                .stream()
                .filter(permission -> SysStatus.ENABLED == permission.getStatus())
                .map(SysPermission::getCode)
                .distinct()
                .collect(Collectors.toList());

        userAuthCache.putPermissions(userId, permissionCodes);
        return permissionCodes;
    }

    private SysUser getUser(Long id) {
        SysUser user = sysUserRepository.findById(id);
        if (user == null) {
            throw new BusinessException(SystemErrorCode.USER_NOT_FOUND);
        }
        return user;
    }

    private void validateRegistration(RegisterDTO dto) {
        if (sysUserRepository.countByUsername(dto.getUsername()) > 0) {
            throw new BusinessException(SystemErrorCode.USERNAME_EXISTS);
        }
        if (StringUtils.hasText(dto.getEmail()) && sysUserRepository.countByEmail(dto.getEmail()) > 0) {
            throw new BusinessException(SystemErrorCode.EMAIL_EXISTS);
        }
        if (StringUtils.hasText(dto.getPhone()) && sysUserRepository.countByPhone(dto.getPhone()) > 0) {
            throw new BusinessException(SystemErrorCode.PHONE_EXISTS);
        }
    }

    private void validateUniquenessForUpdate(Long id, UserDTO dto) {
        if (StringUtils.hasText(dto.getEmail()) && sysUserRepository.countByEmailAndIdNot(dto.getEmail(), id) > 0) {
            throw new BusinessException(SystemErrorCode.EMAIL_EXISTS);
        }
        if (StringUtils.hasText(dto.getPhone()) && sysUserRepository.countByPhoneAndIdNot(dto.getPhone(), id) > 0) {
            throw new BusinessException(SystemErrorCode.PHONE_EXISTS);
        }
    }

    private String emptyToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
