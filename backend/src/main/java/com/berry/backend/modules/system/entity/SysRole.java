package com.berry.backend.modules.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.berry.backend.common.base.BaseEntity;
import com.berry.backend.common.constants.CommonConstants;
import com.berry.backend.modules.system.enums.SysStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 角色实体
 * <p>
 * 封装角色领域行为，维护角色状态一致性
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_sys_role")
public class SysRole extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 角色编码，唯一标识，如 admin、user、editor */
    private String code;

    /** 角色名称 */
    private String name;

    /** 排序 */
    private Integer sort = 0;

    /** 状态：1-启用 0-禁用 */
    private SysStatus status = SysStatus.ENABLED;

    /** 备注 */
    private String remark;

    /** 是否启用 */
    public boolean isEnabled() {
        return SysStatus.ENABLED == this.status;
    }

    /** 是否禁用 */
    public boolean isDisabled() {
        return SysStatus.DISABLED == this.status;
    }

    /** 是否为内置角色（不可删除） */
    public boolean isBuiltIn() {
        return "admin".equals(this.code) || "user".equals(this.code);
    }

    /** 启用角色 */
    public void enable() {
        this.status = SysStatus.ENABLED;
    }

    /** 禁用角色 */
    public void disable() {
        this.status = SysStatus.DISABLED;
    }

    /** 逻辑删除 */
    public void remove() {
        this.deleted = CommonConstants.DELETED_YES;
    }
}
