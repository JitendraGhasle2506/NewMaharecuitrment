package com.maharecruitment.gov.in.payroll.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.payroll.entity.BillGroup;
import com.maharecruitment.gov.in.payroll.entity.BillGroupAudit;
import com.maharecruitment.gov.in.payroll.entity.BillGroupMember;
import com.maharecruitment.gov.in.payroll.entity.BillType;
import com.maharecruitment.gov.in.payroll.repository.BillGroupAuditRepository;
import com.maharecruitment.gov.in.payroll.repository.BillGroupMemberRepository;
import com.maharecruitment.gov.in.payroll.repository.BillGroupRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollEmployeeRepository;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;

/**
 * Bill groups (Regular, Supplementary, Arrears, or any name HR chooses) and their employees with effective dates.
 * Every addition, removal and change is written to the audit trail.
 */
@Service
public class BillGroupService {

    private final BillGroupRepository groupRepository;
    private final BillGroupMemberRepository memberRepository;
    private final BillGroupAuditRepository auditRepository;
    private final PayrollEmployeeRepository employeeRepository;

    public BillGroupService(BillGroupRepository groupRepository, BillGroupMemberRepository memberRepository,
            BillGroupAuditRepository auditRepository, PayrollEmployeeRepository employeeRepository) {
        this.groupRepository = groupRepository;
        this.memberRepository = memberRepository;
        this.auditRepository = auditRepository;
        this.employeeRepository = employeeRepository;
    }

    /** A member row with the employee's name for display. */
    public record MemberView(BillGroupMember member, String employeeCode, String employeeName) {
    }

    /** Employees added and employees skipped with the reason for each. */
    public record AddResult(int added, List<String> skipped) {
    }

    @Transactional(readOnly = true)
    public List<BillGroup> groups() {
        return groupRepository.findAllByOrderByNameAsc();
    }

    @Transactional(readOnly = true)
    public List<BillGroup> activeGroups() {
        return groupRepository.findByActiveTrueOrderByNameAsc();
    }

    @Transactional(readOnly = true)
    public BillGroup require(Long id) {
        return groupRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Bill group not found"));
    }

    @Transactional(readOnly = true)
    public Map<Long, Long> currentMemberCounts() {
        Map<Long, Long> counts = new LinkedHashMap<>();
        for (BillGroup group : groupRepository.findAll()) {
            counts.put(group.getId(), memberRepository.countCurrent(group.getId(), LocalDate.now()));
        }
        return counts;
    }

