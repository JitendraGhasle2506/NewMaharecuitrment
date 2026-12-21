package com.maharecruitment.gov.in.web.template;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import com.maharecruitment.gov.in.payroll.entity.ComponentType;
import com.maharecruitment.gov.in.payroll.entity.EmployeeSalary;
import com.maharecruitment.gov.in.payroll.entity.PayComponent;
import com.maharecruitment.gov.in.payroll.entity.PayrollRun;
import com.maharecruitment.gov.in.payroll.web.EmployeeComponentGridController;
import com.maharecruitment.gov.in.payroll.entity.PayrollRunComponent;
import com.maharecruitment.gov.in.payroll.entity.PayrollRunEmployee;
import com.maharecruitment.gov.in.payroll.entity.RunStatus;
import com.maharecruitment.gov.in.payroll.entity.SalaryStructure;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;
import com.maharecruitment.gov.in.payroll.service.PayrollRunService.Preview;
import com.maharecruitment.gov.in.payroll.service.PayrollRunService.PreviewLine;
import com.maharecruitment.gov.in.payroll.web.MasterPage;
import com.maharecruitment.gov.in.payroll.web.PayrollPermissionController.RoleRow;

/** Renders every payroll page through a real Thymeleaf engine so expression and fragment mistakes fail here. */
class PayrollTemplateRenderTest {

    private SpringTemplateEngine engine;

    @BeforeEach
    void setUp() {
        ClassLoaderTemplateResolver stubHeader = new ClassLoaderTemplateResolver();
        stubHeader.setPrefix("test-templates/");
        stubHeader.setSuffix(".html");
        stubHeader.setResolvablePatterns(Set.of("header/*"));
        stubHeader.setOrder(1);
        stubHeader.setCheckExistence(true);

        ClassLoaderTemplateResolver real = new ClassLoaderTemplateResolver();
        real.setPrefix("templates/");
        real.setSuffix(".html");
        real.setOrder(2);
        real.setCheckExistence(true);

        engine = new SpringTemplateEngine();
        engine.addTemplateResolver(stubHeader);
        engine.addTemplateResolver(real);
    }

    private String render(String template, Map<String, Object> variables) {
        MockServletContext servletContext = new MockServletContext();
        MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
        MockHttpServletResponse response = new MockHttpServletResponse();
        Map<String, Object> vars = new HashMap<>(variables);
        vars.put("_csrf", Map.of("parameterName", "_csrf", "token", "tok"));
        WebContext context = new WebContext(
                JakartaServletWebApplication.buildApplication(servletContext).buildExchange(request, response),
                Locale.ENGLISH, vars);
        return engine.process(template, context);
    }

    @Test
    void genericMasterScreenShowsFormRowsAndActions() {
        MasterPage page = new MasterPage("Pay Components", "Subtitle", "/payroll/masters/components", "components",
                List.of("Code", "Name"),
                List.of(new MasterPage.Row("1", List.of("BASIC", "Basic"), true, true, "Preview", "/payroll/x/1/preview"),
                        new MasterPage.Row("2", List.of("OLD", "Old"), false, true, null, null)),
                List.of(MasterPage.Field.text("code", "Code", "", true, "hint"),
                        MasterPage.Field.select("type", "Type", "EARNING", true, null,
                                List.of(new MasterPage.Option("EARNING", "EARNING"), new MasterPage.Option("DEDUCTION", "DEDUCTION"))),
                        MasterPage.Field.checkbox("show", "Show", true, null),
                        MasterPage.Field.number("amount", "Amount", "5", false, null),
                        MasterPage.Field.textarea("overrides", "Overrides", "HI=1", null)),
                null, true, true, true, "form hint");
        String html = render("payroll/master", Map.of("page", page, "payrollTab", "components"));

        assertThat(html).contains("Pay Components").contains("BASIC").contains("Deactivate").contains("Activate")
                .contains("action=\"/payroll/masters/components/save\"")
                .contains("action=\"/payroll/masters/components/1/toggle\"")
                .contains("href=\"/payroll/masters/components?edit=1\"")
                .contains("<option value=\"EARNING\" selected=\"selected\">")
                .contains("name=\"_csrf\"").contains("Preview");
    }

