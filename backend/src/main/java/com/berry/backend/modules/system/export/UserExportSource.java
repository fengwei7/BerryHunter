package com.berry.backend.modules.system.export;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.berry.backend.common.infra.export.ExportColumn;
import com.berry.backend.common.infra.export.ExportParam;
import com.berry.backend.common.infra.export.ExportSource;
import com.berry.backend.modules.system.entity.SysRole;
import com.berry.backend.modules.system.entity.SysUser;
import com.berry.backend.modules.system.entity.SysUserRole;
import com.berry.backend.modules.system.repository.SysRoleRepository;
import com.berry.backend.modules.system.repository.SysUserRepository;
import com.berry.backend.modules.system.repository.SysUserRoleRepository;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 用户列表 Excel 导出数据源
 */
@Component
@RequiredArgsConstructor
public class UserExportSource implements ExportSource<UserExportSource.UserExportRow> {

    private final SysUserRepository userRepository;
    private final SysUserRoleRepository userRoleRepository;
    private final SysRoleRepository roleRepository;

    @Override
    public String getName() {
        return "user";
    }

    @Override
    public List<ExportColumn<UserExportRow>> getColumns() {
        return Arrays.asList(
                new ExportColumn<>("用户名", UserExportRow::getUsername),
                new ExportColumn<>("昵称", UserExportRow::getNickname),
                new ExportColumn<>("邮箱", UserExportRow::getEmail),
                new ExportColumn<>("手机号", UserExportRow::getPhone),
                new ExportColumn<>("状态", UserExportRow::getStatus),
                new ExportColumn<>("角色", UserExportRow::getRoles),
                new ExportColumn<>("创建时间", UserExportRow::getCreateTime, "yyyy-MM-dd HH:mm:ss")
        );
    }

    @Override
    public List<UserExportRow> queryBatch(int pageIndex, int pageSize, ExportParam param) {
        Page<SysUser> page = userRepository.findPage(pageIndex + 1, pageSize);
        if (page == null || page.getRecords().isEmpty()) {
            return Collections.emptyList();
        }
        List<SysUser> users = page.getRecords();

        // 批量查角色关联（避免 N+1）
        List<Long> userIds = users.stream().map(SysUser::getId).collect(Collectors.toList());
        List<SysUserRole> userRoles = userRoleRepository.findByUserIds(userIds);

        // 批量查角色名称
        Set<Long> roleIds = userRoles.stream().map(SysUserRole::getRoleId).collect(Collectors.toSet());
        List<SysRole> roles = roleIds.isEmpty() ? Collections.emptyList() : roleRepository.findAllByIds(new ArrayList<>(roleIds));
        Map<Long, String> roleNameMap = roles.stream().collect(Collectors.toMap(SysRole::getId, SysRole::getName, (a, b) -> a));
        Map<Long, List<String>> userRoleNamesMap = userRoles.stream()
                .collect(Collectors.groupingBy(
                        SysUserRole::getUserId,
                        Collectors.mapping(ur -> roleNameMap.getOrDefault(ur.getRoleId(), ""), Collectors.toList())
                ));

        return users.stream().map(u -> {
            UserExportRow row = new UserExportRow();
            row.setUsername(u.getUsername());
            row.setNickname(u.getNickname());
            row.setEmail(u.getEmail());
            row.setPhone(u.getPhone());
            row.setStatus(u.getStatus() == com.berry.backend.modules.system.enums.SysStatus.ENABLED ? "启用" : "禁用");
            List<String> roleNames = userRoleNamesMap.getOrDefault(u.getId(), Collections.emptyList());
            row.setRoles(String.join(", ", roleNames));
            row.setCreateTime(u.getCreateTime());
            return row;
        }).collect(Collectors.toList());
    }

    @Data
    public static class UserExportRow {
        private String username;
        private String nickname;
        private String email;
        private String phone;
        private String status;
        private String roles;
        private LocalDateTime createTime;
    }
}
