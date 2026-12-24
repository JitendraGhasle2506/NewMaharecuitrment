package com.maharecruitment.gov.in.web.controller.payroll;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.StringTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import com.maharecruitment.gov.in.payroll.engine.IncomeTaxEngine;
import com.maharecruitment.gov.in.payroll.engine.IncomeTaxEngine.Declared;
import com.maharecruitment.gov.in.payroll.engine.IncomeTaxEngine.Projection;
import com.maharecruitment.gov.in.payroll.engine.IncomeTaxEngine.SlabRule;
import com.maharecruitment.gov.in.payroll.engine.IncomeTaxEngine.SurchargeRule;
import com.maharecruitment.gov.in.payroll.entity.EmployeeTaxCalculation;
import com.maharecruitment.gov.in.payroll.entity.EmployeeTaxDeclaration;
import com.maharecruitment.gov.in.payroll.entity.IncomeTaxSlab;
import com.maharecruitment.gov.in.payroll.entity.IncomeTaxSurcharge;
import com.maharecruitment.gov.in.payroll.entity.IncomeTaxYear;
import com.maharecruitment.gov.in.payroll.service.IncomeTaxProjectionService;
import com.maharecruitment.gov.in.payroll.service.IncomeTaxService;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;

/** Renders the four income tax pages with real objects, so a template error shows up here and not on a live screen. */
class IncomeTaxTemplatesTest {

    private static BigDecimal n(long value) {
        return BigDecimal.valueOf(value);
    }

    private static String render(String name, java.util.function.Consumer<WebContext> model) throws Exception {
        String template = Files.readString(Path.of("src/main/resources/templates/payroll/" + name + ".html"))
                .replaceAll("th:replace=\"[^\"]*\"", "");
        var request = new MockHttpServletRequest("GET", "/portal/payroll/income-tax");
        request.setContextPath("/portal");
        var app = JakartaServletWebApplication.buildApplication(new MockServletContext());
        var context = new WebContext(app.buildExchange(request, new MockHttpServletResponse()));
        context.setVariable("_csrf", Map.of("parameterName", "_csrf", "token", "test-token"));
        model.accept(context);
        var engine = new SpringTemplateEngine();
        engine.setTemplateResolver(new StringTemplateResolver());
        String html = engine.process(template, context);
        Files.writeString(Path.of("target/" + name + "-preview.html"), html);
        return html;
    }

    private static EmployeeEntity employee() {
        EmployeeEntity employee = new EmployeeEntity();
        employee.setEmployeeId(7L);
        employee.setEmployeeCode("MahaIT3033");
        employee.setFullName("Sachin Sapkal");
        employee.setStatus("ACTIVE");
        employee.setRecruitmentType("MAHAIT");
        employee.setJoiningDate(LocalDate.of(2025, 1, 1));
        return employee;
    }

    private static IncomeTaxYear year() {
        IncomeTaxYear year = new IncomeTaxYear();
        year.setId(5L);
        year.setFinancialYear("2026-27");
        year.setRegime("NEW");
        year.setStandardDeduction(n(75_000));
        year.setRebateLimit(n(1_200_000));
        year.setMaxRebate(n(60_000));
        year.setCessPercent(n(4));
        year.setRoundingUnit(10);
        year.setEffectiveDate(LocalDate.of(2026, 4, 1));
        return year;
    }

    private static IncomeTaxEngine.Rules rules() {
        return new IncomeTaxEngine.Rules("2026-27", "NEW", n(75_000), n(1_200_000), n(60_000), n(4), false, 10,
                List.of(new SlabRule(n(0), n(400_000), n(0)), new SlabRule(n(400_000), n(800_000), n(5)),
                        new SlabRule(n(800_000), n(1_200_000), n(10)), new SlabRule(n(1_200_000), n(1_600_000), n(15)),
                        new SlabRule(n(1_600_000), null, n(20))),
                List.of(new SurchargeRule(n(5_000_000), n(10))));
    }

    @Test
    void configurationPageShowsTheYearSlabsAndSurchargeWithTheirForms() throws Exception {
        IncomeTaxSlab slab = new IncomeTaxSlab();
        slab.setId(11L);
        slab.setFinancialYearId(5L);
        slab.setMinIncome(n(400_000));
        slab.setMaxIncome(n(800_000));
        slab.setTaxPercent(n(5));
        IncomeTaxSurcharge surcharge = new IncomeTaxSurcharge();
        surcharge.setId(21L);
        surcharge.setThresholdIncome(n(5_000_000));
        surcharge.setSurchargePercent(n(10));
        String html = render("income-tax-config", c -> {
            c.setVariable("years", List.of(year()));
            c.setVariable("selected", year());
            c.setVariable("slabs", List.of(slab));
            c.setVariable("surcharges", List.of(surcharge));
            c.setVariable("canManage", true);
            c.setVariable("successMessage", "Saved");
        });
        assertThat(html).contains("2026-27 NEW", "Edit 2026-27 NEW", "value=\"75000", "value=\"1200000", "value=\"60000",
                "/portal/payroll/income-tax/config/year/5/slabs", "/portal/payroll/income-tax/config/year/5/slabs/11/delete",
                "/portal/payroll/income-tax/config/year/5/surcharges", "5,000,000", "Add slab", "Add surcharge",
                "value=\"test-token\"", "yearId=5");
        assertThat(render("income-tax-config", c -> {
            c.setVariable("years", List.<IncomeTaxYear>of());
            c.setVariable("selected", null);
            c.setVariable("canManage", false);
        })).contains("No financial year is set up yet.").doesNotContain("Add slab");
    }