    @Test
    void multiselectFieldOffersEveryEmployeeAndAllowsSeveral() {
        MasterPage page = new MasterPage("Employee Components", "s", "/payroll/masters/employee-components",
                "employee-components", List.of("Employee"), List.of(),
                List.of(MasterPage.Field.multiselect("employeeId", "MAHAIT employees", "Hold Ctrl",
                        List.of(new MasterPage.Option("1", "MH001 - Asha"), new MasterPage.Option("2", "MH002 - Bharat")))),
                null, true, true, true, null);
        String html = render("payroll/master", Map.of("page", page));
        assertThat(html).contains("multiple size=\"8\"").contains("name=\"employeeId\"")
                .contains("MH001 - Asha").contains("MH002 - Bharat").contains("Hold Ctrl");
    }

    @Test
    void runPageExplainsTheErrorsByReason() {
        PayrollRun run = run(RunStatus.DRAFT);
        run.setErrorCount(48);
        Map<String, Object> vars = new HashMap<>();
        vars.put("run", run);
        vars.put("runLabel", "November 2026");
        vars.put("lines", List.of());
        vars.put("amounts", Map.of());
        vars.put("earningColumns", Map.of());
        vars.put("deductionColumns", Map.of());
        for (String flag : List.of("canCreate", "canVerify", "canApprove", "canLock", "canReopen", "canExport")) {
            vars.put(flag, false);
        }
        vars.put("problems", List.of(
                new com.maharecruitment.gov.in.payroll.web.PayrollRunController.ProblemCount("Nothing to pay: no salary and no components", 47),
                new com.maharecruitment.gov.in.payroll.web.PayrollRunController.ProblemCount("No attendance found for this employee", 1)));
        String html = render("payroll/run-detail", vars);
        assertThat(html).contains("48 employee(s) cannot be paid").contains("Nothing to pay: no salary and no components")
                .contains("47").contains("left out of the totals");
        vars.put("problems", List.of());
        assertThat(render("payroll/run-detail", vars)).doesNotContain("cannot be paid");
    }

    @Test
    void staleRunShowsARegenerateWarning() {
        PayrollRun run = run(RunStatus.DRAFT);
        Map<String, Object> vars = new HashMap<>();
        vars.put("run", run);
        vars.put("runLabel", "November 2026");
        vars.put("lines", List.of());
        vars.put("amounts", Map.of());
        vars.put("earningColumns", Map.of());
        vars.put("deductionColumns", Map.of());
        for (String flag : List.of("canCreate", "canVerify", "canApprove", "canLock", "canReopen", "canExport")) {
            vars.put(flag, flag.equals("canCreate"));
        }
        vars.put("stale", true);
        String html = render("payroll/run-detail", vars);
        assertThat(html).contains("This run is out of date").contains("Regenerate");
        vars.put("stale", false);
        assertThat(render("payroll/run-detail", vars)).doesNotContain("This run is out of date");
    }

