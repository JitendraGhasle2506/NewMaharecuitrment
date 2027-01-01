package com.maharecruitment.gov.in.web.controller.hr;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.transaction.support.TransactionTemplate;
import com.maharecruitment.gov.in.web.service.AttendanceAuthorityService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.recruitment.service.ReportingManagerService;

@Controller
@RequestMapping("/hr")
@PreAuthorize("hasAuthority('ROLE_HR')")
public class ReportingManagerMappingController {

    private static final Logger log = LoggerFactory.getLogger(ReportingManagerMappingController.class);

    @Autowired
    private ReportingManagerService reportingManagerService;

    @Autowired
    private AttendanceAuthorityService attendance;

    @Autowired
    private TransactionTemplate transactions;

    @GetMapping({ "/reportingManager", "/reportingManagers" })
    public String reportingManagerView(Model model) {
        model.addAttribute("sidebarActive", "Reporting Manager");
        model.addAttribute("attendanceApprovers", attendance.activeApprovers());
        return "hr/reporting-manager-mapping";
    }

    @GetMapping(value = { "/reportingManager", "/reportingManagers" }, params = "edit")
    public String editMapping(@RequestParam("edit") Long id, Model model, RedirectAttributes flash) {
        Map<String, Object> mapping = reportingManagerService.getAllMappings().stream()
                .filter(row -> id.equals(row.get("mappingId"))).findFirst().orElse(null);
        if (mapping == null || Boolean.TRUE.equals(mapping.get("employeeMissing"))) {
            flash.addFlashAttribute("errorMessage", "Check mapping #" + id + ". The mapping or employee record is missing.");
            return "redirect:/hr/reportingManagers";
        }
        model.addAttribute("sidebarActive", "Reporting Manager");
        model.addAttribute("mapping", mapping);
        model.addAttribute("authorities", reportingManagerService.getReportingAuthorities());
        Map<String, List<Map<String, Object>>> managers = new java.util.LinkedHashMap<>();
        for (String type : List.of("HOD", "STM", "PM", "OTHER")) {
            managers.put(type, reportingManagerService.getManagersByType(type));
        }
        model.addAttribute("managers", managers);
        return "hr/reporting-manager-edit";
    }

    @GetMapping("/api/hods")
    @ResponseBody
    public ResponseEntity<List<Map<String, Object>>> getHods() {
        return ResponseEntity.ok(reportingManagerService.getHodUsers());
    }

    @GetMapping("/api/reporting-authorities")
    @ResponseBody
    public ResponseEntity<List<Map<String, Object>>> getReportingAuthorities() {
        return ResponseEntity.ok(reportingManagerService.getReportingAuthorities());
    }

    @GetMapping("/api/cell-authority-users")
    @ResponseBody
    public ResponseEntity<List<Map<String, Object>>> getCellAuthorityUsers() {
        return ResponseEntity.ok(reportingManagerService.getCellAuthorityUsers());
    }

    @GetMapping("/api/managers")
    @ResponseBody
    public ResponseEntity<List<Map<String, Object>>> getManagers(@RequestParam String type) {
        return ResponseEntity.ok(reportingManagerService.getManagersByType(type));
    }

    @GetMapping("/api/projects")
    @ResponseBody
    public ResponseEntity<List<Map<String, Object>>> getProjects() {
        return ResponseEntity.ok(reportingManagerService.getProjects());
    }

    @GetMapping("/api/employees")
    @ResponseBody
    public ResponseEntity<List<Map<String, Object>>> getInternalEmployees(
            @RequestParam(required = false) Long includeEmployeeId,
            @RequestParam(required = false) Long hodUserId,
            @RequestParam(required = false) String managerType,
            @RequestParam(required = false) Long managerEmployeeId) {
        return ResponseEntity.ok(
                reportingManagerService.getInternalEmployees(
                        includeEmployeeId, hodUserId, managerType, managerEmployeeId));
    }

    @GetMapping("/api/mappings")
    @ResponseBody
    public ResponseEntity<List<Map<String, Object>>> getAllMappings() {
        return ResponseEntity.ok(reportingManagerService.getAllMappings());
    }

