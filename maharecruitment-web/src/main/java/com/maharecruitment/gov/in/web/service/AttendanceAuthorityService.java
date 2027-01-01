package com.maharecruitment.gov.in.web.service;

import java.util.HashSet;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.project.notification.dto.NotificationCreateRequest;
import com.project.notification.service.NotificationModules;
import com.project.notification.service.NotificationService;

@Service
public class AttendanceAuthorityService {
    public static final int MAX_APPROVAL_LEVELS = 2;

    private final NamedParameterJdbcTemplate jdbc;
    private final NotificationService notifications;

    public AttendanceAuthorityService(NamedParameterJdbcTemplate jdbc, NotificationService notifications) {
        this.jdbc = jdbc;
        this.notifications = notifications;
    }

    public List<Map<String, Object>> activeApprovers() {
        return jdbc.queryForList("""
                select u.id, u.name, u.email, reviewer.employee_id as reviewer_id
                from users u left join (
                    select user_id, min(employee_id) as employee_id from employee_master
                    where upper(trim(status)) = 'ACTIVE'
                    group by user_id having count(*) = 1
                ) reviewer on reviewer.user_id = u.id
                where u.is_active = true order by lower(u.name), lower(u.email), u.id
                """, Map.of());
    }

    /**
     * Current attendance approval route per employee, Level 1 (final approver) first.
     * Each entry is a display string such as "Level 1: Name".
     */
    public Map<Long, List<String>> currentRoutes() {
        Map<Long, List<String>> routes = new java.util.HashMap<>();
        jdbc.query("""
                select a.employee_id, a.approval_level,
                       coalesce(nullif(trim(u.name), ''), u.email, 'User ' || u.id) as display_name
                from attendance_approval_authority a join users u on u.id = a.approver_user_id
                order by a.employee_id, a.approval_level
                """, Map.of(), rs -> {
            routes.computeIfAbsent(rs.getLong(1), k -> new java.util.ArrayList<>())
                    .add("Level " + rs.getInt(2) + ": " + rs.getString(3));
        });
        return routes;
    }

    @Transactional
    public void replaceRoute(List<Long> employees, long finalId, Long reviewerEmployeeId) {
        List<Long> route = List.of(finalId);
        if (reviewerEmployeeId != null) {
            var reviewers = jdbc.queryForList("""
                    select user_id from employee_master
                    where employee_id = :id and upper(trim(status)) = 'ACTIVE' and user_id is not null
                    """, Map.of("id", reviewerEmployeeId), Long.class);
            if (reviewers.isEmpty()) {
                throw new IllegalArgumentException("Level 2 requires an active employee with a linked user account.");
            }
            // Attendance routes are stored in review order, with Level 1 last.
            route = List.of(reviewers.getFirst(), finalId);
        }
        for (long id : employees.stream().distinct().sorted().toList()) {
            apply(id, lockEmployee(id), route);
        }
    }

    @Transactional
    public void changeFinalApprover(List<Long> employees, long finalId) {
        for (long id : employees.stream().distinct().sorted().toList()) {
            var employee = lockEmployee(id);
            var reviewers = jdbc.queryForList("""
                    select approver_user_id from attendance_approval_authority
                    where employee_id = :id and approval_level > 1 order by approval_level desc
                    """, Map.of("id", id), Long.class);
            if (reviewers.contains(finalId)) {
                throw new IllegalArgumentException("The final attendance approver is already the first reviewer for employee "
                        + employee.get("employee_code") + ". Choose a different approver.");
            }
            var route = new java.util.ArrayList<>(reviewers);
            route.add(finalId);
            apply(id, employee, route);
        }
    }

    private Map<String, Object> lockEmployee(long id) {
        return jdbc.queryForList("""
                select employee_code, user_id from employee_master
                where employee_id = :id and upper(trim(status)) = 'ACTIVE' for update
                """, Map.of("id", id)).stream().findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Active employee not found."));
    }

    @Transactional
    public int save(long employeeId, List<Long> approverIds) {
        return apply(employeeId, lockEmployee(employeeId), approverIds);
    }

    private int apply(long employeeId, Map<String, Object> employee, List<Long> approverIds) {
        if (approverIds == null || approverIds.isEmpty() || approverIds.stream().anyMatch(java.util.Objects::isNull)) {
            throw new IllegalArgumentException("Select an approver for every level.");
        }
        if (approverIds.size() > MAX_APPROVAL_LEVELS) {
            throw new IllegalArgumentException("Attendance supports at most two approval levels.");
        }
        if (new HashSet<>(approverIds).size() != approverIds.size()
                || approverIds.contains(employee.get("user_id"))) {
            throw new IllegalArgumentException("Choose a different approver at each level. Employees cannot approve their own attendance.");
        }
        var active = jdbc.query("""
                select id, coalesce(nullif(trim(name), ''), email, 'User ' || id) as display_name
                from users where is_active = true and id in (:ids)
                order by id for share
                """, Map.of("ids", approverIds), (rs, i) -> Map.entry(rs.getLong(1), rs.getString(2)));
        if (active.size() != approverIds.size()) {
            throw new IllegalArgumentException("Select active user accounts for all approval levels.");
        }

        var previous = jdbc.queryForList("""
                select approver_user_id from attendance_approval_authority
                where employee_id = :id order by approval_level desc
                """, Map.of("id", employeeId), Long.class);
        if (previous.equals(approverIds)) {
            return -1;
        }
        Long managerId = null;
        if (approverIds.size() == 2) {
            var managers = jdbc.queryForList("""
                    select employee_id from employee_master
                    where user_id = :user and upper(trim(status)) = 'ACTIVE'
                    """, Map.of("user", approverIds.getFirst()), Long.class);
            if (managers.size() != 1) {
                throw new IllegalArgumentException("The first reviewer must have one active employee record.");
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
        return moved;
    }

    // Manual requests store employee IDs for the applicant and manager, but a user ID for the HOD.
    private int reroutePending(long employeeId, Long managerId, long hodId) {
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

}
