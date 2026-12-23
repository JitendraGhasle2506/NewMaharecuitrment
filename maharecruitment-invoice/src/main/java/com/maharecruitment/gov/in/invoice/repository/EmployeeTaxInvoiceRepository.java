package com.maharecruitment.gov.in.invoice.repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import com.maharecruitment.gov.in.invoice.dto.EmployeeTaxInvoiceListItem;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceGenerationFilter;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceLineItemView;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceView;
import com.maharecruitment.gov.in.invoice.proforma.ProformaActionView;
import com.maharecruitment.gov.in.invoice.proforma.ProformaStatus;

@Repository
public class EmployeeTaxInvoiceRepository {
    private final NamedParameterJdbcTemplate jdbc;

    public EmployeeTaxInvoiceRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Long> findIdByGenerationToken(String token) {
        return jdbc.query("select id from employee_tax_invoice where generation_token = :token",
                Map.of("token", token), (rs, row) -> rs.getLong("id")).stream().findFirst();
    }

    public long save(String token, TaxInvoiceGenerationFilter filter, TaxInvoiceView invoice, String snapshot) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("token", token)
                .addValue("departmentId", filter.getDepartmentId())
                .addValue("subDepartmentId", filter.getSubDepartmentId())
                .addValue("projectId", filter.getProjectId())
                .addValue("periodStart", filter.getStartDate())
                .addValue("periodEnd", filter.getEndDate())
                .addValue("tiNumber", invoice.getTiNumber())
                .addValue("tiDate", invoice.getTiDate())
                .addValue("requestId", invoice.getRequestId())
                .addValue("projectName", invoice.getProjectName())
                .addValue("billedTo", invoice.getBilledTo())
                .addValue("totalAmount", invoice.getTotalAmount())
                .addValue("generatedOn", invoice.getGeneratedOn())
                .addValue("generatedBy", invoice.getGeneratedByLoginId())
                .addValue("snapshot", snapshot);
        // A retried or concurrent submission of the same preview returns the first saved invoice.
        List<Long> inserted = jdbc.query("""
                insert into employee_tax_invoice (generation_token, department_id, sub_department_id, project_id,
                    period_start, period_end, ti_number, ti_date, request_id, project_name, billed_to,
                    total_amount, generated_on, generated_by, invoice_snapshot, status)
                values (:token, :departmentId, :subDepartmentId, :projectId, :periodStart, :periodEnd,
                    :tiNumber, :tiDate, :requestId, :projectName, :billedTo, :totalAmount,
                    :generatedOn, :generatedBy, :snapshot, 'PENDING_REVIEW')
                on conflict (generation_token) do nothing
                returning id
                """, params, (rs, row) -> rs.getLong("id"));
        if (inserted.isEmpty()) {
            return findIdByGenerationToken(token).orElseThrow();
        }
        long invoiceId = inserted.getFirst();
        saveLines(invoiceId, invoice.getLineItems());
        return invoiceId;
    }

    private void saveLines(long invoiceId, List<TaxInvoiceLineItemView> lineItems) {
        MapSqlParameterSource[] rows = lineItems.stream().map(line -> new MapSqlParameterSource()
                .addValue("invoiceId", invoiceId)
                .addValue("lineNumber", line.getLineNumber())
                .addValue("employeeId", line.getEmployeeId())
                .addValue("employeeCode", line.getEmployeeCode())
                .addValue("employeeName", line.getEmployeeName())
                .addValue("designationName", line.getDesignationName())
                .addValue("levelCode", line.getLevelCode())
                .addValue("billedFrom", line.getBilledFrom())
                .addValue("billedTo", line.getBilledTo())
                .addValue("ratePerMonth", line.getRatePerMonth())
                .addValue("amount", line.getTotalAmount()))
                .toArray(MapSqlParameterSource[]::new);
        jdbc.batchUpdate("""
                insert into employee_tax_invoice_line (employee_tax_invoice_id, line_number, employee_id,
                    employee_code, employee_name, designation_name, level_code, billed_from, billed_to,
                    rate_per_month, amount)
                values (:invoiceId, :lineNumber, :employeeId, :employeeCode, :employeeName, :designationName,
                    :levelCode, :billedFrom, :billedTo, :ratePerMonth, :amount)
                """, rows);
    }

    /** Invoice lines of these employees whose billed days overlap the given range. */
    public List<InvoicedEmployee> findInvoicedEmployees(Collection<Long> employeeIds, LocalDate from, LocalDate to) {
        if (employeeIds.isEmpty()) {
            return List.of();
        }
        return jdbc.query("""
                select line.employee_id, coalesce(invoice.ti_number, 'a pending tax invoice') as ti_number,
                       line.billed_from, line.billed_to
                from employee_tax_invoice_line line
                join employee_tax_invoice invoice on invoice.id = line.employee_tax_invoice_id
                where invoice.deleted_on is null and invoice.status <> 'CANCELLED'
                  and line.employee_id in (:employeeIds) and line.billed_from <= :to and line.billed_to >= :from
                order by line.billed_from, invoice.id
                """, new MapSqlParameterSource("employeeIds", employeeIds).addValue("from", from).addValue("to", to),
                (rs, row) -> new InvoicedEmployee(rs.getLong("employee_id"), rs.getString("ti_number"),
                        rs.getDate("billed_from").toLocalDate(), rs.getDate("billed_to").toLocalDate()));
    }

    public List<String> overlappingProformas(Long projectId, LocalDate from, LocalDate to) {
        return jdbc.queryForList("""
                select invoice_snapshot from employee_proforma_invoice
                where project_id = :project and status <> 'CANCELLED'
                  and period_start <= :to and period_end >= :from
                """, new MapSqlParameterSource("project", projectId).addValue("from", from).addValue("to", to),
                String.class);
    }

    /** Serialises invoice generation per employee until the surrounding transaction ends. */
    public void lockEmployeesForInvoicing(Collection<Long> employeeIds) {
        employeeIds.stream().distinct().sorted().forEach(employeeId -> jdbc.query(
                "select pg_advisory_xact_lock(hashtextextended('employee_tax_invoice_line:' || :employeeId, 0))",
                Map.of("employeeId", employeeId), rs -> null));
    }

    public record InvoicedEmployee(long employeeId, String tiNumber, LocalDate billedFrom, LocalDate billedTo) { }

    public Optional<String> findSnapshotById(long id) {
        return jdbc.query("select invoice_snapshot from employee_tax_invoice where id = :id and deleted_on is null",
                Map.of("id", id), (rs, row) -> rs.getString("invoice_snapshot")).stream().findFirst();
    }

    public Page<EmployeeTaxInvoiceListItem> findAll(String search, Long departmentId, Integer month, Integer year,
            Pageable pageable) {
        return findAll(search, departmentId, month, year, null, null, pageable);
    }

    /** Workflow state of one invoice, or empty when it does not exist. */
    public Optional<WorkflowRecord> findWorkflow(long id) {
        return jdbc.query("""
                select t.status, t.generated_by, t.last_remark, p.pi_number
                from employee_tax_invoice t
                left join employee_proforma_invoice p on p.tax_invoice_id = t.id
                where t.id = :id and t.deleted_on is null
                """,
                Map.of("id", id), (rs, row) -> new WorkflowRecord(id, ProformaStatus.valueOf(rs.getString("status")),
                        rs.getString("generated_by"), rs.getString("last_remark"), rs.getString("pi_number")))
                .stream().findFirst();
    }

    public record WorkflowRecord(long id, ProformaStatus status, String generatedBy, String lastRemark,
            String proformaNumber) {
        public WorkflowRecord(long id, ProformaStatus status, String generatedBy, String lastRemark) {
            this(id, status, generatedBy, lastRemark, null);
        }
    }

    /** Moves the invoice only if it is still in the expected status; false means someone else acted first. */
    public boolean transition(long id, ProformaStatus from, ProformaStatus to, String remark) {
        return jdbc.update("""
                update employee_tax_invoice set status = :to, last_remark = :remark
                where id = :id and status = :from and deleted_on is null
                """, new MapSqlParameterSource().addValue("id", id).addValue("from", from.name())
                .addValue("to", to.name()).addValue("remark", remark)) == 1;
    }

    public boolean assignNumber(long id, String number, String snapshot) {
        return jdbc.update("""
                update employee_tax_invoice
                set ti_number = :number, invoice_snapshot = :snapshot
                where id = :id and status = 'APPROVED' and ti_number is null and deleted_on is null
                """, Map.of("id", id, "number", number, "snapshot", snapshot)) == 1;
    }

    public void addAction(long id, String action, ProformaStatus toStatus, String actor, Integer level,
            String remark) {
        jdbc.update("""
                insert into employee_tax_invoice_action (employee_tax_invoice_id, action, to_status, actor,
                    actor_level, remark)
                values (:id, :action, :toStatus, :actor, :level, :remark)
                """, new MapSqlParameterSource().addValue("id", id).addValue("action", action)
                .addValue("toStatus", toStatus.name()).addValue("actor", actor).addValue("level", level)
                .addValue("remark", remark));
    }

    public List<ProformaActionView> history(long id) {
        return jdbc.query("""
                select action, to_status, actor, actor_level, remark, acted_on
                from employee_tax_invoice_action where employee_tax_invoice_id = :id order by id desc
                """, Map.of("id", id), (rs, row) -> {
            java.sql.Timestamp at = rs.getTimestamp("acted_on");
            return new ProformaActionView(rs.getString("action"), rs.getString("actor"),
                    (Integer) rs.getObject("actor_level"), rs.getString("remark"),
                    at == null ? null : at.toLocalDateTime(), ProformaStatus.valueOf(rs.getString("to_status")));
        });
    }

    /** The deletion log, newest first. */
    public Page<DeletedInvoice> findDeleted(Pageable pageable) {
        Long count = jdbc.queryForObject("select count(*) from employee_tax_invoice where deleted_on is not null",
                Map.of(), Long.class);
        List<DeletedInvoice> rows = jdbc.query("""
                select id, ti_number, project_name, billed_to, total_amount, generated_by, deleted_on, deleted_by,
                    delete_reason from employee_tax_invoice where deleted_on is not null
                order by deleted_on desc, id desc limit :limit offset :offset
                """, new MapSqlParameterSource("limit", pageable.getPageSize()).addValue("offset", pageable.getOffset()),
                (rs, row) -> new DeletedInvoice(rs.getLong("id"), rs.getString("ti_number"),
                        rs.getString("project_name"), rs.getString("billed_to"), rs.getBigDecimal("total_amount"),
                        rs.getString("generated_by"), rs.getTimestamp("deleted_on").toLocalDateTime(),
                        rs.getString("deleted_by"), rs.getString("delete_reason")));
        return new PageImpl<>(rows, pageable, count == null ? 0 : count);
    }

    public record DeletedInvoice(long id, String tiNumber, String projectName, String billedTo,
            java.math.BigDecimal totalAmount, String generatedBy, java.time.LocalDateTime deletedOn, String deletedBy,
            String reason) { }

    public long countByStatus(ProformaStatus status) {
        Long count = jdbc.queryForObject("select count(*) from employee_tax_invoice where status = :status and deleted_on is null",
                Map.of("status", status.name()), Long.class);
        return count == null ? 0 : count;
    }

    public Page<EmployeeTaxInvoiceListItem> findAll(String search, Long departmentId, Integer month, Integer year,
            ProformaStatus status, String generatedBy, Pageable pageable) {
        List<String> conditions = new ArrayList<>();
        conditions.add("deleted_on is null");
        if (status != null) {
            conditions.add("status = :status");
        }
        if (generatedBy != null) {
            conditions.add("generated_by = :generatedBy");
        }
        if (!search.isBlank()) {
            conditions.add("""
                    (lower(ti_number) like :search or lower(request_id) like :search
                        or lower(project_name) like :search or lower(billed_to) like :search)""");
        }
        if (departmentId != null) {
            conditions.add("department_id = :departmentId");
        }
        // Month and year filter on the date the invoice was generated, not the billing period.
        if (month != null) {
            conditions.add("extract(month from generated_on) = :month");
        }
        if (year != null) {
            conditions.add("extract(year from generated_on) = :year");
        }
        String where = conditions.isEmpty() ? "" : " where " + String.join(" and ", conditions) + " ";
        String escapedSearch = search.toLowerCase(java.util.Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        MapSqlParameterSource params = new MapSqlParameterSource("search", "%" + escapedSearch + "%")
                .addValue("status", status == null ? null : status.name()).addValue("generatedBy", generatedBy)
                .addValue("departmentId", departmentId).addValue("month", month).addValue("year", year)
                .addValue("limit", pageable.getPageSize()).addValue("offset", pageable.getOffset());
        Long count = jdbc.queryForObject("select count(*) from employee_tax_invoice" + where, params, Long.class);
        // List only summary columns; large employee snapshots are loaded only when opening an invoice.
        List<EmployeeTaxInvoiceListItem> rows = jdbc.query("""
                select id, ti_number, ti_date, request_id, project_name, billed_to, period_start, period_end,
                    total_amount, generated_on, status, generated_by,
                    (select p.pi_number from employee_proforma_invoice p where p.tax_invoice_id = t.id)
                        as proforma_number
                from employee_tax_invoice t
                """ + where + " order by generated_on desc, id desc limit :limit offset :offset", params,
                (rs, row) -> new EmployeeTaxInvoiceListItem(rs.getLong("id"), rs.getString("ti_number"),
                        rs.getDate("ti_date").toLocalDate(), rs.getString("request_id"), rs.getString("project_name"),
                        rs.getString("billed_to"), rs.getDate("period_start").toLocalDate(),
                        rs.getDate("period_end").toLocalDate(), rs.getBigDecimal("total_amount"),
                        rs.getTimestamp("generated_on").toLocalDateTime(),
                        ProformaStatus.valueOf(rs.getString("status")), rs.getString("generated_by"),
                        rs.getString("proforma_number")));
        return new PageImpl<>(rows, pageable, count == null ? 0 : count);
    }
}
