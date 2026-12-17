package com.maharecruitment.gov.in.web.template;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.StringTemplateResolver;

class InfraAssetReportTemplateTest {

    @Test
    void rendersKpisCategoriesAndRows() throws Exception {
        Map<String, Object> row = new java.util.HashMap<>();
        row.put("asset_id", 1L);
        row.put("asset_code", "AST-1");
        row.put("asset_name", "MAHAIT laptop");
        row.put("make_model", "Dell Latitude");
        row.put("category_name", "Laptop");
        row.put("status", "ALLOCATED");
        row.put("ownership_type", "RENTED");
        row.put("rent_end_date", LocalDate.of(2027, 3, 1));
        row.put("warranty_expiry_date", LocalDate.of(2026, 12, 30));
        row.put("warranty_state", "EXPIRING");
        row.put("holder_name", "Asha Patil");
        row.put("employee_code", "MAHAIT001");
        row.put("department_name", "Technology");
        row.put("allocated_date", LocalDate.of(2026, 11, 2));

        String html = render(List.of(row));

        assertThat(html).contains("Infra Asset Report", "Total assets", "Warranty ending", "Warranty expired",
                "By category", "AST-1 · Dell Latitude", "Asha Patil", "MAHAIT001 · Technology", "02 Nov 2026",
                "Rented", "till 01 Mar 2027", "Ending soon", "/hr/reports/infra-assets/export");
    }

    @Test
    void rendersEmptyState() throws Exception {
        assertThat(render(List.of())).contains("No assets match the selected filters.");
    }

    private String render(List<Map<String, Object>> rows) throws Exception {
        String template = Files.readString(Path.of("src/main/resources/templates/hr/infra-asset-report.html"));
        int start = template.indexOf("<section class=\"iar\">");
        String section = template.substring(start, template.indexOf("</section>", start) + 10);

        StringTemplateResolver resolver = new StringTemplateResolver();
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCacheable(false);
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        var request = new org.springframework.mock.web.MockHttpServletRequest("GET", "/hr/reports/infra-assets");
        var application = org.thymeleaf.web.servlet.JakartaServletWebApplication.buildApplication(
                new org.springframework.mock.web.MockServletContext());
        var context = new org.thymeleaf.context.WebContext(application.buildExchange(request,
                new org.springframework.mock.web.MockHttpServletResponse()));
        context.setVariable("rows", rows);
        context.setVariable("total", rows.size());
        context.setVariable("page", 0);
        context.setVariable("pageSize", 25);
        context.setVariable("hasPrevious", false);
        context.setVariable("hasNext", false);
        context.setVariable("selectedStatus", "ALL");
        context.setVariable("selectedCategory", "ALL");
        context.setVariable("selectedOwnership", "ALL");
        context.setVariable("selectedWarranty", "ALL");
        context.setVariable("search", "");
        context.setVariable("alertDays", 60);
        context.setVariable("categories", List.of(Map.of("category_id", 1L, "category_name", "Laptop")));
        context.setVariable("stats", Map.of("total", 5L, "allocated", 3L, "available", 1L, "unusable", 1L,
                "warranty_expired", 0L, "warranty_expiring", 1L, "rented", 1L));
        context.setVariable("categorySummary", List.of(Map.of("category_name", "Laptop", "total", 5L,
                "allocated", 3L, "available", 1L, "unusable", 1L)));
        return engine.process(section, context);
    }
}
