package com.berry.backend.modules.system.service;

import com.berry.backend.common.cache.UserAuthCache;
import com.berry.backend.common.exception.BusinessException;
import com.berry.backend.modules.system.convert.SysPermissionConvert;
import com.berry.backend.modules.system.dto.PermissionDTO;
import com.berry.backend.modules.system.entity.SysPermission;
import com.berry.backend.modules.system.enums.SysStatus;
import com.berry.backend.modules.system.exception.SystemErrorCode;
import com.berry.backend.modules.system.repository.SysPermissionRepository;
import com.berry.backend.modules.system.repository.SysRolePermissionRepository;
import com.berry.backend.modules.system.service.impl.SysPermissionServiceImpl;
import com.berry.backend.modules.system.vo.PermissionVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 权限服务单测：创建/更新/删除/编码唯一/父权限校验
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SysPermissionServiceImplTest {

    @Mock
    private SysPermissionRepository sysPermissionRepository;
    @Mock
    private SysPermissionConvert sysPermissionConvert;
    @Mock
    private SysRolePermissionRepository sysRolePermissionRepository;
    @Mock
    private UserAuthCache userAuthCache;

    private SysPermissionServiceImpl service;

    private static final long PERM_ID = 20L;
    private static final String PERM_CODE = "user:view";

    @BeforeEach
    void setUp() {
        service = new SysPermissionServiceImpl(sysPermissionRepository, sysPermissionConvert,
                sysRolePermissionRepository, userAuthCache);
    }

    private SysPermission permDO(Long id, String code, Long parentId) {
        SysPermission p = new SysPermission();
        p.setId(id);
        p.setCode(code);
        p.setName(code);
        p.setParentId(parentId);
        p.setStatus(SysStatus.ENABLED);
        p.setDeleted(0);
        return p;
    }

    // ---------- create ----------

    @Test
    void create_codeExists_rejected() {
        when(sysPermissionRepository.countByCode(PERM_CODE)).thenReturn(1L);

        PermissionDTO dto = new PermissionDTO();
        dto.setCode(PERM_CODE);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.create(dto));
        assertEquals(SystemErrorCode.PERMISSION_CODE_EXISTS.getCode(), ex.getCode());
    }

    @Test
    void create_ok_savesPermission() {
        when(sysPermissionRepository.countByCode(PERM_CODE)).thenReturn(0L);
        when(sysPermissionConvert.toEntity(any())).thenAnswer(inv -> {
            PermissionDTO d = inv.getArgument(0);
            SysPermission p = new SysPermission();
            p.setCode(d.getCode());
            return p;
        });

        PermissionDTO dto = new PermissionDTO();
        dto.setCode(PERM_CODE);

        service.create(dto);

        verify(sysPermissionRepository).save(any(SysPermission.class));
    }

    // ---------- update ----------

    @Test
    void update_permissionNotFound_rejected() {
        when(sysPermissionRepository.findByCode(PERM_CODE)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.update(PERM_CODE, new PermissionDTO()));
        assertEquals(SystemErrorCode.PERMISSION_NOT_FOUND.getCode(), ex.getCode());
    }

    @Test
    void update_newCodeExists_rejected() {
        SysPermission perm = permDO(PERM_ID, PERM_CODE, null);
        when(sysPermissionRepository.findByCode(PERM_CODE)).thenReturn(perm);
        when(sysPermissionRepository.countByCode("new-code")).thenReturn(1L);

        PermissionDTO dto = new PermissionDTO();
        dto.setCode("new-code");

        BusinessException ex = assertThrows(BusinessException.class, () -> service.update(PERM_CODE, dto));
        assertEquals(SystemErrorCode.PERMISSION_CODE_EXISTS.getCode(), ex.getCode());
    }

    // ---------- delete ----------

    @Test
    void delete_permissionNotFound_rejected() {
        when(sysPermissionRepository.findByCode(PERM_CODE)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.delete(PERM_CODE));
        assertEquals(SystemErrorCode.PERMISSION_NOT_FOUND.getCode(), ex.getCode());
    }

    @Test
    void delete_ok_clearsRelations() {
        SysPermission perm = permDO(PERM_ID, PERM_CODE, null);
        when(sysPermissionRepository.findByCode(PERM_CODE)).thenReturn(perm);

        service.delete(PERM_CODE);

        verify(sysRolePermissionRepository).deleteByPermissionId(PERM_ID);
        verify(userAuthCache).clear();
        verify(sysPermissionRepository).save(argThat(p -> p.getDeleted() == 1));
    }

    // ---------- findByCode ----------

    @Test
    void findByCode_notFound_rejected() {
        when(sysPermissionRepository.findByCode(PERM_CODE)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.findByCode(PERM_CODE));
        assertEquals(SystemErrorCode.PERMISSION_NOT_FOUND.getCode(), ex.getCode());
    }

    @Test
    void findByCode_ok_returnsVO() {
        SysPermission perm = permDO(PERM_ID, PERM_CODE, null);
        when(sysPermissionRepository.findByCode(PERM_CODE)).thenReturn(perm);
        when(sysPermissionConvert.toVO(perm)).thenReturn(new PermissionVO());

        assertNotNull(service.findByCode(PERM_CODE));
    }

    // ---------- resolveParentId (via create/update with parentCode) ----------

    @Test
    void create_parentIsSelf_rejected() {
        when(sysPermissionRepository.countByCode(PERM_CODE)).thenReturn(0L);
        when(sysPermissionConvert.toEntity(any())).thenAnswer(inv -> {
            PermissionDTO d = inv.getArgument(0);
            SysPermission p = new SysPermission();
            p.setCode(d.getCode());
            return p;
        });

        PermissionDTO dto = new PermissionDTO();
        dto.setCode(PERM_CODE);
        dto.setParentCode(PERM_CODE);

        BusinessException ex = assertThrows(BusinessException.class, () -> service.create(dto));
        assertEquals(SystemErrorCode.PERMISSION_PARENT_SELF.getCode(), ex.getCode());
    }

    @Test
    void create_parentNotFound_rejected() {
        when(sysPermissionRepository.countByCode(PERM_CODE)).thenReturn(0L);
        when(sysPermissionConvert.toEntity(any())).thenAnswer(inv -> {
            PermissionDTO d = inv.getArgument(0);
            SysPermission p = new SysPermission();
            p.setCode(d.getCode());
            return p;
        });
        when(sysPermissionRepository.findByCode("parent")).thenReturn(null);

        PermissionDTO dto = new PermissionDTO();
        dto.setCode(PERM_CODE);
        dto.setParentCode("parent");

        BusinessException ex = assertThrows(BusinessException.class, () -> service.create(dto));
        assertEquals(SystemErrorCode.PERMISSION_PARENT_NOT_FOUND.getCode(), ex.getCode());
    }

    @Test
    void create_parentOk_savesWithParentId() {
        when(sysPermissionRepository.countByCode(PERM_CODE)).thenReturn(0L);
        when(sysPermissionConvert.toEntity(any())).thenAnswer(inv -> {
            PermissionDTO d = inv.getArgument(0);
            SysPermission p = new SysPermission();
            p.setCode(d.getCode());
            return p;
        });
        when(sysPermissionRepository.findByCode("parent")).thenReturn(permDO(99L, "parent", null));

        PermissionDTO dto = new PermissionDTO();
        dto.setCode(PERM_CODE);
        dto.setParentCode("parent");

        service.create(dto);

        verify(sysPermissionRepository).save(argThat(p -> p.getParentId() != null && p.getParentId() == 99L));
    }
}
