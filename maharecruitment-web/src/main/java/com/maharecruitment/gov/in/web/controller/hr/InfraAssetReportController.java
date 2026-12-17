package com.maharecruitment.gov.in.web.controller.hr;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Read-only HR report on the equipment the infra team manages: stock, who holds what, warranty and rental alerts. */
@Controller
@RequestMapping("/hr/reports/infra-assets")
@PreAuthorize("hasAuthority('ROLE_HR')")
public class InfraAssetReportController {

    private static final int PAGE_SIZE = 25;
    private static final int WARRANTY_ALERT_DAYS = 60;
    private static final Set<String> STATUSES = Set.of("AVAILABLE", "ALLOCATED", "DAMAGED", "RETIRED", "LOST");
    private static final Set<String> OWNERSHIPS = Set.of("OWNED", "RENTED");
    private static final Set<String> WARRANTIES = Set.of("EXPIRED", "EXPIRING");

    private static final String SELECT = """
            select a.asset_id, a.asset_code, a.asset_name, a.make_model, c.category_name, a.status, a.ownership_type,
                   a.purchase_date, a.warranty_expiry_date, a.rent_end_date,
                   cur.employee_code, cur.full_name as holder_name, cur.department_name, cur.allocated_date,
                   case when a.warranty_expiry_date is null then 'NONE'
                        when a.warranty_expiry_date < current_date then 'EXPIRED'
                        when a.warranty_expiry_date <= current_date + %d then 'EXPIRING'
                        else 'ACTIVE' end as warranty_state
            """.formatted(WARRANTY_ALERT_DAYS);
    private static final String FROM = """
            from asset_master a
            join asset_category c on c.category_id = a.category_id
            left join lateral (
                select e.employee_code, e.full_name, d.department_name, al.allocated_date
                from asset_allocation al
                join employee_master e on e.employee_id = al.employee_id
                left join department_mst d on d.department_id = e.department_id
                where al.asset_id = a.asset_id and al.allocation_status in ('ASSIGNED', 'PENDING_RETURN')
                order by al.allocated_date desc, al.allocation_id desc limit 1) cur on true
            """;
    private static final String ORDER = " order by a.asset_code";

    private final NamedParameterJdbcTemplate jdbc;

