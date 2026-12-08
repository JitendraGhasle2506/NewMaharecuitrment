package com.maharecruitment.gov.in.payroll.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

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

import com.maharecruitment.gov.in.payroll.entity.EmployeeSalary;
import com.maharecruitment.gov.in.payroll.entity.SalaryStructure;
import com.maharecruitment.gov.in.payroll.repository.EmployeeSalaryRepository;
import com.maharecruitment.gov.in.payroll.repository.PayComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollEmployeeRepository;
import com.maharecruitment.gov.in.payroll.repository.RolePermissionRepository;
import com.maharecruitment.gov.in.payroll.repository.SalaryStructureRepository;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollRunService;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;

class EmployeeSalaryMasterControllerTest {

    private static final TestingAuthenticationToken ADMIN = new TestingAuthenticationToken("admin", "x", "ROLE_ADMIN");

    private EmployeeSalaryRepository repository;
    private SalaryStructureRepository structures;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        repository = mock(EmployeeSalaryRepository.class);
        structures = mock(SalaryStructureRepository.class);
        PayrollEmployeeRepository employees = mock(PayrollEmployeeRepository.class);
        EmployeeEntity employee = new EmployeeEntity();
        employee.setEmployeeId(7L);
        employee.setEmployeeCode("MH007");
        employee.setFullName("Atul Waghmare");
        employee.setRecruitmentType("MAHAIT");
        employee.setJoiningDate(LocalDate.of(2025, 6, 15));
        when(employees.findAllMahait()).thenReturn(List.of(employee));
        when(repository.findAllByOrderByEmployeeIdAscEffectiveFromDesc()).thenReturn(List.of());
        when(repository.save(any(EmployeeSalary.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(structures.findByNameIgnoreCase(PayrollRunService.COMPONENTS_ONLY)).thenReturn(Optional.empty());
        when(structures.save(any(SalaryStructure.class))).thenAnswer(invocation -> {
            SalaryStructure saved = invocation.getArgument(0);
            saved.setId(99L);
            return saved;
        });
        mvc = MockMvcBuilders.standaloneSetup(new EmployeeSalaryMasterController(
                new PayrollAccessService(mock(RolePermissionRepository.class)), repository, structures, employees,
                mock(PayComponentRepository.class), mock(PayrollRunService.class),
                mock(com.maharecruitment.gov.in.payroll.service.BillGroupService.class)))
                .setViewResolvers(new InternalResourceViewResolver())
                .build();
    }

    @Test
    void onlyTheEmployeeIsRequired() throws Exception {
        mvc.perform(post("/payroll/masters/salaries/save").principal(ADMIN).param("employeeId", "7"))
                .andExpect(redirectedUrl("/payroll/masters/salaries"))
                .andExpect(flash().attribute("successMessage", "Saved."));

        ArgumentCaptor<EmployeeSalary> saved = ArgumentCaptor.forClass(EmployeeSalary.class);
        verify(repository).save(saved.capture());
        EmployeeSalary salary = saved.getValue();
        assertThat(salary.getEmployeeId()).isEqualTo(7L);
        assertThat(salary.getStructure().getName()).isEqualTo(PayrollRunService.COMPONENTS_ONLY);
        assertThat(salary.getEffectiveFrom()).as("defaults to the joining date").isEqualTo(LocalDate.of(2025, 6, 15));
        assertThat(salary.getInputAmount()).isNull();
        assertThat(salary.getCtcAmount()).isNull();
        assertThat(salary.getEffectiveTo()).isNull();
    }

    @Test
    void theRuleLessStructureIsCreatedOnceAndReused() throws Exception {
        SalaryStructure existing = new SalaryStructure();
        existing.setId(99L);
        existing.setName(PayrollRunService.COMPONENTS_ONLY);
        when(structures.findByNameIgnoreCase(PayrollRunService.COMPONENTS_ONLY)).thenReturn(Optional.of(existing));

        mvc.perform(post("/payroll/masters/salaries/save").principal(ADMIN).param("employeeId", "7"))
                .andExpect(flash().attribute("successMessage", "Saved."));

        verify(structures, times(0)).save(any(SalaryStructure.class));
        ArgumentCaptor<EmployeeSalary> saved = ArgumentCaptor.forClass(EmployeeSalary.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getStructure()).isSameAs(existing);
    }

    @Test
    void anEmployeeIsStillRequiredAndMustBeMahait() throws Exception {
        mvc.perform(post("/payroll/masters/salaries/save").principal(ADMIN))
                .andExpect(flash().attribute("errorMessage", "Employee is required"));
        mvc.perform(post("/payroll/masters/salaries/save").principal(ADMIN).param("employeeId", "123"))
                .andExpect(flash().attribute("errorMessage", "Payroll is only for MAHAIT employees"));
        verify(repository, times(0)).save(any(EmployeeSalary.class));
    }
}
