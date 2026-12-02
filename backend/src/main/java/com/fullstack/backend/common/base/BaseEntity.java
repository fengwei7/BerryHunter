package com.fullstack.backend.common.base;

import com.fullstack.backend.common.constants.CommonConstants;
import lombok.Data;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import javax.persistence.*;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @CreatedDate
    @Column(updatable = false)
    private LocalDateTime createTime;

    @LastModifiedDate
    private LocalDateTime updateTime;

    @CreatedBy
    @Column(updatable = false, length = 32)
    private String createBy;

    @LastModifiedBy
    @Column(length = 32)
    private String updateBy;

    @Version
    @Column(nullable = false)
    private Integer version = CommonConstants.VERSION_ONE;

    @Column(nullable = false)
    private Integer deleted = CommonConstants.DELETED_NO;
}
