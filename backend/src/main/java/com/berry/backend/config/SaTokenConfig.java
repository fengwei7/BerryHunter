package com.berry.backend.config;

import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpUtil;
import com.berry.backend.common.constants.ApiConstants;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class SaTokenConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 仅放行注册/登录；info、logout、password 均需登录
        // /ws/chat 在握手拦截器中自行鉴权（token 走查询参数）；/files/** 依赖 UUID 文件名不可猜测
        // SaInterceptor 默认开启注解鉴权，支持 @SaCheckRole/@SaCheckPermission
        registry.addInterceptor(new SaInterceptor(handle -> {
            SaRouter.match("/**")
                    .notMatch(ApiConstants.API + "/auth/register", ApiConstants.API + "/auth/login",
                            "/error", "/ws/chat", "/files/**")
                    .check(r -> StpUtil.checkLogin());
        })).addPathPatterns("/**");
    }
}