    @GetMapping("/api/reporting-assignments")
    @ResponseBody
    public ResponseEntity<List<Map<String, Object>>> getEmployeeReportingAssignments() {
        Map<Long, List<String>> routes = attendance.currentRoutes();
        List<Map<String, Object>> rows = new java.util.ArrayList<>();
        for (Map<String, Object> assignment : reportingManagerService.getEmployeeReportingAssignments()) {
            Map<String, Object> row = new java.util.LinkedHashMap<>(assignment);
            Object id = assignment.get("employeeId");
            row.put("attendanceApprovers",
                    id instanceof Number n ? routes.getOrDefault(n.longValue(), List.of()) : List.of());
            rows.add(row);
        }
        return ResponseEntity.ok(rows);
    }

    @GetMapping("/api/cell-reporting-mappings")
    @ResponseBody
    public ResponseEntity<List<Map<String, Object>>> getCellReportingMappings() {
        return ResponseEntity.ok(reportingManagerService.getCellReportingMappings());
    }

    @PostMapping("/saveCellReportingMapping")
    public String saveCellReportingMapping(
            @RequestParam(required = false) Long mappingId,
            @RequestParam Long cellId,
            @RequestParam(defaultValue = "1") Integer authorityLevel,
            @RequestParam Long authorityUserId,
            RedirectAttributes redirectAttributes) {
        try {
            reportingManagerService.saveCellReportingMapping(
                    mappingId, cellId, authorityLevel, authorityUserId);
            redirectAttributes.addFlashAttribute(
                    "successMessage", "Cell Level " + authorityLevel + " reporting authority mapped successfully.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            log.warn("Cell reporting mapping validation failed for cellId={}, authorityLevel={}, authorityUserId={}: {}",
                    cellId, authorityLevel, authorityUserId, e.getMessage());
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Error mapping cell reporting authority: " + e.getMessage());
        } catch (Exception e) {
            log.error("Unexpected cell reporting mapping failure for cellId={}, authorityLevel={}, authorityUserId={}",
                    cellId, authorityLevel, authorityUserId, e);
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Unable to save the cell reporting authority. Please try again.");
        }
        return "redirect:/hr/reportingManagers";
    }

