package com.fullstack.backend.modules.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fullstack.backend.common.base.BaseEntity;
import com.fullstack.backend.common.constants.CommonConstants;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 角色实体
 * <p>
 * 封装角色领域行为，维护角色状态一致性
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_role")
public class SysRole extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 角色编码，唯一标识，如 admin、user、editor */
    private String code;

    /** 角色名称 */
    private String name;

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

    /** 是否为内置角色（不可删除） */
    public boolean isBuiltIn() {
        return "admin".equals(this.code) || "user".equals(this.code);
    }

    /** 启用角色 */
    public void enable() {
        this.status = CommonConstants.STATUS_ENABLED;
    }

    /** 禁用角色 */
    public void disable() {
        this.status = CommonConstants.STATUS_DISABLED;
    }

    /** 逻辑删除 */
    public void remove() {
        this.deleted = CommonConstants.DELETED_YES;
    }
}
