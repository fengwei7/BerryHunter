package com.fullstack.backend.common.config;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.fullstack.backend.common.constants.CommonConstants;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * MyBatis-Plus 自动填充处理器
 * <p>
 * 替代 JPA 的 AuditingEntityListener，实现 createTime/updateTime/createBy/updateBy/version/deleted 的自动填充
 */
@Slf4j
@Component
public class MyBatisPlusMetaObjectHandler implements MetaObjectHandler {

    @Override
    public void insertFill(MetaObject metaObject) {
        LocalDateTime now = LocalDateTime.now();
        this.strictInsertFill(metaObject, "createTime", LocalDateTime.class, now);
        this.strictInsertFill(metaObject, "updateTime", LocalDateTime.class, now);
        this.strictInsertFill(metaObject, "createBy", String.class, getCurrentAuditor());
        this.strictInsertFill(metaObject, "updateBy", String.class, getCurrentAuditor());
        this.strictInsertFill(metaObject, "version", Integer.class, CommonConstants.VERSION_ONE);
        this.strictInsertFill(metaObject, "deleted", Integer.class, CommonConstants.DELETED_NO);
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        this.strictUpdateFill(metaObject, "updateTime", LocalDateTime.class, LocalDateTime.now());
        this.strictUpdateFill(metaObject, "updateBy", String.class, getCurrentAuditor());
    }

    private String getCurrentAuditor() {
        try {
            if (StpUtil.isLogin()) {
                String id = StpUtil.getLoginIdAsString();
                return id.isEmpty() ? CommonConstants.SYSTEM_AUDITOR : id;
            }
        } catch (Exception e) {
            // 非 Web 上下文（启动初始化、定时任务等）无请求上下文，降级为系统审计人
        }
        return CommonConstants.SYSTEM_AUDITOR;
    }
}
