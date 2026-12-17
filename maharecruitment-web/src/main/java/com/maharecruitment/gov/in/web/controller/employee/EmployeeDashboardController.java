package com.maharecruitment.gov.in.web.controller.employee;

import java.net.URLConnection;
import java.nio.file.Path;
import java.security.Principal;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;

import com.maharecruitment.gov.in.recruitment.exception.RecruitmentNotificationException;
import com.maharecruitment.gov.in.common.dto.SessionUserDTO;
import com.maharecruitment.gov.in.web.dto.employee.EmployeeProfileDTO;
import com.maharecruitment.gov.in.web.dto.employee.EmployeeProfileUpdateResponse;
import com.maharecruitment.gov.in.web.dto.employee.RequestStatusSummary;
import com.maharecruitment.gov.in.web.service.employee.EmployeeDashboardContentService;
import com.maharecruitment.gov.in.web.service.employee.EmployeeProfileService;
import com.maharecruitment.gov.in.recruitment.service.AdditionalChargeService;
import com.maharecruitment.gov.in.asset.service.AssetService;
import com.maharecruitment.gov.in.asset.service.model.EmployeeAssetView;
import com.maharecruitment.gov.in.attendance.dto.AttendanceRegisterDTO;
import com.maharecruitment.gov.in.attendance.service.AttendanceRegisterService;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequestMapping("/employee")
@PreAuthorize("hasAuthority('ROLE_EMPLOYEE')")
@Slf4j
public class EmployeeDashboardController {

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private AttendanceRegisterService attendanceRegisterService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private EmployeeRepository employeeRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private AssetService assetService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.maharecruitment.gov.in.attendance.repository.LeaveApplicationRepository leaveApplicationRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.maharecruitment.gov.in.attendance.repository.TourApplicationRepository tourApplicationRepository;

    private static final String SESSION_USER_KEY = "SESSION_USER";
    private static final String EMPLOYEE_PROFILE_REFRESHED_KEY = "employeeProfileSessionRefreshed";

    private final EmployeeProfileService employeeProfileService;
    private final EmployeeDashboardContentService employeeDashboardContentService;
    private final AdditionalChargeService additionalChargeService;

    public EmployeeDashboardController(
            EmployeeProfileService employeeProfileService,
            EmployeeDashboardContentService employeeDashboardContentService,
            AdditionalChargeService additionalChargeService) {
        this.employeeProfileService = employeeProfileService;
        this.employeeDashboardContentService = employeeDashboardContentService;
        this.additionalChargeService = additionalChargeService;
    }

    @GetMapping("/dashboard")
    public String dashboard(Principal principal, HttpSession session, Model model) {
        EmployeeProfileDTO profile = addProfileAttributes(principal, session, model);
        SessionUserDTO sessionUser = extractSessionUser(session);
        model.addAttribute("showTeamAttendance", !hasExecutiveRole(sessionUser));
        model.addAttribute("pageHeading", "Employee Dashboard");
        model.addAttribute("pageSubtitle", profile.isProfileAvailable()
                ? "Welcome back, " + profile.getFullName() + ". Here is what is happening today."
                : "Complete your profile to keep MahaIT employee records up to date.");
        model.addAttribute("dashboardContent", employeeDashboardContentService.getDashboardContent(profile));
        model.addAttribute("personalAdditionalCharges",
                additionalChargeService.personalActiveCharges(resolveLoginEmail(principal)));
        Long employeeId = resolveEmployeeId(sessionUser);
        model.addAttribute("todayAttendance", resolveTodayAttendance(employeeId));
        List<EmployeeAssetView> assets = resolveAssets(employeeId);
        model.addAttribute("currentAssets", assets.stream().filter(EmployeeAssetView::current).toList());
        model.addAttribute("pastAssets", assets.stream().filter(asset -> !asset.current()).toList());
        EmployeeLeaveTour leaveTour = resolveLeaveTour(employeeId);
        model.addAttribute("leaveSummary", leaveTour.leave());
        model.addAttribute("tourSummary", leaveTour.tour());
        addHierarchyAttributes(model);
        return "employee/dashboard";
    }