    public InfraAssetReportController(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping
    public String report(@RequestParam(defaultValue = "ALL") String status,
            @RequestParam(defaultValue = "ALL") String category,
            @RequestParam(defaultValue = "ALL") String ownership,
            @RequestParam(defaultValue = "ALL") String warranty,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") int page, Model model) {
        Filter filter = filter(status, category, ownership, warranty, search);
        long total = jdbc.queryForObject("select count(*) " + FROM + filter.where, filter.params, Long.class);
        int lastPage = (int) Math.max(0, (total - 1) / PAGE_SIZE);
        int pageNumber = Math.min(Math.max(page, 0), lastPage);
        Map<String, Object> params = new HashMap<>(filter.params);
        params.put("limit", PAGE_SIZE);
        params.put("offset", (long) pageNumber * PAGE_SIZE);
        List<Map<String, Object>> rows = jdbc.queryForList(SELECT + FROM + filter.where + ORDER
                + " limit :limit offset :offset", params);
        rows.forEach(InfraAssetReportController::useLocalDates);
        model.addAttribute("rows", rows);
        model.addAttribute("total", total);
        model.addAttribute("page", pageNumber);
        model.addAttribute("pageSize", PAGE_SIZE);
        model.addAttribute("hasPrevious", pageNumber > 0);
        model.addAttribute("hasNext", pageNumber < lastPage);
        model.addAttribute("selectedStatus", filter.status);
        model.addAttribute("selectedCategory", filter.category);
        model.addAttribute("selectedOwnership", filter.ownership);
        model.addAttribute("selectedWarranty", filter.warranty);
        model.addAttribute("search", filter.search);
        model.addAttribute("alertDays", WARRANTY_ALERT_DAYS);
        model.addAttribute("categories", jdbc.queryForList(
                "select category_id, category_name from asset_category order by lower(category_name)", Map.of()));
        model.addAttribute("stats", jdbc.queryForMap("""
                select count(*) as total,
                       count(*) filter (where status = 'ALLOCATED') as allocated,
                       count(*) filter (where status = 'AVAILABLE') as available,
                       count(*) filter (where status in ('DAMAGED', 'LOST', 'RETIRED')) as unusable,
                       count(*) filter (where warranty_expiry_date < current_date) as warranty_expired,
                       count(*) filter (where warranty_expiry_date between current_date
                                        and current_date + %d) as warranty_expiring,
                       count(*) filter (where upper(ownership_type) = 'RENTED') as rented
                from asset_master
                """.formatted(WARRANTY_ALERT_DAYS), Map.of()));
        model.addAttribute("categorySummary", jdbc.queryForList("""
                select c.category_name,
                       count(a.asset_id) as total,
                       count(a.asset_id) filter (where a.status = 'ALLOCATED') as allocated,
                       count(a.asset_id) filter (where a.status = 'AVAILABLE') as available,
                       count(a.asset_id) filter (where a.status in ('DAMAGED', 'LOST', 'RETIRED')) as unusable
                from asset_category c left join asset_master a on a.category_id = c.category_id
                group by c.category_id, c.category_name
                having count(a.asset_id) > 0
                order by total desc, lower(c.category_name)
                """, Map.of()));
        return "hr/infra-asset-report";
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam(defaultValue = "ALL") String status,
            @RequestParam(defaultValue = "ALL") String category,
            @RequestParam(defaultValue = "ALL") String ownership,
            @RequestParam(defaultValue = "ALL") String warranty,
            @RequestParam(defaultValue = "") String search) {
        Filter filter = filter(status, category, ownership, warranty, search);
        List<Map<String, Object>> rows = jdbc.queryForList(SELECT + FROM + filter.where + ORDER, filter.params);
        StringBuilder csv = new StringBuilder("﻿Sr No,Asset Code,Asset Name,Category,Make / Model,Ownership,"
                + "Status,Issued To,Employee Code,Department,Issued On,Purchase Date,Warranty Expiry,"
                + "Warranty State,Rent End\r\n");
        int index = 1;
        for (Map<String, Object> row : rows) {
            List<String> cells = List.of(String.valueOf(index++), text(row.get("asset_code")),
                    text(row.get("asset_name")), text(row.get("category_name")), text(row.get("make_model")),
                    text(row.get("ownership_type")), text(row.get("status")), text(row.get("holder_name")),
                    text(row.get("employee_code")), text(row.get("department_name")), text(row.get("allocated_date")),
                    text(row.get("purchase_date")), text(row.get("warranty_expiry_date")),
                    text(row.get("warranty_state")), text(row.get("rent_end_date")));
            csv.append(String.join(",", cells.stream().map(InfraAssetReportController::csv).toList())).append("\r\n");
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"infra-asset-report-" + LocalDate.now() + ".csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static Filter filter(String status, String category, String ownership, String warranty, String search) {
        Filter filter = new Filter();
        StringBuilder where = new StringBuilder(" where 1 = 1");
        filter.status = pick(status, STATUSES);
        filter.ownership = pick(ownership, OWNERSHIPS);
        filter.warranty = pick(warranty, WARRANTIES);
        if (!"ALL".equals(filter.status)) {
            where.append(" and a.status = :status");
            filter.params.put("status", filter.status);
        }
        if (!"ALL".equals(filter.ownership)) {
            where.append(" and upper(a.ownership_type) = :ownership");
            filter.params.put("ownership", filter.ownership);
        }
        if ("EXPIRED".equals(filter.warranty)) {
            where.append(" and a.warranty_expiry_date < current_date");
        } else if ("EXPIRING".equals(filter.warranty)) {
            where.append(" and a.warranty_expiry_date between current_date and current_date + ")
                    .append(WARRANTY_ALERT_DAYS);
        }
        filter.category = "ALL";
        try {
            long categoryId = Long.parseLong(category == null ? "" : category.trim());
            filter.category = String.valueOf(categoryId);
            where.append(" and a.category_id = :categoryId");
            filter.params.put("categoryId", categoryId);
        } catch (NumberFormatException ignored) {
            // "ALL" or anything non-numeric means no category filter
        }
        filter.search = search == null ? "" : search.trim();
        if (!filter.search.isEmpty()) {
            where.append(" and (lower(a.asset_code) like :q or lower(a.asset_name) like :q"
                    + " or lower(coalesce(a.make_model, '')) like :q or lower(coalesce(cur.full_name, '')) like :q"
                    + " or lower(coalesce(cur.employee_code, '')) like :q"
                    + " or lower(c.category_name) like :q)");
            filter.params.put("q", "%" + filter.search.toLowerCase(Locale.ROOT) + "%");
        }
        filter.where = where.toString();
        return filter;
    }

    /** JDBC returns java.sql.Date; the template formats java.time values. */
    private static void useLocalDates(Map<String, Object> row) {
        row.replaceAll((key, value) -> value instanceof java.sql.Date date ? date.toLocalDate() : value);
    }

    private static String pick(String value, Set<String> allowed) {
        String normalized = value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
        return allowed.contains(normalized) ? normalized : "ALL";
    }

    private static String text(Object value) {
        return value == null ? "" : value.toString();
    }

    private static String csv(String value) {
        String safe = value;
        if (!safe.isEmpty() && "=+-@".indexOf(safe.charAt(0)) >= 0) {
            safe = "'" + safe; // stop spreadsheet formula injection
        }
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    private static final class Filter {
        String status = "ALL";
        String category = "ALL";
        String ownership = "ALL";
        String warranty = "ALL";
        String search = "";
        String where = "";
        final Map<String, Object> params = new HashMap<>();
    }
}
