package com.maharecruitment.gov.in.web.controller.hr;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.StringTemplateResolver;
import org.thymeleaf.templatemode.TemplateMode;

class ReportingManagerTemplateTest {

    private static final Path TEMPLATE_PATH = Path.of(
            "src/main/resources/templates/hr/reporting-manager-mapping.html");

    @Test
    void inlineJavascriptIsValidThymeleafMarkup() throws Exception {
        String template = Files.readString(TEMPLATE_PATH);
        int scriptStart = template.indexOf("<script th:inline=\"javascript\">");
        int scriptEnd = template.indexOf("</script>", scriptStart) + "</script>".length();
        String inlineScript = template.substring(scriptStart, scriptEnd)
                .replace("/*[[@{/}]]*/", "");

        StringTemplateResolver resolver = new StringTemplateResolver();
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCacheable(false);
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);

        assertThatCode(() -> engine.process(inlineScript, new Context()))
                .doesNotThrowAnyException();
    }

    @Test
    void searchableDropdownsAreNotAttachedToClippingCardContainer() throws Exception {
        String template = Files.readString(TEMPLATE_PATH);

        assertThat(template)
                .contains("select.select2({")
                .doesNotContain("dropdownParent: select.closest('.card-body')");
    }

    @Test
    void authorityAndManagerTypesAreChosenFromDropdownsNotRadioButtons() throws Exception {
        String template = Files.readString(TEMPLATE_PATH);

        assertThat(template)
                .contains("<select autocomplete=\"off\" class=\"form-select\" id=\"authorityTypeSelect\" name=\"authorityType\" required>",
                        "Select Reporting Authority (COO, HOD, STM, PM or Other Employee)",
                        "<option value=\"COO\">", "<option value=\"HOD\">", "<option value=\"STM\">",
                        "<option value=\"PM\">", "<option value=\"OTHER\">Other Employee</option>",
                        "id=\"managerTypeSelect\"", "id=\"managerTypeInput\" name=\"managerType\"")
                .doesNotContain("type=\"radio\"");
    }

    @Test
    void bulkScreenSubmitsSelectedEmployeesToBulkAction() throws Exception {
        assertThat(Files.readString(TEMPLATE_PATH))
                .contains("id=\"bulkAuthorityBtn\"", "id=\"bulkEmployeeIds\"", "Select all filtered", "Selected only", "Cell defaults",
                        "id=\"assignmentMatches\"", "class=\"assignment-source\"",
                        "th:formaction=\"@{/hr/changeReportingAuthorities}\"", "bulkIds.has(String(assignment.employeeId))");
    }

    @Test
    void changeAuthorityScreenSupportsEmployeesAndReportingManagers() throws Exception {
        String template = Files.readString(TEMPLATE_PATH);

        assertThat(template)
                .containsSubsequence("Level 1 - HOD / highest authority", "Level 2 - Reporting manager")
                .contains("id=\"changeAuthorityBtn\"",
                        "id=\"authorityChangeCard\"",
                        "th:action=\"@{/hr/changeReportingAuthority}\"",
                        "name=\"employeeId\"",
                        "name=\"authorityUserId\"",
                        "id=\"sameAttendanceAuthority\"", "name=\"attendanceApproverId\"",
                        "Keep current attendance approver", "syncAttendanceChoice()",
                        "Same as reporting hierarchy", "Levels 1 and 2",
                        "id=\"changeManagerTypeSelect\"",
                        "name=\"managerType\"",
                        "id=\"changeManagerSelect\"",
                        "name=\"managerEmployeeId\"",
                        "Current reporting HOD / authority",
                        "Current project manager",
                        "id=\"assignmentRows\"",
                        "$('#assignmentRows').on('change', 'input'",
                        "[Reporting manager] ",
                        "their existing team assignments will not change",
                        "Change reporting authority or manager type");
    }

    @Test
    void cellMappingLoadsCellsAndAllActiveUsersIndependently() throws Exception {
        String template = Files.readString(TEMPLATE_PATH);

        assertThat(template)
                .contains("hr/api/cell-reporting-mappings",
                        "hr/api/cell-authority-users",
                        "cellMappingsRequest.done(function()",
                        "cellAuthorityUsersRequest.done(function()",
                        "text: authority.name + ' [' + authority.roles + ']'",
                        "Add L2",
                        "Edit L2 #",
                        "All active users are available for Level 1 and Level 2.")
                .doesNotContain("$.when(cellMappingsRequest, reportingAuthoritiesRequest).done(function()");
    }
}
