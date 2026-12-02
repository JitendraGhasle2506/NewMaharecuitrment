package com.maharecruitment.gov.in.web.service.master;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.auth.dto.AgencyUserProvisioningRequest;
import com.maharecruitment.gov.in.auth.dto.AgencyUserProvisioningResult;
import com.maharecruitment.gov.in.auth.repository.UserAgencyMappingRepository;
import com.maharecruitment.gov.in.auth.service.AgencyUserProvisioningService;
import com.maharecruitment.gov.in.master.entity.AgencyStatus;
import com.maharecruitment.gov.in.master.service.AgencyMasterService;
import com.maharecruitment.gov.in.web.service.verification.AccountNotificationService;

import jakarta.validation.Validator;

@Service
@Transactional
public class AgencyUserManagementService {

    private final AgencyMasterService agencies;
    private final UserAgencyMappingRepository mappings;
    private final AgencyUserProvisioningService provisioning;
    private final AccountNotificationService notifications;
    private final Validator validator;

    public AgencyUserManagementService(
            AgencyMasterService agencies,
            UserAgencyMappingRepository mappings,
            AgencyUserProvisioningService provisioning,
            AccountNotificationService notifications,
            Validator validator) {
        this.agencies = agencies;
        this.mappings = mappings;
        this.provisioning = provisioning;
        this.notifications = notifications;
        this.validator = validator;
    }

    @Transactional(readOnly = true)
    public List<AgencyUserRow> list(Long agencyId) {
        return mappings.findByAgencyId(agencyId).stream()
                .map(mapping -> new AgencyUserRow(
                        mapping.getUser().getId(),
                        mapping.getUser().getName(),
                        mapping.getUser().getEmail(),
                        Boolean.TRUE.equals(mapping.getActive()) && Boolean.TRUE.equals(mapping.getUser().getActive()),
                        Boolean.TRUE.equals(mapping.getActive())))
                .sorted(Comparator.comparing(AgencyUserRow::email, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public void add(Long agencyId, AgencyUserProvisioningRequest request) {
        if (agencies.getById(agencyId).getStatus() != AgencyStatus.ACTIVE) {
            throw new IllegalArgumentException("Activate the agency before adding users.");
        }
        validator.validate(request).stream().findFirst().ifPresent(violation -> {
            throw new IllegalArgumentException(violation.getMessage());
        });
        request.setAgencyId(agencyId);
        request.setPreviousEmail(null);
        AgencyUserProvisioningResult account = provisioning.createOrSyncAgencyUser(request);
        notifications.sendAgencyCredentials(
                account.getEmail(), request.getMobileNo(), request.getName(),
                account.getEmail(), account.getTemporaryPassword());
    }

    public void deactivate(Long agencyId, Long userId, String actor) {
        var mapping = mappings.findByUser_IdAndAgencyId(userId, agencyId)
                .orElseThrow(() -> new IllegalArgumentException("User is not linked to this agency."));
        if (Boolean.TRUE.equals(mapping.getActive())) {
            LocalDateTime now = LocalDateTime.now();
            mapping.setActive(false);
            mapping.setEffectiveTo(now);
            mapping.setUpdatedDate(now);
            mapping.setUpdatedBy(actor);
        }
    }

    public record AgencyUserRow(Long id, String name, String email, boolean active, boolean canDeactivate) {
    }
}
