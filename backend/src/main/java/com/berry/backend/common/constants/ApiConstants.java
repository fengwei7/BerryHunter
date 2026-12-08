package com.berry.backend.common.constants;

/**
 * REST 固定前缀常量：仅收敛 /api 前缀，避免各控制器硬编码重复
 */
public final class ApiConstants {

    private ApiConstants() {
    }

    public static final String API = "/api";
}