package com.maharecruitment.gov.in.invoice.proforma;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ProformaLevelStageRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public ProformaLevelStageRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Stored settings by level; the stage is kept as text so an unknown value cannot break the page. */
    public Map<Integer, StoredLevel> findAll() {
        Map<Integer, StoredLevel> levels = new LinkedHashMap<>();
        jdbc.query("select level_no, stage, tax_invoice_enabled from proforma_level_stage order by level_no",
                rs -> {
                    levels.put(rs.getInt("level_no"),
                            new StoredLevel(rs.getString("stage"), rs.getBoolean("tax_invoice_enabled")));
                });
        return levels;
    }

    public void upsert(int level, ProformaStage stage, boolean taxInvoice, String updatedBy) {
        jdbc.update("""
                insert into proforma_level_stage (level_no, stage, tax_invoice_enabled, updated_by, updated_on)
                values (:level, :stage, :taxInvoice, :by, current_timestamp)
                on conflict (level_no) do update set stage = excluded.stage,
                    tax_invoice_enabled = excluded.tax_invoice_enabled, updated_by = excluded.updated_by,
                    updated_on = current_timestamp
                """, new MapSqlParameterSource().addValue("level", level).addValue("stage", stage.name())
                .addValue("taxInvoice", taxInvoice).addValue("by", updatedBy));
    }

    public record StoredLevel(String stage, boolean taxInvoice) {
    }
}
