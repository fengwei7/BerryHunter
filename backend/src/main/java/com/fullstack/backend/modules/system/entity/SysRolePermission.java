package com.fullstack.backend.modules.system.entity;

import lombok.Data;

import javax.persistence.*;
import java.io.Serializable;

/**
 * 角色权限关联表
 * <p>
 * 冗余 roleCode/permissionCode 便于直接排查问题；
 * 编码变更时由服务层同步刷新，鉴权仍以 ID 关联为准
 */
@Data
@Entity
@Table(name = "sys_role_permission", uniqueConstraints = {
        @UniqueConstraint(name = "uk_role_permission", columnNames = {"role_id", "permission_id"})
})
public class SysRolePermission implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, name = "role_id")
    private Long roleId;

    @Column(nullable = false, name = "permission_id")
    private Long permissionId;

    /** 冗余：角色编码 */
    @Column(nullable = false, name = "role_code", length = 64)
    private String roleCode;

    /** 冗余：权限编码 */
    @Column(nullable = false, name = "permission_code", length = 64)
    private String permissionCode;
}
