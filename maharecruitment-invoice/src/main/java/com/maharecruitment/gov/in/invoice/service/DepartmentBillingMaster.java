package com.maharecruitment.gov.in.invoice.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DepartmentBillingMaster {
    private final NamedParameterJdbcTemplate jdbc;

    public List<Project> projects() {
        return jdbc.query("""
                select p.project_id, p.project_name, d.department_name, p.department_id
                from project_mst p join department_mst d on d.department_id = p.department_id
                where p.active_flag = 'Y' order by p.project_name, d.department_name, p.project_id
                """, (rs, row) -> new Project(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getLong(4)));
    }

    public List<Revision> revisions(Long projectId) {
        return jdbc.query("""
                select %s p.project_id, p.project_name, d.department_name, b.bill_name, b.billing_address,
                       b.tan, b.gstin, b.updated_by, b.updated_on
                from invoice_project_billing b
                join project_mst p on p.project_id = b.project_id and p.department_id = b.department_id
                join department_mst d on d.department_id = b.department_id
                where p.active_flag = 'Y' %s
                order by p.project_id, b.revision_id desc
                """.formatted(projectId == null ? "distinct on (p.project_id)" : "",
                        projectId == null ? "" : "and p.project_id = :id"),
                new MapSqlParameterSource("id", projectId),
                (rs, row) -> new Revision(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getString(5), rs.getString(6), rs.getString(7), rs.getString(8),
                        rs.getObject(9, LocalDateTime.class)));
    }

    public Optional<BillingDetails> findByCode(Long departmentId, String code) {
        if (departmentId == null || code == null || code.isBlank()) {
            return find(departmentId, null);
        }
        List<Long> ids = jdbc.queryForList("""
                select project_id from project_mst where department_id = :department and project_code = :code
                """, Map.of("department", departmentId, "code", code.strip()), Long.class);
        return find(departmentId, ids.size() == 1 ? ids.get(0) : null);
    }

    public Optional<BillingDetails> find(Long departmentId, Long projectId) {
        if (departmentId == null) {
            return Optional.empty();
        }
        if (projectId != null) {
            var saved = jdbc.query("""
                    select gstin, billing_address, bill_name, tan from invoice_project_billing
                    where department_id = :department and project_id = :project
                    order by revision_id desc limit 1
                    """, Map.of("department", departmentId, "project", projectId),
                    (rs, row) -> new BillingDetails(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4)));
            if (!saved.isEmpty()) {
                return Optional.of(saved.get(0));
            }
        }
        return jdbc.query("""
                select gstin, billing_address from invoice_department_billing_master where department_id = :id
                """, Map.of("id", departmentId),
                (rs, row) -> new BillingDetails(rs.getString(1), rs.getString(2), null, null)).stream().findFirst();
    }

    public boolean save(long projectId, BillingDetails details, String login) {
        return jdbc.update("""
                insert into invoice_project_billing (project_id, department_id, bill_name, billing_address, tan, gstin, updated_by)
                select project_id, department_id, :name, :address, :tan, :gstin, :login from project_mst
                where project_id = :id and active_flag = 'Y' and department_id is not null
                """, new MapSqlParameterSource("id", projectId).addValue("name", details.billName().strip())
                        .addValue("address", details.billingAddress().strip()).addValue("tan", normalize(details.tan()))
                        .addValue("gstin", normalize(details.gstin())).addValue("login", login)) == 1;
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.strip().toUpperCase(Locale.ROOT);
    }

    public record Project(long id, String name, String departmentName, long departmentId) { }
    public record BillingDetails(String gstin, String billingAddress, String billName, String tan) { }
    public record Revision(long projectId, String projectName, String departmentName, String billName,
            String billingAddress, String tan, String gstin, String updatedBy, LocalDateTime updatedOn) { }
}
