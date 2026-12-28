package com.maharecruitment.gov.in.payroll.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.ui.ConcurrentModel;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.payroll.entity.RolePermission;
import com.maharecruitment.gov.in.payroll.repository.PayrollEmployeeRepository;
import com.maharecruitment.gov.in.payroll.repository.RolePermissionRepository;
import com.maharecruitment.gov.in.payroll.service.IncomeTaxConfigService;
import com.maharecruitment.gov.in.payroll.service.IncomeTaxProjectionService;
import com.maharecruitment.gov.in.payroll.service.IncomeTaxService;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.TaxDeclarationService;

/** Who may open and change the income tax screens, and that bad input becomes a message instead of an error page. */
class IncomeTaxControllersTest {

    private static final TestingAuthenticationToken ADMIN = new TestingAuthenticationToken("admin", "x", "ROLE_ADMIN");
    private static final TestingAuthenticationToken HR_VIEWER = new TestingAuthenticationToken("viewer", "x", "ROLE_HR");
    private static final TestingAuthenticationToken NOBODY = new TestingAuthenticationToken("nobody", "x", "ROLE_STAFF");

    private PayrollAccessService access;
    private IncomeTaxConfigService configService;
    private TaxDeclarationService declarationService;
    private IncomeTaxConfigController config;
    private IncomeTaxDeclarationController declarations;
    private IncomeTaxDashboardController dashboard;
    private IncomeTaxCalculationController calculation;

    @BeforeEach
    void setUp() {
        RolePermissionRepository permissions = mock(RolePermissionRepository.class);
        RolePermission viewer = new RolePermission();
        viewer.setRoleName("ROLE_HR");
        viewer.setPermission("TAX_VIEW");
        when(permissions.findByRoleNameIn(anyCollection())).thenAnswer(invocation -> {
            java.util.Collection<String> roles = invocation.getArgument(0);
            return roles.contains("ROLE_HR") ? List.of(viewer) : List.of();
        });
        access = new PayrollAccessService(permissions);
        configService = mock(IncomeTaxConfigService.class);
        declarationService = mock(TaxDeclarationService.class);
        IncomeTaxService taxService = mock(IncomeTaxService.class);
        IncomeTaxProjectionService projection = mock(IncomeTaxProjectionService.class);
        PayrollEmployeeRepository employees = mock(PayrollEmployeeRepository.class);
        config = new IncomeTaxConfigController(access, configService);
        declarations = new IncomeTaxDeclarationController(access, declarationService, taxService, employees);
        dashboard = new IncomeTaxDashboardController(access, projection);
        calculation = new IncomeTaxCalculationController(access, projection, taxService, employees);
    }

    @Test
    void aUserWithNoTaxPermissionCannotOpenAnyScreen() {
        assertThatThrownBy(() -> config.page(null, NOBODY, new ConcurrentModel())).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> declarations.page(null, null, null, NOBODY, new ConcurrentModel()))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> calculation.page(null, null, NOBODY, new ConcurrentModel()))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> dashboard.page(null, NOBODY, new ConcurrentModel())).isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void aViewerOpensTheScreensButCannotChangeAnything() {
        when(configService.years()).thenReturn(List.of());
        ConcurrentModel model = new ConcurrentModel();
        assertThat(config.page(null, HR_VIEWER, model)).isEqualTo(IncomeTaxForm.VIEW_CONFIG);
        assertThat(model.getAttribute("canManage")).isEqualTo(false);

        RedirectAttributes redirect = mock(RedirectAttributes.class);
        assertThatThrownBy(() -> config.saveYear(null, "2026-27", "NEW", "75000", "1200000", "60000", "4", null, "10", null,
                null, HR_VIEWER, redirect)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> config.deleteSlab(1L, 2L, HR_VIEWER, redirect)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> declarations.save(7L, "2026-27", "NEW", null, null, null, null, null, null, "submit",
                HR_VIEWER, redirect)).isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> dashboard.recalculate("2026-27", "2026-12", HR_VIEWER, redirect))
                .isInstanceOf(AccessDeniedException.class);
        verify(configService, never()).saveYear(any(), any(), any(), any(), any(), any(), any(), anyBoolean(), org.mockito.ArgumentMatchers.anyInt(),
                any(), anyBoolean(), any());
    }

    @Test
    void anAdministratorSavesAYearAndLandsOnIt() {
        com.maharecruitment.gov.in.payroll.entity.IncomeTaxYear saved = new com.maharecruitment.gov.in.payroll.entity.IncomeTaxYear();
        saved.setId(9L);
        saved.setFinancialYear("2026-27");
        when(configService.saveYear(any(), any(), any(), any(), any(), any(), any(), anyBoolean(),
                org.mockito.ArgumentMatchers.anyInt(), any(), anyBoolean(), any())).thenReturn(saved);
        RedirectAttributes redirect = mock(RedirectAttributes.class);
        String view = config.saveYear(null, "2026-27", "NEW", "75000", "1200000", "60000", "4", null, "10", "2026-04-01",
                null, ADMIN, redirect);
        assertThat(view).isEqualTo("redirect:/payroll/income-tax/config?yearId=9");
    }

    @Test
    void badInputComesBackAsAMessage() {
        RedirectAttributes redirect = mock(RedirectAttributes.class);
        String view = config.saveYear(null, "2026-27", "NEW", "not a number", "1200000", "60000", "4", null, "10", null, null,
                ADMIN, redirect);
        assertThat(view).isEqualTo("redirect:/payroll/income-tax/config");
        verify(redirect).addFlashAttribute("errorMessage", "Standard deduction is not a number: not a number");

        when(declarationService.save(any(), any(), any(), anyBoolean(), any(), any(), any(), any(), any(), anyBoolean(), any()))
                .thenThrow(new IllegalArgumentException("The OLD regime is not set up for 2026-27"));
        RedirectAttributes second = mock(RedirectAttributes.class);
        String back = declarations.save(7L, "2026-27", "OLD", null, "0", "0", "0", "0", null, "submit", ADMIN, second);
        assertThat(back).isEqualTo("redirect:/payroll/income-tax/declarations?fy=2026-27&employeeId=7");
        verify(second).addFlashAttribute("errorMessage", "The OLD regime is not set up for 2026-27");
    }

    @Test
    void aDeclarationIsASubmissionOnlyWhenTheSubmitButtonWasPressed() {
        RedirectAttributes redirect = mock(RedirectAttributes.class);
        declarations.save(7L, "2026-27", "NEW", null, "600000", "20000", "0", "0", "remark", "draft", ADMIN, redirect);
        verify(declarationService).save(7L, "2026-27", "NEW", true, new BigDecimal("600000"), new BigDecimal("20000"),
                BigDecimal.ZERO, BigDecimal.ZERO, "remark", false, "admin");
        declarations.save(7L, "2026-27", "NEW", "on", "0", "0", "0", "0", null, "submit", ADMIN, redirect);
        verify(declarationService).save(7L, "2026-27", "NEW", false, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, null, true, "admin");
    }
}
