package com.maharecruitment.gov.in.web.controller.hr;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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

/** Read-only HR report: which seating location each active employee is mapped to. */
@Controller
@RequestMapping("/hr/reports/employee-seating-locations")
@PreAuthorize("hasAuthority('ROLE_HR')")
public class EmployeeSeatingLocationReportController {

    private static final int PAGE_SIZE = 25;
    private static final String UNMAPPED = "UNMAPPED";
    /** Short office name when available (the address in location_name can be very long). */
    /** The one location an employee is counted under: primary first, else lowest id. */
    private static final String PRIMARY_LOCATION_ID =
            "(select x.location_id from employee_location_mapping x where x.employee_id = e.employee_id order by x.is_primary desc nulls last, x.location_id limit 1)";

    private static final String LOCATION_LABEL =
            "coalesce(nullif(trim(l.office_name), ''), trim(l.location_name))";

    private final NamedParameterJdbcTemplate jdbc;

    public EmployeeSeatingLocationReportController(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping
    public String report(@RequestParam(defaultValue = "ALL") String type,
            @RequestParam(defaultValue = "ALL") String location,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") int page, Model model) {
        Filter filter = filter(type, location, search);
        int pageNumber = Math.max(page, 0);
        long total = jdbc.queryForObject("select count(*) " + FROM + filter.where, filter.params, Long.class);
        int lastPage = (int) Math.max(0, (total - 1) / PAGE_SIZE);
        pageNumber = Math.min(pageNumber, lastPage);
        Map<String, Object> params = new HashMap<>(filter.params);
        params.put("limit", PAGE_SIZE);
        params.put("offset", (long) pageNumber * PAGE_SIZE);
        model.addAttribute("rows", jdbc.queryForList(SELECT + FROM + filter.where + ORDER + " limit :limit offset :offset", params));
        model.addAttribute("total", total);
        model.addAttribute("page", pageNumber);
        model.addAttribute("hasPrevious", pageNumber > 0);
        model.addAttribute("hasNext", pageNumber < lastPage);
        model.addAttribute("pageSize", PAGE_SIZE);
        model.addAttribute("selectedType", filter.type);
        model.addAttribute("selectedLocation", filter.location);
        model.addAttribute("search", filter.search);
        model.addAttribute("locations", jdbc.queryForList(
                "select location_id, " + LOCATION_LABEL + " as label from m_location_master l "
                        + "where coalesce(active_flag, 'Y') <> 'N' order by lower(coalesce(nullif(trim(l.office_name), ''), trim(l.location_name)))", Map.of()));
        Map<String, Object> stats = new HashMap<>(jdbc.queryForMap("""
                select count(*) as total,
                       count(*) filter (where upper(trim(e.recruitment_type)) = 'MAHAIT') as mahait,
                       count(*) filter (where upper(trim(e.recruitment_type)) = 'INTERNAL') as internal,
                       count(*) filter (where upper(trim(e.recruitment_type)) = 'EXTERNAL') as external,
                       count(*) filter (where mapped) as mapped,
                       count(*) filter (where not mapped) as unmapped,
                       count(*) filter (where mapped and upper(trim(e.recruitment_type)) = 'MAHAIT') as mahait_mapped,
                       count(*) filter (where not mapped and upper(trim(e.recruitment_type)) = 'MAHAIT') as mahait_unmapped,
                       count(*) filter (where mapped and upper(trim(e.recruitment_type)) = 'INTERNAL') as internal_mapped,
                       count(*) filter (where not mapped and upper(trim(e.recruitment_type)) = 'INTERNAL') as internal_unmapped,
                       count(*) filter (where mapped and upper(trim(e.recruitment_type)) = 'EXTERNAL') as external_mapped,
                       count(*) filter (where not mapped and upper(trim(e.recruitment_type)) = 'EXTERNAL') as external_unmapped
                from (select employee_master.*, exists (select 1 from employee_location_mapping m
                              where m.employee_id = employee_master.employee_id) as mapped
                      from employee_master
                      where upper(trim(coalesce(status, ''))) = 'ACTIVE') e
                """, Map.of()));
        long grandTotal = ((Number) stats.get("total")).longValue();
        stats.put("pct_total", percent(((Number) stats.get("mapped")).longValue(), grandTotal));
        for (String kind : List.of("mahait", "internal", "external")) {
            stats.put("pct_" + kind, percent(((Number) stats.get(kind + "_mapped")).longValue(),
                    ((Number) stats.get(kind)).longValue()));
        }
        model.addAttribute("stats", stats);
        List<Map<String, Object>> summary = jdbc.queryForList("""
                select coalesce(%s, 'Not mapped') as label, count(*) as employees
                from employee_master e
                left join lateral (select x.location_id from employee_location_mapping x
                                   where x.employee_id = e.employee_id
                                   order by x.is_primary desc nulls last, x.location_id limit 1) m on true
                left join m_location_master l on l.location_id = m.location_id
                where upper(trim(coalesce(e.status, ''))) = 'ACTIVE'
                group by 1 order by employees desc, 1
                """.formatted(LOCATION_LABEL), Map.of());
        summary.forEach(row -> row.put("pct", percent(((Number) row.get("employees")).longValue(), grandTotal)));
        // Mapped locations are scaled against the largest mapped location so small offices stay visible; the
        // "Not mapped" bucket is shown separately because it would dwarf them.
        Map<String, Object> notMapped = null;
        List<Map<String, Object>> mappedLocations = new java.util.ArrayList<>();
        for (Map<String, Object> row : summary) {
            if ("Not mapped".equals(row.get("label"))) {
                notMapped = row;
            } else {
                mappedLocations.add(row);
            }
        }
        long largest = mappedLocations.stream().mapToLong(r -> ((Number) r.get("employees")).longValue()).max().orElse(1);
        mappedLocations.forEach(r -> r.put("bar", Math.max(2, ((Number) r.get("employees")).longValue() * 100 / Math.max(largest, 1))));
        model.addAttribute("summary", summary);
        model.addAttribute("notMappedRow", notMapped);
        model.addAttribute("mappedLocations", mappedLocations);
        return "hr/employee-seating-location-report";
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam(defaultValue = "ALL") String type,
            @RequestParam(defaultValue = "ALL") String location,
            @RequestParam(defaultValue = "") String search) {
        Filter filter = filter(type, location, search);
        List<Map<String, Object>> rows = jdbc.queryForList(SELECT + FROM + filter.where + ORDER, filter.params);
        StringBuilder csv = new StringBuilder("﻿Sr No,Employee Code,Employee Name,Type,Department,Designation,Primary Seating Location,All Seating Locations\r\n");
        int index = 1;
        for (Map<String, Object> row : rows) {
            List<String> cells = List.of(String.valueOf(index++), text(row.get("employee_code")), text(row.get("full_name")),
                    text(row.get("recruitment_type")), text(row.get("department_name")), text(row.get("designation_name")),
                    text(row.get("primary_location")), text(row.get("all_locations")));
            csv.append(String.join(",", cells.stream().map(EmployeeSeatingLocationReportController::csv).toList())).append("\r\n");
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"employee-seating-locations-" + LocalDate.now() + ".csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static final String SELECT = """
            select e.employee_id, e.employee_code, e.full_name, e.recruitment_type,
                   d.department_name, des.designation_name,
                   loc.primary_location, loc.all_locations, coalesce(loc.location_count, 0) as location_count
            """;
    private static final String FROM = """
            from employee_master e
            left join department_mst d on d.department_id = e.department_id
            left join manpower_designation_master des on des.designation_id = e.designation_id
            left join lateral (
                select max(case when m.is_primary then %1$s end) as primary_location,
                       string_agg(%1$s, ', ' order by m.is_primary desc, lower(l.location_name)) as all_locations,
                       count(*) as location_count
                from employee_location_mapping m
                join m_location_master l on l.location_id = m.location_id
                where m.employee_id = e.employee_id
            ) loc on true
            """.formatted(LOCATION_LABEL);
    private static final String ORDER = " order by lower(e.full_name), e.employee_id";

    private record Filter(String where, Map<String, Object> params, String type, String location, String search) { }

    private Filter filter(String type, String location, String search) {
        String selectedType = switch (type.trim().toUpperCase(Locale.ROOT)) {
            case "INTERNAL" -> "INTERNAL";
            case "MAHAIT" -> "MAHAIT";
            case "EXTERNAL" -> "EXTERNAL";
            default -> "ALL";
        };
        String term = search.trim();
        String selectedLocation = "ALL";
        List<String> where = new ArrayList<>(List.of("upper(trim(coalesce(e.status, ''))) = 'ACTIVE'"));
        Map<String, Object> params = new HashMap<>();
        if (!"ALL".equals(selectedType)) {
            where.add("upper(trim(e.recruitment_type)) = :type");
            params.put("type", selectedType);
        }
        if (!term.isEmpty()) {
            where.add("(strpos(lower(e.full_name), lower(:search)) > 0 or strpos(lower(coalesce(e.employee_code, '')), lower(:search)) > 0)");
            params.put("search", term);
        }
        String requested = location.trim();
        if (UNMAPPED.equalsIgnoreCase(requested)) {
            selectedLocation = UNMAPPED;
            where.add("coalesce(loc.location_count, 0) = 0");
        } else if (requested.startsWith("office:")) {
            String office = requested.substring("office:".length()).trim();
            selectedLocation = "office:" + office;
            where.add("exists (select 1 from m_location_master xl where xl.location_id = "
                    + PRIMARY_LOCATION_ID + " and lower(trim(xl.office_name)) = lower(:officeName))");
            params.put("officeName", office);
        } else if (requested.matches("\\d{1,18}")) {
            selectedLocation = requested;
            where.add(PRIMARY_LOCATION_ID + " = :locationId");
            params.put("locationId", Long.parseLong(requested));
        }
        return new Filter(" where " + String.join(" and ", where), params, selectedType, selectedLocation, term);
    }

    /** Whole-number percentage, rounded; 0 when the denominator is 0. */
    private static long percent(long part, long whole) {
        return whole <= 0 ? 0 : Math.round(part * 100.0 / whole);
    }

    private static String text(Object value) {
        return value == null ? "" : value.toString().trim();
    }

    /** Quote CSV cells and neutralise spreadsheet formula injection. */
    private static String csv(String value) {
        String safe = !value.isEmpty() && "=+-@\t\r".indexOf(value.charAt(0)) >= 0 ? "'" + value : value;
        return '"' + safe.replace("\"", "\"\"") + '"';
    }
}
