package com.berry.backend.modules.system.convert;

import com.berry.backend.modules.system.dto.RoleDTO;
import com.berry.backend.modules.system.entity.SysRole;
import com.berry.backend.modules.system.enums.SysStatus;
import com.berry.backend.modules.system.vo.RoleVO;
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

    /** 对外仍以 int 输出状态（VO 契约不变） */
    default Integer mapStatus(SysStatus status) {
        return status != null ? status.getValue() : null;
    }

    /** 入参 int 解析为枚举，未知值返回 null（与服务层默认值配合） */
    default SysStatus mapStatus(Integer status) {
        return SysStatus.of(status);
    }
}
