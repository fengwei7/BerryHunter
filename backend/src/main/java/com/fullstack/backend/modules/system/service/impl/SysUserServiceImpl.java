package com.fullstack.backend.modules.system.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.fullstack.backend.common.constants.CommonConstants;
import com.fullstack.backend.common.exception.BusinessException;
import com.fullstack.backend.common.util.PasswordUtils;
import com.fullstack.backend.modules.system.convert.SysUserConvert;
import com.fullstack.backend.modules.system.dto.LoginDTO;
import com.fullstack.backend.modules.system.dto.RegisterDTO;
import com.fullstack.backend.modules.system.dto.UserDTO;
import com.fullstack.backend.modules.system.entity.SysUser;
import com.fullstack.backend.modules.system.repository.SysUserRepository;
import com.fullstack.backend.modules.system.service.SysUserService;
import com.fullstack.backend.modules.system.vo.UserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SysUserServiceImpl implements SysUserService {

    private final SysUserRepository sysUserRepository;
    private final SysUserConvert sysUserConvert;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserVO register(RegisterDTO dto) {
        if (sysUserRepository.existsByUsernameAndDeleted(dto.getUsername(), CommonConstants.DELETED_NO)) {
            throw new BusinessException("用户名已存在");
        }

        SysUser user = sysUserConvert.toEntity(dto);
        user.setPassword(PasswordUtils.encode(dto.getPassword()));
        user.setStatus(CommonConstants.STATUS_ENABLED);
        user.setDeleted(CommonConstants.DELETED_NO);

        sysUserRepository.save(user);
        log.info("User registered: {}", user.getUsername());
        return sysUserConvert.toVO(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String login(LoginDTO dto) {
        SysUser user = sysUserRepository
                .findByUsernameAndDeleted(dto.getUsername(), CommonConstants.DELETED_NO)
                .orElseThrow(() -> new BusinessException(401, "用户名或密码错误"));

        if (!PasswordUtils.matches(dto.getPassword(), user.getPassword())) {
            throw new BusinessException(401, "用户名或密码错误");
        }

        if (CommonConstants.STATUS_DISABLED.equals(user.getStatus())) {
            throw new BusinessException(403, "账号已被禁用");
        }

        StpUtil.login(user.getId());
        log.info("User login: {}", user.getUsername());
        return StpUtil.getTokenValue();
    }

    @Override
    public UserVO getCurrentUser() {
        long userId = StpUtil.getLoginIdAsLong();
        return findById(userId);
    }

    @Override
    public UserVO findById(Long id) {
        SysUser user = sysUserRepository
                .findByIdAndDeleted(id, CommonConstants.DELETED_NO)
                .orElseThrow(() -> new BusinessException("用户不存在"));
        return sysUserConvert.toVO(user);
    }

    @Override
    public List<UserVO> findAll() {
        List<SysUser> list = sysUserRepository.findAll();
        return sysUserConvert.toVOList(list);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserVO update(Long id, UserDTO dto) {
        SysUser user = sysUserRepository
                .findByIdAndDeleted(id, CommonConstants.DELETED_NO)
                .orElseThrow(() -> new BusinessException("用户不存在"));

        sysUserConvert.updateEntity(dto, user);
        sysUserRepository.save(user);
        return sysUserConvert.toVO(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        SysUser user = sysUserRepository
                .findByIdAndDeleted(id, CommonConstants.DELETED_NO)
                .orElseThrow(() -> new BusinessException("用户不存在"));
        user.setDeleted(CommonConstants.DELETED_YES);
        sysUserRepository.save(user);
        log.info("User deleted: {}", user.getUsername());
    }
}
