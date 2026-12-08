package com.maharecruitment.gov.in.web.controller;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.maharecruitment.gov.in.common.security.SensitivePayloadDecryptor;
import com.maharecruitment.gov.in.master.entity.DesignationType;
import com.maharecruitment.gov.in.master.repository.ManpowerDesignationMasterRepository;
import com.maharecruitment.gov.in.recruitment.exception.RecruitmentNotificationException;
import com.maharecruitment.gov.in.web.dto.hr.MahaitEmployeeOnboardingForm;
import com.maharecruitment.gov.in.web.service.onboarding.CandidateIdentityValidationService;
import com.maharecruitment.gov.in.web.service.onboarding.MahaitEmployeeOnboardingService;
import com.maharecruitment.gov.in.web.service.security.CredentialEncryptionService.CredentialDecryptionException;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@Controller
@RequestMapping("/mahait-admin/employees/new")
@PreAuthorize("hasAuthority('ROLE_MAHAIT_ADMIN')")
public class MahaitEmployeeOnboardingController {

    private static final String IDENTITY_PURPOSE = "MAHAIT_EMPLOYEE_ONBOARDING";

    private final MahaitEmployeeOnboardingService employeeService;
    private final ManpowerDesignationMasterRepository designationRepository;
    private final SensitivePayloadDecryptor decryptor;
    private final CandidateIdentityValidationService identityValidation;

    public MahaitEmployeeOnboardingController(
            MahaitEmployeeOnboardingService employeeService,
            ManpowerDesignationMasterRepository designationRepository,
            SensitivePayloadDecryptor decryptor,
            CandidateIdentityValidationService identityValidation) {
        this.employeeService = employeeService;
        this.designationRepository = designationRepository;
        this.decryptor = decryptor;
        this.identityValidation = identityValidation;
    }

    @GetMapping
    public String showForm(Model model) {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        model.addAttribute("onboardingForm",
                new MahaitEmployeeOnboardingForm(null, null, null, null, null, null, today, null,
                        null, null, null, null, null, null, null, null, null, null, null, null));
        return formView(model);
    }

    @PostMapping
    public String onboard(
            @Valid @ModelAttribute("onboardingForm") MahaitEmployeeOnboardingForm form,
            BindingResult binding,
            @RequestParam(defaultValue = "") String aadhaarEncrypted,
            @RequestParam(defaultValue = "") String panEncrypted,
            @RequestParam(defaultValue = "") String encryptionKeyId,
            @RequestParam(defaultValue = "0") long timestamp,
            @RequestParam(defaultValue = "") String nonce,
            Model model,
            HttpServletResponse response) {
        if (binding.hasErrors()) {
            return formView(model);
        }
        try {
            Map<String, String> identity = decryptIdentity(
                    aadhaarEncrypted, panEncrypted, encryptionKeyId, timestamp, nonce);
            String aadhaar = identity.get("aadhaar");
            String pan = identity.get("pan");
            identityValidation.validateUniqueGovernmentIds(null, aadhaar, pan);
            var employee = employeeService.onboardMahaitEmployee(form, aadhaar, pan);
            response.setHeader("Cache-Control", "no-store");
            model.addAttribute("newEmployee", employee);
            return "mahait-admin/employee-onboarded";
        } catch (IllegalArgumentException | RecruitmentNotificationException ex) {
            binding.reject("onboarding.invalid", ex.getMessage());
        } catch (DataIntegrityViolationException ex) {
            binding.reject("onboarding.conflict",
                    "Employee details conflict with an existing record. Check the employee code, email and mobile number.");
        }
        return formView(model);
    }

    private Map<String, String> decryptIdentity(
            String aadhaarEncrypted, String panEncrypted, String keyId, long timestamp, String nonce) {
        try {
            var decrypted = decryptor.decryptSensitivePayloads(
                    Map.of("aadhaar", aadhaarEncrypted, "pan", panEncrypted), keyId, timestamp, nonce,
                    IDENTITY_PURPOSE);
            String aadhaar = decrypted.getOrDefault("aadhaar", "").trim();
            String pan = decrypted.getOrDefault("pan", "").trim().toUpperCase(Locale.ROOT);
            if (aadhaar.matches("[0-9]{12}") && pan.matches("[A-Z]{5}[0-9]{4}[A-Z]")) {
                return Map.of("aadhaar", aadhaar, "pan", pan);
            }
        } catch (CredentialDecryptionException ex) {
            throw new RecruitmentNotificationException("Unable to process Aadhaar and PAN. Enter both numbers again.");
        }
        throw new RecruitmentNotificationException("Enter a valid Aadhaar number and PAN.");
    }

    private String formView(Model model) {
        model.addAttribute("designations",
                designationRepository.findByDesignationTypeAndActiveFlagIgnoreCaseOrderByDesignationNameAsc(
                        DesignationType.M, "Y"));
        model.addAttribute("projects", employeeService.projects());
        model.addAttribute("authorities", employeeService.authorities());
        model.addAttribute("managerGroups", employeeService.managers());
        return "mahait-admin/employee-onboarding";
    }
}
