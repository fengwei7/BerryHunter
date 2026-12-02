package com.fullstack.backend.modules.system.convert;

import com.fullstack.backend.modules.system.dto.RoleDTO;
import com.fullstack.backend.modules.system.entity.SysRole;
import com.fullstack.backend.modules.system.vo.RoleVO;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface SysRoleConvert {

    SysRole toEntity(RoleDTO dto);

    RoleVO toVO(SysRole entity);

    List<RoleVO> toVOList(List<SysRole> entities);

    void updateEntity(RoleDTO dto, @MappingTarget SysRole entity);
}
