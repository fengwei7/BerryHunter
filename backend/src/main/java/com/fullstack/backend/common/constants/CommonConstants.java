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

    /** 默认版本号 */
    public static final Integer VERSION_ONE = 1;



    public static final String DUMMY_HASH = "dummy-password-for-timing";

    /** 系统审计人标识 */
    public static final String SYSTEM_AUDITOR = "-1";


}
