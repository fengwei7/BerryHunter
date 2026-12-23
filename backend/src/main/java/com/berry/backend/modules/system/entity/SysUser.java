package com.berry.backend.modules.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.berry.backend.common.base.BaseEntity;
import com.berry.backend.modules.system.enums.SysStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 用户实体（数据库映射）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("t_sys_user")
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

    private SysStatus status = SysStatus.ENABLED;
}
