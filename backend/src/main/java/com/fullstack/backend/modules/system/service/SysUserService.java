package com.fullstack.backend.modules.system.service;

import com.fullstack.backend.modules.system.dto.LoginDTO;
import com.fullstack.backend.modules.system.dto.RegisterDTO;
import com.fullstack.backend.modules.system.dto.UserDTO;
import com.fullstack.backend.modules.system.vo.UserVO;

import java.util.List;

public interface SysUserService {

    /**
     * 注册
     */
    UserVO register(RegisterDTO dto);

    /**
     * 登录，返回 token
     */
    String login(LoginDTO dto);

    /**
     * 获取当前登录用户信息
     */
    UserVO getCurrentUser();

    /**
     * 根据 ID 查询
     */
    UserVO findById(Long id);

    /**
     * 查询全部
     */
    List<UserVO> findAll();

    /**
     * 更新
     */
    UserVO update(Long id, UserDTO dto);

    /**
     * 逻辑删除
     */
    void delete(Long id);
}
