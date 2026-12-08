package com.fullstack.backend.modules.system.convert;

import com.fullstack.backend.modules.system.dto.RoleDTO;
import com.fullstack.backend.modules.system.entity.SysRole;
import com.fullstack.backend.modules.system.vo.RoleVO;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface SysRoleConvert {

    SysRole toEntity(RoleDTO dto);

    RoleVO toVO(SysRole entity);

    List<RoleVO> toVOList(List<SysRole> entities);

    /** 部分更新：null 字段不覆盖，避免清空 status 等非空字段 */
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    void updateEntity(RoleDTO dto, @MappingTarget SysRole entity);
}
