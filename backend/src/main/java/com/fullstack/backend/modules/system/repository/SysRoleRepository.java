package com.fullstack.backend.modules.system.repository;

import com.fullstack.backend.modules.system.entity.SysRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SysRoleRepository extends JpaRepository<SysRole, Long> {

    Optional<SysRole> findByCode(String code);

    List<SysRole> findByStatusAndDeleted(Integer status, Integer deleted);

    boolean existsByCode(String code);
}
