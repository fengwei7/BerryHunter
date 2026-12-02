package com.fullstack.backend.config;

import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpUtil;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class SaTokenConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 仅放行注册/登录；info、logout、password 均需登录
        // SaInterceptor 默认开启注解鉴权，支持 @SaCheckRole/@SaCheckPermission
        registry.addInterceptor(new SaInterceptor(handle -> {
            SaRouter.match("/**")
                    .notMatch("/api/auth/register", "/api/auth/login", "/error")
                    .check(r -> StpUtil.checkLogin());
        })).addPathPatterns("/**");
    }
}
