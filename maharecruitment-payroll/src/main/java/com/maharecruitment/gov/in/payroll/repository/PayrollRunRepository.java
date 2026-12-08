package com.maharecruitment.gov.in.payroll.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.maharecruitment.gov.in.payroll.entity.PayrollRun;
import com.maharecruitment.gov.in.payroll.entity.RunStatus;

public interface PayrollRunRepository extends JpaRepository<PayrollRun, Long> {

    /** The live (not cancelled) default regular bill of a month, which covers every MAHAIT employee. */
    @Query("select r from PayrollRun r where r.year = :year and r.month = :month and r.billGroup is null "
            + "and r.status <> :cancelled order by r.id desc")
    List<PayrollRun> findLiveDefault(@Param("year") int year, @Param("month") int month,
            @Param("cancelled") RunStatus cancelled);

    @Query("select r from PayrollRun r where r.year = :year and r.month = :month and r.billGroup.id = :groupId "
            + "and r.status <> :cancelled order by r.id desc")
    List<PayrollRun> findLiveForGroup(@Param("year") int year, @Param("month") int month,
            @Param("groupId") Long groupId, @Param("cancelled") RunStatus cancelled);

    default Optional<PayrollRun> findLive(int year, int month, Long groupId) {
        List<PayrollRun> found = groupId == null ? findLiveDefault(year, month, RunStatus.CANCELLED)
                : findLiveForGroup(year, month, groupId, RunStatus.CANCELLED);
        return found.stream().findFirst();
    }

    /** Live regular bills of a month: what a supplementary or arrears bill refers back to. */
    @Query("select r from PayrollRun r where r.year = :year and r.month = :month and r.status <> :cancelled "
            + "and (r.billType is null or r.billType = :regular) order by r.id")
    List<PayrollRun> findLiveRegular(@Param("year") int year, @Param("month") int month,
            @Param("cancelled") RunStatus cancelled,
            @Param("regular") com.maharecruitment.gov.in.payroll.entity.BillType regular);

    List<PayrollRun> findAllByOrderByYearDescMonthDescIdDesc();
}
