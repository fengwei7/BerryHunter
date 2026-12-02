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
public class SysUser extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @Column(nullable = false, unique = true, length = 14)
    private String code;

    @Column(nullable = false, unique = true, length = 64)
    private String username;

    @Column(nullable = false, length = 128)
    private String password;

    @Column(length = 64)
    private String nickname;

    @Column(unique = true, length = 128)
    private String email;

    @Column(unique = true, length = 20)
    private String phone;

    @Column(length = 255)
    private String avatar;

    @Column
    private Integer gender;

    @Column(length = 500)
    private String remark;

    @Column(nullable = false)
    private Integer status = 1;
}