    private record EmployeeLeaveTour(RequestStatusSummary leave, RequestStatusSummary tour) {
    }

    /** Leave and tour status for the signed-in employee; a failure here must not break the dashboard. */
    private EmployeeLeaveTour resolveLeaveTour(Long employeeId) {
        EmployeeLeaveTour empty = new EmployeeLeaveTour(RequestStatusSummary.EMPTY, RequestStatusSummary.EMPTY);
        if (employeeId == null) {
            return empty;
        }
        try {
            RequestStatusSummary leave = leaveApplicationRepository == null ? RequestStatusSummary.EMPTY
                    : summarise(leaveApplicationRepository.countByStatusForEmployee(employeeId),
                            leaveApplicationRepository.findTop3ByEmployeeIdOrderByStartDateDesc(employeeId),
                            l -> new RequestStatusSummary.Item(l.getLeaveType(), l.getStartDate(), l.getEndDate(),
                                    RequestStatusSummary.normalise(l.getStatus())));
            RequestStatusSummary tour = tourApplicationRepository == null ? RequestStatusSummary.EMPTY
                    : summarise(tourApplicationRepository.countByStatusForEmployee(employeeId),
                            tourApplicationRepository.findTop3ByEmployeeIdOrderByStartDateDesc(employeeId),
                            t -> new RequestStatusSummary.Item(
                                    t.getTourCategory() == null ? "Tour" : t.getTourCategory() + " tour",
                                    t.getStartDate(), t.getEndDate(), RequestStatusSummary.normalise(t.getStatus())));
            return new EmployeeLeaveTour(leave, tour);
        } catch (RuntimeException ex) {
            log.warn("Unable to load leave and tour status for the employee dashboard", ex);
            return empty;
        }
    }

    /** Counts come from a grouped database query and only the latest few rows are loaded. */
    private static <T> RequestStatusSummary summarise(List<Object[]> statusCounts, List<T> latest,
            java.util.function.Function<T, RequestStatusSummary.Item> mapper) {
        int total = 0;
        java.util.Map<String, Integer> byStatus = new java.util.HashMap<>();
        for (Object[] row : statusCounts) {
            String status = RequestStatusSummary.normalise(row[0] == null ? "" : row[0].toString());
            int count = ((Number) row[1]).intValue();
            total += count;
            byStatus.merge(status, count, Integer::sum);
        }
        if (total == 0) {
            return RequestStatusSummary.EMPTY;
        }
        return new RequestStatusSummary(total, byStatus.getOrDefault("PENDING", 0),
                byStatus.getOrDefault("APPROVED", 0), byStatus.getOrDefault("REJECTED", 0),
                latest.stream().map(mapper).toList());
    }

    /** One employee lookup per page view, shared by the attendance, asset and leave/tour sections. */
    private Long resolveEmployeeId(SessionUserDTO sessionUser) {
        if (employeeRepository == null || sessionUser == null || sessionUser.id() == null) {
            return null;
        }
        try {
            return employeeRepository.findByUser_Id(sessionUser.id()).map(e -> e.getEmployeeId()).orElse(null);
        } catch (RuntimeException ex) {
            log.warn("Unable to resolve the employee for the dashboard", ex);
            return null;
        }
    }

    /** Assets issued to the signed-in employee by the infra team; a failure here must not break the dashboard. */
    private List<EmployeeAssetView> resolveAssets(Long employeeId) {
        if (assetService == null || employeeId == null) {
            return List.of();
        }
        try {
            return assetService.getAssetsForEmployee(employeeId);
        } catch (RuntimeException ex) {
            log.warn("Unable to load assets for the employee dashboard", ex);
            return List.of();
        }
    }

