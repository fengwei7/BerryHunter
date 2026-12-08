package com.berry.backend.modules.chat.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;

@Data
public class ReadReportDTO {

    @NotNull(message = "readSeq 不能为空")
    private Long readSeq;
}