    @Test
    void componentGridShowsAnAmountBoxPerEmployeeAndComponentAndGreysOutStructureComponents() {
        PayComponent project = new PayComponent();
        project.setId(7L);
        project.setCode("PROJ_ALLOW");
        project.setName("Project Allowance");
        project.setType(ComponentType.EARNING);
        PayComponent basic = new PayComponent();
        basic.setId(8L);
        basic.setCode("BASIC");
        basic.setName("Basic");
        basic.setType(ComponentType.EARNING);
        var rows = List.of(
                new EmployeeComponentGridController.GridRow(1L, "MH001 - Asha", "Engineer", "ACTIVE",
                        List.of(new EmployeeComponentGridController.GridCell(7L, "3000", false),
                                new EmployeeComponentGridController.GridCell(8L, "", true))),
                new EmployeeComponentGridController.GridRow(2L, "MH002 - Bharat", "Clerk", "ACTIVE",
                        List.of(new EmployeeComponentGridController.GridCell(7L, "", false),
                                new EmployeeComponentGridController.GridCell(8L, "", false))));
        Map<String, Object> vars = new HashMap<>();
        vars.put("allComponents", List.of(project, basic));
        vars.put("selected", List.of(project, basic));
        vars.put("selectedIds", List.of(7L, 8L));
        vars.put("rows", rows);
        vars.put("prorate", Map.of(7L, false));
        vars.put("effectiveFrom", "2026-04-01");
        vars.put("effectiveTo", "");
        String html = render("payroll/employee-components-grid", vars);

        assertThat(html).contains("name=\"amt_1_7\"").contains("value=\"3000\"")
                .contains("name=\"amt_2_7\"").contains("name=\"amt_2_8\"")
                .doesNotContain("name=\"amt_1_8\"")            // blocked: already in the structure
                .contains("in structure")
                .contains("action=\"/payroll/masters/employee-components/grid/save\"")
                .contains("name=\"componentIds\" value=\"7\"").contains("name=\"prorate_7\"")
                .contains("name=\"prorate_8\"");
        assertThat(html).containsPattern("id=\"p_8\"[^>]*checked");   // default is to prorate
        assertThat(html).doesNotContainPattern("id=\"p_7\"[^>]*checked"); // saved row said no proration
        String firstStep = render("payroll/employee-components-grid", Map.of("allComponents", List.of(project, basic),
                "selected", List.of(), "selectedIds", List.of(), "effectiveFrom", "2026-04-01", "effectiveTo", ""));
        assertThat(firstStep).contains("Load grid").doesNotContain("Save all amounts");
    }

    @Test
    void assignScreenShowsEmployeeDropdownAndACheckboxWithAmountPerComponent() {
        var lines = List.of(
                new com.maharecruitment.gov.in.payroll.web.EmployeeComponentAssignController.ComponentLine(
                        7L, "PROJ_ALLOW", "Project Allowance", "EARNING", false, true, "3000", false, "2026-04-01 to open", false),
                new com.maharecruitment.gov.in.payroll.web.EmployeeComponentAssignController.ComponentLine(
                        9L, "RECOVERY", "Recovery", "DEDUCTION", false, false, "", true, "", false),
                new com.maharecruitment.gov.in.payroll.web.EmployeeComponentAssignController.ComponentLine(
                        8L, "BASIC", "Basic", "EARNING", true, false, "24407", true, "Salary structure", true));
        Map<String, Object> vars = new HashMap<>();
        vars.put("employees", List.of(
                new com.maharecruitment.gov.in.payroll.web.EmployeeComponentAssignController.EmployeeOption(1L, "MH001 Asha"),
                new com.maharecruitment.gov.in.payroll.web.EmployeeComponentAssignController.EmployeeOption(2L, "MH002 Bharat")));
        vars.put("employeeId", 1L);
        vars.put("employeeLabel", "MH001 Asha");
        vars.put("effectiveFrom", "2026-04-01");
        vars.put("effectiveTo", "");
        vars.put("lines", lines);
        String html = render("payroll/employee-components-assign", vars);

        // the site's CSP forbids inline event attributes (script-src-attr 'none'), so none may be used on payroll pages
        assertThat(html).doesNotContain("onchange=").doesNotContain("onclick=").doesNotContain("onsubmit=")
                .contains("addEventListener('change', reload)").contains("Load components")
                .contains("id=\"pickForm\"")
                .contains("<option value=\"1\" selected=\"selected\">MH001 Asha</option>")
                .contains("<option value=\"2\">MH002 Bharat</option>")
                .contains("action=\"/payroll/masters/employee-components/assign/save\"")
                .contains("name=\"assign_7\"").contains("name=\"amt_7\"").contains("value=\"3000\"")
                .contains("name=\"seen_9\"").contains("name=\"assign_9\"")
                .doesNotContain("name=\"assign_8\"").doesNotContain("name=\"amt_8\"")   // BASIC is not a tickable employee component
                // ...but its current amount is shown in an editable box that saves as an override
                .contains("name=\"samt_8\"").contains("name=\"sorig_8\"").contains("name=\"sover_8\"")
                .contains("overridden for this employee").doesNotContain("&#10003;")
                .contains("name=\"componentIds\" value=\"8\"").contains("2026-04-01 to open");
        assertThat(html).containsPattern("name=\"assign_7\"[^>]*checked");
        assertThat(html).doesNotContainPattern("name=\"assign_9\"[^>]*checked");
        assertThat(render("payroll/employee-components-assign", Map.of("employees", List.of(), "lines", List.of(),
                "effectiveFrom", "2026-04-01", "effectiveTo", ""))).contains("Select an employee").doesNotContain("Save assignments");
    }