    @Test
    void readOnlyUsersSeeFiguresButNoForms() throws Exception {
        IncomeTaxSlab slab = new IncomeTaxSlab();
        slab.setId(11L);
        slab.setMinIncome(n(400_000));
        slab.setTaxPercent(n(5));
        String html = render("income-tax-config", c -> {
            c.setVariable("years", List.of(year()));
            c.setVariable("selected", year());
            c.setVariable("slabs", List.of(slab));
            c.setVariable("surcharges", List.<IncomeTaxSurcharge>of());
            c.setVariable("canManage", false);
        });
        assertThat(html).contains("400,000", "No limit").doesNotContain("Add slab", "Save changes", "/delete");
    }

    @Test
    void declarationPageListsEmployeesAndFillsTheFormFromTheDeclaration() throws Exception {
        EmployeeEntity employee = employee();
        EmployeeTaxDeclaration declaration = new EmployeeTaxDeclaration();
        declaration.setId(3L);
        declaration.setEmployeeId(7L);
        declaration.setFinancialYear("2026-27");
        declaration.setRegime("NEW");
        declaration.setPreviousEmployerSalary(n(600_000));
        declaration.setPreviousEmployerTds(n(20_000));
        declaration.setStatus(EmployeeTaxDeclaration.SUBMITTED);
        String html = render("income-tax-declaration", c -> {
            c.setVariable("fy", "2026-27");
            c.setVariable("q", "sap");
            c.setVariable("employees", List.of(employee));
            c.setVariable("regimes", List.of("NEW"));
            c.setVariable("declarations", List.of(declaration));
            c.setVariable("names", Map.of(7L, employee));
            c.setVariable("employee", employee);
            c.setVariable("declaration", declaration);
            c.setVariable("canManage", true);
        });
        assertThat(html).contains("MahaIT3033 - Sachin Sapkal", "value=\"600000", "value=\"20000", "SUBMITTED",
                "name=\"action\" value=\"submit\"", "Submit declaration", "Verify",
                "/portal/payroll/income-tax/declarations/3/verify", "(1 found)");
        assertThat(render("income-tax-declaration", c -> {
            c.setVariable("fy", "2026-27");
            c.setVariable("q", "");
            c.setVariable("employees", List.of(employee));
            c.setVariable("regimes", List.<String>of());
            c.setVariable("declarations", List.<EmployeeTaxDeclaration>of());
            c.setVariable("names", Map.of(7L, employee));
            c.setVariable("employee", employee);
            c.setVariable("canManage", true);
        })).contains("No income tax rules are set up for").doesNotContain("Submit declaration");
    }

    @Test
    void calculationPageShowsTheWorkedExample() throws Exception {
        // Rs 15,00,000 a year: taxable 14,25,000, tax 93,750, cess 3,750, annual tax 97,500, 8,125 a month
        var plan = IncomeTaxEngine.plan(rules(), new Declared(null, null, null, null, true),
                new Projection(n(0), n(0), n(125_000), n(125_000), 11, true));
        var decision = new IncomeTaxService.Decision("2026-27", "NEW", new Declared(null, n(0), null, null, true), plan,
                plan.tds(), null);
        var projected = new IncomeTaxProjectionService.Projected(employee(), YearMonth.of(2026, 4), n(125_000), n(125_000),
                decision, null);
        EmployeeTaxCalculation history = new EmployeeTaxCalculation();
        history.setCalcMonth(4);
        history.setCalcYear(2026);
        history.setSource("RUN");
        history.setCalculatedBy("hr");
        history.setTaxableIncome(n(1_425_000));
        history.setTotalAnnualTax(n(97_500));
        history.setMonthlyTds(n(8_125));
        String html = render("income-tax-calculation", c -> {
            c.setVariable("employees", List.of(employee()));
            c.setVariable("employeeId", 7L);
            c.setVariable("month", "2026-04");
            c.setVariable("projected", projected);
            c.setVariable("history", List.of(history));
            c.setVariable("canSave", true);
        });
        assertThat(html).contains("Sachin Sapkal (MahaIT3033)", "1,500,000", "1,425,000", "93,750", "3,750.00", "97,500",
                "8,125", "20,000", "40,000", "33,750", "Save to history", "Payroll bill", "no limit");
    }

    @Test
    void dashboardShowsTheTotalsAndEveryEmployee() throws Exception {
        var summary = new IncomeTaxProjectionService.Summary("2026-27", 3, 2, 1, 1, n(97_500), n(8_125), n(89_375),
                List.of(new IncomeTaxProjectionService.Row(7L, "MahaIT3033", "Sachin Sapkal", true, "NEW", n(1_425_000),
                        n(97_500), n(8_125), n(89_375), n(8_125)),
                        new IncomeTaxProjectionService.Row(8L, "MahaIT0001", "Asha A", false, null, null, null, null, null,
                                null)));
        String html = render("income-tax-dashboard", c -> {
            c.setVariable("summary", summary);
            c.setVariable("fy", "2026-27");
            c.setVariable("month", "2026-12");
            c.setVariable("canCalculate", true);
        });
        assertThat(html).contains("Total employees", "Employees with zero tax", "Employees with taxable income",
                "Total projected tax liability", "Total tax deducted", "Remaining tax liability", "97,500", "89,375",
                "MahaIT3033 - Sachin Sapkal", "Not calculated", "Calculate all employees",
                "/portal/payroll/income-tax/calculation?employeeId=7");
    }
}
