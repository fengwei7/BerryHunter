package com.fullstack.backend.modules.system.entity;

import com.fullstack.backend.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.hibernate.annotations.Where;

import javax.persistence.Column;
import javax.persistence.Entity;

/**
 * 权限实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Where(clause = "deleted = 0")
public class SysPermission extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 权限编码，唯一标识，如 user:create、role:delete */
    @Column(nullable = false, unique = true, length = 64)
    private String code;

    /** 权限名称 */
    @Column(nullable = false, length = 64)
    private String name;

    /** 权限类型：MENU-菜单、BUTTON-按钮、API-接口 */
    @Column(nullable = false, length = 16)
    private String type;

    /** 父权限 ID，用于树形结构 */
    @Column
    private Long parentId;

    /** 排序 */
    @Column
    private Integer sort = 0;

    /** 状态：1-启用 0-禁用 */
    @Column(nullable = false)
    private Integer status = 1;

    /** 备注 */
    @Column(length = 500)
    private String remark;
}
