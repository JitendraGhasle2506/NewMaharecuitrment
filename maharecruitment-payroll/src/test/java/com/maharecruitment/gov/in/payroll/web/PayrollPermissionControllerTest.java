package com.maharecruitment.gov.in.payroll.web;

import static org.assertj.core.api.Assertions.assertThat;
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
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.view.InternalResourceViewResolver;

import com.maharecruitment.gov.in.auth.entity.Role;
import com.maharecruitment.gov.in.auth.repository.RoleRepository;
import com.maharecruitment.gov.in.payroll.entity.RolePermission;
import com.maharecruitment.gov.in.payroll.repository.RolePermissionRepository;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;

class PayrollPermissionControllerTest {

    private static final TestingAuthenticationToken ADMIN = new TestingAuthenticationToken("admin", "x", "ROLE_ADMIN");
    private static final TestingAuthenticationToken HR = new TestingAuthenticationToken("hr", "x", "ROLE_HR");

    private RolePermissionRepository permissions;
    private MockMvc mvc;

    private static Role role(long id, String name) {
        Role role = new Role();
        role.setId(id);
        role.setName(name);
        return role;
    }

    @BeforeEach
    void setUp() {
        permissions = mock(RolePermissionRepository.class);
        RolePermission hrRunCreate = new RolePermission();
        hrRunCreate.setRoleName("ROLE_HR");
        hrRunCreate.setPermission("RUN_CREATE");
        when(permissions.findAll()).thenReturn(List.of(hrRunCreate));
        when(permissions.findByRoleNameIn(anyCollection())).thenAnswer(invocation -> {
            java.util.Collection<String> names = invocation.getArgument(0);
            return names.contains("ROLE_HR") ? List.of(hrRunCreate) : List.of();
        });
        RoleRepository roles = mock(RoleRepository.class);
        when(roles.findAllByOrderByNameAsc()).thenReturn(List.of(role(1, "ROLE_ADMIN"), role(2, "ROLE_HR"), role(3, "ROLE_EMPLOYEE")));
        mvc = MockMvcBuilders.standaloneSetup(new PayrollPermissionController(
                new PayrollAccessService(permissions), roles, permissions))
                .setViewResolvers(new InternalResourceViewResolver())
                .build();
    }

    @Test
    @SuppressWarnings("unchecked")
    void adminSeesEveryRoleWithItsGrantsAndAdminIsLocked() throws Exception {
        MvcResult result = mvc.perform(get("/payroll/permissions").principal(ADMIN))
                .andExpect(status().isOk())
                .andExpect(view().name("payroll/permissions"))
                .andExpect(model().attributeExists("roles", "permissions"))
                .andExpect(model().attributeDoesNotExist("noAccess"))
                .andReturn();
        List<PayrollPermissionController.RoleRow> rows =
                (List<PayrollPermissionController.RoleRow>) result.getModelAndView().getModel().get("roles");
        assertThat(rows).extracting(PayrollPermissionController.RoleRow::roleName)
                .containsExactly("ROLE_ADMIN", "ROLE_HR", "ROLE_EMPLOYEE");
        assertThat(rows.get(0).locked()).isTrue();
        assertThat(rows.get(0).granted()).hasSize(PayrollPermission.values().length);
        assertThat(rows.get(1).granted()).containsExactly("RUN_CREATE");
        assertThat(rows.get(2).granted()).isEmpty();
    }

    @Test
    void aRoleWithoutTheManagePermissionGetsAnExplanationNotAnError() throws Exception {
        mvc.perform(get("/payroll/permissions").principal(HR))
                .andExpect(status().isOk())
                .andExpect(view().name("payroll/permissions"))
                .andExpect(model().attribute("noAccess", true))
                .andExpect(model().attribute("roles", List.of()));
    }

    @Test
    void savingReplacesTheGrantsOfEveryTickedRoleAndNeverTouchesAdmin() throws Exception {
        mvc.perform(post("/payroll/permissions").principal(ADMIN)
                .param("p_2_RUN_CREATE", "on").param("p_2_RUN_VERIFY", "on").param("p_2_NOT_A_PERMISSION", "on")
                .param("p_3_PAYSLIP_VIEW_SELF", "on"))
                .andExpect(redirectedUrl("/payroll/permissions"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(permissions).deleteByRoleName("ROLE_HR");
        verify(permissions).deleteByRoleName("ROLE_EMPLOYEE");
        verify(permissions, never()).deleteByRoleName("ROLE_ADMIN");
        ArgumentCaptor<RolePermission> saved = ArgumentCaptor.forClass(RolePermission.class);
        verify(permissions, org.mockito.Mockito.times(3)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(RolePermission::getRoleName, RolePermission::getPermission)
                .containsExactlyInAnyOrder(
                        org.assertj.core.api.Assertions.tuple("ROLE_HR", "RUN_CREATE"),
                        org.assertj.core.api.Assertions.tuple("ROLE_HR", "RUN_VERIFY"),
                        org.assertj.core.api.Assertions.tuple("ROLE_EMPLOYEE", "PAYSLIP_VIEW_SELF"));
    }

    @Test
    void savingWithoutThePermissionIsRefusedAndChangesNothing() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> mvc.perform(post("/payroll/permissions").principal(HR)
                .param("p_2_RUN_LOCK", "on")))
                .hasRootCauseInstanceOf(AccessDeniedException.class);
        verify(permissions, never()).deleteByRoleName(any());
        verify(permissions, never()).save(any());
    }

    @Test
    void permissionsOfRolesAreCalculatedFromTheTable() {
        PayrollAccessService access = new PayrollAccessService(permissions);
        assertThat(access.permissionsOfRoles(Set.of("ROLE_HR"))).containsExactly(PayrollPermission.RUN_CREATE);
        assertThat(access.permissionsOfRoles(Set.of("ROLE_ADMIN"))).hasSize(PayrollPermission.values().length);
        assertThat(access.permissionsOfRoles(Set.of("ROLE_EMPLOYEE"))).isEmpty();
    }
}
