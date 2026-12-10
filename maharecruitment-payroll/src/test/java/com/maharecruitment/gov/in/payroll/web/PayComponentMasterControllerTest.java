package com.maharecruitment.gov.in.payroll.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.view.InternalResourceViewResolver;

import com.maharecruitment.gov.in.payroll.entity.ComponentType;
import com.maharecruitment.gov.in.payroll.entity.PayComponent;
import com.maharecruitment.gov.in.payroll.entity.RolePermission;
import com.maharecruitment.gov.in.payroll.repository.PayComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.RolePermissionRepository;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;

class PayComponentMasterControllerTest {

    private PayComponentRepository repository;
    private RolePermissionRepository permissions;
    private MockMvc mvc;

    private static final TestingAuthenticationToken HR = new TestingAuthenticationToken("hr", "x", "ROLE_HR");
    private static final TestingAuthenticationToken NOBODY = new TestingAuthenticationToken("emp", "x", "ROLE_EMPLOYEE");
    private static final TestingAuthenticationToken ADMIN = new TestingAuthenticationToken("admin", "x", "ROLE_ADMIN");

    @BeforeEach
    void setUp() {
        repository = mock(PayComponentRepository.class);
        permissions = mock(RolePermissionRepository.class);
        when(permissions.findByRoleNameIn(anyCollection())).thenAnswer(invocation -> {
            java.util.Collection<String> roles = invocation.getArgument(0);
            return roles.contains("ROLE_HR")
                    ? List.of(grant("ROLE_HR", PayrollPermission.MASTER_VIEW), grant("ROLE_HR", PayrollPermission.MASTER_MANAGE))
                    : List.of();
        });
        when(repository.save(any(PayComponent.class))).thenAnswer(invocation -> invocation.getArgument(0));
        PayComponent basic = new PayComponent();
        basic.setId(1L);
        basic.setCode("BASIC");
        basic.setName("Basic");
        when(repository.findAllByOrderByDisplayOrderAscIdAsc()).thenReturn(List.of(basic));
        when(repository.findById(1L)).thenReturn(Optional.of(basic));
        when(repository.findByCodeIgnoreCase(any())).thenReturn(Optional.empty());

        mvc = MockMvcBuilders
                .standaloneSetup(new PayComponentMasterController(new PayrollAccessService(permissions), repository))
                .setViewResolvers(new InternalResourceViewResolver())
                .build();
    }

    private static RolePermission grant(String role, PayrollPermission permission) {
        RolePermission granted = new RolePermission();
        granted.setRoleName(role);
        granted.setPermission(permission.name());
        return granted;
    }

    @Test
    void pageListsRowsAndOffersTheFormToARoleThatMayManage() throws Exception {
        mvc.perform(get("/payroll/masters/components").principal(HR))
                .andExpect(status().isOk())
                .andExpect(view().name("payroll/master"))
                .andExpect(model().attributeExists("page"));
    }

    @Test
    void roleWithoutPayrollPermissionIsRefused() {
        assertThatThrownBy(() -> mvc.perform(get("/payroll/masters/components").principal(NOBODY)))
                .hasRootCauseInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        assertThatThrownBy(() -> mvc.perform(post("/payroll/masters/components/save").principal(NOBODY)
                .param("code", "X").param("name", "X").param("type", "EARNING")))
                .hasRootCauseInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void adminAlwaysHasEveryPermissionWithoutAnyGrant() throws Exception {
        mvc.perform(get("/payroll/masters/components").principal(ADMIN)).andExpect(status().isOk());
    }

    @Test
    void savingANewComponentUppercasesItsCodeAndStampsTheAuditUser() throws Exception {
        mvc.perform(post("/payroll/masters/components/save").principal(HR)
                .param("code", "special_pay").param("name", "Special Pay").param("type", "EARNING")
                .param("displayOrder", "55").param("showOnPayslip", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/payroll/masters/components"))
                .andExpect(flash().attribute("successMessage", "Saved."));

        ArgumentCaptor<PayComponent> saved = ArgumentCaptor.forClass(PayComponent.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getCode()).isEqualTo("SPECIAL_PAY");
        assertThat(saved.getValue().getType()).isEqualTo(ComponentType.EARNING);
        assertThat(saved.getValue().getDisplayOrder()).isEqualTo(55);
        assertThat(saved.getValue().getCreatedBy()).isEqualTo("hr");
        assertThat(saved.getValue().getUpdatedBy()).isEqualTo("hr");
    }

    @Test
    void badInputComesBackAsAMessageAndNothingIsSaved() throws Exception {
        mvc.perform(post("/payroll/masters/components/save").principal(HR)
                .param("code", "9bad").param("name", "Bad").param("type", "EARNING"))
                .andExpect(redirectedUrl("/payroll/masters/components"))
                .andExpect(flash().attributeExists("errorMessage"));
        mvc.perform(post("/payroll/masters/components/save").principal(HR)
                .param("code", "CTC").param("name", "Reserved").param("type", "EARNING"))
                .andExpect(flash().attribute("errorMessage", "CTC is reserved for formulas"));
        verify(repository, never()).save(any());
    }

    @Test
    void editingKeepsTheCodeAndTogglingFlipsTheActiveFlag() throws Exception {
        mvc.perform(post("/payroll/masters/components/save").principal(HR)
                .param("id", "1").param("code", "HACKED").param("name", "Basic Pay").param("type", "EARNING")
                .param("displayOrder", "10"))
                .andExpect(flash().attribute("successMessage", "Saved."));
        ArgumentCaptor<PayComponent> saved = ArgumentCaptor.forClass(PayComponent.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getCode()).as("code is immutable").isEqualTo("BASIC");
        assertThat(saved.getValue().getName()).isEqualTo("Basic Pay");

        mvc.perform(post("/payroll/masters/components/1/toggle").principal(HR))
                .andExpect(redirectedUrl("/payroll/masters/components"))
                .andExpect(flash().attribute("successMessage", "Deactivated."));
    }
}
