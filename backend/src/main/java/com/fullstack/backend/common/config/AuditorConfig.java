package com.fullstack.backend.common.config;

import cn.dev33.satoken.stp.StpUtil;
import com.fullstack.backend.common.constants.SaTokenConstants;
import org.springframework.data.domain.AuditorAware;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class AuditorConfig implements AuditorAware<String> {

    @Override
    @NonNull
    public Optional<String> getCurrentAuditor() {
        if (StpUtil.isLogin()) {
            String id = StpUtil.getLoginIdAsString();
            return Optional.of(id.isEmpty() ? "-1" : id);
        }
        return Optional.of("-1");
    }
}
