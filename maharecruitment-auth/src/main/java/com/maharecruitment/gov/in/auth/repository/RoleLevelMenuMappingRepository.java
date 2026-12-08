package com.maharecruitment.gov.in.auth.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.maharecruitment.gov.in.auth.entity.MstMenu;
import com.maharecruitment.gov.in.auth.entity.RoleLevelMenuMapping;

public interface RoleLevelMenuMappingRepository extends JpaRepository<RoleLevelMenuMapping, Long> {

    @Query("""
            select distinct m.menu
            from RoleLevelMenuMapping m
            where m.role.id = :roleId and m.levelNo = :levelNo
              and upper(coalesce(m.menu.isActive, 'Y')) = 'Y'
            order by m.menu.menuId
            """)
    List<MstMenu> findMenusByRoleIdAndLevel(@Param("roleId") Long roleId, @Param("levelNo") Integer levelNo);

    @Query("""
            select distinct m.menu
            from RoleLevelMenuMapping m
            where upper(m.role.name) = upper(:roleName) and m.levelNo = :levelNo
              and upper(coalesce(m.menu.isActive, 'Y')) = 'Y'
            order by m.menu.menuId
            """)
    List<MstMenu> findMenusByRoleNameAndLevel(@Param("roleName") String roleName, @Param("levelNo") Integer levelNo);

    @Modifying
    @Query("delete from RoleLevelMenuMapping m where m.role.id = :roleId and m.levelNo = :levelNo")
    void deleteByRoleIdAndLevel(@Param("roleId") Long roleId, @Param("levelNo") Integer levelNo);
}
