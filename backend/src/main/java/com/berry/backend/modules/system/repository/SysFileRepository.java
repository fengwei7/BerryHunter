package com.berry.backend.modules.system.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.berry.backend.modules.system.entity.SysFile;
import com.berry.backend.modules.system.mapper.SysFileMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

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

    public void save(SysFile entity) {
        if (entity.getId() == null) {
            mapper.insert(entity);
        } else {
            mapper.updateById(entity);
        }
    }
}