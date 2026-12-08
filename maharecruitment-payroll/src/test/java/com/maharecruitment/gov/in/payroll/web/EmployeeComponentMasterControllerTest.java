package com.maharecruitment.gov.in.payroll.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import java.math.BigDecimal;
import java.time.LocalDate;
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
import com.maharecruitment.gov.in.payroll.entity.EmployeeComponent;
import com.maharecruitment.gov.in.payroll.entity.PayComponent;
import com.maharecruitment.gov.in.payroll.repository.EmployeeComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.EmployeeSalaryRepository;
import com.maharecruitment.gov.in.payroll.repository.PayComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollEmployeeRepository;
import com.maharecruitment.gov.in.payroll.repository.RolePermissionRepository;
import com.maharecruitment.gov.in.payroll.repository.StructureRuleRepository;
import com.maharecruitment.gov.in.payroll.service.EmployeeComponentService;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;

class EmployeeComponentMasterControllerTest {

    private static final TestingAuthenticationToken ADMIN = new TestingAuthenticationToken("admin", "x", "ROLE_ADMIN");

    private EmployeeComponentRepository repository;
    private MockMvc mvc;
    private PayComponent allowance;

    @BeforeEach
    void setUp() {
        repository = mock(EmployeeComponentRepository.class);
        PayrollEmployeeRepository employees = mock(PayrollEmployeeRepository.class);
        PayComponentRepository components = mock(PayComponentRepository.class);

        allowance = new PayComponent();
        allowance.setId(10L);
        allowance.setCode("PROJ_ALLOW");
        allowance.setName("Project Allowance");
        allowance.setType(ComponentType.EARNING);
        when(components.findById(10L)).thenReturn(Optional.of(allowance));

        when(employees.findAllMahait()).thenReturn(List.of(employee(1L, "MH001", "Asha A"),
                employee(2L, "MH002", "Bharat B"), employee(3L, "MH003", "Chitra C")));

        // Bharat already has the same component for overlapping dates, so he must be skipped
        EmployeeComponent existing = new EmployeeComponent();
        existing.setId(99L);
        existing.setEmployeeId(2L);
        existing.setComponent(allowance);
        existing.setAmount(new BigDecimal("100"));
        existing.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        when(repository.findAllByOrderByEmployeeIdAscEffectiveFromDesc()).thenReturn(List.of(existing));
        when(repository.save(any(EmployeeComponent.class))).thenAnswer(invocation -> invocation.getArgument(0));

        EmployeeSalaryRepository salaries = mock(EmployeeSalaryRepository.class);
        when(salaries.findAllByOrderByEmployeeIdAscEffectiveFromDesc()).thenReturn(List.of());

        EmployeeComponentService service = new EmployeeComponentService(repository, employees, components, salaries,
                mock(StructureRuleRepository.class));
        mvc = MockMvcBuilders.standaloneSetup(new EmployeeComponentMasterController(
                new PayrollAccessService(mock(RolePermissionRepository.class)), repository, employees, components,
                service))
                .setViewResolvers(new InternalResourceViewResolver())
                .build();
    }

    private static EmployeeEntity employee(Long id, String code, String name) {
        EmployeeEntity employee = new EmployeeEntity();
        employee.setEmployeeId(id);
        employee.setEmployeeCode(code);
        employee.setFullName(name);
        employee.setRecruitmentType("MAHAIT");
        return employee;
    }

    @Test
    void oneSubmitCreatesOneRecordPerSelectedEmployeeAndSkipsTheOnesThatConflict() throws Exception {
        mvc.perform(post("/payroll/masters/employee-components/save").principal(ADMIN)
                .param("employeeId", "1", "2", "3")
                .param("componentId", "10").param("amount", "3000").param("prorate", "true")
                .param("effectiveFrom", "2026-04-01").param("remarks", "approved"))
                .andExpect(redirectedUrl("/payroll/masters/employee-components"))
                .andExpect(flash().attribute("successMessage", "Saved 2 record(s). 1 skipped, see below."))
                .andExpect(flash().attribute("errorMessage",
                        "Skipped: MH002 Bharat B: PROJ_ALLOW is already given to this employee for 2026-01-01 to open. End that one first."));

        ArgumentCaptor<EmployeeComponent> saved = ArgumentCaptor.forClass(EmployeeComponent.class);
        verify(repository, times(2)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(EmployeeComponent::getEmployeeId).containsExactly(1L, 3L);
        assertThat(saved.getAllValues()).allSatisfy(row -> {
            assertThat(row.getComponent().getCode()).isEqualTo("PROJ_ALLOW");
            assertThat(row.getAmount()).isEqualByComparingTo("3000");
            assertThat(row.isProrate()).isTrue();
            assertThat(row.getCreatedBy()).isEqualTo("admin");
            assertThat(row.getRemarks()).isEqualTo("approved");
        });
    }

    @Test
    void noEmployeeSelectedIsRefused() throws Exception {
        mvc.perform(post("/payroll/masters/employee-components/save").principal(ADMIN)
                .param("componentId", "10").param("amount", "3000").param("effectiveFrom", "2026-04-01"))
                .andExpect(redirectedUrl("/payroll/masters/employee-components"))
                .andExpect(flash().attribute("errorMessage", "Select at least one employee"));
        verify(repository, never()).save(any());
    }

    @Test
    void aSingleSelectionStillWorksLikeBefore() throws Exception {
        mvc.perform(post("/payroll/masters/employee-components/save").principal(ADMIN)
                .param("employeeId", "1")
                .param("componentId", "10").param("amount", "250").param("effectiveFrom", "2026-04-01"))
                .andExpect(redirectedUrl("/payroll/masters/employee-components"))
                .andExpect(flash().attribute("successMessage", "Saved."));
        verify(repository, times(1)).save(any(EmployeeComponent.class));
    }
}