    @Test
    void readOnlyViewerGetsNoFormAndNoActions() {
        MasterPage page = new MasterPage("Slabs", "s", "/payroll/masters/slabs", "slabs", List.of("Group"),
                List.of(new MasterPage.Row("1", List.of("PT"), true, true, null, null)),
                List.of(MasterPage.Field.text("slabGroup", "Slab group", "", true, null)), null, false, false, true, null);
        String html = render("payroll/master", Map.of("page", page));
        assertThat(html).doesNotContain("/save").doesNotContain("Deactivate").contains("PT");
    }

    @Test
    void runsListAndGenerateForm() {
        PayrollRun run = run(RunStatus.DRAFT);
        String html = render("payroll/runs", Map.of(
                "runs", List.of(run), "defaultMonth", 11, "defaultYear", 2026,
                "months", List.of(new String[] { "10", "October" }, new String[] { "11", "November" }),
                "canCreate", true));
        assertThat(html).contains("November 2026").contains("DRAFT").contains(">Generate</button>").contains("use Regenerate on the bill page")
                .contains("<option value=\"11\" selected=\"selected\">November</option>");
    }

    @Test
    void runDetailGridWithDynamicColumnsAndWorkflowButtons() {
        PayrollRun run = run(RunStatus.APPROVED);
        PayrollRunEmployee line = line(run);
        Map<Long, Map<String, BigDecimal>> amounts = Map.of(10L,
                Map.of("BASIC", new BigDecimal("20339"), "PT", new BigDecimal("200")));
        String html = render("payroll/run-detail", Map.ofEntries(
                Map.entry("run", run), Map.entry("runLabel", "November 2026"), Map.entry("lines", List.of(line)),
                Map.entry("amounts", amounts),
                Map.entry("earningColumns", Map.of("BASIC", "Basic Scale")),
                Map.entry("deductionColumns", Map.of("PT", "Professional Tax")),
                Map.entry("canCreate", true), Map.entry("canVerify", true), Map.entry("canApprove", true),
                Map.entry("canLock", true), Map.entry("canReopen", true), Map.entry("canExport", true)));
        assertThat(html).contains("Payroll").contains("November 2026").contains("Basic Scale").contains("Professional Tax")
                .contains("20,339").contains("36,426").contains("WARNING").doesNotContain("5 LOP day(s)").doesNotContain(">Remarks<")
                .contains("/payroll/runs/1/lock").contains("/payroll/runs/1/reopen")
                .doesNotContain("/payroll/runs/1/verify").contains("register.csv");
    }

    @Test
    void payslipShowsFullAndEarnedAndDraftNotice() {
        PayrollRun run = run(RunStatus.DRAFT);
        PayrollRunEmployee line = line(run);
        PayrollRunComponent basic = component(line, "BASIC", "Basic Scale", ComponentType.EARNING, "24407", "20339");
        PayrollRunComponent pt = component(line, "PT", "Professional Tax", ComponentType.DEDUCTION, "200", "200");
        String html = render("payroll/payslip", Map.of(
                "line", line, "run", run, "runLabel", "November 2026", "earnings", List.of(basic),
                "deductions", List.of(pt), "draft", true, "monthName", "November"));
        assertThat(html).contains("Payslip for the month of").contains("November").contains("20,339.00").contains("DRAFT")
                .contains("Professional Tax").contains("36,426").contains("Total Earnings").contains("Net Pay for the month");
    }

    @Test
    void permissionsMatrixListsEveryPermissionAndLocksAdmin() {
        String html = render("payroll/permissions", Map.of(
                "permissions", PayrollPermission.values(),
                "roles", List.of(new RoleRow(1L, "ROLE_ADMIN", Set.of("RUN_LOCK"), true),
                        new RoleRow(2L, "ROLE_HR", Set.of("RUN_CREATE"), false))));
        assertThat(html).contains("RUN_LOCK").contains("PERMISSION_MANAGE").contains("name=\"p_2_RUN_CREATE\"")
                .contains("ROLE_HR").contains("disabled=\"disabled\"");
    }

