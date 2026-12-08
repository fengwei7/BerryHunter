package com.fullstack.backend.modules.system.convert;

import com.fullstack.backend.modules.system.dto.RegisterDTO;
import com.fullstack.backend.modules.system.dto.UserDTO;
import com.fullstack.backend.modules.system.entity.SysUser;
import com.fullstack.backend.modules.system.vo.UserVO;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

import java.util.List;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface SysUserConvert {

    /** 密码由服务层 BCrypt 加密后显式设置，禁止明文映射 */
    @Mapping(target = "password", ignore = true)
    SysUser toEntity(RegisterDTO dto);

    /** 角色和权限由服务层查询后显式设置 */
    @Mapping(target = "roles", ignore = true)
    @Mapping(target = "permissions", ignore = true)
    UserVO toVO(SysUser entity);

    List<UserVO> toVOList(List<SysUser> entities);

    /** 部分更新：null 字段不覆盖；状态变更只能由管理员接口显式处理 */
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "status", ignore = true)
    void updateEntity(UserDTO dto, @MappingTarget SysUser entity);
}
