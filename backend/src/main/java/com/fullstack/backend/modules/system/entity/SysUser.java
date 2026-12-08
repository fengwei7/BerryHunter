package com.fullstack.backend.modules.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.fullstack.backend.common.base.BaseEntity;
import com.fullstack.backend.common.constants.CommonConstants;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 用户实体 —— 人员聚合根
 * <p>
 * 封装用户领域行为，维护用户状态与业务规则一致性
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_user")
public class SysUser extends BaseEntity {

    private static final long serialVersionUID = 1L;

    private String code;

    private String username;

    private String password;

    private String nickname;

    private String email;

    private String phone;

    private String avatar;

    private Integer gender;

    private String remark;

    private Integer status = CommonConstants.STATUS_ENABLED;

    /** 是否启用 */
    public boolean isEnabled() {
        return CommonConstants.STATUS_ENABLED.equals(this.status);
    }

    /** 是否禁用 */
    public boolean isDisabled() {
        return CommonConstants.STATUS_DISABLED.equals(this.status);
    }

    /** 启用账号 */
    public void enable() {
        this.status = CommonConstants.STATUS_ENABLED;
    }

    /** 禁用账号 */
    public void disable() {
        this.status = CommonConstants.STATUS_DISABLED;
    }

    /** 逻辑删除 */
    public void remove() {
        this.deleted = CommonConstants.DELETED_YES;
    }

    /** 是否已删除 */
    public boolean isRemoved() {
        return CommonConstants.DELETED_YES.equals(this.deleted);
    }
}
