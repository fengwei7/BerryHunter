package com.fullstack.backend.common.constants;

public final class CommonConstants {

    private CommonConstants() {
    }

    /** 启用状态 */
    public static final Integer STATUS_ENABLED = 1;

    /** 禁用状态 */
    public static final Integer STATUS_DISABLED = 0;

    /** 逻辑删除：已删除 */
    public static final Integer DELETED_YES = 1;

    /** 逻辑删除：未删除 */
    public static final Integer DELETED_NO = 0;

    /** 默认密码（初始化或重置时使用） */
    public static final String DEFAULT_PASSWORD = "123456";
}
