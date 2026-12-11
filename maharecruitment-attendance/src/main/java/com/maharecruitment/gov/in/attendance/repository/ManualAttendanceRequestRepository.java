package com.maharecruitment.gov.in.attendance.repository;

import com.maharecruitment.gov.in.attendance.entity.ManualAttendanceRequestEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

@Repository
public interface ManualAttendanceRequestRepository extends JpaRepository<ManualAttendanceRequestEntity, Long> {

    List<ManualAttendanceRequestEntity> findByUserIdAndAttendanceDate(Long userId, LocalDate attendanceDate);

    List<ManualAttendanceRequestEntity> findByUserIdAndAttendanceDateBetween(Long userId, LocalDate startDate, LocalDate endDate);

    List<ManualAttendanceRequestEntity> findByUserIdInAndAttendanceDateBetween(
            Collection<Long> userIds,
            LocalDate startDate,
            LocalDate endDate);

    List<ManualAttendanceRequestEntity> findByUserIdAndAttendanceDateBetweenAndHodStatusIgnoreCase(
            Long userId,
            LocalDate startDate,
            LocalDate endDate,
            String hodStatus);

    List<ManualAttendanceRequestEntity> findByUserIdOrderByAttendanceDateDesc(Long userId);

    List<ManualAttendanceRequestEntity> findByManagerIdAndManagerStatus(Long managerId, String managerStatus);

    List<ManualAttendanceRequestEntity> findByHodIdAndManagerStatusAndHodStatus(Long hodId, String managerStatus, String hodStatus);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select request from ManualAttendanceRequestEntity request where request.id = :id")
    Optional<ManualAttendanceRequestEntity> findForDecision(@Param("id") Long id);

}
