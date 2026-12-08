package com.fullstack.backend.modules.system.service;

import com.fullstack.backend.modules.system.dto.PermissionDTO;
import com.fullstack.backend.modules.system.vo.PermissionVO;

import java.util.List;

public interface SysPermissionService {

    /**
     * 创建权限
     */
    PermissionVO create(PermissionDTO dto);

    /**
     * 更新权限
     */
    PermissionVO update(String code, PermissionDTO dto);

    /**
     * 删除权限（逻辑删除）
     */
    void delete(String code);

    /**
     * 根据编码查询
     */
    PermissionVO findByCode(String code);

    /**
     * 查询全部有效权限
     */
    List<PermissionVO> listAll();
}