    @Test
    void permissionsPageExplainsWhenTheUserMayNotManageRoles() {
        String html = render("payroll/permissions", Map.of("permissions", PayrollPermission.values(), "roles", List.of(),
                "noAccess", true, "payrollPerms", Set.of("MASTER_VIEW")));
        assertThat(html).contains("You do not have permission to manage payroll roles").contains("PERMISSION_MANAGE")
                .doesNotContain("Save permissions");
    }

    @Test
    void dashboardRendersWithoutDataAndWithoutTheStepTabs() {
        String html = render("payroll/dashboard", Map.ofEntries(
                Map.entry("hasData", false), Map.entry("pendingArrears", 0), Map.entry("pendingArrearsAmount", "₹0"),
                Map.entry("awaitingVerify", 0L), Map.entry("awaitingApproval", 0L), Map.entry("awaitingLock", 0L),
                Map.entry("recent", List.of()), Map.entry("canCreate", true),
                Map.entry("kpis", List.of(new com.maharecruitment.gov.in.payroll.web.PayrollDashboardController.Kpi(
                        "Net payable", "-", "after the first run", "green", "fa-solid fa-wallet", ""),
                        new com.maharecruitment.gov.in.payroll.web.PayrollDashboardController.Kpi(
                        "Employees paid", "49", "1 bill(s)", "blue", "fa-solid fa-users", "", "/payroll/dashboard/employees"))),
                Map.entry("setup", List.of(new com.maharecruitment.gov.in.payroll.web.PayrollDashboardController.SetupStep(
                        "Pay components", "text", "/payroll/masters/components", false))),
                Map.entry("setupDone", 0L), Map.entry("setupTotal", 1), Map.entry("setupComplete", false),
                Map.entry("setupPercent", 0L), Map.entry("shortcuts", List.of())));
        assertThat(html).contains("Payroll dashboard").contains("Getting started").contains("Net payable")
                .contains("Pay components").doesNotContain("Step 1");
    }

    @Test
    void salaryPreviewAndMyPayslipsRender() {
        EmployeeSalary salary = new EmployeeSalary();
        SalaryStructure structure = new SalaryStructure();
        structure.setName("MAHAIT Standard");
        salary.setStructure(structure);
        salary.setEffectiveFrom(LocalDate.of(2026, 4, 1));
        Preview preview = new Preview(
                List.of(new PreviewLine("BASIC", "Basic Scale", ComponentType.EARNING, new BigDecimal("24407"))),
                new BigDecimal("51060"), new BigDecimal("48060"), new BigDecimal("3624"), new BigDecimal("44436"));
        String html = render("payroll/salary-preview",
                Map.of("salary", salary, "employeeLabel", "E1 - A", "preview", preview));
        assertThat(html).contains("51,060.00").contains("44,436.00").contains("MAHAIT Standard");

        PayrollRun run = run(RunStatus.LOCKED);
        PayrollRunEmployee line = line(run);
        String mine = render("payroll/my-payslips", Map.of("payslips", List.of(line), "employeeFound", true));
        assertThat(mine).contains("November 2026").contains("/payroll/my-payslips/10");
    }

