package com.maharecruitment.gov.in.web.controller.admin;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.StringTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

class AdminMenuTemplateTest {
    @Test
    void rendersNamedActionsAndPreservesSearchAndDeleteProtection() throws Exception {
        String template = Files.readString(Path.of("src/main/resources/templates/admin/menus/list.html"))
                .replaceAll("th:replace=\"[^\"]*\"", "");
        var request = new MockHttpServletRequest("GET", "/portal/admin/menus");
        request.setContextPath("/portal");
        var app = JakartaServletWebApplication.buildApplication(new MockServletContext());
        var context = new WebContext(app.buildExchange(request, new MockHttpServletResponse()));
        var menu = Map.of("menuId", 7, "menuNameEnglish", "Team reports", "isSubMenu", 1,
                "isActive", "Y", "url", "/reports/" + "monthly".repeat(12),
                "roles", List.of(Map.of("name", "ROLE_DEPARTMENT_REPORTING_ADMINISTRATOR")));
        context.setVariable("menus", new PageImpl<>(List.of(menu), PageRequest.of(1, 10), 90));
        context.setVariable("pageSize", 10);
        context.setVariable("searchTerm", "reports");
        context.setVariable("_csrf", Map.of("parameterName", "_csrf", "token", "test-token"));
        var engine = new SpringTemplateEngine();
        engine.setTemplateResolver(new StringTemplateResolver());
        String html = engine.process(template, context);
        assertThat(html).contains("aria-label=\"Edit Team reports\"", "aria-label=\"Delete Team reports\"",
                "/portal/admin/menus/7/edit", "/portal/admin/menus/7/delete", "js-confirm-action",
                "value=\"test-token\"", "search=reports", "aria-label=\"Add menu\"");
        Files.writeString(Path.of("target/admin-menu-preview.html"), html);
        context.setVariable("menus", new PageImpl<>(List.of()));
        assertThat(engine.process(template, context)).contains("No menus matched your search")
                .doesNotContain("js-confirm-action");
    }
}
