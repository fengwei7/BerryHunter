package com.berry.backend.modules.system.service;

import cn.dev33.satoken.stp.StpUtil;
import com.berry.backend.common.cache.UserAuthCache;
import com.berry.backend.common.exception.BusinessException;
import com.berry.backend.common.util.CodeGenerator;
import com.berry.backend.common.util.PasswordUtils;
import com.berry.backend.modules.system.convert.SysUserConvert;
import com.berry.backend.modules.system.dto.ChangePasswordDTO;
import com.berry.backend.modules.system.dto.LoginDTO;
import com.berry.backend.modules.system.dto.RegisterDTO;
import com.berry.backend.modules.system.dto.UserDTO;
import com.berry.backend.modules.system.entity.SysRole;
import com.berry.backend.modules.system.entity.SysUser;
import com.berry.backend.modules.system.entity.SysUserRole;
import com.berry.backend.modules.system.enums.SysStatus;
import com.berry.backend.modules.system.exception.SystemErrorCode;
import com.berry.backend.modules.system.repository.*;
import com.berry.backend.modules.system.service.impl.SysUserServiceImpl;
import com.berry.backend.modules.system.vo.UserVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

/**
 * 用户服务单测：注册校验 / 登录鉴权 / 改密 / 删除 / 角色分配
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SysUserServiceImplTest {

    @Mock
    private SysUserRepository sysUserRepository;
    @Mock
    private SysUserConvert sysUserConvert;
    @Mock
    private CodeGenerator codeGenerator;
    @Mock
    private SysUserRoleRepository sysUserRoleRepository;
    @Mock
    private SysRoleRepository sysRoleRepository;
    @Mock
    private SysRolePermissionRepository sysRolePermissionRepository;
    @Mock
    private SysPermissionRepository sysPermissionRepository;
    @Mock
    private UserAuthCache userAuthCache;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private SysUserServiceImpl service;

    private static final long USER_ID = 1L;
    private static final String USER_CODE = "user-code-1";
    private static final String USERNAME = "alice";
    private static final String RAW_PASSWORD = "password123";

    @BeforeEach
    void setUp() {
        service = new SysUserServiceImpl(sysUserRepository, sysUserConvert, codeGenerator,
                sysUserRoleRepository, sysRoleRepository, sysRolePermissionRepository,
                sysPermissionRepository, userAuthCache, eventPublisher);
    }

    private SysUser userDO(Long id, String code, String username, SysStatus status) {
        SysUser u = new SysUser();
        u.setId(id);
        u.setCode(code);
        u.setUsername(username);
        u.setPassword(PasswordUtils.encode(RAW_PASSWORD));
        u.setStatus(status);
        u.setDeleted(0);
        return u;
    }

    private RegisterDTO registerDTO() {
        RegisterDTO dto = new RegisterDTO();
        dto.setUsername(USERNAME);
        dto.setPassword(RAW_PASSWORD);
        dto.setNickname("Alice");
        return dto;
    }

    // ---------- register ----------

    @Test
    void register_usernameExists_rejected() {
        when(sysUserRepository.countByUsername(USERNAME)).thenReturn(1L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.register(registerDTO()));
        assertEquals(SystemErrorCode.USERNAME_EXISTS.getCode(), ex.getCode());
    }

    @Test
    void register_ok_savesUserAndAssignsDefaultRole() {
        when(sysUserRepository.countByUsername(USERNAME)).thenReturn(0L);
        when(sysUserConvert.toEntity(any())).thenAnswer(inv -> {
            RegisterDTO d = inv.getArgument(0);
            SysUser u = new SysUser();
            u.setUsername(d.getUsername());
            return u;
        });
        when(sysUserConvert.toVO(any())).thenReturn(new UserVO());
        when(codeGenerator.get()).thenReturn(USER_CODE);
        when(sysRoleRepository.findByCode("user")).thenReturn(roleDO(10L, "user"));

        service.register(registerDTO());

        verify(sysUserRepository).save(any(SysUser.class));
        verify(sysUserRoleRepository).save(any(SysUserRole.class));
    }

    // ---------- login ----------

    @Test
    void login_userNotFound_rejected() {
        when(sysUserRepository.findByUsername(USERNAME)).thenReturn(null);

        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            BusinessException ex = assertThrows(BusinessException.class,
                    () -> service.login(loginDTO()));
            assertEquals(SystemErrorCode.LOGIN_FAILED.getCode(), ex.getCode());
        }
    }

    @Test
    void login_wrongPassword_rejected() {
        SysUser u = userDO(USER_ID, USER_CODE, USERNAME, SysStatus.ENABLED);
        when(sysUserRepository.findByUsername(USERNAME)).thenReturn(u);

        LoginDTO dto = new LoginDTO();
        dto.setUsername(USERNAME);
        dto.setPassword("wrong");

        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            BusinessException ex = assertThrows(BusinessException.class, () -> service.login(dto));
            assertEquals(SystemErrorCode.LOGIN_FAILED.getCode(), ex.getCode());
        }
    }

    @Test
    void login_disabledUser_rejected() {
        SysUser u = userDO(USER_ID, USER_CODE, USERNAME, SysStatus.DISABLED);
        when(sysUserRepository.findByUsername(USERNAME)).thenReturn(u);

        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            BusinessException ex = assertThrows(BusinessException.class, () -> service.login(loginDTO()));
            assertEquals(SystemErrorCode.USER_DISABLED.getCode(), ex.getCode());
        }
    }

    @Test
    void login_ok_returnsToken() {
        SysUser u = userDO(USER_ID, USER_CODE, USERNAME, SysStatus.ENABLED);
        when(sysUserRepository.findByUsername(USERNAME)).thenReturn(u);

        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            stp.when(() -> StpUtil.login(USER_ID)).thenAnswer(inv -> null);
            stp.when(StpUtil::getTokenValue).thenReturn("token-abc");

            String token = service.login(loginDTO());
            assertEquals("token-abc", token);
            stp.verify(() -> StpUtil.login(USER_ID));
        }
    }

    // ---------- findByCode / update ----------

    @Test
    void findByCode_notFound_rejected() {
        when(sysUserRepository.findByCode(USER_CODE)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.findByCode(USER_CODE));
        assertEquals(SystemErrorCode.USER_NOT_FOUND.getCode(), ex.getCode());
    }

    @Test
    void findByCode_ok_returnsVO() {
        SysUser u = userDO(USER_ID, USER_CODE, USERNAME, SysStatus.ENABLED);
        when(sysUserRepository.findByCode(USER_CODE)).thenReturn(u);
        when(sysUserConvert.toVO(u)).thenReturn(new UserVO());

        assertNotNull(service.findByCode(USER_CODE));
    }

    @Test
    void update_userNotFound_rejected() {
        when(sysUserRepository.findByCode(USER_CODE)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.update(USER_CODE, new UserDTO()));
        assertEquals(SystemErrorCode.USER_NOT_FOUND.getCode(), ex.getCode());
    }

    // ---------- changePassword ----------

    @Test
    void changePassword_wrongOldPassword_rejected() {
        SysUser u = userDO(USER_ID, USER_CODE, USERNAME, SysStatus.ENABLED);
        when(sysUserRepository.findById(USER_ID)).thenReturn(u);

        ChangePasswordDTO dto = new ChangePasswordDTO();
        dto.setOldPassword("wrong");
        dto.setNewPassword("newpass");

        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            stp.when(StpUtil::getLoginIdAsLong).thenReturn(USER_ID);
            BusinessException ex = assertThrows(BusinessException.class, () -> service.changePassword(dto));
            assertEquals(SystemErrorCode.OLD_PASSWORD_ERROR.getCode(), ex.getCode());
        }
    }

    // ---------- delete ----------

    @Test
    void delete_self_rejected() {
        SysUser u = userDO(USER_ID, USER_CODE, USERNAME, SysStatus.ENABLED);
        when(sysUserRepository.findByCode(USER_CODE)).thenReturn(u);

        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            stp.when(StpUtil::getLoginIdAsLong).thenReturn(USER_ID);
            BusinessException ex = assertThrows(BusinessException.class, () -> service.delete(USER_CODE));
            assertEquals(SystemErrorCode.CANNOT_DELETE_SELF.getCode(), ex.getCode());
        }
    }

    @Test
    void delete_other_ok() {
        SysUser u = userDO(USER_ID, USER_CODE, USERNAME, SysStatus.ENABLED);
        when(sysUserRepository.findByCode(USER_CODE)).thenReturn(u);

        try (MockedStatic<StpUtil> stp = mockStatic(StpUtil.class)) {
            stp.when(StpUtil::getLoginIdAsLong).thenReturn(999L);
            service.delete(USER_CODE);
            verify(sysUserRepository).save(argThat(x -> x.getDeleted() == 1));
        }
    }

    // ---------- assignRoles ----------

    @Test
    void assignRoles_userNotFound_rejected() {
        when(sysUserRepository.findByCode(USER_CODE)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.assignRoles(USER_CODE, Arrays.asList("admin")));
        assertEquals(SystemErrorCode.USER_NOT_FOUND.getCode(), ex.getCode());
    }

    @Test
    void assignRoles_emptyList_rejected() {
        when(sysUserRepository.findByCode(USER_CODE)).thenReturn(userDO(USER_ID, USER_CODE, USERNAME, SysStatus.ENABLED));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.assignRoles(USER_CODE, Collections.emptyList()));
        assertEquals(SystemErrorCode.ROLE_LIST_EMPTY.getCode(), ex.getCode());
    }

    @Test
    void assignRoles_roleNotFound_rejected() {
        SysUser u = userDO(USER_ID, USER_CODE, USERNAME, SysStatus.ENABLED);
        when(sysUserRepository.findByCode(USER_CODE)).thenReturn(u);
        when(sysRoleRepository.findByCode("admin")).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.assignRoles(USER_CODE, Arrays.asList("admin")));
        assertEquals(SystemErrorCode.ROLE_NOT_FOUND.getCode(), ex.getCode());
    }

    @Test
    void assignRoles_ok_clearsOldAndSavesNew() {
        SysUser u = userDO(USER_ID, USER_CODE, USERNAME, SysStatus.ENABLED);
        when(sysUserRepository.findByCode(USER_CODE)).thenReturn(u);
        when(sysRoleRepository.findByCode("admin")).thenReturn(roleDO(10L, "admin"));

        service.assignRoles(USER_CODE, Arrays.asList("admin"));

        verify(sysUserRoleRepository).deleteByUserId(USER_ID);
        verify(sysUserRoleRepository).save(any(SysUserRole.class));
        verify(userAuthCache).evict(USER_ID);
    }

    // ---------- helpers ----------

    private LoginDTO loginDTO() {
        LoginDTO dto = new LoginDTO();
        dto.setUsername(USERNAME);
        dto.setPassword(RAW_PASSWORD);
        return dto;
    }

    private SysRole roleDO(Long id, String code) {
        SysRole r = new SysRole();
        r.setId(id);
        r.setCode(code);
        r.setName(code);
        r.setStatus(SysStatus.ENABLED);
        return r;
    }
}
