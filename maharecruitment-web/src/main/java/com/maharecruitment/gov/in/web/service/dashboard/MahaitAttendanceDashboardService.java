package com.maharecruitment.gov.in.web.service.dashboard;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.maharecruitment.gov.in.attendance.service.InternalEmployeeAttendanceReportService;
import com.maharecruitment.gov.in.attendance.service.model.InternalAttendanceReportFilter;

@Service
public class MahaitAttendanceDashboardService {

    private final InternalEmployeeAttendanceReportService attendanceReports;

    public MahaitAttendanceDashboardService(InternalEmployeeAttendanceReportService attendanceReports) {
        this.attendanceReports = attendanceReports;
    }

    public Summary summarize(LocalDate date) {
        var filter = new InternalAttendanceReportFilter();
        filter.setMahaitOnly(true);
        filter.setEmployeeStatus("ACTIVE");
        filter.setMonth(date.getMonthValue());
        filter.setYear(date.getYear());

        Map<Status, Long> counts = new EnumMap<>(Status.class);
        for (var employee : attendanceReports.buildReport(filter).getRows()) {
            String code = employee.getDailyStatus().get(date.getDayOfMonth());
            if (code != null && !code.isBlank()) {
                counts.merge(Status.fromCode(code), 1L, Long::sum);
            }
        }
        return new Summary(counts);
    }

    public record Summary(Map<Status, Long> counts) {

        public Summary {
            counts = Map.copyOf(counts);
        }

        public long total() {
            return counts.values().stream().mapToLong(Long::longValue).sum();
        }

        public long count(Status status) {
            return counts.getOrDefault(status, 0L);
        }
    }

    public enum Status {
        PRESENT, ABSENT, LEAVE, TOUR, COMP_OFF, NON_WORKING, OTHER;

        private static Status fromCode(String code) {
            return switch (code) {
                case "P" -> PRESENT;
                case "A" -> ABSENT;
                case "L" -> LEAVE;
                case "T" -> TOUR;
                case "CO" -> COMP_OFF;
                case "H", "W" -> NON_WORKING;
                default -> OTHER;
            };
        }
    }
}
