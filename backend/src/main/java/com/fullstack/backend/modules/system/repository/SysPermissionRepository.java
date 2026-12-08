package com.fullstack.backend.modules.system.repository;

import com.fullstack.backend.modules.system.entity.SysPermission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SysPermissionRepository extends JpaRepository<SysPermission, Long> {

    Optional<SysPermission> findByCode(String code);

    List<SysPermission> findByStatusAndDeleted(Integer status, Integer deleted);

    /** 含软删记录：编码一经占用永不复用，与唯一索引口径一致 */
    @Query(value = "SELECT COUNT(1) FROM sys_permission WHERE code = :code", nativeQuery = true)
    long countByCode(@Param("code") String code);
}