    @Test
    void billGroupsAndTheirEmployeesRender() {
        com.maharecruitment.gov.in.payroll.entity.BillGroup group = new com.maharecruitment.gov.in.payroll.entity.BillGroup();
        group.setId(3L);
        group.setName("Arrears Bill");
        group.setBillType(com.maharecruitment.gov.in.payroll.entity.BillType.ARREARS);
        String list = render("payroll/bill-groups", Map.of("groups", List.of(group), "counts", Map.of(3L, 4L),
                "types", com.maharecruitment.gov.in.payroll.entity.BillType.values(), "canManage", true));
        assertThat(list).contains("Arrears Bill").contains("Arrears").contains("/payroll/bill-groups/3")
                .contains("/payroll/bill-groups/3/toggle").contains("Create group");

        com.maharecruitment.gov.in.payroll.entity.BillGroupMember member = new com.maharecruitment.gov.in.payroll.entity.BillGroupMember();
        member.setId(9L);
        member.setBillGroup(group);
        member.setEmployeeId(5L);
        member.setEffectiveFrom(LocalDate.of(2026, 11, 1));
        com.maharecruitment.gov.in.payroll.entity.BillGroupAudit audit = new com.maharecruitment.gov.in.payroll.entity.BillGroupAudit();
        audit.setAction("EMPLOYEE_ADDED");
        audit.setEmployeeName("Asha Patil");
        audit.setActedBy("hr");
        audit.setActedAt(LocalDateTime.of(2026, 12, 1, 9, 0));
        com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity employee = new com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity();
        employee.setEmployeeId(5L);
        employee.setEmployeeCode("MH001");
        employee.setFullName("Asha Patil");
        String members = render("payroll/bill-group-members", Map.of("group", group,
                "members", List.of(new com.maharecruitment.gov.in.payroll.service.BillGroupService.MemberView(member, "MH001", "Asha Patil")),
                "audit", List.of(audit), "employees", List.of(employee), "currentIds", Set.of(5L), "today", "2026-12-01", "canManage", true));
        assertThat(members).contains("Asha Patil").contains("EMPLOYEE_ADDED").contains("/payroll/bill-groups/3/members")
                .contains("/payroll/bill-groups/3/members/remove-selected").contains("name=\"memberIds\"").contains("selectAllMembers").contains("/payroll/bill-groups/3/sync").contains("emp-check")
                .contains("checked=\"checked\"").contains("name=\"listedIds\"");
    }

    @Test
    void arrearsPageShowsTheFormAndApprovalButtons() {
        PayComponent basic = new PayComponent();
        basic.setId(1L);
        basic.setCode("BASIC");
        basic.setName("Basic Scale");
        basic.setType(ComponentType.EARNING);
        com.maharecruitment.gov.in.payroll.entity.ArrearsEntry entry = new com.maharecruitment.gov.in.payroll.entity.ArrearsEntry();
        entry.setId(4L);
        entry.setEmployeeId(5L);
        entry.setComponent(basic);
        entry.setPeriodFrom(LocalDate.of(2026, 3, 1));
        entry.setPeriodTo(LocalDate.of(2026, 5, 1));
        entry.setAmount(new BigDecimal("3000"));
        entry.setCalcDetails("3 month(s) Mar 2026 to May 2026 x 1000 = 3000");
        com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity employee = new com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity();
        employee.setEmployeeId(5L);
        employee.setEmployeeCode("MH001");
        employee.setFullName("Asha Patil");
        String html = render("payroll/arrears", Map.of("entries", List.of(entry), "names", Map.of(5L, "Asha Patil (MH001)"),
                "employees", List.of(employee), "components", List.of(basic), "canManage", true, "canApprove", true,
                "lastMonth", "2026-11"));
        assertThat(html).contains("Asha Patil (MH001)").contains("3,000.00").contains("PENDING")
                .contains("/payroll/arrears/4/approve").contains("/payroll/arrears/4/reject").contains("Add arrears")
                .contains("type=\"month\"");
    }

    @Test
    void deleteConfirmationShowsTheBillFiguresAndAMandatoryReason() {
        var summary = new com.maharecruitment.gov.in.payroll.service.PayrollRunService.BillSummary(1L, "REG-202611-0001",
                com.maharecruitment.gov.in.payroll.entity.BillType.REGULAR, null, 2026, 11, RunStatus.DRAFT, 49,
                new BigDecimal("128700"), new BigDecimal("7243"), new BigDecimal("121457"), true, false);
        String html = render("payroll/run-withdraw", Map.of("summary", summary, "runLabel", "November 2026",
                "reasons", List.of("Amount mismatch", "Duplicate bill generated")));
        assertThat(html).contains("Delete this bill?").contains("REG-202611-0001").contains("Regular").contains("November 2026")
                .contains("49").contains("128,700.00").contains("7,243.00").contains("121,457.00")
                .contains("Amount mismatch").contains("name=\"reasonChoice\"").contains("/payroll/runs/1/withdraw")
                .contains("Delete bill");

        var approved = new com.maharecruitment.gov.in.payroll.service.PayrollRunService.BillSummary(1L, "REG-202611-0001",
                com.maharecruitment.gov.in.payroll.entity.BillType.REGULAR, null, 2026, 11, RunStatus.APPROVED, 49,
                new BigDecimal("128700"), new BigDecimal("7243"), new BigDecimal("121457"), false, true);
        String cancel = render("payroll/run-withdraw", Map.of("summary", approved, "runLabel", "November 2026",
                "reasons", List.of("Amount mismatch")));
        assertThat(cancel).contains("Cancel this bill?").contains("cannot be deleted directly").contains("Cancel bill");
    }

