package com.berry.backend.modules.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.berry.backend.common.base.BaseEntity;
import com.berry.backend.modules.system.enums.SysStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 角色实体（数据库映射）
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
}
