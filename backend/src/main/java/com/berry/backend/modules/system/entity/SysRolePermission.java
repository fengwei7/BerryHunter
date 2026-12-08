package com.berry.backend.modules.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;

/**
 * 角色权限关联表
 * <p>
 * 冗余 roleCode/permissionCode 便于直接排查问题；
 * 编码变更时由服务层同步刷新，鉴权仍以 ID 关联为准
 */
@Data
@TableName("t_sys_role_permission")
public class SysRolePermission implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long roleId;

    private Long permissionId;

    /** 冗余：角色编码 */
    private String roleCode;

    /** 冗余：权限编码 */
    private String permissionCode;
}
