package com.maharecruitment.gov.in.web.service.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.maharecruitment.gov.in.auth.dto.AgencyUserProvisioningRequest;
import com.maharecruitment.gov.in.auth.dto.AgencyUserProvisioningResult;
import com.maharecruitment.gov.in.auth.entity.User;
import com.maharecruitment.gov.in.auth.entity.UserAgencyMappingEntity;
import com.maharecruitment.gov.in.auth.repository.UserAgencyMappingRepository;
import com.maharecruitment.gov.in.auth.service.AgencyUserProvisioningService;
import com.maharecruitment.gov.in.master.dto.AgencyMasterResponse;
import com.maharecruitment.gov.in.master.entity.AgencyStatus;
import com.maharecruitment.gov.in.master.service.AgencyMasterService;
import com.maharecruitment.gov.in.web.service.verification.AccountNotificationService;

import jakarta.validation.Validation;

class AgencyUserManagementServiceTest {

    private final AgencyMasterService agencies = mock(AgencyMasterService.class);
    private final UserAgencyMappingRepository mappings = mock(UserAgencyMappingRepository.class);
    private final AgencyUserProvisioningService provisioning = mock(AgencyUserProvisioningService.class);
    private final AccountNotificationService notifications = mock(AccountNotificationService.class);

    @Test
    void addsANewAccountToTheSelectedAgencyAndUsesExistingCredentialDelivery() {
        try (var validatorFactory = Validation.buildDefaultValidatorFactory()) {
            var service = new AgencyUserManagementService(
                    agencies, mappings, provisioning, notifications, validatorFactory.getValidator());
            AgencyMasterResponse agency = mock(AgencyMasterResponse.class);
            when(agency.getStatus()).thenReturn(AgencyStatus.ACTIVE);
            when(agencies.getById(8L)).thenReturn(agency);
            var request = new AgencyUserProvisioningRequest();
            request.setName("Agency Contact");
            request.setEmail("contact@example.test");
            request.setMobileNo("9876543210");
            request.setPreviousEmail("other@example.test");
            when(provisioning.createOrSyncAgencyUser(request)).thenReturn(AgencyUserProvisioningResult.builder()
                    .email(request.getEmail()).temporaryPassword("test-password").created(true).build());

            service.add(8L, request);

            assertThat(request.getAgencyId()).isEqualTo(8L);
            assertThat(request.getPreviousEmail()).isNull();
            verify(notifications).sendAgencyCredentials(
                    request.getEmail(), request.getMobileNo(), request.getName(), request.getEmail(), "test-password");
        }
    }

    @Test
    void deactivatesOnlyTheSelectedAgencyMappingAndKeepsTheUserVisible() {
        var service = new AgencyUserManagementService(agencies, mappings, provisioning, notifications, null);
        User user = new User();
        user.setId(10L);
        user.setName("Agency Contact");
        user.setEmail("contact@example.test");
        var mapping = new UserAgencyMappingEntity();
        mapping.setAgencyId(8L);
        mapping.setUser(user);
        when(mappings.findByUser_IdAndAgencyId(10L, 8L)).thenReturn(Optional.of(mapping));
        when(mappings.findByAgencyId(8L)).thenReturn(List.of(mapping));

        assertThatThrownBy(() -> service.deactivate(9L, 10L, "admin@example.test"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(mapping.getActive()).isTrue();

        service.deactivate(8L, 10L, "admin@example.test");

        assertThat(mapping.getEffectiveTo()).isNotNull();
        assertThat(mapping.getUpdatedBy()).isEqualTo("admin@example.test");
        assertThat(service.list(8L)).containsExactly(new AgencyUserManagementService.AgencyUserRow(
                10L, "Agency Contact", "contact@example.test", false, false));
    }
}
