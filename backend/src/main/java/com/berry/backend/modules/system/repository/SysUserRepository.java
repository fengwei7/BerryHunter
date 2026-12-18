package com.berry.backend.modules.system.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.berry.backend.modules.system.entity.SysUser;
import com.berry.backend.modules.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.List;

/**
 * 用户仓储
 * <p>
 * 用户聚合根的数据访问层，负责人员领域对象的持久化与查询
 */
@Repository
@RequiredArgsConstructor
public class SysUserRepository {

    private final SysUserMapper mapper;

    public SysUser findByUsername(String username) {
        return mapper.selectOne(
                Wrappers.<SysUser>lambdaQuery()
                        .eq(SysUser::getUsername, username)
        );
    }

    public SysUser findByCode(String code) {
        return mapper.selectOne(
                Wrappers.<SysUser>lambdaQuery()
                        .eq(SysUser::getCode, code)
        );
    }

    /** 批量按 code 查用户（chat 成员/群解析用） */
    public List<SysUser> findByCodes(List<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return Collections.emptyList();
        }
        return mapper.selectList(
                Wrappers.<SysUser>lambdaQuery()
                        .in(SysUser::getCode, codes)
        );
    }

    public SysUser findById(Long id) {
        return mapper.selectById(id);
    }

    public List<SysUser> findByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        return mapper.selectBatchIds(ids);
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

    public Page<SysUser> findPage(int page, int size) {
        Page<SysUser> mpPage = new Page<>(page, size);
        mpPage.setOrders(Collections.singletonList(
                com.baomidou.mybatisplus.core.metadata.OrderItem.desc("id")
        ));
        return mapper.selectPage(mpPage, null);
    }

    public long countByUsername(String username) {
        return mapper.selectCount(
                Wrappers.<SysUser>lambdaQuery()
                        .eq(SysUser::getUsername, username)
        );
    }

    public long countByEmail(String email) {
        return mapper.selectCount(
                Wrappers.<SysUser>lambdaQuery()
                        .eq(SysUser::getEmail, email)
        );
    }

    public long countByPhone(String phone) {
        return mapper.selectCount(
                Wrappers.<SysUser>lambdaQuery()
                        .eq(SysUser::getPhone, phone)
        );
    }

    public long countByCode(String code) {
        return mapper.selectCount(
                Wrappers.<SysUser>lambdaQuery()
                        .eq(SysUser::getCode, code)
        );
    }

    public long countByEmailAndIdNot(String email, Long id) {
        return mapper.selectCount(
                Wrappers.<SysUser>lambdaQuery()
                        .eq(SysUser::getEmail, email)
                        .ne(SysUser::getId, id)
        );
    }

    public long countByPhoneAndIdNot(String phone, Long id) {
        return mapper.selectCount(
                Wrappers.<SysUser>lambdaQuery()
                        .eq(SysUser::getPhone, phone)
                        .ne(SysUser::getId, id)
        );
    }

    public void save(SysUser entity) {
        if (entity.getId() == null) {
            mapper.insert(entity);
        } else {
            mapper.updateById(entity);
        }
    }

    public void deleteById(Long id) {
        mapper.deleteById(id);
    }

    public void deleteAll() {
        mapper.delete(null);
    }

    public List<SysUser> findAll() {
        return mapper.selectList(null);
    }
}
