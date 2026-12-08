package com.fullstack.backend.common.config;

import cn.dev33.satoken.stp.StpUtil;
import org.springframework.data.domain.AuditorAware;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class AuditorConfig implements AuditorAware<String> {

    @Override
    @NonNull
    public Optional<String> getCurrentAuditor() {
        try {
            if (StpUtil.isLogin()) {
                String id = StpUtil.getLoginIdAsString();
                return Optional.of(id.isEmpty() ? "-1" : id);
            }
        } catch (Exception e) {
            // 非 Web 上下文（启动初始化、定时任务等）无请求上下文，降级为系统审计人
        }
        return Optional.of("-1");
    }
}
