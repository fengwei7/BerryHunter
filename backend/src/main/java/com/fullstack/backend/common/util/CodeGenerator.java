package com.fullstack.backend.common.util;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * 用户唯一编码生成器
 */
@Component
@RequiredArgsConstructor
public class CodeGenerator {


    public String get() {
        return createCode();
    }

    private String createCode() {
        return UUID.randomUUID().toString();
    }
}