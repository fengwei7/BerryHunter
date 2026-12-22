package com.berry.backend.common.util;

import java.util.UUID;

/**
 * 用户唯一编码生成器
 */
public final class CodeGenerator {

    private CodeGenerator() {
    }

    public static String get() {
        return createCode();
    }

    private static String createCode() {
        return UUID.randomUUID().toString();
    }
}
