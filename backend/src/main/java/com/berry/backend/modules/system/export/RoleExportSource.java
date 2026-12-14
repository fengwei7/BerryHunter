package com.berry.backend.modules.system.export;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.berry.backend.common.infra.export.ExportColumn;
import com.berry.backend.common.infra.export.ExportParam;
import com.berry.backend.common.infra.export.ExportSource;
import com.berry.backend.modules.system.entity.SysRole;
import com.berry.backend.modules.system.entity.SysRolePermission;
import com.berry.backend.modules.system.repository.SysRolePermissionRepository;
import com.berry.backend.modules.system.repository.SysRoleRepository;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 角色列表 Excel 导出数据源
 */
@Component
@RequiredArgsConstructor
public class RoleExportSource implements ExportSource<RoleExportSource.RoleExportRow> {

    private final SysRoleRepository roleRepository;
    private final SysRolePermissionRepository rolePermissionRepository;

    @Override
    public String getName() {
        return "role";
    }

    @Override
    public List<ExportColumn<RoleExportRow>> getColumns() {
        return Arrays.asList(
                new ExportColumn<>("角色编码", RoleExportRow::getCode),
                new ExportColumn<>("角色名称", RoleExportRow::getName),
                new ExportColumn<>("排序", RoleExportRow::getSort),
                new ExportColumn<>("状态", RoleExportRow::getStatus),
                new ExportColumn<>("权限数量", RoleExportRow::getPermissionCount),
                new ExportColumn<>("创建时间", RoleExportRow::getCreateTime, "yyyy-MM-dd HH:mm:ss")
        );
    }

    @Override
    public List<RoleExportRow> queryBatch(int pageIndex, int pageSize, ExportParam param) {
        Page<SysRole> page = roleRepository.findPage(pageIndex + 1, pageSize);
        if (page == null || page.getRecords().isEmpty()) {
            return Collections.emptyList();
        }
        List<SysRole> roles = page.getRecords();

        // 批量查权限数量（避免 N+1）
        List<Long> roleIds = roles.stream().map(SysRole::getId).collect(Collectors.toList());
        List<SysRolePermission> rolePermissions = rolePermissionRepository.findByRoleIds(roleIds);
        Map<Long, Long> permissionCountMap = rolePermissions.stream()
                .collect(Collectors.groupingBy(SysRolePermission::getRoleId, Collectors.counting()));

        return roles.stream().map(r -> {
            RoleExportRow row = new RoleExportRow();
            row.setCode(r.getCode());
            row.setName(r.getName());
            row.setSort(r.getSort());
            row.setStatus(r.getStatus() == com.berry.backend.modules.system.enums.SysStatus.ENABLED ? "启用" : "禁用");
            row.setPermissionCount(permissionCountMap.getOrDefault(r.getId(), 0L).intValue());
            row.setCreateTime(r.getCreateTime());
            return row;
        }).collect(Collectors.toList());
    }

    @Data
    public static class RoleExportRow {
        private String code;
        private String name;
        private Integer sort;
        private String status;
        private Integer permissionCount;
        private LocalDateTime createTime;
    }
}
