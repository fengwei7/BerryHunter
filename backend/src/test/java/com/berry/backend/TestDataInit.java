package com.berry.backend;

import com.berry.backend.common.util.CodeGenerator;
import com.berry.backend.common.util.PasswordUtils;
import com.berry.backend.modules.system.entity.SysRole;
import com.berry.backend.modules.system.entity.SysUser;
import com.berry.backend.modules.system.entity.SysUserRole;
import com.berry.backend.modules.system.enums.SysStatus;
import com.berry.backend.modules.system.repository.SysRoleRepository;
import com.berry.backend.modules.system.repository.SysUserRepository;
import com.berry.backend.modules.system.repository.SysUserRoleRepository;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 测试数据初始化工具类
 * <p>
 * 需要时手动运行，不会随应用启动自动执行。
 * 执行前请确认：保留角色权限数据，仅清理并重建用户数据。
 */
@Slf4j
@SpringBootTest
@Transactional
class TestDataInit {

    @Autowired
    private SysUserRepository sysUserRepository;

    @Autowired
    private SysUserRoleRepository sysUserRoleRepository;

    @Autowired
    private SysRoleRepository sysRoleRepository;

    @Autowired
    private CodeGenerator codeGenerator;

    @Test
    void initTestUsers() {
        log.info("Starting test user initialization...");

        // 1. 清理所有现有用户（保留角色权限数据）
        sysUserRoleRepository.deleteAll();
        sysUserRepository.deleteAll();
        log.info("All existing users cleared.");

        // 2. 获取角色映射
        Map<String, SysRole> roleMap = sysRoleRepository.findAll().stream()
                .collect(Collectors.toMap(SysRole::getCode, r -> r));

        // 3. 创建测试账号
        createUser("admin", "管理员", "admin123", Collections.singletonList("admin"), roleMap);
        createUser("user1", "测试用户1", "user123", Collections.singletonList("user"), roleMap);
        createUser("viewer", "测试用户2", "viewer123", Collections.singletonList("user"), roleMap);

        log.info("Test user initialization completed.");
    }

    private void createUser(String username, String nickname, String rawPassword,
                            List<String> roleCodes, Map<String, SysRole> roleMap) {
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setNickname(nickname);
        user.setPassword(PasswordUtils.encode(rawPassword));
        user.setCode(codeGenerator.get());
        user.setStatus(SysStatus.ENABLED);
        user.setDeleted(0);
        sysUserRepository.save(user);

        for (String roleCode : roleCodes) {
            SysRole role = roleMap.get(roleCode);
            if (role == null) {
                continue;
            }
            SysUserRole relation = new SysUserRole();
            relation.setUserId(user.getId());
            relation.setRoleId(role.getId());
            relation.setUserCode(user.getCode());
            relation.setUsername(user.getUsername());
            relation.setRoleCode(role.getCode());
            sysUserRoleRepository.save(relation);
        }
        log.info("Test user created: {} / {}", username, rawPassword);
    }
}
