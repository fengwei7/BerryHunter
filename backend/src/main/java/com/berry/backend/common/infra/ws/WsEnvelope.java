package com.berry.backend.common.infra.ws;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * WS 出站帧 envelope：{type, data}
 * <p>
 * 通用格式，所有 WebSocket 模块共用。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class WsEnvelope {

    /** JSON 字段名：帧类型 */
    public static final String FIELD_TYPE = "type";
    /** JSON 字段名：帧数据 */
    public static final String FIELD_DATA = "data";

    private String type;

    private Object data;
}
