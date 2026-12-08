package com.fullstack.backend.modules.system.entity;

import lombok.Data;

import javax.persistence.*;
import java.io.Serializable;

/**
 * 用户角色关联表
 * <p>
 * 冗余 userCode/username/roleCode 便于直接排查问题；
 * 角色编码变更时由服务层同步刷新，鉴权仍以 ID 关联为准
 */
@Data
@Entity
@Table(name = "sys_user_role", uniqueConstraints = {
        @UniqueConstraint(name = "uk_user_role", columnNames = {"user_id", "role_id"})
})
public class SysUserRole implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, name = "user_id")
    private Long userId;

    @Column(nullable = false, name = "role_id")
    private Long roleId;

    /** 冗余：用户唯一编码（UUID，36位） */
    @Column(nullable = false, name = "user_code", length = 36)
    private String userCode;

    /** 冗余：用户名 */
    @Column(nullable = false, length = 64)
    private String username;

    /** 冗余：角色编码 */
    @Column(nullable = false, name = "role_code", length = 64)
    private String roleCode;
}
