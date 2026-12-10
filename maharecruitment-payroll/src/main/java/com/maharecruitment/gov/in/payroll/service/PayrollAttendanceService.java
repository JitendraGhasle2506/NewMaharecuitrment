package com.maharecruitment.gov.in.payroll.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.attendance.entity.HolidayMasterEntity;
import com.maharecruitment.gov.in.attendance.entity.LeaveApplicationEntity;
import com.maharecruitment.gov.in.attendance.repository.HolidayRepository;
import com.maharecruitment.gov.in.attendance.repository.LeaveApplicationRepository;
import com.maharecruitment.gov.in.attendance.repository.WeekOffWorkingDayRepository;
import com.maharecruitment.gov.in.attendance.service.InternalEmployeeAttendanceReportService;
import com.maharecruitment.gov.in.attendance.service.model.InternalAttendanceReportFilter;
import com.maharecruitment.gov.in.attendance.service.model.InternalAttendanceReportRow;
import com.maharecruitment.gov.in.attendance.service.model.InternalAttendanceReportView;

/**
 * The single point where payroll reads attendance. It reuses the attendance module's monthly report so the
 * day-status rules (present, absent, leave, tour, holiday, week off, comp off) are never duplicated, then
 * corrects one thing for pay: leave that falls on a weekend or holiday is not a leave day.
 */
@Service
@Transactional(readOnly = true)
public class PayrollAttendanceService {

    /** One working day of approved leave and the leave type text from the application. */
    public record LeaveDay(LocalDate date, String leaveType) {
    }

    public static final class MonthAttendance {
        public int present;
        public int weekOff;
        public int holiday;
        public int tour;
        public int compOff;
        public int absent;
        /** Days with no status: before joining, after exit, or not yet happened. */
        public int blank;
        public final List<LeaveDay> leaveDays = new ArrayList<>();
    }

    private final InternalEmployeeAttendanceReportService reportService;
    private final HolidayRepository holidayRepository;
    private final WeekOffWorkingDayRepository weekOffWorkingDayRepository;
    private final LeaveApplicationRepository leaveApplicationRepository;

    public PayrollAttendanceService(
            InternalEmployeeAttendanceReportService reportService,
            HolidayRepository holidayRepository,
            WeekOffWorkingDayRepository weekOffWorkingDayRepository,
            LeaveApplicationRepository leaveApplicationRepository) {
        this.reportService = reportService;
        this.holidayRepository = holidayRepository;
        this.weekOffWorkingDayRepository = weekOffWorkingDayRepository;
        this.leaveApplicationRepository = leaveApplicationRepository;
    }

    /** Attendance of the given employees for the month; employees without a row get an all-blank result. */
    public Map<Long, MonthAttendance> loadMonth(int year, int month, Collection<Long> employeeIds) {
        YearMonth yearMonth = YearMonth.of(year, month);
        LocalDate start = yearMonth.atDay(1);
        LocalDate end = yearMonth.atEndOfMonth();

        InternalAttendanceReportFilter filter = new InternalAttendanceReportFilter();
        filter.setMonth(month);
        filter.setYear(year);
        filter.setEmployeeStatus("ALL");
        InternalAttendanceReportView view = reportService.buildReport(filter);
        Map<Long, InternalAttendanceReportRow> rows = new HashMap<>();
        for (InternalAttendanceReportRow row : view.getRows()) {
            rows.put(row.getEmployeeId(), row);
        }

        Set<LocalDate> holidays = holidayRepository.findByHolidayDateBetween(start, end).stream()
                .map(HolidayMasterEntity::getHolidayDate)
                .collect(Collectors.toSet());
        Set<LocalDate> workingOverrides = new HashSet<>();
        weekOffWorkingDayRepository.findByWorkingDateBetween(start, end)
                .forEach(day -> workingOverrides.add(day.getWorkingDate()));

        List<Long> ids = new ArrayList<>(employeeIds);
        Map<Long, List<LeaveApplicationEntity>> leaves = ids.isEmpty() ? Map.of()
                : leaveApplicationRepository.findByEmployeeIdInAndStatusOrderByApplicationDateDesc(ids, "APPROVED")
                        .stream()
                        .collect(Collectors.groupingBy(LeaveApplicationEntity::getEmployeeId));

        Map<Long, MonthAttendance> result = new HashMap<>();
        for (Long id : ids) {
            MonthAttendance attendance = new MonthAttendance();
            InternalAttendanceReportRow row = rows.get(id);
            List<LeaveApplicationEntity> employeeLeaves = leaves.getOrDefault(id, List.of());
            for (LocalDate date = start; !date.isAfter(end); date = date.plusDays(1)) {
                String code = row == null || row.getDailyStatus() == null ? ""
                        : row.getDailyStatus().getOrDefault(date.getDayOfMonth(), "");
                if (code == null) {
                    code = "";
                }
                switch (code) {
                    case "P":
                        attendance.present++;
                        break;
                    case "A":
                        attendance.absent++;
                        break;
                    case "W":
                        attendance.weekOff++;
                        break;
                    case "H":
                        attendance.holiday++;
                        break;
                    case "T":
                        attendance.tour++;
                        break;
                    case "CO":
                        attendance.compOff++;
                        break;
                    case "L":
                        classifyLeave(attendance, date, employeeLeaves, holidays, workingOverrides);
                        break;
                    default:
                        attendance.blank++;
                        break;
                }
            }
            result.put(id, attendance);
        }
        return result;
    }

    private void classifyLeave(MonthAttendance attendance, LocalDate date, List<LeaveApplicationEntity> leaves,
            Set<LocalDate> holidays, Set<LocalDate> workingOverrides) {
        if (holidays.contains(date)) {
            attendance.holiday++;
            return;
        }
        boolean weekend = date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY;
        if (weekend && !workingOverrides.contains(date)) {
            attendance.weekOff++;
            return;
        }
        String type = null;
        for (LeaveApplicationEntity leave : leaves) {
            if (leave.getCompOffWorkDate() == null && leave.getStartDate() != null && leave.getEndDate() != null
                    && !date.isBefore(leave.getStartDate()) && !date.isAfter(leave.getEndDate())) {
                type = leave.getLeaveType();
                break;
            }
        }
        attendance.leaveDays.add(new LeaveDay(date, type));
    }
}
