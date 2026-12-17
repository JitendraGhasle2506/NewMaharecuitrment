package com.maharecruitment.gov.in.web.template;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.StringTemplateResolver;

class LeaveTourHistoryTemplateTest {

    @Test
    void leaveHistoryRendersTheEmptyStateAndSharedDesign() throws Exception {
        String html = render("view-leave.html", "leaveHistory");
        assertThat(html).contains("My Leave Applications", "lt-table", "No leave applications found in your history.")
                .contains("Approved / Rejected By", "Pending With")
                .doesNotContain("lt-stats");
    }

    @Test
    void tourHistoryRendersTheEmptyStateAndSharedDesign() throws Exception {
        String html = render("view-tour.html", "tourHistory");
        assertThat(html).contains("My Tour Applications", "lt-table", "No tour applications found in your history.")
                .contains("Approval Progress")
                .doesNotContain("lt-stats");
    }

    @Test
    void everyPageUsesTheSharedStylesheetInsteadOfInlineStyles() throws Exception {
        for (String page : List.of("apply-leave.html", "view-leave.html", "apply-tour.html", "view-tour.html")) {
            String template = Files.readString(Path.of("src/main/resources/templates/attendance/" + page));
            assertThat(template).as(page).contains("employee-leave-tour.css").doesNotContain("<style>");
        }
    }

    private String render(String page, String listVariable) throws Exception {
        String template = Files.readString(Path.of("src/main/resources/templates/attendance/" + page));
        int start = template.indexOf("<section>");
        int end = template.indexOf("</section>", start) + "</section>".length();
        String section = template.substring(start, end)
                .replaceAll("\\s+th:href=\"[^\"]+\"", "");
        StringTemplateResolver resolver = new StringTemplateResolver();
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCacheable(false);
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        Context context = new Context();
        context.setVariable(listVariable, List.of());
        return engine.process(section, context);
    }
}
