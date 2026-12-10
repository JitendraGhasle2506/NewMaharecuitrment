package com.maharecruitment.gov.in.payroll.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.maharecruitment.gov.in.payroll.entity.RolePermission;

public interface RolePermissionRepository extends JpaRepository<RolePermission, Long> {
    List<RolePermission> findByRoleNameIn(Collection<String> roleNames);

    List<RolePermission> findByRoleName(String roleName);

    void deleteByRoleName(String roleName);
}
