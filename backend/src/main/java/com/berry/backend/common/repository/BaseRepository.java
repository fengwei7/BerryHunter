package com.berry.backend.common.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.OrderItem;
import com.baomidou.mybatisplus.core.toolkit.ReflectionKit;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.util.Collections;
import java.util.List;

/**
 * 通用仓储基类
 * <p>
 * 封装 insert/update 判断、按 ID 查询、批量查询、全表操作等公共方法，
 * 减少各 Repository 重复代码。各模块 Repository 直接继承即可。
 *
 * @param <M> Mapper 类型
 * @param <T> Entity 类型
 */
public abstract class BaseRepository<M extends BaseMapper<T>, T> {

    protected final M mapper;

    protected BaseRepository(M mapper) {
        this.mapper = mapper;
    }

    public T findById(Long id) {
        return mapper.selectById(id);
    }

    public List<T> findByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        return mapper.selectBatchIds(ids);
    }

    public void save(T entity) {
        Object id = ReflectionKit.getFieldValue(entity, "id");
        if (id == null) {
            mapper.insert(entity);
        } else {
            mapper.updateById(entity);
        }
    }

    public void deleteById(Long id) {
        mapper.deleteById(id);
    }

    public List<T> findAll() {
        return mapper.selectList(null);
    }

    public void deleteAll() {
        mapper.delete(null);
    }

    /**
     * 按 code 查询（默认列名为 "code"）。
     * <p>
     * 若实体编码字段名不是 "code"，子类直接覆盖即可。
     */
    public T findByCode(String code) {
        return mapper.selectOne(
                Wrappers.<T>query().eq("code", code).last("LIMIT 1")
        );
    }

    /**
     * 分页查询（默认按 updateTime 降序）。
     * <p>
     * 若需自定义排序或其他条件，子类直接覆盖即可。
     */
    public Page<T> findPage(int page, int size) {
        Page<T> mpPage = new Page<>(page, size);
        mpPage.setOrders(Collections.singletonList(OrderItem.desc("update_time")));
        return mapper.selectPage(mpPage, null);
    }
}