    @Test
    void salaryChangeStatementHighlightsIncreasesDecreasesNewAndRemovedComponents() {
        var rows = List.of(
                new com.maharecruitment.gov.in.payroll.service.SalaryChangeService.ComponentChange(1L, "BASIC", "Basic Salary",
                        ComponentType.EARNING, new BigDecimal("30000"), new BigDecimal("32000"), new BigDecimal("2000"), "INCREASED"),
                new com.maharecruitment.gov.in.payroll.service.SalaryChangeService.ComponentChange(2L, "SPL", "Special Allowance",
                        ComponentType.EARNING, new BigDecimal("3000"), BigDecimal.ZERO, new BigDecimal("-3000"), "REMOVED"),
                new com.maharecruitment.gov.in.payroll.service.SalaryChangeService.ComponentChange(3L, "MED", "Medical Allowance",
                        ComponentType.EARNING, BigDecimal.ZERO, new BigDecimal("1500"), new BigDecimal("1500"), "NEW"));
        var employee = new com.maharecruitment.gov.in.payroll.service.SalaryChangeService.EmployeeChange(5L, "MH001",
                "Asha Patil", "Finance", "Accountant", rows, new BigDecimal("33000"), new BigDecimal("33500"),
                new BigDecimal("500"), new BigDecimal("30000"), new BigDecimal("31000"), new BigDecimal("1000"),
                new BigDecimal("3.33"), "Salary revised effective 01-11-2026", "hr", LocalDateTime.of(2026, 11, 2, 10, 0),
                true, true, true);
        var statement = new com.maharecruitment.gov.in.payroll.service.SalaryChangeService.Statement(2026, 11, 2026, 10,
                "November 2026", "October 2026", true, true, null, List.of(employee), 1);
        String html = render("payroll/salary-change", Map.ofEntries(Map.entry("statement", statement),
                Map.entry("month", 11), Map.entry("year", 2026), Map.entry("changesOnly", true),
                Map.entry("months", List.of(new String[] { "11", "November" })), Map.entry("canExport", true)));
        assertThat(html).contains("Asha Patil").contains("Finance").contains("Accountant").contains("Basic Salary")
                .contains("+2,000").contains("-3,000").contains("chg-INCREASED").contains("chg-REMOVED").contains("chg-NEW")
                .contains("Total Earnings").contains("Net Salary").contains("+3.33%")
                .contains("Salary revised effective 01-11-2026").contains("Export to Excel")
                .contains("/payroll/salary-change/export.xlsx");

        var unavailable = new com.maharecruitment.gov.in.payroll.service.SalaryChangeService.Statement(2026, 11, 2026, 10,
                "November 2026", "October 2026", true, false,
                "Comparison data is not available: there is no payroll for the previous month, October 2026.", List.of(), 0);
        String none = render("payroll/salary-change", Map.ofEntries(Map.entry("statement", unavailable),
                Map.entry("month", 11), Map.entry("year", 2026), Map.entry("changesOnly", true),
                Map.entry("months", List.of(new String[] { "11", "November" })), Map.entry("canExport", true)));
        assertThat(none).contains("Comparison data is not available").doesNotContain("Export to Excel");
    }

