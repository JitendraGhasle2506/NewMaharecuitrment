package com.maharecruitment.gov.in.attendance.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.maharecruitment.gov.in.attendance.dto.AttendanceRegisterDTO;
import com.maharecruitment.gov.in.attendance.repository.DailyAttendanceInternalRepository;
import com.maharecruitment.gov.in.attendance.repository.HolidayRepository;
import com.maharecruitment.gov.in.attendance.repository.LeaveApplicationRepository;
import com.maharecruitment.gov.in.attendance.repository.ManualAttendanceRequestRepository;
import com.maharecruitment.gov.in.attendance.repository.TourApplicationRepository;
import com.maharecruitment.gov.in.attendance.repository.WeekOffWorkingDayRepository;
import com.maharecruitment.gov.in.auth.entity.DepartmentRegistrationEntity;
import com.maharecruitment.gov.in.master.entity.LocationMaster;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeLocationMappingEntity;
import com.maharecruitment.gov.in.recruitment.repository.CellReportingAuthorityMappingRepository;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeCellMappingRepository;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeLocationMappingRepository;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeReportingMappingRepository;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;

class AttendanceRegisterServiceImplSecurityTest {

    @Test
    void attendanceDtoContainsOnlyMaskedAadhaarAndNoPhotoFilePath() {
        AttendanceRegisterServiceImpl service = new AttendanceRegisterServiceImpl();
        EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
        DailyAttendanceInternalRepository dailyRepository = mock(DailyAttendanceInternalRepository.class);
        HolidayRepository holidayRepository = mock(HolidayRepository.class);
        WeekOffWorkingDayRepository weekOffRepository = mock(WeekOffWorkingDayRepository.class);
        EmployeeReportingMappingRepository reportingRepository = mock(EmployeeReportingMappingRepository.class);
        LeaveApplicationRepository leaveRepository = mock(LeaveApplicationRepository.class);
        TourApplicationRepository tourRepository = mock(TourApplicationRepository.class);
        ManualAttendanceRequestRepository manualRepository = mock(ManualAttendanceRequestRepository.class);
        EmployeeLocationMappingRepository locationMappingRepository =
                mock(EmployeeLocationMappingRepository.class);

        ReflectionTestUtils.setField(service, "employeeRepository", employeeRepository);
        ReflectionTestUtils.setField(service, "dailyAttendanceInternalRepository", dailyRepository);
        ReflectionTestUtils.setField(service, "holidayRepository", holidayRepository);
        ReflectionTestUtils.setField(service, "weekOffWorkingDayRepository", weekOffRepository);
        ReflectionTestUtils.setField(service, "employeeReportingMappingRepository", reportingRepository);
        ReflectionTestUtils.setField(service, "employeeCellMappingRepository", mock(EmployeeCellMappingRepository.class));
        ReflectionTestUtils.setField(service, "cellReportingAuthorityMappingRepository",
                mock(CellReportingAuthorityMappingRepository.class));
        ReflectionTestUtils.setField(service, "leaveApplicationRepository", leaveRepository);
        ReflectionTestUtils.setField(service, "tourApplicationRepository", tourRepository);
        ReflectionTestUtils.setField(service, "manualAttendanceRequestRepository", manualRepository);
        ReflectionTestUtils.setField(service, "employeeLocationMappingRepository", locationMappingRepository);

        EmployeeEntity employee = new EmployeeEntity();
        employee.setEmployeeId(501L);
        employee.setFullName("Internal Employee");
        employee.setAadhaarNumber("1234 5678 9012");
        DepartmentRegistrationEntity department = new DepartmentRegistrationEntity();
        department.setAddress("Legacy department address must not be used");
        employee.setDepartmentRegistration(department);
        LocationMaster primaryLocation = location(11L, " Head Office ", " Mumbai ");
        LocationMaster secondaryLocation = location(12L, "", "Pune");
        LocationMaster additionalSecondaryLocation = location(13L, "Regional Office", "Nagpur");

        LocalDate today = LocalDate.now();
        int month = today.getMonthValue();
        int year = today.getYear();
        LocalDate startDate = today.withDayOfMonth(1);
        LocalDate endDate = today.withDayOfMonth(today.lengthOfMonth());

        when(employeeRepository.findById(501L)).thenReturn(Optional.of(employee));
        when(dailyRepository.findByEmployeeIdAndMonthAndYear(501L, month, year)).thenReturn(List.of());
        when(dailyRepository.findByEmployeeIdAndAttendanceDate(501L, today)).thenReturn(Optional.empty());
        when(holidayRepository.findByHolidayDateBetween(startDate, endDate)).thenReturn(List.of());
        when(weekOffRepository.findByWorkingDateBetween(startDate, endDate)).thenReturn(List.of());
        when(reportingRepository.findFirstByEmployeeIdOrderByMappingIdDesc(501L)).thenReturn(Optional.empty());
        when(leaveRepository.findByEmployeeIdAndStatus(501L, "APPROVED")).thenReturn(List.of());
        when(tourRepository.findByEmployeeIdAndStatus(501L, "APPROVED")).thenReturn(List.of());
        when(manualRepository.findByUserIdAndAttendanceDateBetween(501L, startDate, endDate))
                .thenReturn(List.of());
        when(locationMappingRepository
                .findByEmployeeEmployeeIdOrderByPrimaryLocationDescLocationLocationNameAsc(501L))
                .thenReturn(List.of(
                        mapping(employee, primaryLocation, true),
                        mapping(employee, secondaryLocation, false),
                        mapping(employee, additionalSecondaryLocation, false)));

        AttendanceRegisterDTO dto = service.getInternalAttendanceForEmployee(501L, month, year);

        assertThat(dto.getAadhaarNumber()).isEqualTo("XXXXXXXX9012");
        assertThat(dto.toString()).doesNotContain("123456789012");
        assertThat(Arrays.stream(AttendanceRegisterDTO.class.getDeclaredFields())
                .map(java.lang.reflect.Field::getName))
                .doesNotContain("photoPath", "unmaskedAadhaar", "fullAadhaar");
        assertThat(dto.getPrimaryLocation().getLocationId()).isEqualTo(11L);
        assertThat(dto.getPrimaryLocation().getDisplayName()).isEqualTo("Head Office - Mumbai");
        assertThat(dto.getSecondaryLocations())
                .extracting(location -> location.getDisplayName())
                .containsExactly("Pune", "Regional Office - Nagpur");
        assertThat(dto.getAllMappedLocations()).hasSize(3);
        assertThat(dto.getOfficeLocation()).isEqualTo("Head Office - Mumbai");
        assertThat(dto.getOfficeLocation()).doesNotContain("Legacy department address");
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({"INTERNAL,false", "MAHAIT,false", "INTERNAL,true"})
    void attendanceHodMustWaitForConfiguredManager(String recruitmentType, boolean useAuthority) {
        var service = new AttendanceRegisterServiceImpl();
        var employees = mock(EmployeeRepository.class);
        var mappings = mock(EmployeeReportingMappingRepository.class);
        var users = mock(com.maharecruitment.gov.in.auth.repository.UserRepository.class);
        var requests = mock(ManualAttendanceRequestRepository.class);
        ReflectionTestUtils.setField(service, "employeeRepository", employees);
        ReflectionTestUtils.setField(service, "employeeReportingMappingRepository", mappings);
        ReflectionTestUtils.setField(service, "userRepository", users);
        ReflectionTestUtils.setField(service, "manualAttendanceRequestRepository", requests);
        var jdbc = mock(org.springframework.jdbc.core.JdbcTemplate.class);
        ReflectionTestUtils.setField(service, "approvalAuthorityJdbc", jdbc);

        var employee = new EmployeeEntity();
        employee.setRecruitmentType(recruitmentType);
        var manager = new EmployeeEntity();
        var managerUser = new com.maharecruitment.gov.in.auth.entity.User();
        managerUser.setId(21L);
        manager.setUser(managerUser);
        manager.setEmployeeId(20L);
        if (useAuthority) {
            when(jdbc.queryForList(org.mockito.ArgumentMatchers.contains("attendance_approval_authority"),
                    org.mockito.ArgumentMatchers.eq(Long.class), org.mockito.ArgumentMatchers.eq(10L)))
                    .thenReturn(java.util.List.of(21L, 30L));
            when(employees.findByUser_IdAndStatusIgnoreCase(21L, "ACTIVE")).thenReturn(Optional.of(manager));
        }
        var mapping = new com.maharecruitment.gov.in.recruitment.entity.EmployeeReportingMappingEntity();
        mapping.setHodUserId(31L);
        mapping.setAttendanceManagerEmployeeId(20L);
        mapping.setAttendanceHodUserId(30L);
        when(employees.findById(10L)).thenReturn(Optional.of(employee));
        when(employees.findById(20L)).thenReturn(Optional.of(manager));
        when(mappings.findFirstByEmployeeIdAndReportingTypeOrderByMappingIdDesc(10L, "PRIMARY"))
                .thenReturn(Optional.of(mapping));
        when(users.existsById(30L)).thenReturn(true);

        assertThat(service.submitManualAttendance(10L, LocalDate.of(2026, 12, 1), "10:00", "18:00", "Correction"))
                .isTrue();

        var savedRequest = org.mockito.ArgumentCaptor.forClass(
                com.maharecruitment.gov.in.attendance.entity.ManualAttendanceRequestEntity.class);
        org.mockito.Mockito.verify(requests).save(savedRequest.capture());
        var request = savedRequest.getValue();
        assertThat(request.getManagerId()).isEqualTo(20L);
        assertThat(request.getHodId()).isEqualTo(30L);
        assertThat(request.getManagerStatus()).isEqualTo("PENDING");
        if (useAuthority) {
            org.mockito.Mockito.verifyNoInteractions(mappings);
        }
        when(requests.findForDecision(1L)).thenReturn(Optional.of(request));

        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> service.approveRejectManualAttendance(1L, 30L, "REJECTED", "", "HOD"))
                .isInstanceOf(IllegalStateException.class);
        service.approveRejectManualAttendance(1L, 20L, "APPROVED", "", "MANAGER");
        assertThat(request.getHodStatus()).isEqualTo("PENDING");
        service.approveRejectManualAttendance(1L, 30L, "REJECTED", "", "HOD");
        assertThat(request.getHodStatus()).isEqualTo("REJECTED");
    }

    private LocationMaster location(Long id, String officeName, String locationName) {
        LocationMaster location = new LocationMaster();
        location.setLocationId(id);
        location.setOfficeName(officeName);
        location.setLocationName(locationName);
        location.setLatitude(new BigDecimal("19.0760"));
        location.setLongitude(new BigDecimal("72.8777"));
        location.setRadiusMeters(150);
        location.setActiveFlag("Y");
        return location;
    }

    private EmployeeLocationMappingEntity mapping(
            EmployeeEntity employee,
            LocationMaster location,
            boolean primary) {
        EmployeeLocationMappingEntity mapping = new EmployeeLocationMappingEntity();
        mapping.setEmployee(employee);
        mapping.setLocation(location);
        mapping.setPrimaryLocation(primary);
        return mapping;
    }
}
