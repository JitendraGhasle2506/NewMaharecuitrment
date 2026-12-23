package com.maharecruitment.gov.in.invoice.proforma;

import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceGenerationFilter;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceView;

@Repository
public class ProformaInvoiceRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public ProformaInvoiceRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Next number of the calendar year; the row lock held until commit keeps numbers unique and gap-free. */
    public int nextSequence(int year) {
        Integer next = jdbc.queryForObject("""
                insert into proforma_invoice_sequence (pi_year, last_sequence) values (:year, 1)
                on conflict (pi_year) do update set last_sequence = proforma_invoice_sequence.last_sequence + 1
                returning last_sequence
                """, Map.of("year", year), Integer.class);
        return next == null ? 1 : next;
    }

    public Optional<Long> findIdByToken(String token) {
        return jdbc.query("select id from employee_proforma_invoice where generation_token = :token",
                Map.of("token", token), (rs, row) -> rs.getLong("id")).stream().findFirst();
    }

    public long insert(String token, TaxInvoiceGenerationFilter filter,
            TaxInvoiceView invoice, int year, int sequence, String actor, String snapshot) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("token", token).addValue("piNumber", invoice.getTiNumber())
                .addValue("year", year).addValue("sequence", sequence)
                .addValue("departmentId", filter.getDepartmentId())
                .addValue("subDepartmentId", filter.getSubDepartmentId())
                .addValue("projectId", filter.getProjectId())
                .addValue("periodStart", filter.getStartDate()).addValue("periodEnd", filter.getEndDate())
                .addValue("piDate", invoice.getTiDate())
                .addValue("projectName", invoice.getProjectName()).addValue("billedTo", invoice.getBilledTo())
                .addValue("totalAmount", invoice.getTotalAmount())
                .addValue("status", ProformaStatus.PENDING_REVIEW.name())
                .addValue("actor", actor).addValue("snapshot", snapshot);
        Long id = jdbc.queryForObject("""
                insert into employee_proforma_invoice (generation_token, pi_number, pi_year, pi_sequence,
                    department_id, sub_department_id, project_id, period_start, period_end, pi_date, project_name,
                    billed_to, total_amount, status, generated_by, generated_on, last_action_on, invoice_snapshot)
                values (:token, :piNumber, :year, :sequence, :departmentId, :subDepartmentId, :projectId,
                    :periodStart, :periodEnd, :piDate, :projectName, :billedTo, :totalAmount, :status, :actor,
                    current_timestamp, current_timestamp, :snapshot)
                returning id
                """, params, Long.class);
        return id == null ? 0 : id;
    }

    public Optional<ProformaInvoiceRecord> findById(long id) {
        return findById(id, false);
    }

    public Optional<ProformaInvoiceRecord> lockById(long id) {
        return findById(id, true);
    }

    private Optional<ProformaInvoiceRecord> findById(long id, boolean lock) {
        String query = """
                select p.id, p.pi_number, p.status, p.generated_by, p.total_amount, p.last_remark,
                       p.invoice_snapshot, p.tax_invoice_id, (t.deleted_on is not null or t.status = 'CANCELLED') as tax_invoice_inactive
                from employee_proforma_invoice p
                left join employee_tax_invoice t on t.id = p.tax_invoice_id
                where p.id = :id
                """;
        return jdbc.query(query + (lock ? " for update of p" : ""), Map.of("id", id),
                (rs, row) -> new ProformaInvoiceRecord(rs.getLong("id"), rs.getString("pi_number"),
                        ProformaStatus.valueOf(rs.getString("status")), rs.getString("generated_by"),
                        rs.getBigDecimal("total_amount"), rs.getString("last_remark"), rs.getString("invoice_snapshot"),
                        (Long) rs.getObject("tax_invoice_id"), rs.getBoolean("tax_invoice_inactive")))
                .stream().findFirst();
    }

    public List<ApprovedProformaOption> findAvailableForTaxInvoice(String owner) {
        return jdbc.query("""
                select p.id, p.pi_number, p.project_name, p.billed_to
                from employee_proforma_invoice p
                left join employee_tax_invoice t on t.id = p.tax_invoice_id
                where p.status = :approved and (p.tax_invoice_id is null or t.deleted_on is not null or t.status = 'CANCELLED')
                  and (cast(:owner as varchar) is null or lower(p.generated_by) = lower(:owner))
                order by p.pi_date desc, p.id desc
                """, new MapSqlParameterSource("approved", ProformaStatus.APPROVED.name()).addValue("owner", owner),
                (rs, row) -> new ApprovedProformaOption(rs.getLong("id"), rs.getString("pi_number"),
                        rs.getString("project_name"), rs.getString("billed_to")));
    }

    public record ApprovedProformaOption(long id, String number, String projectName, String billedTo) { }

    /** The department, project and period the proforma invoice was generated for. */
    public Optional<TaxInvoiceGenerationFilter> findSelection(long id) {
        return jdbc.query("""
                select department_id, sub_department_id, project_id, period_start, period_end
                from employee_proforma_invoice where id = :id
                """, Map.of("id", id), (rs, row) -> {
            TaxInvoiceGenerationFilter filter = new TaxInvoiceGenerationFilter();
            filter.setDepartmentId(rs.getLong("department_id"));
            filter.setSubDepartmentId((Long) rs.getObject("sub_department_id"));
            filter.setProjectId(rs.getLong("project_id"));
            filter.setStartDate(rs.getDate("period_start").toLocalDate());
            filter.setEndDate(rs.getDate("period_end").toLocalDate());
            return filter;
        }).stream().findFirst();
    }

    /** Links a tax invoice to an approved proforma when there is no active tax invoice. */
    public boolean linkTaxInvoice(long id, long taxInvoiceId) {
        return jdbc.update("""
                update employee_proforma_invoice set tax_invoice_id = :ti, last_action_on = current_timestamp
                where id = :id and status = :approved
                  and (tax_invoice_id is null or exists (
                      select 1 from employee_tax_invoice previous
                      where previous.id = employee_proforma_invoice.tax_invoice_id
                        and (previous.deleted_on is not null or previous.status = 'CANCELLED')
                  ))
                """, new MapSqlParameterSource().addValue("id", id).addValue("ti", taxInvoiceId)
                .addValue("approved", ProformaStatus.APPROVED.name())) == 1;
    }

    /** Moves the invoice only if it is still in the expected status, so two users cannot act on it twice. */
    public boolean transition(long id, ProformaStatus from, ProformaStatus to, String remark) {
        return jdbc.update("""
                update employee_proforma_invoice set status = :to, last_remark = :remark,
                    last_action_on = current_timestamp
                where id = :id and status = :from
                """, new MapSqlParameterSource().addValue("id", id).addValue("from", from.name())
                .addValue("to", to.name()).addValue("remark", remark)) == 1;
    }

    /** Resubmission also stores the corrected document. */
    public boolean resubmit(long id, TaxInvoiceView invoice, String snapshot) {
        return jdbc.update("""
                update employee_proforma_invoice set status = :to, last_remark = null, pi_date = :piDate,
                    billed_to = :billedTo, total_amount = :total, invoice_snapshot = :snapshot,
                    last_action_on = current_timestamp
                where id = :id and status = :from
                """, new MapSqlParameterSource().addValue("id", id)
                .addValue("from", ProformaStatus.RETURNED.name())
                .addValue("to", ProformaStatus.PENDING_REVIEW.name())
                .addValue("piDate", invoice.getTiDate()).addValue("billedTo", invoice.getBilledTo())
                .addValue("total", invoice.getTotalAmount()).addValue("snapshot", snapshot)) == 1;
    }

    public void addAction(long id, String action, ProformaStatus toStatus, String actor, int level, String remark) {
        jdbc.update("""
                insert into employee_proforma_invoice_action (proforma_invoice_id, action, to_status, actor,
                    actor_level, remark, acted_on)
                values (:id, :action, :toStatus, :actor, :level, :remark, current_timestamp)
                """, new MapSqlParameterSource().addValue("id", id).addValue("action", action)
                .addValue("toStatus", toStatus.name()).addValue("actor", actor).addValue("level", level)
                .addValue("remark", remark));
    }

    public List<ProformaActionView> history(long id) {
        return jdbc.query("""
                select action, to_status, actor, actor_level, remark, acted_on
                from employee_proforma_invoice_action where proforma_invoice_id = :id order by id desc
                """, Map.of("id", id), (rs, row) -> {
            Timestamp at = rs.getTimestamp("acted_on");
            return new ProformaActionView(rs.getString("action"), rs.getString("actor"),
                    (Integer) rs.getObject("actor_level"), rs.getString("remark"),
                    at == null ? null : at.toLocalDateTime(), ProformaStatus.valueOf(rs.getString("to_status")));
        });
    }

    private static final String FILTER = """
            where (cast(:generatedBy as varchar) is null or lower(generated_by) = lower(:generatedBy))
              and (cast(:status as varchar) is null or status = :status)
              and (cast(:fromDate as date) is null or pi_date >= cast(:fromDate as date))
              and (cast(:toDate as date) is null or pi_date <= cast(:toDate as date))
              and (cast(:search as varchar) is null or lower(pi_number) like :search or lower(project_name) like :search
                   or lower(billed_to) like :search or lower(generated_by) like :search)
            """;

    private static MapSqlParameterSource filterParams(String generatedBy, ProformaInvoiceFilter filter) {
        String search = filter.search() == null ? null
                : "%" + filter.search().toLowerCase(java.util.Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%")
                        .replace("_", "\\_") + "%";
        return new MapSqlParameterSource().addValue("generatedBy", generatedBy)
                .addValue("status", filter.status() == null ? null : filter.status().name())
                .addValue("fromDate", filter.fromDate() == null ? null : java.sql.Date.valueOf(filter.fromDate()))
                .addValue("toDate", filter.toDate() == null ? null : java.sql.Date.valueOf(filter.toDate()))
                .addValue("search", search);
    }

    public long count(String generatedBy, ProformaInvoiceFilter filter) {
        Long total = jdbc.queryForObject("select count(*) from employee_proforma_invoice " + FILTER,
                filterParams(generatedBy, filter), Long.class);
        return total == null ? 0 : total;
    }

    /** Most recently touched first; a generator passes their login so only their own invoices are listed. */
    public List<ProformaInvoiceListItem> list(String generatedBy, ProformaInvoiceFilter filter, int limit, int offset) {
        return jdbc.query("""
                select id, pi_number, pi_date, project_name, billed_to, period_start, period_end, total_amount,
                       status, generated_by, generated_on, last_remark
                from employee_proforma_invoice
                """ + FILTER + """
                order by last_action_on desc, id desc
                limit :limit offset :offset
                """, filterParams(generatedBy, filter).addValue("limit", limit).addValue("offset", offset),
                (rs, row) -> {
                    Timestamp on = rs.getTimestamp("generated_on");
                    return new ProformaInvoiceListItem(rs.getLong("id"), rs.getString("pi_number"),
                            rs.getDate("pi_date") == null ? null : rs.getDate("pi_date").toLocalDate(),
                            rs.getString("project_name"), rs.getString("billed_to"),
                            rs.getDate("period_start").toLocalDate(), rs.getDate("period_end").toLocalDate(),
                            rs.getBigDecimal("total_amount"), ProformaStatus.valueOf(rs.getString("status")),
                            rs.getString("generated_by"), on == null ? null : on.toLocalDateTime(),
                            rs.getString("last_remark"));
                });
    }

}
