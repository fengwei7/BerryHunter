package com.fullstack.backend.modules.system.service;

import com.fullstack.backend.modules.system.dto.RoleDTO;
import com.fullstack.backend.modules.system.vo.RoleVO;

import java.util.List;

public interface SysRoleService {

    /**
     * 创建角色
     */
    RoleVO create(RoleDTO dto);

    /**
     * 更新角色
     */
    RoleVO update(String code, RoleDTO dto);

    /**
     * 删除角色（逻辑删除）
     */
    void delete(String code);

    /**
     * 根据编码查询
     */
    RoleVO findByCode(String code);

    /**
     * 查询全部有效角色
     */
    List<RoleVO> listAll();
}
