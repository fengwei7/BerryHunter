package com.fullstack.backend.modules.system.entity;

import com.fullstack.backend.common.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.hibernate.annotations.Where;

import javax.persistence.Column;
import javax.persistence.Entity;

@Data
@EqualsAndHashCode(callSuper = true)
@Entity
@Where(clause = "deleted = 0")
public class SysRole extends BaseEntity {

    private static final long serialVersionUID = 1L;

    /** 角色编码，唯一标识，如 admin、user、editor */
    @Column(nullable = false, unique = true, length = 64)
    private String code;

    /** 角色名称 */
    @Column(nullable = false, length = 64)
    private String name;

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
