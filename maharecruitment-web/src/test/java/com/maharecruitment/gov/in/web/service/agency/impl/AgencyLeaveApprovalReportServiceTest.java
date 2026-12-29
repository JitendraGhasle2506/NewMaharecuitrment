package com.maharecruitment.gov.in.web.service.agency.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.maharecruitment.gov.in.attendance.entity.AttendanceRequestAuditLogEntity;
import com.maharecruitment.gov.in.attendance.entity.LeaveApplicationEntity;
import com.maharecruitment.gov.in.attendance.repository.AttendanceRequestAuditLogRepository;
import com.maharecruitment.gov.in.attendance.repository.LeaveApplicationRepository;
import com.maharecruitment.gov.in.auth.repository.UserRepository;
import com.maharecruitment.gov.in.master.entity.AgencyMaster;
import com.maharecruitment.gov.in.master.entity.AgencyStatus;
import com.maharecruitment.gov.in.master.repository.AgencyMasterRepository;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;
import com.maharecruitment.gov.in.recruitment.exception.RecruitmentNotificationException;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;
import com.maharecruitment.gov.in.web.service.agency.AgencyAccessService;
import com.maharecruitment.gov.in.web.service.agency.AgencyUserContext;

class AgencyLeaveApprovalReportServiceTest {
    private final AgencyAccessService access = mock(AgencyAccessService.class);
    private final EmployeeRepository employees = mock(EmployeeRepository.class);
    private final LeaveApplicationRepository leaves = mock(LeaveApplicationRepository.class);
    private final AttendanceRequestAuditLogRepository audit = mock(AttendanceRequestAuditLogRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final AgencyMasterRepository agencies = mock(AgencyMasterRepository.class);
    private final AgencyLeaveApprovalReportService service =
            new AgencyLeaveApprovalReportService(access, employees, leaves, audit, users, agencies);

    @Test
    void hrSelectsActiveAgencyAndLoadsOnlyItsRoster() {
        var agency = new AgencyMaster();
        agency.setAgencyId(7L);
        agency.setAgencyName("Selected Agency");
        agency.setStatus(AgencyStatus.ACTIVE);
        when(agencies.findByStatusOrderByAgencyNameAsc(AgencyStatus.ACTIVE)).thenReturn(List.of(agency));
        when(agencies.findById(7L)).thenReturn(Optional.of(agency));
        when(employees.findActiveAgencyLeaveReportRoster(7L)).thenReturn(List.of(employee(11L)));
        assertThat(service.hrAgencies()).containsExactly(new AgencyLeaveApprovalReportService.AgencyOption(7L, "Selected Agency"));
        assertThat(service.hrSelectionPage(null).employees()).isEmpty();
        var page = service.hrSelectionPage(7L);
        assertThat(page.agencyName()).isEqualTo("Selected Agency");
        assertThat(page.employees()).extracting(e -> e.id()).containsExactly(11L);
        verifyNoInteractions(access, leaves, audit, users);
    }

    @Test
    void hrRejectsUnknownAgencyAndCrossAgencyEmployeeSelection() {
        var agency = new AgencyMaster();
        agency.setAgencyId(7L);
        agency.setAgencyName("Selected Agency");
        agency.setStatus(AgencyStatus.ACTIVE);
        when(agencies.findById(7L)).thenReturn(Optional.of(agency));
        when(agencies.findById(99L)).thenReturn(Optional.empty());
        when(employees.findActiveAgencyReportEmployees(7L, Set.of(11L, 99L))).thenReturn(List.of(employee(11L)));
        assertThatThrownBy(() -> service.buildForHrAgency(99L, 12, 2025, List.of(11L)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.buildForHrAgency(7L, 12, 2025, List.of(11L, 99L)))
                .isInstanceOf(RecruitmentNotificationException.class);
        verifyNoInteractions(access, leaves, audit, users);
    }

    @Test
    void hrDownloadUsesExactlySelectedAgencyAndEmployees() {
        var agency = new AgencyMaster();
        agency.setAgencyId(7L);
        agency.setAgencyName("Selected Agency");
        agency.setStatus(AgencyStatus.ACTIVE);
        when(agencies.findById(7L)).thenReturn(Optional.of(agency));
        when(employees.findActiveAgencyReportEmployees(7L, Set.of(11L))).thenReturn(List.of(employee(11L)));
        when(leaves.findApprovedForAgencyPeriod(7L, Set.of(11L), LocalDate.of(2025, 12, 1),
                LocalDate.of(2025, 12, 31))).thenReturn(List.of());
        var report = service.buildForHrAgency(7L, 12, 2025, List.of(11L));
        assertThat(report.agencyName()).isEqualTo("Selected Agency");
        assertThat(report.employees()).isEmpty();
        verify(leaves).findApprovedForAgencyPeriod(7L, Set.of(11L), LocalDate.of(2025, 12, 1), LocalDate.of(2025, 12, 31));
        verifyNoInteractions(access, audit, users);
    }

    @Test
    void selectionPageLoadsOnlyTheCurrentAgencysActiveRosterWithoutAttendanceOrLeaveQueries() {
        when(access.requireActiveAgencyContext("agency")).thenReturn(new AgencyUserContext(1L, 7L, "Agency"));
        when(employees.findActiveAgencyLeaveReportRoster(7L)).thenReturn(List.of(employee(11L), employee(12L)));
        var page = service.selectionPage("agency");
        assertThat(page.agencyName()).isEqualTo("Agency");
        assertThat(page.employees()).extracting(e -> e.id()).containsExactly(11L, 12L);
        verifyNoInteractions(leaves, audit, users);
    }

    @Test
    void rejectsEntireSelectionWhenAnEmployeeIsOutsideAgency() {
        when(access.requireActiveAgencyContext("agency")).thenReturn(new AgencyUserContext(1L, 7L, "Agency"));
        EmployeeEntity employee = employee(11L);
        when(employees.findActiveAgencyReportEmployees(7L, Set.of(11L, 99L))).thenReturn(List.of(employee));
        assertThatThrownBy(() -> service.build("agency", 12, 2025, List.of(11L, 99L)))
                .isInstanceOf(RecruitmentNotificationException.class);
        verifyNoInteractions(leaves, audit, users);
    }

    @Test
    void rejectsNoSelectionWithoutReadingEmployees() {
        when(access.requireActiveAgencyContext("agency")).thenReturn(new AgencyUserContext(1L, 7L, "Agency"));
        assertThatThrownBy(() -> service.build("agency", 12, 2025, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(employees, leaves, audit, users);
    }

    @Test
    void usesActualAuditActorsInOrderAndClipsCrossMonthCalendarDays() {
        when(access.requireActiveAgencyContext("agency")).thenReturn(new AgencyUserContext(1L, 7L, "Agency"));
        when(employees.findActiveAgencyReportEmployees(7L, Set.of(11L, 12L)))
                .thenReturn(List.of(employee(11L), employee(12L)));
        LeaveApplicationEntity leave = new LeaveApplicationEntity();
        leave.setLeaveId(21L);
        leave.setEmployeeId(11L);
        leave.setStatus("APPROVED");
        leave.setStartDate(LocalDate.of(2025, 11, 29));
        leave.setEndDate(LocalDate.of(2025, 12, 3));
        when(leaves.findApprovedForAgencyPeriod(7L, Set.of(11L, 12L),
                LocalDate.of(2025, 12, 1), LocalDate.of(2025, 12, 31))).thenReturn(List.of(leave));
        var forward = event("FORWARD", "MANAGER", "Actual delegate", "Project Manager");
        var finalDecision = event("APPROVE", "HOD", "Actual HOD", "Director");
        when(audit.findByRequestTypeAndRequestIdInAndActionTypeInOrderByOccurredAtAscIdAsc(
                "LEAVE", List.of(21L), List.of("FORWARD", "APPROVE"))).thenReturn(List.of(forward, finalDecision));
        var report = service.build("agency", 12, 2025, List.of(11L, 11L, 12L));
        assertThat(report.employees()).extracting(e -> e.id()).containsExactly(11L);
        var entry = report.employees().get(0).leaves().getFirst();
        assertThat(entry.calendarDaysInPeriod()).isEqualTo(3);
        assertThat(entry.decisions()).extracting(d -> d.name()).containsExactly("Actual delegate", "Actual HOD");
        assertThat(entry.decisions().getLast().designation()).isEqualTo("Director");
        assertThat(entry.decisions().getLast().occurredAt()).isEqualTo(finalDecision.getOccurredAt());
        assertThat(entry.decisions().getLast().remarks()).isEqualTo("Sanctioned");
    }

    @Test
    void excludesAllEmployeesWhenNoApprovedLeaveExistsInThePeriod() {
        when(access.requireActiveAgencyContext("agency")).thenReturn(new AgencyUserContext(1L, 7L, "Agency"));
        when(employees.findActiveAgencyReportEmployees(7L, Set.of(11L, 12L)))
                .thenReturn(List.of(employee(11L), employee(12L)));
        when(leaves.findApprovedForAgencyPeriod(7L, Set.of(11L, 12L),
                LocalDate.of(2025, 12, 1), LocalDate.of(2025, 12, 31))).thenReturn(List.of());
        assertThat(service.build("agency", 12, 2025, List.of(11L, 12L)).employees()).isEmpty();
        verifyNoInteractions(audit, users);
    }

    @Test
    void missingAuditDoesNotInventApprovalDateOrUseAssignedApprover() {
        when(access.requireActiveAgencyContext("agency")).thenReturn(new AgencyUserContext(1L, 7L, "Agency"));
        when(employees.findActiveAgencyReportEmployees(7L, Set.of(11L))).thenReturn(List.of(employee(11L)));
        LeaveApplicationEntity leave = new LeaveApplicationEntity();
        leave.setEmployeeId(11L);
        leave.setLeaveId(21L);
        leave.setStartDate(LocalDate.of(2025, 12, 1));
        leave.setEndDate(LocalDate.of(2025, 12, 1));
        leave.setHodApproverUserId(999L);
        leave.setStatus("APPROVED");
        when(leaves.findApprovedForAgencyPeriod(7L, Set.of(11L),
                LocalDate.of(2025, 12, 1), LocalDate.of(2025, 12, 31))).thenReturn(List.of(leave));
        var decision = service.build("agency", 12, 2025, List.of(11L))
                .employees().getFirst().leaves().getFirst().decisions().getFirst();
        assertThat(decision.name()).isNull();
        assertThat(decision.occurredAt()).isNull();
        verifyNoInteractions(users);
    }

    private EmployeeEntity employee(long id) {
        var employee = new EmployeeEntity();
        employee.setEmployeeId(id);
        employee.setFullName("Employee " + id);
        return employee;
    }

    private AttendanceRequestAuditLogEntity event(String action, String stage, String name, String designation) {
        var event = new AttendanceRequestAuditLogEntity();
        event.setRequestId(21L);
        event.setEmployeeId(11L);
        event.setActionType(action);
        event.setPreviousStage(stage);
        event.setActorName(name);
        event.setActorDesignation(designation);
        event.setOccurredAt(LocalDateTime.of(2025, 12, 1, 10, 0));
        event.setRemarks("Sanctioned");
        return event;
    }
}
