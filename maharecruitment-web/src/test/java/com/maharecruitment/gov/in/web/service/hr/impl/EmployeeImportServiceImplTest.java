package com.maharecruitment.gov.in.web.service.hr.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import com.maharecruitment.gov.in.auth.entity.Role;
import com.maharecruitment.gov.in.auth.entity.User;
import com.maharecruitment.gov.in.auth.repository.RoleRepository;
import com.maharecruitment.gov.in.auth.repository.UserRepository;
import com.maharecruitment.gov.in.auth.service.UserManagementService;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;
import com.maharecruitment.gov.in.web.dto.hr.MahaitEmployeeOnboardingForm;

class EmployeeImportServiceImplTest {

    @Test
    void directOnboardingRejectsExistingLoginWithoutUpdatingRecords() {
        var employees = mock(EmployeeRepository.class);
        var users = mock(UserRepository.class);
        var roles = mock(RoleRepository.class);
        var userManagement = mock(UserManagementService.class);
        var transaction = mock(TransactionTemplate.class);
        when(transaction.execute(any())).thenAnswer(invocation ->
                invocation.<TransactionCallback<?>>getArgument(0).doInTransaction(new SimpleTransactionStatus()));
        when(roles.findByNameIgnoreCase("ROLE_EMPLOYEE")).thenReturn(Optional.of(new Role()));
        when(users.findByEmailIgnoreCase("employee@example.com")).thenReturn(Optional.of(new User()));
        var service = new EmployeeImportServiceImpl(employees, users, userManagement, null, roles, null,
                null, null, null, null, null, null, null, transaction);
        var form = new MahaitEmployeeOnboardingForm(null, "New Employee", "employee@example.com", "9876543210",
                LocalDate.of(1990, 1, 1), LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 3), 4L,
                "Other", "AB+", "Residential address", "Contact Name", "Sibling", "9876543211", null,
                null, null, null, null, null);

        assertThatThrownBy(() -> service.onboardMahaitEmployee(form, "123456789012", "ABCDE1234F"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Email already exists for a user.");
        verifyNoInteractions(employees, userManagement);
    }

    @Test
    void downloadedCsvTemplateContainsAlignedMahaitSample() {
        EmployeeImportServiceImpl service = new EmployeeImportServiceImpl(
                null, null, null, null, null, null, null,
                null, null, null, null, null, null, null);

        String[] rows = new String(service.buildCsvTemplate(), StandardCharsets.UTF_8).split("\\R");

        assertThat(rows).hasSize(4);
        assertThat(rows[3]).contains(",MAHAIT,Sneha Deshmukh,");
        assertThat(rows)
                .allSatisfy(row -> assertThat(row.split(",", -1)).hasSize(27));
    }
}
