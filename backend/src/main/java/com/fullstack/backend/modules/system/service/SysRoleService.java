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
    RoleVO update(Long id, RoleDTO dto);

    /**
     * 删除角色（逻辑删除）
     */
    void delete(Long id);

    /**
     * 根据 ID 查询
     */
    RoleVO findById(Long id);

    /**
     * 查询全部有效角色
     */
    List<RoleVO> listAll();
}
