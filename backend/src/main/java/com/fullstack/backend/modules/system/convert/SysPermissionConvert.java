package com.fullstack.backend.modules.system.convert;

import com.fullstack.backend.modules.system.dto.PermissionDTO;
import com.fullstack.backend.modules.system.entity.SysPermission;
import com.fullstack.backend.modules.system.vo.PermissionVO;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface SysPermissionConvert {

    SysPermission toEntity(PermissionDTO dto);

    PermissionVO toVO(SysPermission entity);

    List<PermissionVO> toVOList(List<SysPermission> entities);

    /** 部分更新：null 字段不覆盖，避免清空 status 等非空字段 */
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    void updateEntity(PermissionDTO dto, @MappingTarget SysPermission entity);
}