    private AttendanceRegisterDTO resolveTodayAttendance(Long employeeId) {
        if (attendanceRegisterService == null || employeeId == null) {
            return null;
        }
        try {
            java.time.LocalDate today = java.time.LocalDate.now();
            return attendanceRegisterService.getInternalAttendanceForEmployee(
                    employeeId, today.getMonthValue(), today.getYear());
        } catch (RuntimeException ex) {
            log.warn("Unable to load today's attendance for the employee dashboard", ex);
            return null;
        }
    }

    private boolean hasExecutiveRole(SessionUserDTO user) {
        return user != null && user.roles() != null
                && user.roles().stream().anyMatch(role ->
                        "ROLE_CTO".equals(role) || "ROLE_CFO".equals(role) || "ROLE_COO".equals(role));
    }

    @GetMapping("/employee-hierarchy")
    public String employeeHierarchy(Model model) {
        addHierarchyAttributes(model);
        return "employee/employee-hierarchy";
    }

    private void addHierarchyAttributes(Model model) {
        model.addAttribute("hierarchyApi", "/employee/api/employee-hierarchy");
        model.addAttribute("hierarchyPhotoApi", "/employee/api/employee-hierarchy/photo");
        model.addAttribute("hierarchySelfMode", true);
    }

    @GetMapping("/profile/update")
    public String profileUpdatePage(Principal principal, HttpSession session, Model model) {
        EmployeeProfileDTO profile = addProfileAttributes(principal, session, model);
        model.addAttribute("pageHeading", "Update Profile");
        model.addAttribute("pageSubtitle", profile.isProfileAvailable()
                ? "View and update your personal information."
                : "Complete your profile to keep MahaIT employee records up to date.");
        return "employee/profile-update";
    }

    @GetMapping("/profile")
    @ResponseBody
    public ResponseEntity<EmployeeProfileDTO> profile(Principal principal) {
        return ResponseEntity.ok(employeeProfileService.getCurrentEmployeeProfile(resolveLoginEmail(principal)));
    }

    @GetMapping("/profile/sensitive")
    @ResponseBody
    public ResponseEntity<Map<String, String>> sensitiveProfileValue(
            Principal principal,
            @RequestParam String field) {
        String value = employeeProfileService.getCurrentEmployeeSensitiveIdentity(
                resolveLoginEmail(principal),
                field);
        log.info("Employee viewed sensitive profile field. login={}, field={}",
                resolveLoginEmail(principal), field);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .body(Map.of("field", field, "value", value == null ? "" : value));
    }

    @PostMapping("/profile/update")
    @ResponseBody
    public ResponseEntity<EmployeeProfileUpdateResponse> updateProfile(
            Principal principal,
            HttpSession session,
            @Valid @ModelAttribute EmployeeProfileDTO profileDTO,
            BindingResult bindingResult) {
        if (bindingResult.hasErrors()) {
            profileDTO.clearEncryptedSubmission();
            return ResponseEntity.badRequest().body(new EmployeeProfileUpdateResponse(
                    false,
                    "Please correct the highlighted fields.",
                    null,
                    fieldErrors(bindingResult),
                    false));
        }

        try {
            String currentEmail = resolveLoginEmail(principal);
            EmployeeProfileDTO savedProfile = employeeProfileService.updateCurrentEmployeeProfile(
                    currentEmail,
                    profileDTO);
            boolean emailChanged = currentEmail != null
                    && !currentEmail.equalsIgnoreCase(savedProfile.getEmail());
            if (emailChanged) {
                session.invalidate();
            } else {
                refreshSessionUser(session, savedProfile);
            }
            return ResponseEntity.ok(new EmployeeProfileUpdateResponse(
                    true,
                    emailChanged
                            ? "Profile and email updated successfully. Please sign in with your new email address."
                            : "Profile updated successfully",
                    savedProfile,
                    Map.of(),
                    emailChanged));
        } catch (RecruitmentNotificationException ex) {
            return ResponseEntity.badRequest().body(new EmployeeProfileUpdateResponse(
                    false,
                    ex.getMessage(),
                    null,
                    Map.of(),
                    false));
        }
    }

