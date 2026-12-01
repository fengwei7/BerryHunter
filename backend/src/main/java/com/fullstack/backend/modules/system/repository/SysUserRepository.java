package com.fullstack.backend.modules.system.repository;

import com.fullstack.backend.modules.system.entity.SysUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SysUserRepository extends JpaRepository<SysUser, Long> {

    Optional<SysUser> findByUsernameAndDeleted(String username, Integer deleted);

    Optional<SysUser> findByIdAndDeleted(Long id, Integer deleted);

    boolean existsByUsernameAndDeleted(String username, Integer deleted);
}
