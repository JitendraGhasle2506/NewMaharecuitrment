package com.maharecruitment.gov.in.web.controller.payroll;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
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
import com.maharecruitment.gov.in.payroll.engine.IncomeTaxEngine.Income;
import com.maharecruitment.gov.in.payroll.engine.IncomeTaxEngine.SlabRule;
import com.maharecruitment.gov.in.payroll.engine.IncomeTaxEngine.SurchargeRule;
import com.maharecruitment.gov.in.payroll.entity.TdsChallan;
import com.maharecruitment.gov.in.payroll.entity.TdsQuarterReturn;
import com.maharecruitment.gov.in.payroll.service.Form16Service.AmountLine;
import com.maharecruitment.gov.in.payroll.service.Form16Service.ChallanRow;
import com.maharecruitment.gov.in.payroll.service.Form16Service.Deductor;
import com.maharecruitment.gov.in.payroll.service.Form16Service.Form16;
import com.maharecruitment.gov.in.payroll.service.Form16Service.PartA;
import com.maharecruitment.gov.in.payroll.service.Form16Service.PartB;
import com.maharecruitment.gov.in.payroll.service.Form16Service.Person;
import com.maharecruitment.gov.in.payroll.service.Form16Service.QuarterRow;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;

/** Renders the three Form 16 pages with real objects. */
class Form16TemplatesTest {

    private static BigDecimal n(long v) {
        return BigDecimal.valueOf(v);
    }

    private static String render(String name, java.util.function.Consumer<WebContext> model) throws Exception {
        String template = Files.readString(Path.of("src/main/resources/templates/payroll/" + name + ".html"))
                .replaceAll("th:replace=\"[^\"]*\"", "");
        var request = new MockHttpServletRequest("GET", "/portal/payroll/form16");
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

    private static Form16 form() {
        var rules = new IncomeTaxEngine.Rules("2026-27", "NEW", n(75_000), n(1_200_000), n(60_000), n(4), false, 10,
                List.of(new SlabRule(n(0), n(400_000), n(0)), new SlabRule(n(400_000), n(800_000), n(5)),
                        new SlabRule(n(800_000), n(1_200_000), n(10)), new SlabRule(n(1_200_000), n(1_600_000), n(15)),
                        new SlabRule(n(1_600_000), null, n(20))),
                List.of(new SurchargeRule(n(5_000_000), n(10))));
        var tax = IncomeTaxEngine.calculate(rules, new Income(n(1_500_000), n(0), n(0), n(0), false));
        var quarters = List.of(new QuarterRow(1, "Apr-Jun", "RCPT1", n(24_375), n(24_375)),
                new QuarterRow(2, "Jul-Sep", "-", n(24_375), n(0)), new QuarterRow(3, "Oct-Dec", "-", n(24_375), n(0)),
                new QuarterRow(4, "Jan-Mar", "-", n(24_375), n(0)));
        var challans = List.of(new ChallanRow("Apr 2026", n(8_125), "0510308", "00001", LocalDate.of(2026, 5, 7), true),
                new ChallanRow("May 2026", n(8_125), null, null, null, false));
        var partA = new PartA(quarters, n(97_500), n(24_375), challans);
        var partB = new PartB("NEW", List.of(new AmountLine("Basic", n(1_500_000))), n(1_500_000), n(0), List.of(), n(0),
                n(1_500_000), n(0), n(0), tax, n(97_500), n(0), n(0));
        return new Form16("2026-27", "2027-28", LocalDate.of(2026, 4, 1), LocalDate.of(2027, 3, 31),
                new Deductor("MITCL", "Mumbai", "NOT SET", "NOT SET", "NOT SET", "NOT SET"),
                new Person(7L, "MahaIT3033", "Sachin Sapkal", "ABCDE1234F", "Pune", "Analyst"), true,
                List.of("Deductor TAN is NOT SET"), partA, partB);
    }

    @Test
    void certificateRendersBothParts() throws Exception {
        String html = render("form16", c -> {
            c.setVariable("fy", "2026-27");
            c.setVariable("self", false);
            c.setVariable("form", form());
        });
        assertThat(html).contains("FORM NO. 16 - PART A", "FORM NO. 16 - PART B", "RCPT1", "0510308", "PROVISIONAL",
                "Sachin Sapkal", "97,500.00", "not entered");
        assertThat(html).doesNotContain("th:text");
    }

    @Test
    void certificateRendersErrorWithoutForm() throws Exception {
        String html = render("form16", c -> {
            c.setVariable("fy", "2026-27");
            c.setVariable("self", true);
            c.setVariable("errorMessage", "Not ready");
        });
        assertThat(html).contains("Not ready");
    }

    @Test
    void listRenders() throws Exception {
        EmployeeEntity e = new EmployeeEntity();
        e.setEmployeeId(7L);
        e.setEmployeeCode("MahaIT3033");
        e.setFullName("Sachin Sapkal");
        String html = render("form16-list", c -> {
            c.setVariable("fy", "2026-27");
            c.setVariable("q", "");
            c.setVariable("employees", List.of(e));
            c.setVariable("deductor", form().deductor());
        });
        assertThat(html).contains("Open Form 16", "MahaIT3033", "TAN or PAN is not set");
    }

    @Test
    void challansRenders() throws Exception {
        TdsChallan ch = new TdsChallan();
        ch.setId(3L);
        ch.setFinancialYear("2026-27");
        ch.setDeductionYear(2026);
        ch.setDeductionMonth(4);
        ch.setBsrCode("0510308");
        ch.setChallanSerial("00001");
        ch.setDepositDate(LocalDate.of(2026, 5, 7));
        TdsQuarterReturn q = new TdsQuarterReturn();
        q.setFinancialYear("2026-27");
        q.setQuarter(2);
        q.setReceiptNumber("RCPT-Q2");
        String html = render("form16-challans", c -> {
            c.setVariable("fy", "2026-27");
            c.setVariable("challans", List.of(ch));
            c.setVariable("quarters", List.of(q));
        });
        assertThat(html).contains("0510308", "RCPT-Q2", "Save challan");
        assertThat(html).contains("autocomplete=\"off\"");
    }
}
