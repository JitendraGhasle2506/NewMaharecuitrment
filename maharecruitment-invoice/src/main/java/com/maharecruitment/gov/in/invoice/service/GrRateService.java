package com.maharecruitment.gov.in.invoice.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.maharecruitment.gov.in.invoice.exception.TaxInvoiceException;
import com.maharecruitment.gov.in.master.entity.ManpowerDesignationRate;

@Service
public class GrRateService {
    private final JdbcTemplate jdbc;

    public GrRateService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Config(BigDecimal salary, BigDecimal agency, BigDecimal mahaIt, BigDecimal gst,
                         int scale, RoundingMode mode) {
        public Config {
            if (salary.signum() <= 0 || scale < 0 || scale > 2 || mode == null || mode == RoundingMode.UNNECESSARY
                    || gst.stripTrailingZeros().scale() > 3) {
                throw new IllegalArgumentException("Check salary percentage, GST precision and rounding settings.");
            }
            for (var pct : List.of(salary, agency, mahaIt, gst)) {
                if (pct.signum() < 0 || pct.compareTo(BigDecimal.valueOf(100)) > 0
                        || pct.stripTrailingZeros().scale() > 4) {
                    throw new IllegalArgumentException("Percentages must be between 0 and 100 with up to four decimals.");
                }
            }
        }

        public Price calculate(BigDecimal ctc) {
            return ManpowerMarginFormula.compute(ctc, this);
        }
    }

    public record Price(BigDecimal agencyMargin, BigDecimal mahaItMargin, BigDecimal rate) {}
    public record Approval(BigDecimal amount, boolean override) {
        public boolean withinRounding(BigDecimal calculated) {
            // Two independently rounded whole-rupee margins can differ from a rounded total by one rupee.
            return amount.subtract(calculated).abs().compareTo(BigDecimal.ONE) <= 0;
        }
    }

    public record Schedule(Config config, Map<Long, Approval> approvals) {
        public Price price(ManpowerDesignationRate source) {
            var calculated = config.calculate(source.getGrossMonthlyCtc());
            var approval = source.getRateId() == null ? null : approvals.get(source.getRateId());
            if (approval == null || approval.amount().compareTo(calculated.rate()) == 0) return calculated;
            if (!approval.override() || !approval.withinRounding(calculated.rate())) {
                throw new TaxInvoiceException("GR rate mismatch for designation " + source.getDesignationId()
                        + " (" + source.getLevelCode() + "). Calculated " + calculated.rate()
                        + ", approved " + approval.amount() + ". Review GR rate settings.");
            }
            return new Price(calculated.agencyMargin(), calculated.mahaItMargin(), approval.amount());
        }
    }

    // One database snapshot per invoice, independent of headcount and number of months.
    public Schedule schedule() {
        return jdbc.query("""
                select c.*, a.rate_id, a.approved_rate, a.use_override
                from invoice_gr_config c left join designation_approved_gr_rate a on true where c.id=1
                """, rs -> {
            if (!rs.next()) throw new TaxInvoiceException("GR rate configuration is missing.");
            var config = new Config(rs.getBigDecimal("salary_pct"), rs.getBigDecimal("agency_pct"),
                    rs.getBigDecimal("mahait_pct"), rs.getBigDecimal("gst_pct"), rs.getInt("rounding_scale"),
                    RoundingMode.valueOf(rs.getString("rounding_mode")));
            Map<Long, Approval> approvals = new LinkedHashMap<>();
            do {
                if (rs.getObject("rate_id") != null) {
                    approvals.put(rs.getLong("rate_id"),
                            new Approval(rs.getBigDecimal("approved_rate"), rs.getBoolean("use_override")));
                }
            } while (rs.next());
            return new Schedule(config, Map.copyOf(approvals));
        });
    }

    public void save(Config config) {
        jdbc.update("""
                update invoice_gr_config set salary_pct=?, agency_pct=?, mahait_pct=?, gst_pct=?,
                    rounding_scale=?, rounding_mode=? where id=1
                """, config.salary(), config.agency(), config.mahaIt(), config.gst(), config.scale(), config.mode().name());
    }

    public record Row(long id, String designation, String level, java.time.LocalDate effectiveFrom,
                      BigDecimal ctc, Price calculated, Approval approval) {}

    public List<Row> rows(Schedule schedule) {
        return jdbc.query("""
                select r.rate_id, d.designation_name, r.level_code, r.effective_from, r.gross_monthly_ctc
                from manpower_designation_rate r join manpower_designation_master d using (designation_id)
                where r.active_flag='Y' order by d.designation_name, r.level_code, r.effective_from desc
                """, (rs, n) -> {
            long id = rs.getLong(1);
            BigDecimal ctc = rs.getBigDecimal(5);
            return new Row(id, rs.getString(2), rs.getString(3), rs.getDate(4).toLocalDate(), ctc,
                    schedule.config().calculate(ctc), schedule.approvals().get(id));
        });
    }

    public void approve(long id, BigDecimal amount, boolean override) {
        if (amount == null && !override) {
            jdbc.update("delete from designation_approved_gr_rate where rate_id=?", id);
            return;
        }
        if (amount == null || amount.signum() <= 0 || amount.stripTrailingZeros().scale() > 2
                || amount.compareTo(new BigDecimal("1000000000000")) >= 0) {
            throw new IllegalArgumentException("Enter a positive approved amount with at most two decimals.");
        }
        if (override) {
            var ctc = jdbc.queryForObject("select gross_monthly_ctc from manpower_designation_rate where rate_id=?",
                    BigDecimal.class, id);
            if (!new Approval(amount, true).withinRounding(schedule().config().calculate(ctc).rate())) {
                throw new IllegalArgumentException("Override exceeds the one-rupee rounding limit.");
            }
        }
        jdbc.update("""
                insert into designation_approved_gr_rate(rate_id, approved_rate, use_override) values (?,?,?)
                on conflict (rate_id) do update set approved_rate=excluded.approved_rate, use_override=excluded.use_override
                """, id, amount, override);
    }
}