    @PostMapping("/saveReportingMapping")
    public String saveReportingMapping(
            @RequestParam Long hodUserId,
            @RequestParam(required = false) String managerType,
            @RequestParam(required = false) Long managerEmployeeId,
            @RequestParam(required = false) Long projectId,
            @RequestParam(required = false) Long mappingId,
            @RequestParam List<Long> employeeIds,
            RedirectAttributes redirectAttributes) {

        try {
            if (mappingId == null) {
                reportingManagerService.saveMapping(
                        hodUserId, managerType, managerEmployeeId, projectId, employeeIds);
                redirectAttributes.addFlashAttribute(
                        "successMessage", "Reporting managers mapped successfully.");
            } else {
                if (employeeIds.size() != 1) {
                    throw new IllegalArgumentException("Select exactly one employee when editing a mapping.");
                }
                reportingManagerService.updateMapping(
                        mappingId, hodUserId, managerType, managerEmployeeId, projectId, employeeIds.get(0));
                redirectAttributes.addFlashAttribute(
                        "successMessage", "Reporting manager mapping updated successfully.");
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            log.warn("Reporting mapping validation failed for hodUserId={} and managerType={}: {}",
                    hodUserId, managerType, e.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", "Error mapping reporting managers: " + e.getMessage());
        } catch (Exception e) {
            log.error("Unexpected reporting mapping failure for hodUserId={} and managerType={}",
                    hodUserId, managerType, e);
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Unable to save reporting manager mapping. Please try again.");
        }

        return "redirect:/hr/reportingManagers";
    }

    public enum AttendanceLevels { KEEP, ONE, TWO }

    private void updateAttendance(List<Long> employeeIds, Long authorityUserId, Long managerEmployeeId,
            boolean sameAttendanceAuthority, Long attendanceApproverId,
            AttendanceLevels attendanceLevels, Long reviewerEmployeeId) {
        if (sameAttendanceAuthority) {
            attendance.replaceRoute(employeeIds, authorityUserId, managerEmployeeId);
            return;
        }
        if (attendanceLevels == AttendanceLevels.KEEP) {
            if (attendanceApproverId != null) {
                attendance.changeFinalApprover(employeeIds, attendanceApproverId);
            }
            return;
        }
        if (attendanceApproverId == null || (attendanceLevels == AttendanceLevels.TWO && reviewerEmployeeId == null)) {
            throw new IllegalArgumentException("Select an attendance approver for each level.");
        }
        attendance.replaceRoute(employeeIds, attendanceApproverId,
                attendanceLevels == AttendanceLevels.TWO ? reviewerEmployeeId : null);
    }

    @PostMapping("/changeReportingAuthorities")
    public String changeReportingAuthorities(
            @RequestParam(required = false) List<Long> employeeIds,
            @RequestParam Long authorityUserId,
            @RequestParam(required = false) String managerType,
            @RequestParam(required = false) Long managerEmployeeId,
            @RequestParam(defaultValue = "false") boolean sameAttendanceAuthority,
            @RequestParam(required = false) Long attendanceApproverId,
            @RequestParam(defaultValue = "KEEP") AttendanceLevels attendanceLevels,
            @RequestParam(required = false) Long reviewerEmployeeId,
            RedirectAttributes flash) {
        try {
            int count = transactions.execute(status -> {
                int updated = reportingManagerService.changeReportingAuthorities(
                        employeeIds, authorityUserId, managerType, managerEmployeeId);
                updateAttendance(employeeIds, authorityUserId, managerEmployeeId,
                        sameAttendanceAuthority, attendanceApproverId, attendanceLevels, reviewerEmployeeId);
                return updated;
            });
            flash.addFlashAttribute("successMessage", "Reporting assignments updated for " + count + " employees.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            flash.addFlashAttribute("errorMessage", "No assignments changed. " + e.getMessage());
        } catch (Exception e) {
            log.error("Bulk assignment failed for authorityUserId={}", authorityUserId, e);
            flash.addFlashAttribute("errorMessage", "Unable to save reporting assignments. Please try again.");
        }
        return "redirect:/hr/reportingManager";
    }

    @PostMapping("/changeReportingAuthority")
    public String changeReportingAuthority(
            @RequestParam Long employeeId,
            @RequestParam Long authorityUserId,
            @RequestParam(required = false) String managerType,
            @RequestParam(required = false) Long managerEmployeeId,
            @RequestParam(defaultValue = "false") boolean sameAttendanceAuthority,
            @RequestParam(required = false) Long attendanceApproverId,
            @RequestParam(defaultValue = "KEEP") AttendanceLevels attendanceLevels,
            @RequestParam(required = false) Long reviewerEmployeeId,
            RedirectAttributes redirectAttributes) {
        try {
            transactions.executeWithoutResult(status -> {
                reportingManagerService.changeReportingAuthority(
                        employeeId, authorityUserId, managerType, managerEmployeeId);
                updateAttendance(List.of(employeeId), authorityUserId, managerEmployeeId,
                        sameAttendanceAuthority, attendanceApproverId, attendanceLevels, reviewerEmployeeId);
            });
            redirectAttributes.addFlashAttribute(
                    "successMessage", "Employee reporting assignment changed successfully.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            log.warn("Reporting authority change failed for employeeId={} and authorityUserId={}: {}",
                    employeeId, authorityUserId, e.getMessage());
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Unable to change reporting authority: " + e.getMessage());
        } catch (Exception e) {
            log.error("Unexpected reporting authority change failure for employeeId={} and authorityUserId={}",
                    employeeId, authorityUserId, e);
            redirectAttributes.addFlashAttribute(
                    "errorMessage", "Unable to change the reporting authority. Please try again.");
        }
        return "redirect:/hr/reportingManagers";
    }
}
