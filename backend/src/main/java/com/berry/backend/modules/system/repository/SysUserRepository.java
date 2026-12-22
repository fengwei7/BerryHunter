package com.berry.backend.modules.system.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.berry.backend.common.repository.BaseRepository;
import com.berry.backend.modules.system.entity.SysUser;
import com.berry.backend.modules.system.mapper.SysUserMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 用户仓储
 * <p>
 * 用户聚合根的数据访问层，负责人员领域对象的持久化与查询
 */
@Repository
public class SysUserRepository extends BaseRepository<SysUserMapper, SysUser> {

    public SysUserRepository(SysUserMapper mapper) {
        super(mapper);
    }

    public SysUser findByUsername(String username) {
        return mapper.selectOne(
                Wrappers.<SysUser>lambdaQuery()
                        .eq(SysUser::getUsername, username)
        );
    }

    /** 批量按 code 查用户 */
    public List<SysUser> findByCodes(List<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        return mapper.selectList(
                Wrappers.<SysUser>lambdaQuery()
                        .in(SysUser::getCode, codes)
        );
    }

    public List<SysUser> searchByKeyword(String keyword, Long excludeUserId, int limit) {
        return mapper.selectList(
                Wrappers.<SysUser>lambdaQuery()
                        .ne(excludeUserId != null, SysUser::getId, excludeUserId)
                        .and(keyword != null && !keyword.isEmpty(), w -> w
                                .like(SysUser::getUsername, keyword)
                                .or()
                                .like(SysUser::getNickname, keyword))
                        .orderByAsc(SysUser::getId)
                        .last("LIMIT " + limit)
        );
    }

    public long countByUsername(String username) {
        return mapper.countByUsername(username);
    }

    public long countByEmail(String email) {
        return mapper.countByEmail(email);
    }

    public long countByPhone(String phone) {
        return mapper.countByPhone(phone);
    }

    public long countByCode(String code) {
        return mapper.countByCode(code);
    }

    public long countByEmailAndIdNot(String email, Long id) {
        return mapper.countByEmailAndIdNot(email, id);
    }

    public long countByPhoneAndIdNot(String phone, Long id) {
        return mapper.countByPhoneAndIdNot(phone, id);
    }
}
