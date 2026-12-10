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

    public List<SavedBilling> listSaved() {
        return jdbc.query("""
                select b.department_id, d.department_name, b.gstin, b.billing_address, b.updated_by, b.updated_on
                from invoice_department_billing_master b
                join department_mst d on d.department_id = b.department_id
                order by d.department_name, b.department_id
                """, (rs, row) -> new SavedBilling(rs.getLong("department_id"), rs.getString("department_name"),
                        rs.getString("gstin"), rs.getString("billing_address"), rs.getString("updated_by"),
                        rs.getObject("updated_on", LocalDateTime.class)));
    }

    public List<BillingChange> history(Long departmentId) {
        if (departmentId == null) {
            return List.of();
        }
        return jdbc.query("""
                select action, old_gstin, old_billing_address, new_gstin, new_billing_address, changed_by, changed_on
                from invoice_department_billing_history
                where department_id = :departmentId
                order by history_id desc
                """, Map.of("departmentId", departmentId),
                (rs, row) -> new BillingChange(rs.getString("action"), rs.getString("old_gstin"),
                        rs.getString("old_billing_address"), rs.getString("new_gstin"),
                        rs.getString("new_billing_address"), rs.getString("changed_by"),
                        rs.getObject("changed_on", LocalDateTime.class)));
    }

    public Optional<BillingDetails> find(Long departmentId) {
        if (departmentId == null) {
            return Optional.empty();
        }
        return jdbc.query("""
                select gstin, billing_address
                from invoice_department_billing_master
                where department_id = :departmentId
                """, Map.of("departmentId", departmentId),
                (rs, row) -> new BillingDetails(rs.getString("gstin"), rs.getString("billing_address")))
                .stream().findFirst();
    }

    public boolean save(long departmentId, String gstin, String billingAddress, String login) {
        String normalizedGstin = gstin == null || gstin.isBlank() ? null : gstin.strip().toUpperCase(Locale.ROOT);
        return jdbc.update("""
                insert into invoice_department_billing_master (department_id, gstin, billing_address, updated_by)
                select department_id, :gstin, :address, :login from department_mst where department_id = :departmentId
                on conflict (department_id) do update
                set gstin = excluded.gstin, billing_address = excluded.billing_address,
                    updated_by = excluded.updated_by, updated_on = current_timestamp
                """, new MapSqlParameterSource("departmentId", departmentId)
                        .addValue("gstin", normalizedGstin).addValue("address", billingAddress.strip())
                        .addValue("login", login)) == 1;
    }

    public record BillingDetails(String gstin, String billingAddress) { }

    public record SavedBilling(long departmentId, String departmentName, String gstin, String billingAddress,
            String updatedBy, LocalDateTime updatedOn) { }

    public record BillingChange(String action, String oldGstin, String oldBillingAddress, String newGstin,
            String newBillingAddress, String changedBy, LocalDateTime changedOn) { }
}
