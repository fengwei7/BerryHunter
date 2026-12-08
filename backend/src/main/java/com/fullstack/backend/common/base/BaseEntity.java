package com.fullstack.backend.common.base;

import com.baomidou.mybatisplus.annotation.*;
import com.fullstack.backend.common.constants.CommonConstants;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
public abstract class BaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @Version
    @TableField(fill = FieldFill.INSERT)
    private Integer version = CommonConstants.VERSION_ONE;

    @TableLogic
    @TableField(fill = FieldFill.INSERT)
    protected Integer deleted = CommonConstants.DELETED_NO;
}
