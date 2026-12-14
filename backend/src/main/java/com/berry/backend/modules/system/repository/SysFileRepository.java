package com.berry.backend.modules.system.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.berry.backend.modules.system.entity.SysFile;
import com.berry.backend.modules.system.mapper.SysFileMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;

/**
 * 通用文件仓储
 */
@Repository
@RequiredArgsConstructor
public class SysFileRepository {

    private final SysFileMapper mapper;

    public SysFile findById(Long id) {
        return mapper.selectById(id);
    }

    public SysFile findByCode(String code) {
        return mapper.selectOne(
                Wrappers.<SysFile>lambdaQuery()
                        .eq(SysFile::getCode, code)
        );
    }

    public List<SysFile> findByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        return mapper.selectBatchIds(ids);
    }

    public List<SysFile> findAllByCodes(List<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return Collections.emptyList();
        }
        return mapper.selectList(
                Wrappers.<SysFile>lambdaQuery()
                        .in(SysFile::getCode, codes)
        );
    }

    public Page<SysFile> page(Long uploaderId, LocalDate startDate, LocalDate endDate,
                              String originalName, Page<SysFile> page) {
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysFile> wrapper = Wrappers.lambdaQuery();
        wrapper.eq(uploaderId != null, SysFile::getUploaderId, uploaderId);
        if (startDate != null) {
            wrapper.ge(SysFile::getCreateTime, LocalDateTime.of(startDate, LocalTime.MIN));
        }
        if (endDate != null) {
            wrapper.le(SysFile::getCreateTime, LocalDateTime.of(endDate, LocalTime.MAX));
        }
        if (originalName != null && !originalName.isEmpty()) {
            wrapper.like(SysFile::getOriginalName, originalName);
        }
        wrapper.orderByDesc(SysFile::getCreateTime);
        return mapper.selectPage(page, wrapper);
    }

    public List<SysFile> findByCreateTimeBefore(LocalDateTime before, int page, int size) {
        return mapper.selectList(
                Wrappers.<SysFile>lambdaQuery()
                        .lt(SysFile::getCreateTime, before)
                        .orderByAsc(SysFile::getCreateTime)
                        .last("LIMIT " + size + " OFFSET " + (page - 1) * size)
        );
    }

    public void deleteById(Long id) {
        mapper.deleteById(id);
    }

    public void save(SysFile entity) {
        if (entity.getId() == null) {
            mapper.insert(entity);
        } else {
            mapper.updateById(entity);
        }
    }
}