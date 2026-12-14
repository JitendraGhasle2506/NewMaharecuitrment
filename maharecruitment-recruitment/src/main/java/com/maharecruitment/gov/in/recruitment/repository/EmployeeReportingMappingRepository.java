package com.maharecruitment.gov.in.recruitment.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.maharecruitment.gov.in.recruitment.entity.EmployeeReportingMappingEntity;

@Repository
public interface EmployeeReportingMappingRepository extends JpaRepository<EmployeeReportingMappingEntity, Long> {

    @Query("select distinct m.employeeId from EmployeeReportingMappingEntity m")
    List<Long> findMappedResourceIds();

    @org.springframework.data.jpa.repository.Modifying
    @Query("delete from EmployeeReportingMappingEntity m where m.employeeId = :employeeId "
            + "and coalesce(m.reportingType, 'PRIMARY') = 'PRIMARY'")
    int deletePrimaryResourceMappings(@Param("employeeId") Long employeeId);

    List<EmployeeReportingMappingEntity> findByProjectId(Long projectId);

    List<EmployeeReportingMappingEntity> findByManagerEmployeeId(Long managerEmployeeId);

    List<EmployeeReportingMappingEntity> findByHodUserId(Long hodUserId);

    List<EmployeeReportingMappingEntity> findByEmployeeIdIn(Collection<Long> employeeIds);

    EmployeeReportingMappingEntity findByEmployeeId(Long employeeId);

    Optional<EmployeeReportingMappingEntity> findFirstByEmployeeIdAndReportingTypeOrderByMappingIdDesc(
            Long employeeId, String reportingType);

    long deleteByEmployeeId(Long employeeId);

    Optional<EmployeeReportingMappingEntity> findFirstByEmployeeIdOrderByMappingIdDesc(Long employeeId);

    @Query("""
            select distinct mapping.employeeId
            from EmployeeReportingMappingEntity mapping
            where mapping.hodUserId = :authorityUserId
               or (:managerEmployeeId is not null and mapping.managerEmployeeId = :managerEmployeeId)
            order by mapping.employeeId
            """)
    List<Long> findEmployeeIdsByAuthorityIdentity(
            @Param("authorityUserId") Long authorityUserId,
            @Param("managerEmployeeId") Long managerEmployeeId);

    /**
     * Only employees who report straight to the user: mapped to the user as reporting authority with no
     * intermediate manager, or mapped to the user's own employee record as their manager. Employees the
     * user covers only through a manager are not included.
     */
    @Query("""
            select distinct mapping.employeeId
            from EmployeeReportingMappingEntity mapping
            where (mapping.hodUserId = :authorityUserId and mapping.managerEmployeeId is null)
               or (:managerEmployeeId is not null and mapping.managerEmployeeId = :managerEmployeeId)
            order by mapping.employeeId
            """)
    List<Long> findDirectEmployeeIdsByAuthorityIdentity(
            @Param("authorityUserId") Long authorityUserId,
            @Param("managerEmployeeId") Long managerEmployeeId);

    @Query("""
            select mapping.employeeId as employeeId,
                   mapping.hodUserId as hodUserId,
                   mapping.mappingId as mappingId
            from EmployeeReportingMappingEntity mapping
            where mapping.employeeId in :employeeIds
              and mapping.hodUserId is not null
            """)
    List<EmployeeReportingHodProjection> findHodReferencesByEmployeeIdIn(
            @Param("employeeIds") Collection<Long> employeeIds);
}