    @Transactional
    public BillGroup save(Long id, String name, BillType type, String description, String actor) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Bill group name is required");
        }
        String clean = name.trim();
        groupRepository.findByNameIgnoreCase(clean).ifPresent(other -> {
            if (id == null || !other.getId().equals(id)) {
                throw new IllegalArgumentException("A bill group named '" + clean + "' already exists");
            }
        });
        BillGroup group;
        String action;
        String details;
        if (id == null) {
            group = new BillGroup();
            group.setCreatedBy(actor);
            action = "GROUP_CREATED";
            details = "Created as " + type.label() + " bill group";
        } else {
            group = require(id);
            action = "GROUP_UPDATED";
            details = "Name '" + group.getName() + "' -> '" + clean + "', type " + group.getBillType().label() + " -> "
                    + type.label();
        }
        group.setName(clean);
        group.setBillType(type);
        group.setDescription(blankToNull(description));
        group.setUpdatedBy(actor);
        group = groupRepository.save(group);
        audit(group, null, null, action, details, actor);
        return group;
    }

    @Transactional
    public BillGroup toggle(Long id, String actor) {
        BillGroup group = require(id);
        group.setActive(!group.isActive());
        group.setUpdatedBy(actor);
        groupRepository.save(group);
        audit(group, null, null, group.isActive() ? "GROUP_ACTIVATED" : "GROUP_DEACTIVATED", null, actor);
        return group;
    }

    @Transactional(readOnly = true)
    public List<MemberView> members(Long groupId) {
        List<BillGroupMember> rows = memberRepository.findByBillGroupIdAndActiveTrueOrderByEffectiveFromDescIdDesc(groupId);
        Map<Long, EmployeeEntity> employees = new LinkedHashMap<>();
        employeeRepository.findAllById(rows.stream().map(BillGroupMember::getEmployeeId).distinct().toList())
                .forEach(e -> employees.put(e.getEmployeeId(), e));
        List<MemberView> views = new ArrayList<>();
        for (BillGroupMember row : rows) {
            EmployeeEntity employee = employees.get(row.getEmployeeId());
            views.add(new MemberView(row, employee == null ? "" : employee.getEmployeeCode(),
                    employee == null ? "Employee #" + row.getEmployeeId() : employee.getFullName()));
        }
        return views;
    }

    @Transactional(readOnly = true)
    public List<BillGroupAudit> audit(Long groupId) {
        return auditRepository.findTop100ByBillGroupIdOrderByActedAtDescIdDesc(groupId);
    }

    /** MAHAIT employees HR may add to a group. */
    @Transactional(readOnly = true)
    public List<EmployeeEntity> eligibleEmployees() {
        return employeeRepository.findAllMahait().stream()
                .filter(e -> "ACTIVE".equalsIgnoreCase(e.getStatus()))
                .toList();
    }

    @Transactional
    public AddResult addMembers(Long groupId, List<Long> employeeIds, LocalDate from, LocalDate to, String remarks,
            String actor) {
        BillGroup group = require(groupId);
        if (!group.isActive()) {
            throw new IllegalStateException("Bill group '" + group.getName() + "' is inactive. Activate it first.");
        }
        if (employeeIds == null || employeeIds.isEmpty()) {
            throw new IllegalArgumentException("Select at least one employee");
        }
        if (from == null) {
            throw new IllegalArgumentException("Effective from date is required");
        }
        if (to != null && to.isBefore(from)) {
            throw new IllegalArgumentException("Effective to cannot be before effective from");
        }
        Map<Long, EmployeeEntity> eligible = new LinkedHashMap<>();
        employeeRepository.findAllMahait().forEach(e -> eligible.put(e.getEmployeeId(), e));
        int added = 0;
        List<String> skipped = new ArrayList<>();
        for (Long employeeId : employeeIds.stream().distinct().toList()) {
            EmployeeEntity employee = eligible.get(employeeId);
            if (employee == null) {
                skipped.add("Employee #" + employeeId + " is not a MAHAIT employee");
                continue;
            }
            String label = employee.getFullName() + " (" + employee.getEmployeeCode() + ")";
            BillGroupMember existing = memberRepository.findByBillGroupIdAndEmployeeIdAndActiveTrue(groupId, employeeId).stream()
                    .filter(m -> (m.getEffectiveTo() == null || !m.getEffectiveTo().isBefore(from))
                            && (to == null || !m.getEffectiveFrom().isAfter(to)))
                    .findFirst().orElse(null);
            if (existing != null) {
                skipped.add(label + " - overlapping membership in '" + group.getName() + "' from "
                        + existing.getEffectiveFrom()
                        + (existing.getEffectiveTo() == null ? " (no end date)" : " to " + existing.getEffectiveTo()));
                continue;
            }
            BillGroupMember member = new BillGroupMember();
            member.setBillGroup(group);
            member.setEmployeeId(employeeId);
            member.setEffectiveFrom(from);
            member.setEffectiveTo(to);
            member.setRemarks(blankToNull(remarks));
            member.setCreatedBy(actor);
            member.setUpdatedBy(actor);
            memberRepository.save(member);
            audit(group, employeeId, employee.getFullName(), "EMPLOYEE_ADDED",
                    "From " + from + (to == null ? "" : " to " + to) + (member.getRemarks() == null ? "" : ". " + member.getRemarks()),
                    actor);
            added++;
        }
        return new AddResult(added, skipped);
    }

    /** Employees that belong to the group today (open ended or ending later). */
    @Transactional(readOnly = true)
    public java.util.Set<Long> currentMemberIds(Long groupId) {
        LocalDate today = LocalDate.now();
        java.util.Set<Long> ids = new java.util.HashSet<>();
        for (BillGroupMember m : memberRepository.findByBillGroupIdAndActiveTrueOrderByEffectiveFromDescIdDesc(groupId)) {
            if (m.getEffectiveTo() == null || !m.getEffectiveTo().isBefore(today)) {
                ids.add(m.getEmployeeId());
            }
        }
        return ids;
    }

    public record SyncResult(int attached, int detached, List<String> skipped) {
    }

    /**
     * Checkbox save: among the listed employees, the checked ones are attached (from {@code attachFrom}) and the
     * unchecked ones that are members now are detached (from {@code detachFrom}).
     */
    @Transactional
    public SyncResult sync(Long groupId, java.util.Collection<Long> listed, java.util.Collection<Long> checked,
            LocalDate attachFrom, LocalDate detachFrom, String actor) {
        require(groupId);
        java.util.Set<Long> selected = new java.util.HashSet<>(checked == null ? List.of() : checked);
        java.util.Set<Long> now = currentMemberIds(groupId);
        List<Long> toAttach = new ArrayList<>();
        for (Long id : selected) {
            if (!now.contains(id)) {
                toAttach.add(id);
            }
        }
        int attached = 0;
        List<String> skipped = new ArrayList<>();
        if (!toAttach.isEmpty()) {
            AddResult result = addMembers(groupId, toAttach, attachFrom, null, null, actor);
            attached = result.added();
            skipped.addAll(result.skipped());
        }
        int detached = 0;
        for (BillGroupMember member : memberRepository.findByBillGroupIdAndActiveTrueOrderByEffectiveFromDescIdDesc(groupId)) {
            boolean current = member.getEffectiveTo() == null || !member.getEffectiveTo().isBefore(LocalDate.now());
            if (current && listed != null && listed.contains(member.getEmployeeId())
                    && !selected.contains(member.getEmployeeId())) {
                removeMember(groupId, member.getId(), detachFrom, actor);
                detached++;
            }
        }
        return new SyncResult(attached, detached, skipped);
    }

    /** The employee stops belonging to the group from {@code removeFrom}; earlier months keep the membership. */
    @Transactional
    public void removeMember(Long groupId, Long memberId, LocalDate removeFrom, String actor) {
        BillGroup group = require(groupId);
        BillGroupMember member = memberRepository.findById(memberId)
                .filter(m -> m.getBillGroup().getId().equals(groupId) && m.isActive())
                .orElseThrow(() -> new IllegalArgumentException("Group member not found"));
        LocalDate date = removeFrom == null ? LocalDate.now().withDayOfMonth(1) : removeFrom;
        String name = employeeRepository.findById(member.getEmployeeId()).map(EmployeeEntity::getFullName)
                .orElse("Employee #" + member.getEmployeeId());
        if (!date.isAfter(member.getEffectiveFrom())) {
            member.setActive(false); // never effective: drop the row entirely
        } else {
            member.setEffectiveTo(date.minusDays(1));
        }
        member.setUpdatedBy(actor);
        memberRepository.save(member);
        audit(group, member.getEmployeeId(), name, "EMPLOYEE_REMOVED", "Removed from " + date, actor);
    }

    /** Removes several members at once; returns how many were removed. */
    @Transactional
    public int removeMembers(Long groupId, java.util.Collection<Long> memberIds, LocalDate removeFrom, String actor) {
        int removed = 0;
        for (Long memberId : memberIds == null ? java.util.List.<Long>of() : memberIds) {
            removeMember(groupId, memberId, removeFrom, actor);
            removed++;
        }
        return removed;
    }

    /** Employee ids that belong to the group during the month. */
    @Transactional(readOnly = true)
    public List<Long> memberIdsForMonth(Long groupId, LocalDate monthStart, LocalDate monthEnd) {
        return memberRepository.findEffective(groupId, monthStart, monthEnd).stream()
                .map(BillGroupMember::getEmployeeId).distinct().toList();
    }

    private void audit(BillGroup group, Long employeeId, String employeeName, String action, String details, String actor) {
        BillGroupAudit entry = new BillGroupAudit();
        entry.setBillGroupId(group.getId());
        entry.setGroupName(group.getName());
        entry.setEmployeeId(employeeId);
        entry.setEmployeeName(employeeName);
        entry.setAction(action);
        entry.setDetails(details == null ? null : details.length() > 490 ? details.substring(0, 490) : details);
        entry.setActedBy(actor);
        auditRepository.save(entry);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
