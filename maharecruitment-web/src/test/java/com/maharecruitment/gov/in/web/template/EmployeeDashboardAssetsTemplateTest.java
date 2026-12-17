package com.maharecruitment.gov.in.web.template;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.StringTemplateResolver;

import com.maharecruitment.gov.in.asset.entity.AssetOwnershipType;
import com.maharecruitment.gov.in.asset.service.model.EmployeeAssetView;

class EmployeeDashboardAssetsTemplateTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 17);

    private static EmployeeAssetView asset(String name, String category, String status, LocalDate warranty,
            LocalDate returned) {
        return EmployeeAssetView.of(1L, name, "AST-1", category, "Dell Latitude", AssetOwnershipType.OWNED,
                TODAY.minusDays(30), returned, warranty, null, status, "Handle with care", TODAY);
    }

    @Test
    void rendersCurrentAssetsWarrantyAlertsAndHistory() throws Exception {
        String html = render(
                List.of(asset("MAHAIT", "laptop", "ASSIGNED", TODAY.plusDays(20), null),
                        asset("Monitor", "monitor", "PENDING_RETURN", TODAY.minusDays(1), null)),
                List.of(asset("Old phone", "mobile", "RETURNED", null, TODAY.minusDays(5))));

        assertThat(html)
                .contains("My assets", "MAHAIT", "AST-1", "Laptop", "Dell Latitude")
                .contains("fa-solid fa-laptop", "fa-solid fa-display")
                .contains("Warranty ends in", "Warranty expired", "Return pending", "Assigned")
                .contains("Previously issued", "Old phone", "Handle with care");
    }

    @Test
    void rendersEmptyStateWithoutAssets() throws Exception {
        assertThat(render(List.of(), List.of()))
                .contains("No assets have been issued to you yet")
                .doesNotContain("Previously issued");
    }

    private String render(List<EmployeeAssetView> current, List<EmployeeAssetView> past) throws Exception {
        String template = Files.readString(Path.of("src/main/resources/templates/employee/dashboard.html"));
        int start = template.indexOf("<section class=\"employee-assets\"");
        int end = template.indexOf("<div class=\"dashboard-community-grid\">", start);
        String section = template.substring(start, end);

        StringTemplateResolver resolver = new StringTemplateResolver();
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCacheable(false);
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        Context context = new Context();
        context.setVariable("currentAssets", current);
        context.setVariable("pastAssets", past);
        return engine.process(section, context);
    }
}
