package com.maharecruitment.gov.in.recruitment.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.maharecruitment.gov.in.recruitment.entity.InternalVacancyOpeningEntity;
import com.maharecruitment.gov.in.recruitment.entity.InternalVacancyOpeningStatus;
import com.maharecruitment.gov.in.recruitment.repository.projection.InternalVacancyOpeningStatusCountProjection;

@Repository
public interface InternalVacancyOpeningRepository extends JpaRepository<InternalVacancyOpeningEntity, Long> {

    @EntityGraph(attributePaths = { "projectMst", "cell", "requirements", "requirements.designationMst" })
    List<InternalVacancyOpeningEntity> findAllByOrderByInternalVacancyOpeningIdDesc();

    @EntityGraph(attributePaths = { "projectMst", "cell", "requirements", "requirements.designationMst" })
    Optional<InternalVacancyOpeningEntity> findDetailedByInternalVacancyOpeningId(Long internalVacancyOpeningId);

    @EntityGraph(attributePaths = { "projectMst", "cell", "requirements", "requirements.designationMst" })
    Optional<InternalVacancyOpeningEntity> findDetailedByInternalVacancyOpeningIdAndCreatedByEmailIgnoreCase(
            Long internalVacancyOpeningId,
            String createdByEmail);

    @EntityGraph(attributePaths = { "projectMst", "cell" })
    @Query(value = "select opening "
            + "from InternalVacancyOpeningEntity opening "
            + "left join opening.projectMst project left join opening.cell cell "
            + "where (:searchPattern is null "
            + "or upper(opening.requestId) like :searchPattern "
            + "or upper(project.projectName) like :searchPattern or upper(cell.cellName) like :searchPattern) "
            + "and (:actorEmail is null or opening.createdByEmail = :actorEmail) "
            + "and (coalesce(:excludedStatuses) is null or opening.status not in :excludedStatuses)",
            countQuery = "select count(opening) "
                    + "from InternalVacancyOpeningEntity opening "
                    + "left join opening.projectMst project left join opening.cell cell "
                    + "where (:searchPattern is null "
                    + "or upper(opening.requestId) like :searchPattern "
                    + "or upper(project.projectName) like :searchPattern or upper(cell.cellName) like :searchPattern) "
                    + "and (:actorEmail is null or opening.createdByEmail = :actorEmail) "
                    + "and (coalesce(:excludedStatuses) is null or opening.status not in :excludedStatuses)")
    Page<InternalVacancyOpeningEntity> findPageBySearchWithFilters(
            @Param("searchPattern") String searchPattern,
            @Param("actorEmail") String actorEmail,
            @Param("excludedStatuses") List<InternalVacancyOpeningStatus> excludedStatuses,
            Pageable pageable);

    @Query("select opening.status as status, count(opening) as totalCount "
            + "from InternalVacancyOpeningEntity opening "
            + "left join opening.projectMst project left join opening.cell cell "
            + "where (:searchPattern is null "
            + "or upper(opening.requestId) like :searchPattern "
            + "or upper(project.projectName) like :searchPattern or upper(cell.cellName) like :searchPattern) "
            + "and (:actorEmail is null or opening.createdByEmail = :actorEmail) "
            + "and (coalesce(:excludedStatuses) is null or opening.status not in :excludedStatuses) "
            + "group by opening.status")
    List<InternalVacancyOpeningStatusCountProjection> summarizeStatusCountsWithFilters(
            @Param("searchPattern") String searchPattern,
            @Param("actorEmail") String actorEmail,
            @Param("excludedStatuses") List<InternalVacancyOpeningStatus> excludedStatuses);
}
