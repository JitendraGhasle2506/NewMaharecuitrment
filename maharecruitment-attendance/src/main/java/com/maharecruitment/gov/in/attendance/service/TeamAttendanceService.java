package com.maharecruitment.gov.in.attendance.service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import com.maharecruitment.gov.in.attendance.service.model.TeamAttendanceMemberView;
import com.maharecruitment.gov.in.attendance.service.model.TeamAttendanceOverview;

public interface TeamAttendanceService {

    TeamAttendanceOverview getOverview(Long authorityUserId, YearMonth period);

    List<TeamAttendanceMemberView> getDailyAttendance(Long authorityUserId, LocalDate date);

    Optional<TeamAttendanceMemberView> getAuthorizedMember(
            Long authorityUserId,
            Long employeeId,
            YearMonth period);
}
