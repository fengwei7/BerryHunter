package com.fullstack.backend.modules.system.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fullstack.backend.modules.system.dto.ChangePasswordDTO;
import com.fullstack.backend.modules.system.dto.LoginDTO;
import com.fullstack.backend.modules.system.dto.RegisterDTO;
import com.fullstack.backend.modules.system.dto.UserDTO;
import com.fullstack.backend.modules.system.vo.RoleVO;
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
     * 根据编码查询（管理员）
     */
    UserVO findByCode(String code);

    /**
     * 分页查询用户列表（管理员）
     */
    Page<UserVO> list(int page, int size);

    /**
     * 更新指定用户（管理员，可变更状态）
     */
    UserVO update(String code, UserDTO dto);

    /**
     * 更新当前登录用户资料（忽略状态字段）
     */
    UserVO updateProfile(UserDTO dto);

    /**
     * 修改当前用户密码，成功后失效全部会话
     */
    void changePassword(ChangePasswordDTO dto);

    /**
     * 逻辑删除（管理员）
     */
    void delete(String code);

    /**
     * 给用户分配角色
     */
    void assignRoles(String userCode, List<String> roleCodes);

    /**
     * 获取用户的角色列表
     */
    List<RoleVO> getUserRoles(String userCode);
}
