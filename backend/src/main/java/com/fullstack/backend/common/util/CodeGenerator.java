package com.fullstack.backend.common.util;

import com.fullstack.backend.modules.system.repository.SysUserRepository;
import lombok.RequiredArgsConstructor;
import org.hibernate.id.UUIDGenerator;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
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