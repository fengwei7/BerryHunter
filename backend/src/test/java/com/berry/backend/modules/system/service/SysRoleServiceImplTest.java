package com.berry.backend.modules.system.service;

import com.berry.backend.common.cache.UserAuthCache;
import com.berry.backend.common.exception.BusinessException;
import com.berry.backend.modules.system.convert.SysRoleConvert;
import com.berry.backend.modules.system.dto.RoleDTO;
import com.berry.backend.modules.system.entity.SysPermission;
import com.berry.backend.modules.system.entity.SysRole;
import com.berry.backend.modules.system.entity.SysRolePermission;
import com.berry.backend.modules.system.enums.SysStatus;
import com.berry.backend.modules.system.exception.SystemErrorCode;
import com.berry.backend.modules.system.repository.SysPermissionRepository;
import com.berry.backend.modules.system.repository.SysRolePermissionRepository;
import com.berry.backend.modules.system.repository.SysRoleRepository;
import com.berry.backend.modules.system.repository.SysUserRoleRepository;
import com.berry.backend.modules.system.service.impl.SysRoleServiceImpl;
import com.berry.backend.modules.system.vo.RoleVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

/**
 * 角色服务单测：创建/更新/删除/内置角色保护/权限绑定
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SysRoleServiceImplTest {

    @Mock
    private SysRoleRepository sysRoleRepository;
    @Mock
    private SysRoleConvert sysRoleConvert;
    @Mock
    private SysRolePermissionRepository sysRolePermissionRepository;
    @Mock
    private SysPermissionRepository sysPermissionRepository;
    @Mock
    private SysUserRoleRepository sysUserRoleRepository;
    @Mock
    private UserAuthCache userAuthCache;

    private SysRoleServiceImpl service;

    private static final long ROLE_ID = 10L;
    private static final String ROLE_CODE = "test-role";

    @BeforeEach
    void setUp() {
        service = new SysRoleServiceImpl(sysRoleRepository, sysRoleConvert, sysRolePermissionRepository,
                sysPermissionRepository, sysUserRoleRepository, userAuthCache);
    }

    private SysRole roleDO(Long id, String code, SysStatus status) {
        SysRole r = new SysRole();
        r.setId(id);
        r.setCode(code);
        r.setName(code);
        r.setStatus(status);
        r.setDeleted(0);
        return r;
    }

    // ---------- create ----------

    @Test
    void create_codeExists_rejected() {
        when(sysRoleRepository.countByCode(ROLE_CODE)).thenReturn(1L);

        RoleDTO dto = new RoleDTO();
        dto.setCode(ROLE_CODE);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.create(dto));
        assertEquals(SystemErrorCode.ROLE_CODE_EXISTS.getCode(), ex.getCode());
    }

    @Test
    void create_ok_savesRoleAndBindsPermissions() {
        when(sysRoleRepository.countByCode(ROLE_CODE)).thenReturn(0L);
        when(sysRoleConvert.toEntity(any())).thenAnswer(inv -> {
            RoleDTO d = inv.getArgument(0);
            SysRole r = new SysRole();
            r.setCode(d.getCode());
            return r;
        });
        when(sysRoleConvert.toVO(any())).thenReturn(new RoleVO());
        doAnswer(inv -> {
            SysRole r = inv.getArgument(0);
            r.setId(ROLE_ID);
            return null;
        }).when(sysRoleRepository).save(any(SysRole.class));
        when(sysPermissionRepository.findByCode("perm1")).thenReturn(permDO(1L, "perm1"));
        when(sysRoleRepository.findByCode(ROLE_CODE)).thenReturn(roleDO(ROLE_ID, ROLE_CODE, SysStatus.ENABLED));

        RoleDTO dto = new RoleDTO();
        dto.setCode(ROLE_CODE);
        dto.setPermissionCodes(Arrays.asList("perm1"));

        service.create(dto);

        verify(sysRoleRepository).save(any(SysRole.class));
        verify(sysRolePermissionRepository).save(any(SysRolePermission.class));
    }

    // ---------- update ----------

    @Test
    void update_roleNotFound_rejected() {
        when(sysRoleRepository.findByCode(ROLE_CODE)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.update(ROLE_CODE, new RoleDTO()));
        assertEquals(SystemErrorCode.ROLE_NOT_FOUND.getCode(), ex.getCode());
    }

    @Test
    void update_newCodeExists_rejected() {
        SysRole role = roleDO(ROLE_ID, ROLE_CODE, SysStatus.ENABLED);
        when(sysRoleRepository.findByCode(ROLE_CODE)).thenReturn(role);
        when(sysRoleRepository.countByCode("new-code")).thenReturn(1L);

        RoleDTO dto = new RoleDTO();
        dto.setCode("new-code");

        BusinessException ex = assertThrows(BusinessException.class, () -> service.update(ROLE_CODE, dto));
        assertEquals(SystemErrorCode.ROLE_CODE_EXISTS.getCode(), ex.getCode());
    }

    // ---------- delete ----------

    @Test
    void delete_builtinAdmin_rejected() {
        BusinessException ex = assertThrows(BusinessException.class, () -> service.delete("admin"));
        assertEquals(SystemErrorCode.BUILTIN_ROLE_PROTECTED.getCode(), ex.getCode());
    }

    @Test
    void delete_roleNotFound_rejected() {
        when(sysRoleRepository.findByCode(ROLE_CODE)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.delete(ROLE_CODE));
        assertEquals(SystemErrorCode.ROLE_NOT_FOUND.getCode(), ex.getCode());
    }

    @Test
    void delete_ok_clearsRelations() {
        SysRole role = roleDO(ROLE_ID, ROLE_CODE, SysStatus.ENABLED);
        when(sysRoleRepository.findByCode(ROLE_CODE)).thenReturn(role);

        service.delete(ROLE_CODE);

        verify(sysUserRoleRepository).findByRoleId(ROLE_ID);
        verify(sysRolePermissionRepository).deleteByRoleId(ROLE_ID);
        verify(sysRoleRepository).save(argThat(r -> r.getDeleted() == 1));
    }

    // ---------- findByCode ----------

    @Test
    void findByCode_notFound_rejected() {
        when(sysRoleRepository.findByCode(ROLE_CODE)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.findByCode(ROLE_CODE));
        assertEquals(SystemErrorCode.ROLE_NOT_FOUND.getCode(), ex.getCode());
    }

    @Test
    void findByCode_ok_returnsVO() {
        SysRole role = roleDO(ROLE_ID, ROLE_CODE, SysStatus.ENABLED);
        when(sysRoleRepository.findByCode(ROLE_CODE)).thenReturn(role);
        when(sysRoleConvert.toVO(role)).thenReturn(new RoleVO());

        assertNotNull(service.findByCode(ROLE_CODE));
    }

    // ---------- bindPermissions (via create) ----------

    @Test
    void create_permissionNotFound_rejected() {
        when(sysRoleRepository.countByCode(ROLE_CODE)).thenReturn(0L);
        when(sysRoleConvert.toEntity(any())).thenAnswer(inv -> {
            RoleDTO d = inv.getArgument(0);
            SysRole r = new SysRole();
            r.setCode(d.getCode());
            return r;
        });
        doAnswer(inv -> {
            SysRole r = inv.getArgument(0);
            r.setId(ROLE_ID);
            return null;
        }).when(sysRoleRepository).save(any(SysRole.class));
        when(sysPermissionRepository.findByCode("missing")).thenReturn(null);

        RoleDTO dto = new RoleDTO();
        dto.setCode(ROLE_CODE);
        dto.setPermissionCodes(Arrays.asList("missing"));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.create(dto));
        assertEquals(SystemErrorCode.PERMISSION_CODE_NOT_FOUND.getCode(), ex.getCode());
    }

    // ---------- helpers ----------

    private SysPermission permDO(Long id, String code) {
        SysPermission p = new SysPermission();
        p.setId(id);
        p.setCode(code);
        p.setName(code);
        p.setStatus(SysStatus.ENABLED);
        return p;
    }
}
