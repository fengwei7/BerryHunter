package com.fullstack.backend.modules.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fullstack.backend.common.base.BaseEntity;
import com.fullstack.backend.common.constants.CommonConstants;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 权限实体
 * <p>
 * 封装权限领域行为，维护权限状态一致性
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_permission")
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
    private Integer status = CommonConstants.STATUS_ENABLED;

    /** 备注 */
    private String remark;

    /** 是否启用 */
    public boolean isEnabled() {
        return CommonConstants.STATUS_ENABLED.equals(this.status);
    }

    /** 是否禁用 */
    public boolean isDisabled() {
        return CommonConstants.STATUS_DISABLED.equals(this.status);
    }

    /** 启用权限 */
    public void enable() {
        this.status = CommonConstants.STATUS_ENABLED;
    }

    /** 禁用权限 */
    public void disable() {
        this.status = CommonConstants.STATUS_DISABLED;
    }

    /** 逻辑删除 */
    public void remove() {
        this.deleted = CommonConstants.DELETED_YES;
    }
}
