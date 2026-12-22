package com.maharecruitment.gov.in.web.controller.hr;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.web.service.AttendanceAuthorityService;

@Controller
@RequestMapping("/hr/attendance-approval-authorities")
@PreAuthorize("hasAuthority('ROLE_HR')")
public class AttendanceApprovalAuthorityController {

    private static final int PAGE_SIZE = 25;
    private static final int MAX_APPROVAL_LEVELS = AttendanceAuthorityService.MAX_APPROVAL_LEVELS;
    private static final String VIEW = "hr/attendance-approval-authorities";
    private static final String REDIRECT = "redirect:/hr/attendance-approval-authorities/";
    private static final String EMPLOYEES = """
            select employee_id, user_id, employee_code, full_name, recruitment_type
            from employee_master
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final AttendanceAuthorityService attendance;

    public AttendanceApprovalAuthorityController(NamedParameterJdbcTemplate jdbc, AttendanceAuthorityService attendance) {
        this.jdbc = jdbc;
        this.attendance = attendance;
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
        var employee = employee(employeeId);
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
    public String save(@PathVariable long employeeId,
            @RequestParam(name = "approverIds", required = false) List<Long> approverIds,
            RedirectAttributes redirect) {
        try {
            int moved = attendance.save(employeeId, approverIds);
            redirect.addFlashAttribute("successMessage", moved < 0 ? "Attendance approval levels are unchanged."
                    : "Attendance approval levels saved. Pending corrections updated: " + moved);
        } catch (IllegalArgumentException ex) {
            redirect.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return REDIRECT + employeeId;
    }

    private Map<String, Object> employee(long id) {
        return jdbc.queryForList(EMPLOYEES + """
                where employee_id = :id and upper(trim(coalesce(status, ''))) = 'ACTIVE'
                """,
                Map.of("id", id)).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee not found."));
    }
}
