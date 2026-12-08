package com.berry.backend.modules.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;

/**
 * 用户角色关联表
 * <p>
 * 冗余 userCode/username/roleCode 便于直接排查问题；
 * 角色编码变更时由服务层同步刷新，鉴权仍以 ID 关联为准
 */
@Data
@TableName("t_sys_user_role")
public class SysUserRole implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long userId;

    private Long roleId;

    /** 冗余：用户唯一编码（UUID，36位） */
    private String userCode;

    /** 冗余：用户名 */
    private String username;

    /** 冗余：角色编码 */
    private String roleCode;
}
