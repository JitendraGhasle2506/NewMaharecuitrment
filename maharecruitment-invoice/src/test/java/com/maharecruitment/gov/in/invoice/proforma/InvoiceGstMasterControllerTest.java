package com.maharecruitment.gov.in.invoice.proforma;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.view.ThymeleafViewResolver;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import com.maharecruitment.gov.in.auth.entity.User;
import com.maharecruitment.gov.in.auth.repository.UserRepository;
import com.maharecruitment.gov.in.invoice.service.InvoiceGstService;

class InvoiceGstMasterControllerTest {
    private static final LocalDate START_DATE = LocalDate.of(2027, 1, 1);

    private final UserRepository users = mock(UserRepository.class);
    private final InvoiceGstService gst = mock(InvoiceGstService.class);
    private final InvoiceGstMasterController controller = new InvoiceGstMasterController(
            new ProformaActorResolver(users, mock(ProformaLevelStageService.class)), gst);

    @Test
    void levelOneCanViewAndSaveTheTotalRate() {
        var actor = auditor(1);
        when(gst.currentRate()).thenReturn(new BigDecimal("18.0000"));
        var model = new ExtendedModelMap();

        assertEquals("invoice/gst-master", controller.show(actor, model, null));
        assertEquals("18", model.get("gstRate"));
        assertEquals("redirect:/auditor/gst-master",
                controller.save(actor, "12", START_DATE, new RedirectAttributesModelMap()));
        verify(gst).updateRate(new BigDecimal("12"), START_DATE);
    }

    @Test
    void editLoadsTheSavedRateAndDate() {
        var rows = List.of(new InvoiceGstService.SavedRate(START_DATE, "12"));
        when(gst.savedRates()).thenReturn(rows);
        var model = new ExtendedModelMap();
        controller.show(auditor(1), model, START_DATE);
        assertEquals(rows, model.get("savedRates"));
        assertEquals(true, model.get("editing"));
        assertEquals("12", model.get("gstRate"));
        assertEquals(START_DATE, model.get("effectiveFrom"));
    }

    @Test
    void rendersSavedDateAndEditLink() throws Exception {
        var templates = new ClassLoaderTemplateResolver();
        templates.setPrefix("templates/");
        templates.setSuffix(".html");
        var engine = new SpringTemplateEngine();
        engine.setTemplateResolver(templates);
        var views = new ThymeleafViewResolver();
        views.setTemplateEngine(engine);
        var mvc = MockMvcBuilders.standaloneSetup(controller).setViewResolvers(views).build();
        when(gst.savedRates()).thenReturn(List.of(new InvoiceGstService.SavedRate(START_DATE, "12")));
        when(gst.currentRate()).thenReturn(BigDecimal.valueOf(18));
        when(gst.today()).thenReturn(START_DATE.minusDays(1));
        String path = "/auditor/gst-master";
        var actor = auditor(1);
        String page = mvc.perform(get(path).principal(actor)).andReturn().getResponse().getContentAsString();
        assertThat(page).contains("Add GST rate", "01-01-2027", "12%", "?edit=2027-01-01");
        String edit = mvc.perform(get(path).param("edit", START_DATE.toString()).principal(actor))
                .andReturn().getResponse().getContentAsString();
        assertThat(edit).contains("Update GST rate", "readonly", "value=\"12\"");
    }

    @Test
    void levelTwoCannotViewOrSaveTheMaster() {
        var actor = auditor(2);

        assertThrows(AccessDeniedException.class, () -> controller.show(actor, new ExtendedModelMap(), null));
        assertThrows(AccessDeniedException.class,
                () -> controller.save(actor, "12", START_DATE, new RedirectAttributesModelMap()));
        verifyNoInteractions(gst);
    }

    private UsernamePasswordAuthenticationToken auditor(int level) {
        var user = new User();
        user.setAuditorLevel(level);
        when(users.findByEmailIgnoreCaseAndActiveTrue("auditor@example.com")).thenReturn(Optional.of(user));
        return new UsernamePasswordAuthenticationToken("auditor@example.com", "unused",
                List.of(new SimpleGrantedAuthority("ROLE_FINANCE")));
    }
}
