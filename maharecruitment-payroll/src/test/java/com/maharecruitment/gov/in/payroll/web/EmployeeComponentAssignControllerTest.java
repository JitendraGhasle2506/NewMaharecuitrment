package com.maharecruitment.gov.in.payroll.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.view.InternalResourceViewResolver;

import com.maharecruitment.gov.in.payroll.repository.PayComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.RolePermissionRepository;
import com.maharecruitment.gov.in.payroll.service.EmployeeComponentService;
import com.maharecruitment.gov.in.payroll.service.EmployeeComponentService.OverrideChange;
import com.maharecruitment.gov.in.payroll.service.EmployeeComponentService.Result;
import com.maharecruitment.gov.in.payroll.service.EmployeeComponentService.Selection;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollRunService;

/** What the browser posts from the Assign components screen turns into the right add / change / remove calls. */
class EmployeeComponentAssignControllerTest {

    private static final TestingAuthenticationToken ADMIN = new TestingAuthenticationToken("admin", "x", "ROLE_ADMIN");

    private EmployeeComponentService service;
    private PayrollRunService runService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(EmployeeComponentService.class);
        runService = mock(PayrollRunService.class);
        when(service.saveForEmployee(any(), anyList(), any(), any(), any(), any())).thenReturn(new Result(0, 0, 1, List.of()));
        when(service.saveOverrides(any(), any(), anyList(), anyList(), any(), anyList())).thenReturn(2);
        mvc = MockMvcBuilders.standaloneSetup(new EmployeeComponentAssignController(
                new PayrollAccessService(mock(RolePermissionRepository.class)), service,
                mock(PayComponentRepository.class), runService))
                .setViewResolvers(new InternalResourceViewResolver())
                .build();
    }

    @Test
    @SuppressWarnings("unchecked")
    void untickedComponentsAreRemovedAndTickedOnesAreSaved() throws Exception {
        mvc.perform(post("/payroll/masters/employee-components/assign/save").principal(ADMIN)
                .param("employeeId", "5781").param("effectiveFrom", "2026-12-01").param("effectiveTo", "")
                .param("componentIds", "7", "9", "10", "11", "12")
                // 7: assigned component, unticked -> remove
                .param("seen_7", "1")
                // 9: assigned component, still ticked, amount changed
                .param("seen_9", "1").param("assign_9", "true").param("amt_9", "100").param("prorate_9", "true")
                // 10: structure component, unticked -> removed for this employee (override 0)
                .param("sseen_10", "1").param("sorig_10", "14644").param("samt_10", "14644")
                // 11: structure component that was removed earlier, ticked again -> back to the structure amount
                .param("sseen_11", "1").param("sassign_11", "true").param("sorig_11", "0").param("sover_11", "1").param("samt_11", "0")
                // 12: structure component, ticked, a different amount typed -> override
                .param("sseen_12", "1").param("sassign_12", "true").param("sorig_12", "7322").param("samt_12", "8000"))
                .andExpect(redirectedUrl("/payroll/masters/employee-components/assign?employeeId=5781&effectiveFrom=2026-12-01&effectiveTo="))
                .andExpect(flash().attributeExists("successMessage"));

        ArgumentCaptor<List<Selection>> selections = ArgumentCaptor.forClass(List.class);
        verify(service).saveForEmployee(eq(5781L), selections.capture(), eq(LocalDate.of(2026, 12, 1)), eq(null), any(), eq("admin"));
        assertThat(selections.getValue()).extracting(Selection::componentId, Selection::assigned)
                .containsExactlyInAnyOrder(org.assertj.core.api.Assertions.tuple(7L, false),
                        org.assertj.core.api.Assertions.tuple(9L, true));
        assertThat(selections.getValue()).filteredOn(s -> s.componentId() == 9L).singleElement()
                .satisfies(s -> {
                    assertThat(s.amount()).isEqualByComparingTo("100");
                    assertThat(s.prorate()).isTrue();
                });

        ArgumentCaptor<List<OverrideChange>> overrides = ArgumentCaptor.forClass(List.class);
        verify(service).saveOverrides(eq(5781L), eq(LocalDate.of(2026, 12, 1)), overrides.capture(), anyList(), eq("admin"), anyList());
        assertThat(overrides.getValue()).hasSize(3);
        assertThat(overrides.getValue()).filteredOn(c -> c.componentId() == 10L).singleElement()
                .satisfies(c -> assertThat(c.amount()).isEqualByComparingTo(BigDecimal.ZERO));
        assertThat(overrides.getValue()).filteredOn(c -> c.componentId() == 11L).singleElement()
                .satisfies(c -> assertThat(c.amount()).isNull());
        assertThat(overrides.getValue()).filteredOn(c -> c.componentId() == 12L).singleElement()
                .satisfies(c -> assertThat(c.amount()).isEqualByComparingTo("8000"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void aStructureComponentThatIsAlreadyRemovedAndStaysUntickedChangesNothing() throws Exception {
        mvc.perform(post("/payroll/masters/employee-components/assign/save").principal(ADMIN)
                .param("employeeId", "5781").param("effectiveFrom", "2026-12-01")
                .param("componentIds", "11")
                .param("sseen_11", "1").param("sorig_11", "0").param("sover_11", "1").param("samt_11", "0"))
                .andExpect(flash().attributeExists("successMessage"));

        ArgumentCaptor<List<OverrideChange>> overrides = ArgumentCaptor.forClass(List.class);
        verify(service).saveOverrides(eq(5781L), any(), overrides.capture(), anyList(), any(), anyList());
        assertThat(overrides.getValue()).isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    void livePreviewRecalculatesEveryRuleFromTheTypedBasic() throws Exception {
        when(service.currentSalary(any(), any())).thenReturn(java.util.Optional.empty());
        when(runService.defaultStructureId()).thenReturn(1L);
        when(runService.liveAmounts(eq(1L), any(), any(), any())).thenReturn(new java.util.LinkedHashMap<>(
                java.util.Map.of("DA", new BigDecimal("30300"), "HRA", new BigDecimal("15150"))));
        mvc.perform(post("/payroll/masters/employee-components/assign/preview").principal(ADMIN)
                .param("employeeId", "5781").param("effectiveFrom", "2026-12-01").param("ov_BASIC", "50500"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.DA").value("30300"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.HRA").value("15150"));
        ArgumentCaptor<java.util.Map<String, BigDecimal>> typed = ArgumentCaptor.forClass(java.util.Map.class);
        verify(runService).liveAmounts(eq(1L), any(), any(), typed.capture());
        assertThat(typed.getValue()).containsEntry("BASIC", new BigDecimal("50500"));
    }
}
