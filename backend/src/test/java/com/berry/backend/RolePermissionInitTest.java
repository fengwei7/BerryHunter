package com.berry.backend;

import com.berry.backend.modules.system.entity.SysPermission;
import com.berry.backend.modules.system.entity.SysRole;
import com.berry.backend.modules.system.entity.SysRolePermission;
import com.berry.backend.modules.system.enums.SysStatus;
import com.berry.backend.modules.system.repository.SysPermissionRepository;
import com.berry.backend.modules.system.repository.SysRolePermissionRepository;
import com.berry.backend.modules.system.repository.SysRoleRepository;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 角色与权限数据初始化测试类
 * <p>
 * 手动运行，不会随应用启动自动执行。
 * 执行前请确认：数据库中现有角色权限数据可被覆盖重建。
 */
@Slf4j
@SpringBootTest
@Transactional
class RolePermissionInitTest {

    @Autowired
    private SysPermissionRepository sysPermissionRepository;

    @Autowired
    private SysRoleRepository sysRoleRepository;

    @Autowired
    private SysRolePermissionRepository sysRolePermissionRepository;

    @Test
    void initRolePermissions() {
        log.info("Starting role & permission initialization...");

        // 1. 初始化权限
        List<PermissionDef> permissionDefs = Arrays.asList(
                new PermissionDef("user:view", "用户查看", "API"),
                new PermissionDef("user:create", "用户创建", "API"),
                new PermissionDef("user:update", "用户更新", "API"),
                new PermissionDef("user:delete", "用户删除", "API"),
                new PermissionDef("user:assign", "分配用户角色", "API"),
                new PermissionDef("role:view", "角色查看", "API"),
                new PermissionDef("role:create", "角色创建", "API"),
                new PermissionDef("role:update", "角色更新", "API"),
                new PermissionDef("role:delete", "角色删除", "API"),
                new PermissionDef("permission:view", "权限查看", "API"),
                new PermissionDef("permission:create", "权限创建", "API"),
                new PermissionDef("permission:update", "权限更新", "API"),
                new PermissionDef("permission:delete", "权限删除", "API")
        );

        for (PermissionDef def : permissionDefs) {
            if (sysPermissionRepository.countByCode(def.code) == 0) {
                SysPermission permission = new SysPermission();
                permission.setCode(def.code);
                permission.setName(def.name);
                permission.setType(def.type);
                permission.setStatus(SysStatus.ENABLED);
                permission.setDeleted(0);
                sysPermissionRepository.save(permission);
                log.info("Permission initialized: {}", def.code);
            }
        }

        // 获取所有权限 ID 映射
        Map<String, Long> permissionIdMap = sysPermissionRepository.findAll().stream()
                .collect(Collectors.toMap(SysPermission::getCode, SysPermission::getId));

        // 2. 初始化角色
        SysRole adminRole = initRole("admin", "管理员", 0);
        SysRole userRole = initRole("user", "普通用户", 1);

        // 3. 绑定权限（内置角色以种子列表为准，先清后建，自愈历史多余授权）
        // admin 拥有全部权限
        bindPermissions(adminRole, permissionDefs.stream().map(d -> d.code).collect(Collectors.toList()), permissionIdMap);

        // user 不携带任何管理权限，防止注册即可提权；个人资料/信息接口仅需登录
        bindPermissions(userRole, Collections.emptyList(), permissionIdMap);

        log.info("Role & permission initialization completed.");
    }

    private SysRole initRole(String code, String name, int sort) {
        SysRole existing = sysRoleRepository.findByCode(code);
        if (existing != null) {
            return existing;
        }
        // 软删角色仍占用唯一编码，避免重复插入撞唯一索引导致启动失败
        if (sysRoleRepository.countByCode(code) > 0) {
            throw new IllegalStateException("内置角色编码已被软删除记录占用: " + code);
        }
        SysRole role = new SysRole();
        role.setCode(code);
        role.setName(name);
        role.setSort(sort);
        role.setStatus(SysStatus.ENABLED);
        role.setDeleted(0);
        sysRoleRepository.save(role);
        log.info("Role initialized: {}", code);
        return role;
    }

    private void bindPermissions(SysRole role, List<String> permissionCodes, Map<String, Long> permissionIdMap) {
        // 内置角色授权以种子列表为唯一权威：先清空旧关联再重建
        sysRolePermissionRepository.deleteByRoleId(role.getId());
        for (String code : permissionCodes) {
            Long permissionId = permissionIdMap.get(code);
            if (permissionId == null) {
                continue;
            }
            SysRolePermission relation = new SysRolePermission();
            relation.setRoleId(role.getId());
            relation.setPermissionId(permissionId);
            relation.setRoleCode(role.getCode());
            relation.setPermissionCode(code);
            sysRolePermissionRepository.save(relation);
        }
    }

    private static class PermissionDef {
        final String code;
        final String name;
        final String type;

        PermissionDef(String code, String name, String type) {
            this.code = code;
            this.name = name;
            this.type = type;
        }
    }
}