    @Test
    void runsListShowsBillNumbersTypesAndDeleteOrCancelLinks() {
        PayrollRun draft = run(RunStatus.DRAFT);
        draft.setBillNumber("REG-202611-0001");
        PayrollRun approved = run(RunStatus.APPROVED);
        approved.setId(2L);
        approved.setBillType(com.maharecruitment.gov.in.payroll.entity.BillType.SUPPLEMENTARY);
        approved.setBillNumber("SUP-202611-0002");
        com.maharecruitment.gov.in.payroll.entity.PayrollBillDeletion gone = new com.maharecruitment.gov.in.payroll.entity.PayrollBillDeletion();
        gone.setBillNumber("REG-202610-0007");
        gone.setBillType(com.maharecruitment.gov.in.payroll.entity.BillType.REGULAR);
        gone.setAction("DELETED");
        gone.setReason("Amount mismatch");
        gone.setActedBy("hr");
        gone.setActedAt(LocalDateTime.of(2026, 11, 3, 10, 0));
        String html = render("payroll/runs", Map.ofEntries(Map.entry("runs", List.of(draft, approved)),
                Map.entry("defaultMonth", 11), Map.entry("defaultYear", 2026),
                Map.entry("months", List.of(new String[] { "11", "November" })), Map.entry("canCreate", true),
                Map.entry("canDelete", true), Map.entry("canCancel", true), Map.entry("billGroups", List.of()),
                Map.entry("deletions", List.of())));
        assertThat(html).contains("REG-202611-0001").contains("SUP-202611-0002").contains("Supplementary")
                .contains("/payroll/runs/1/withdraw").contains("/payroll/runs/2/withdraw").contains(">Delete<").contains(">Cancel<")
                .contains("/payroll/audit-log").doesNotContain("REG-202610-0007").doesNotContain("Amount mismatch")
                .contains("Regular bill - all MAHAIT employees");

        // the deleted and cancelled history has its own page
        String audit = render("payroll/audit-log", Map.of("deletions", List.of(gone)));
        assertThat(audit).contains("Audit log").contains("REG-202610-0007").contains("Amount mismatch").contains("DELETED");
    }

    private static PayrollRun run(RunStatus status) {
        PayrollRun run = new PayrollRun();
        run.setId(1L);
        run.setYear(2026);
        run.setMonth(11);
        run.setStatus(status);
        run.setEmployeeCount(1);
        run.setErrorCount(0);
        run.setTotalGross(new BigDecimal("40050"));
        run.setTotalNet(new BigDecimal("36426"));
        run.setGeneratedAt(LocalDateTime.of(2026, 12, 1, 9, 30));
        run.setSettingsSnapshot("DAYS_BASIS=CALENDAR");
        return run;
    }

    private static PayrollRunEmployee line(PayrollRun run) {
        PayrollRunEmployee line = new PayrollRunEmployee();
        line.setId(10L);
        line.setRun(run);
        line.setEmployeeId(5L);
        line.setEmployeeCode("MH001");
        line.setEmployeeName("Asha Patil");
        line.setDesignation("Network Support Engineer");
        line.setStructureName("MAHAIT Standard");
        line.setDaysInMonth(30);
        line.setPresentDays(13);
        line.setWeekOffDays(6);
        line.setHolidayDays(4);
        line.setLeaveAdjustedDays(new BigDecimal("2"));
        line.setAbsentDays(5);
        line.setLopDays(new BigDecimal("5"));
        line.setPaidDays(new BigDecimal("25"));
        line.setGrossFull(new BigDecimal("48060"));
        line.setGrossEarned(new BigDecimal("40050"));
        line.setTotalDeduction(new BigDecimal("3624"));
        line.setNetPayable(new BigDecimal("36426"));
        line.setLineStatus("WARNING");
        line.setMessage("5 LOP day(s)");
        return line;
    }

    private static PayrollRunComponent component(PayrollRunEmployee line, String code, String name, ComponentType type,
            String full, String earned) {
        PayrollRunComponent component = new PayrollRunComponent();
        component.setRunEmployee(line);
        component.setCode(code);
        component.setName(name);
        component.setType(type);
        component.setFullAmount(new BigDecimal(full));
        component.setEarnedAmount(new BigDecimal(earned));
        return component;
    }
}
