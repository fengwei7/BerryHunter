package com.fullstack.backend.modules.system.convert;

import com.fullstack.backend.modules.system.dto.RegisterDTO;
import com.fullstack.backend.modules.system.dto.UserDTO;
import com.fullstack.backend.modules.system.entity.SysUser;
import com.fullstack.backend.modules.system.vo.UserVO;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface SysUserConvert {

    SysUser toEntity(RegisterDTO dto);

    UserVO toVO(SysUser entity);

    List<UserVO> toVOList(List<SysUser> entities);

    void updateEntity(UserDTO dto, @MappingTarget SysUser entity);
}