    @PostMapping("/profile/photo/upload")
    @ResponseBody
    public ResponseEntity<EmployeeProfileUpdateResponse> uploadPhoto(
            Principal principal,
            HttpSession session,
            @RequestParam("file") MultipartFile file) {
        try {
            EmployeeProfileDTO savedProfile = employeeProfileService.uploadCurrentEmployeePhoto(
                    resolveLoginEmail(principal),
                    file);
            refreshSessionUser(session, savedProfile);
            return ResponseEntity.ok(new EmployeeProfileUpdateResponse(
                    true,
                    "Photo uploaded successfully.",
                    savedProfile,
                    Map.of(),
                    false));
        } catch (RecruitmentNotificationException ex) {
            return ResponseEntity.badRequest().body(new EmployeeProfileUpdateResponse(
                    false,
                    ex.getMessage(),
                    null,
                    Map.of(),
                    false));
        } catch (RuntimeException ex) {
            log.error("Employee profile photo upload failed for login={}", resolveLoginEmail(principal), ex);
            return ResponseEntity.internalServerError().body(new EmployeeProfileUpdateResponse(
                    false,
                    "Unable to upload photo. Please try again after some time.",
                    null,
                    Map.of(),
                    false));
        }
    }

    @PostMapping("/upload-photo")
    @ResponseBody
    public ResponseEntity<EmployeeProfileUpdateResponse> legacyUploadPhoto(
            Principal principal,
            HttpSession session,
            @RequestParam("file") MultipartFile file) {
        return uploadPhoto(principal, session, file);
    }

    @GetMapping("/profile/photo")
    public ResponseEntity<Resource> photo(Principal principal) {
        try {
            Path path = employeeProfileService.resolveCurrentEmployeePhoto(resolveLoginEmail(principal))
                    .orElse(null);
            if (path == null) {
                return ResponseEntity.notFound().build();
            }

            Resource resource = new UrlResource(path.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                return ResponseEntity.notFound().build();
            }

            String contentType = URLConnection.guessContentTypeFromName(path.getFileName().toString());
            if (contentType == null) {
                contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
            }

            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(contentType))
                    .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePrivate())
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + path.getFileName() + "\"")
                    .body(resource);
        } catch (Exception ex) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    private String resolveLoginEmail(Principal principal) {
        return principal != null ? principal.getName() : null;
    }

    private Map<String, String> fieldErrors(BindingResult bindingResult) {
        Map<String, String> errors = new LinkedHashMap<>();
        bindingResult.getFieldErrors().forEach(error ->
                errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        return errors;
    }

    private SessionUserDTO refreshSessionUser(HttpSession session, EmployeeProfileDTO profile) {
        if (session == null) {
            return null;
        }

        SessionUserDTO sessionUser = extractSessionUser(session);
        if (sessionUser == null) {
            return null;
        }

        SessionUserDTO refreshedUser = new SessionUserDTO(
                sessionUser.id(),
                profile.getFullName(),
                profile.getEmail(),
                sessionUser.roles(),
                sessionUser.departmentId(),
                profile.getMobileNo(),
                profile.getPhotoUrl(),
                sessionUser.loginTime(),
                sessionUser.lastLoginTime());
        session.setAttribute(SESSION_USER_KEY, refreshedUser);
        session.setAttribute(EMPLOYEE_PROFILE_REFRESHED_KEY, Boolean.TRUE);
        return refreshedUser;
    }

    private SessionUserDTO extractSessionUser(HttpSession session) {
        Object candidate = session.getAttribute(SESSION_USER_KEY);
        if (candidate instanceof SessionUserDTO dto) {
            return dto;
        }
        return null;
    }

    private EmployeeProfileDTO addProfileAttributes(Principal principal, HttpSession session, Model model) {
        EmployeeProfileDTO profile = employeeProfileService.getCurrentEmployeeProfile(resolveLoginEmail(principal));
        SessionUserDTO loggedInUser = refreshSessionUser(session, profile);
        model.addAttribute("profile", profile);
        model.addAttribute("sessionUser", loggedInUser);
        model.addAttribute("loggedInUser", loggedInUser);
        return profile;
    }
}
