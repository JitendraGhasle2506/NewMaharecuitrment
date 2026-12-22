package com.maharecruitment.gov.in.web.controller.hr;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import com.project.notification.dto.NotificationCreateRequest;
import com.project.notification.service.NotificationModules;
import com.project.notification.service.NotificationService;

@Controller
@RequestMapping("/hr/attendance-approval-authorities")
@PreAuthorize("hasAuthority('ROLE_HR')")
public class AttendanceApprovalAuthorityController {

    private static final int PAGE_SIZE = 25;
    private static final int MAX_APPROVAL_LEVELS = 2;
    private static final String VIEW = "hr/attendance-approval-authorities";
    private static final String REDIRECT = "redirect:/hr/attendance-approval-authorities/";
    private static final String EMPLOYEES = """
            select employee_id, user_id, employee_code, full_name, recruitment_type
            from employee_master
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final NotificationService notifications;

    public AttendanceApprovalAuthorityController(NamedParameterJdbcTemplate jdbc, NotificationService notifications) {
        this.jdbc = jdbc;
        this.notifications = notifications;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "INTERNAL") String type,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") int page, Model model) {
        int pageNumber = Math.max(page, 0);
        String term = search.trim();
        String selectedType = switch (type.trim().toUpperCase(Locale.ROOT)) {
            case "MAHAIT" -> "MAHAIT";
            case "EXTERNAL" -> "EXTERNAL";
            default -> "INTERNAL";
        };
        var employees = jdbc.queryForList("""
                with page_employees as (
                    select employee_id, full_name, recruitment_type
                    from employee_master
                    where upper(trim(coalesce(status, ''))) = 'ACTIVE'
                      and upper(trim(recruitment_type)) = :type
                      and (strpos(lower(full_name), lower(:search)) > 0
                           or strpos(lower(coalesce(employee_code, '')), lower(:search)) > 0)
                    order by lower(full_name), employee_id
                    limit :limit offset :offset
                )
                select employee.*, approval.approver_names
                from page_employees employee
                left join lateral (
                    select string_agg(approver.name, ', ' order by authority.approval_level desc) as approver_names
                    from attendance_approval_authority authority
                    join users approver on approver.id = authority.approver_user_id
                    where authority.employee_id = employee.employee_id
                ) approval on true
                order by lower(employee.full_name), employee.employee_id
                """, Map.of("type", selectedType, "search", term,
                        "limit", PAGE_SIZE + 1, "offset", (long) pageNumber * PAGE_SIZE));
        model.addAttribute("selectedType", selectedType);
        model.addAttribute("employees", employees.stream().limit(PAGE_SIZE).toList());
        model.addAttribute("hasNext", employees.size() > PAGE_SIZE);
        model.addAttribute("page", pageNumber);
        model.addAttribute("search", term);
        return VIEW;
    }

    @GetMapping("/{employeeId}")
    public String edit(@PathVariable long employeeId, Model model) {
        var employee = employee(employeeId, false);
        model.addAttribute("employee", employee);
        var levels = jdbc.queryForList("""
                select approver_user_id
                from attendance_approval_authority
                where employee_id = :id order by approval_level desc
                """, Map.of("id", employeeId));
        model.addAttribute("levels", levels.isEmpty() ? List.of(Map.of()) : levels);
        model.addAttribute("maxApprovalLevels", MAX_APPROVAL_LEVELS);
        model.addAttribute("approvers", jdbc.queryForList("""
                select u.id, u.name, u.email, u.is_active as active
                from users u
                where u.id is distinct from (select user_id from employee_master where employee_id = :id)
                  and (u.is_active = true or exists (
                      select 1 from attendance_approval_authority a
                      where a.employee_id = :id and a.approver_user_id = u.id
                  ))
                order by lower(u.name), lower(u.email), u.id
                """, Map.of("id", employeeId)));
        return VIEW;
    }

    @PostMapping("/{employeeId}")
    @Transactional
    public String save(@PathVariable long employeeId,
            @RequestParam(name = "approverIds", required = false) List<Long> approverIds,
            RedirectAttributes redirect) {
        var employee = employee(employeeId, true);
        String target = REDIRECT + employeeId;
        if (approverIds == null || approverIds.isEmpty() || approverIds.stream().anyMatch(java.util.Objects::isNull)) {
            redirect.addFlashAttribute("errorMessage", "Select an approver for every level.");
            return target;
        }
        if (approverIds.size() > MAX_APPROVAL_LEVELS) {
            redirect.addFlashAttribute("errorMessage", "Attendance supports at most two approval levels.");
            return target;
        }
        if (new HashSet<>(approverIds).size() != approverIds.size()
                || approverIds.contains(employee.get("user_id"))) {
            redirect.addFlashAttribute("errorMessage", "Choose a different approver at each level. Employees cannot approve their own attendance.");
            return target;
        }
        var active = jdbc.query("""
                select id, coalesce(nullif(trim(name), ''), email, 'User ' || id) as display_name
                from users where is_active = true and id in (:ids)
                order by id for share
                """, Map.of("ids", approverIds), (rs, i) -> Map.entry(rs.getLong(1), rs.getString(2)));
        if (active.size() != approverIds.size()) {
            redirect.addFlashAttribute("errorMessage", "Select active user accounts for all approval levels.");
            return target;
        }

        var previous = jdbc.queryForList("""
                select approver_user_id from attendance_approval_authority
                where employee_id = :id order by approval_level desc
                """, Map.of("id", employeeId), Long.class);
        if (previous.equals(approverIds)) {
            redirect.addFlashAttribute("successMessage", "Attendance approval levels are unchanged.");
            return target;
        }
        Long managerId = null;
        if (approverIds.size() == 2) {
            var managers = jdbc.queryForList("""
                    select employee_id from employee_master
                    where user_id = :user and upper(trim(status)) = 'ACTIVE'
                    """, Map.of("user", approverIds.getFirst()), Long.class);
            if (managers.size() != 1) {
                redirect.addFlashAttribute("errorMessage", "The first reviewer must have one active employee record.");
                return target;
            }
            managerId = managers.getFirst();
        }
        jdbc.update("delete from attendance_approval_authority where employee_id = :id", Map.of("id", employeeId));
        var rows = new MapSqlParameterSource[approverIds.size()];
        for (int index = 0; index < approverIds.size(); index++) {
            int level = approverIds.size() - index;
            rows[index] = new MapSqlParameterSource()
                    .addValue("employeeId", employeeId)
                    .addValue("level", level)
                    .addValue("approverId", approverIds.get(index))
                    .addValue("stageName", Integer.toString(level));
        }
        jdbc.batchUpdate("""
                insert into attendance_approval_authority (employee_id, approval_level, approver_user_id, stage_name)
                values (:employeeId, :level, :approverId, :stageName)
                """, rows);
        int moved = reroutePending(employeeId, managerId, approverIds.getLast());
        if (employee.get("user_id") instanceof Number user) {
            var names = active.stream().collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
            String route = managerId == null ? "Final approver: " + names.get(approverIds.getLast())
                    : "Manager: " + names.get(approverIds.getFirst()) + ". Final approver: " + names.get(approverIds.getLast());
            notifications.createNotification(NotificationCreateRequest.builder()
                    .eventType("ATTENDANCE_AUTHORITY_CHANGED").title("Attendance approver changed")
                    .message("Your manual attendance approval route has changed. " + route + "."
                            + (moved > 0 ? " Pending corrections have been reassigned. No need to resubmit." : ""))
                    .referenceId(employeeId).module(NotificationModules.GENERIC)
                    .userIds(List.of(user.longValue())).actionRequired(false).build());
        }
        redirect.addFlashAttribute("successMessage", "Attendance approval levels saved. Pending corrections updated: " + moved);
        return target;
    }

    // Manual requests store employee IDs for the applicant and manager, but a user ID for the HOD.
    int reroutePending(long employeeId, Long managerId, long hodId) {
        return jdbc.update("""
                update manual_attendance_requests
                set hod_id = :hod,
                    manager_id = case when manager_status = 'APPROVED' and manager_id is not null
                                      then manager_id else :manager end,
                    manager_status = case when :single or (manager_status = 'APPROVED' and manager_id is not null)
                                          then 'APPROVED' else 'PENDING' end,
                    updated_at = current_timestamp
                where user_id = :employee and hod_status = 'PENDING'
                  and manager_status in ('PENDING', 'APPROVED')
                """, new MapSqlParameterSource("employee", employeeId).addValue("hod", hodId)
                .addValue("manager", managerId, java.sql.Types.BIGINT).addValue("single", managerId == null));
    }

    private Map<String, Object> employee(long id, boolean lock) {
        return jdbc.queryForList(EMPLOYEES + """
                where employee_id = :id and upper(trim(coalesce(status, ''))) = 'ACTIVE'
                """ + (lock ? " for update" : ""),
                Map.of("id", id)).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee not found."));
    }
}
