package com.maharecruitment.gov.in.web.service.dashboard;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;
import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.master.entity.CellMaster;
import com.maharecruitment.gov.in.master.entity.ProjectMst;
import com.maharecruitment.gov.in.master.repository.CellMasterRepository;
import com.maharecruitment.gov.in.master.repository.ProjectMstRepository;
import com.maharecruitment.gov.in.attendance.entity.DailyAttendanceInternalEntity;
import com.maharecruitment.gov.in.attendance.repository.DailyAttendanceInternalRepository;
import com.maharecruitment.gov.in.attendance.service.AttendanceEventTimeResolver;
import com.maharecruitment.gov.in.attendance.service.AttendanceEventTimeResolver.AttendanceEventWindow;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeCellMappingEntity;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeProjectMappingEntity;
import com.maharecruitment.gov.in.recruitment.dto.organization.EmployeeReportingType;
import com.maharecruitment.gov.in.recruitment.repository.CellReportingAuthorityMappingRepository;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeCellMappingRepository;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeProjectMappingRepository;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;
import com.maharecruitment.gov.in.recruitment.service.ReportingManagerService;
import com.maharecruitment.gov.in.recruitment.service.organization.EmployeeHierarchyService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class HodDashboardService {
    private final ReportingManagerService reportingManagerService;
    private final EmployeeHierarchyService employeeHierarchyService;
    private final EmployeeRepository employeeRepository;
    private final EmployeeCellMappingRepository employeeCellMappingRepository;
    private final EmployeeProjectMappingRepository employeeProjectMappingRepository;
    private final CellReportingAuthorityMappingRepository cellReportingAuthorityMappingRepository;
    private final CellMasterRepository cellMasterRepository;
    private final ProjectMstRepository projectMstRepository;
    private final DailyAttendanceInternalRepository dailyAttendanceInternalRepository;

    @Transactional(readOnly = true)
    public HodDashboardView getDashboard(Long hodUserId) {
        if (hodUserId == null) {
            return HodDashboardView.empty();
        }
        List<Long> scopedIds = employeeRepository.findByUser_Id(hodUserId)
                .map(employee -> employeeHierarchyService.subordinateIds(
                        employee.getEmployeeId(), EmployeeReportingType.PRIMARY))
                .orElseGet(() -> reportingManagerService.getEffectiveEmployeeIdsForAuthority(hodUserId));
        List<EmployeeEntity> activeEmployees = scopedIds.isEmpty() ? List.of()
                : employeeRepository.findByEmployeeIdInOrderByFullNameAscEmployeeIdAsc(scopedIds).stream()
                        .filter(employee -> "ACTIVE".equalsIgnoreCase(employee.getStatus())).toList();
        List<Long> employeeIds = activeEmployees.stream().map(employee -> employee.getEmployeeId()).toList();
        List<EmployeeCellMappingEntity> employeeCellMappings = employeeIds.isEmpty()
                ? List.of()
                : employeeCellMappingRepository.findByEmployeeEmployeeIdInOrderByEmployeeEmployeeIdAsc(employeeIds);
        List<EmployeeProjectMappingEntity> employeeProjectMappings = employeeIds.isEmpty()
                ? List.of()
                : employeeProjectMappingRepository.findByEmployeeEmployeeIdIn(employeeIds);

        Map<Long, CellMaster> cellsById = new LinkedHashMap<>();
        employeeCellMappings.forEach(mapping -> addCell(cellsById, mapping.getCell()));
        List<Long> directlyAssignedCellIds = cellReportingAuthorityMappingRepository
                .findCellIdsByAuthorityUserId(hodUserId).stream()
                .filter(cellId -> !cellsById.containsKey(cellId))
                .toList();
        if (!directlyAssignedCellIds.isEmpty()) {
            cellMasterRepository.findByCellIdIn(directlyAssignedCellIds)
                    .forEach(cell -> addCell(cellsById, cell));
        }

        Map<Long, EmployeeCellMappingEntity> cellMappingsByEmployeeId = cellMappingsByEmployeeId(employeeCellMappings);
        Map<Long, EmployeeProjectMappingEntity> projectMappingsByEmployeeId = projectMappingsByEmployeeId(employeeProjectMappings);
        Map<Long, ProjectMst> projectsById = relevantProjects(cellsById.keySet(), employeeProjectMappings);
        Map<Long, Integer> employeeCountsByProjectId = countEmployeesByProject(employeeProjectMappings);
        Map<Long, Integer> projectCountsByCellId = countProjectsByCell(projectsById.values());

        Map<Long, EmployeeView> employeeViewsById = new LinkedHashMap<>();
        if (!employeeIds.isEmpty()) {
            activeEmployees.forEach(employee ->
                    employeeViewsById.put(employee.getEmployeeId(), toEmployeeView(
                            employee,
                            cellMappingsByEmployeeId.get(employee.getEmployeeId()),
                            projectMappingsByEmployeeId.get(employee.getEmployeeId()))));
        }
        List<EmployeeView> employees = List.copyOf(employeeViewsById.values());
        Map<Long, AttendanceEventWindow> presentAttendanceByEmployeeId = presentAttendanceByEmployeeId(
                employeeViewsById.keySet(), LocalDate.now());
        List<PresentEmployeeView> presentEmployees = employeeViewsById.entrySet().stream()
                .filter(entry -> presentAttendanceByEmployeeId.containsKey(entry.getKey()))
                .map(entry -> toPresentEmployeeView(
                        entry.getValue(), presentAttendanceByEmployeeId.get(entry.getKey())))
                .toList();
        List<EmployeeView> absentEmployees = employeeViewsById.entrySet().stream()
                .filter(entry -> !presentAttendanceByEmployeeId.containsKey(entry.getKey()))
                .map(Map.Entry::getValue)
                .toList();
        Map<Long, List<EmployeeView>> employeesByCellId = employeeViewsByCellId(
                employeeViewsById, cellMappingsByEmployeeId);
        List<CellView> cells = cellsById.values().stream()
                .map(cell -> new CellView(
                        cell.getCellId(),
                        text(cell.getCellName(), "Unnamed Cell"),
                        cell.getWing() == null ? "-" : text(cell.getWing().getWingName(), "-"),
                        employeesByCellId.getOrDefault(cell.getCellId(), List.of()).size(),
                        projectCountsByCellId.getOrDefault(cell.getCellId(), 0),
                        employeesByCellId.getOrDefault(cell.getCellId(), List.of())))
                .sorted(Comparator.comparing(CellView::cellName, String.CASE_INSENSITIVE_ORDER))
                .toList();
        List<ProjectView> projects = projectsById.values().stream()
                .map(project -> new ProjectView(
                        project.getProjectId(),
                        text(project.getProjectName(), "Unnamed Project"),
                        text(project.getProjectCode(), "-"),
                        project.getCell() == null ? "-" : text(project.getCell().getCellName(), "-"),
                        employeeCountsByProjectId.getOrDefault(project.getProjectId(), 0)))
                .sorted(Comparator.comparing(ProjectView::projectName, String.CASE_INSENSITIVE_ORDER))
                .toList();
        return new HodDashboardView(
                employees.size(),
                cells.size(),
                projects.size(),
                presentEmployees.size(),
                absentEmployees.size(),
                employees,
                cells,
                projects,
                presentEmployees,
                absentEmployees);
    }

    /** Kept for callers that need only the employee directory. */
    @Transactional(readOnly = true)
    public List<EmployeeView> getEmployees(Long hodUserId) {
        return getDashboard(hodUserId).employees();
    }

    private Map<Long, EmployeeCellMappingEntity> cellMappingsByEmployeeId(List<EmployeeCellMappingEntity> mappings) {
        Map<Long, EmployeeCellMappingEntity> result = new HashMap<>();
        mappings.forEach(mapping -> {
            if (mapping.getEmployee() != null && mapping.getEmployee().getEmployeeId() != null) {
                result.put(mapping.getEmployee().getEmployeeId(), mapping);
            }
        });
        return result;
    }

    private Map<Long, EmployeeProjectMappingEntity> projectMappingsByEmployeeId(
            List<EmployeeProjectMappingEntity> mappings) {
        Map<Long, EmployeeProjectMappingEntity> result = new HashMap<>();
        mappings.forEach(mapping -> {
            if (mapping.getEmployee() != null && mapping.getEmployee().getEmployeeId() != null) {
                result.put(mapping.getEmployee().getEmployeeId(), mapping);
            }
        });
        return result;
    }

    private Map<Long, List<EmployeeView>> employeeViewsByCellId(
            Map<Long, EmployeeView> employeeViewsById,
            Map<Long, EmployeeCellMappingEntity> cellMappingsByEmployeeId) {
        Map<Long, List<EmployeeView>> employeesByCellId = new HashMap<>();
        employeeViewsById.forEach((employeeId, employee) -> {
            EmployeeCellMappingEntity mapping = cellMappingsByEmployeeId.get(employeeId);
            if (mapping != null && mapping.getCell() != null && mapping.getCell().getCellId() != null) {
                employeesByCellId.computeIfAbsent(mapping.getCell().getCellId(), unused -> new ArrayList<>())
                        .add(employee);
            }
        });
        employeesByCellId.replaceAll((cellId, employees) -> List.copyOf(employees));
        return employeesByCellId;
    }

    private Map<Long, ProjectMst> relevantProjects(
            Set<Long> cellIds,
            List<EmployeeProjectMappingEntity> employeeProjectMappings) {
        Map<Long, ProjectMst> projects = new LinkedHashMap<>();
        employeeProjectMappings.forEach(mapping -> addProject(projects, mapping.getProject()));
        if (!cellIds.isEmpty()) {
            projectMstRepository.findByCell_CellIdInAndActiveFlagIgnoreCaseOrderByProjectNameAsc(cellIds, "Y").stream()
                    .forEach(project -> addProject(projects, project));
        }
        return projects;
    }

    private Map<Long, Integer> countEmployeesByProject(List<EmployeeProjectMappingEntity> mappings) {
        Map<Long, Integer> counts = new HashMap<>();
        mappings.forEach(mapping -> {
            if (mapping.getProject() != null && mapping.getProject().getProjectId() != null) {
                counts.merge(mapping.getProject().getProjectId(), 1, Integer::sum);
            }
        });
        return counts;
    }

    private Map<Long, AttendanceEventWindow> presentAttendanceByEmployeeId(
            Collection<Long> employeeIds,
            LocalDate attendanceDate) {
        if (employeeIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, AttendanceEventWindow> attendanceByEmployeeId = new HashMap<>();
        for (DailyAttendanceInternalEntity attendance : dailyAttendanceInternalRepository
                .findByEmployeeIdInAndAttendanceDateBetween(employeeIds, attendanceDate, attendanceDate)) {
            if (attendance.getEmployeeId() != null
                    && "PRESENT".equalsIgnoreCase(text(attendance.getStatus(), ""))) {
                AttendanceEventWindow currentWindow = AttendanceEventTimeResolver.resolve(attendance);
                attendanceByEmployeeId.merge(
                        attendance.getEmployeeId(),
                        currentWindow,
                        (existingWindow, newWindow) -> AttendanceEventTimeResolver.resolve(
                                existingWindow.inTime(), existingWindow.outTime(),
                                newWindow.inTime(), newWindow.outTime()));
            }
        }
        return attendanceByEmployeeId;
    }

    private Map<Long, Integer> countProjectsByCell(Collection<ProjectMst> projects) {
        Map<Long, Integer> counts = new HashMap<>();
        projects.forEach(project -> {
            if (project.getCell() != null && project.getCell().getCellId() != null) {
                counts.merge(project.getCell().getCellId(), 1, Integer::sum);
            }
        });
        return counts;
    }

    private void addCell(Map<Long, CellMaster> cellsById, CellMaster cell) {
        if (cell != null && cell.getCellId() != null) {
            cellsById.putIfAbsent(cell.getCellId(), cell);
        }
    }

    private void addProject(Map<Long, ProjectMst> projectsById, ProjectMst project) {
        if (project != null && project.getProjectId() != null) {
            projectsById.putIfAbsent(project.getProjectId(), project);
        }
    }

    private EmployeeView toEmployeeView(
            EmployeeEntity employee,
            EmployeeCellMappingEntity cellMapping,
            EmployeeProjectMappingEntity projectMapping) {
        return new EmployeeView(
                text(employee.getEmployeeCode(), "-"),
                text(employee.getFullName(), "Employee"),
                employee.getDesignation() == null ? "-" : text(employee.getDesignation().getDesignationName(), "-"),
                text(employee.getEmail(), "-"),
                text(employee.getRecruitmentType(), "-"),
                text(employee.getStatus(), "-"),
                cellMapping == null || cellMapping.getCell() == null ? "-"
                        : text(cellMapping.getCell().getCellName(), "-"),
                projectMapping == null || projectMapping.getProject() == null ? "-"
                        : text(projectMapping.getProject().getProjectName(), "-"));
    }

    private PresentEmployeeView toPresentEmployeeView(EmployeeView employee, AttendanceEventWindow attendance) {
        return new PresentEmployeeView(
                employee.fullName(),
                employee.designation(),
                text(AttendanceEventTimeResolver.format(attendance.inTime()), "-"),
                text(AttendanceEventTimeResolver.format(attendance.outTime()), "-"));
    }

    private String text(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    public record HodDashboardView(
            int totalEmployees,
            int totalCells,
            int totalProjects,
            int presentEmployeesCount,
            int absentEmployeesCount,
            List<EmployeeView> employees,
            List<CellView> cells,
            List<ProjectView> projects,
            List<PresentEmployeeView> presentEmployees,
            List<EmployeeView> absentEmployees) {
        private static HodDashboardView empty() {
            return new HodDashboardView(0, 0, 0, 0, 0, List.of(), List.of(), List.of(), List.of(), List.of());
        }
    }

    public record EmployeeView(
            String employeeCode,
            String fullName,
            String designation,
            String email,
            String recruitmentType,
            String status,
            String cellName,
            String projectName) {
    }

    public record PresentEmployeeView(String fullName, String designation, String inTime, String outTime) {
    }

    public record CellView(Long cellId, String cellName, String wingName, int employeeCount, int projectCount,
            List<EmployeeView> employees) {
    }

    public record ProjectView(Long projectId, String projectName, String projectCode, String cellName,
            int employeeCount) {
    }
}
