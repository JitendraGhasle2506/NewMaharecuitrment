package com.maharecruitment.gov.in.invoice.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.view.ThymeleafViewResolver;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import com.maharecruitment.gov.in.invoice.service.GrRateService;

class GrRateControllerTest {
    @Test
    void rendersValidationAndAcceptsConfiguredValues() throws Exception {
        var templates = new ClassLoaderTemplateResolver();
        templates.setPrefix("templates/");
        templates.setSuffix(".html");
        var engine = new SpringTemplateEngine();
        engine.setTemplateResolver(templates);
        var views = new ThymeleafViewResolver();
        views.setTemplateEngine(engine);
        var rates = mock(GrRateService.class);
        var mvc = MockMvcBuilders.standaloneSetup(new GrRateController(rates)).setViewResolvers(views).build();
        var config = new GrRateService.Config(new BigDecimal("80"), new BigDecimal("20"), BigDecimal.TEN,
                new BigDecimal("18"), 0, RoundingMode.HALF_UP);
        var schedule = new GrRateService.Schedule(config, Map.of());
        when(rates.schedule()).thenReturn(schedule);
        BigDecimal salary = new BigDecimal("24199");
        when(rates.rows(schedule)).thenReturn(List.of(
                new GrRateService.Row(1, "Developer", "L1", LocalDate.now(), salary, config.calculate(salary), null),
                new GrRateService.Row(2, "Analyst", "L2", LocalDate.now(), salary, config.calculate(salary),
                        new GrRateService.Approval(new BigDecimal("33273"), true))));
        String html = mvc.perform(get("/admin/gr-rates")).andReturn().getResponse().getContentAsString();
        assertThat(html).contains("33274", "Override applied", "Unverified", "HALF_UP");
        mvc.perform(post("/admin/gr-rates").param("salary", "80").param("agency", "20")
                .param("mahaIt", "10").param("gst", "18").param("mode", "HALF_UP").param("scale", "0"));
        verify(rates).save(config);
        mvc.perform(post("/admin/gr-rates/approval").param("id", "2").param("amount", "33273").param("override", "true"));
        verify(rates).approve(2L, new BigDecimal("33273"), true);
    }
}
