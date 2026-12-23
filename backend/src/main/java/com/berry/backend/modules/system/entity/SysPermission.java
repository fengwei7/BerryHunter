package com.berry.backend.modules.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.berry.backend.common.base.BaseEntity;
import com.berry.backend.modules.system.enums.SysStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 权限实体（数据库映射）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_sys_permission")
public class SysPermission extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 权限编码，唯一标识，如 user:create、role:delete */
    private String code;

    /** 权限名称 */
    private String name;

    /** 权限类型：MENU-菜单、BUTTON-按钮、API-接口 */
    private String type;

    /** 父权限 ID，用于树形结构 */
    private Long parentId;

    /** 排序 */
    private Integer sort = 0;

    /** 状态：1-启用 0-禁用 */
    private SysStatus status = SysStatus.ENABLED;

    /** 备注 */
    private String remark;
}
