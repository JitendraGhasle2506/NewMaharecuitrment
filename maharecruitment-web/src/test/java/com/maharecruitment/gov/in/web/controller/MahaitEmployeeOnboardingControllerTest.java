package com.maharecruitment.gov.in.web.controller;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.LocalDate;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.maharecruitment.gov.in.common.security.SensitivePayloadDecryptor;
import com.maharecruitment.gov.in.master.repository.ManpowerDesignationMasterRepository;
import com.maharecruitment.gov.in.web.dto.hr.EmployeeImportRowResult;
import com.maharecruitment.gov.in.web.dto.hr.MahaitEmployeeOnboardingForm;
import com.maharecruitment.gov.in.web.service.onboarding.CandidateIdentityValidationService;
import com.maharecruitment.gov.in.web.service.onboarding.MahaitEmployeeOnboardingService;

class MahaitEmployeeOnboardingControllerTest {

    private final MahaitEmployeeOnboardingService service = mock(MahaitEmployeeOnboardingService.class);
    private final SensitivePayloadDecryptor decryptor = mock(SensitivePayloadDecryptor.class);
    private final CandidateIdentityValidationService identity = mock(CandidateIdentityValidationService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new MahaitEmployeeOnboardingController(
            service, mock(ManpowerDesignationMasterRepository.class), decryptor, identity)).build();

    @Test
    void validFormBindsDatesAndShowsCredentialsWithoutCaching() throws Exception {
        var form = new MahaitEmployeeOnboardingForm("M100", "New Employee", "employee@example.com",
                "9876543210", LocalDate.of(1990, 1, 1), LocalDate.of(2026, 1, 2), LocalDate.of(2026, 1, 3), 4L,
                "Other", "AB+", "Residential address", "Contact Name", "Sibling", "9876543211", null,
                5L, 6L, "PM:7", 2025, "Senior Analyst");
        var result = new EmployeeImportRowResult(1, true, "CREATED", 1L, 2L, "M100",
                form.fullName(), form.email(), "MAHAIT", form.email(), "temporary-password", "Created");
        when(decryptor.decryptSensitivePayloads(Map.of("aadhaar", "aadhaar-cipher", "pan", "pan-cipher"),
                "key", 123L, "nonce", "MAHAIT_EMPLOYEE_ONBOARDING"))
                .thenReturn(Map.of("aadhaar", "123456789012", "pan", "abcde1234f"));
        when(service.onboardMahaitEmployee(form, "123456789012", "ABCDE1234F")).thenReturn(result);

        mvc.perform(post("/mahait-admin/employees/new")
                .param("employeeCode", "M100").param("fullName", form.fullName()).param("email", form.email())
                .param("mobile", form.mobile()).param("dateOfBirth", "1990-01-01").param("joiningDate", "2026-01-02")
                .param("onboardingDate", "2026-01-03").param("designationId", "4")
                .param("gender", form.gender()).param("bloodGroup", form.bloodGroup()).param("address", form.address())
                .param("emergencyContactName", form.emergencyContactName())
                .param("emergencyContactRelation", form.emergencyContactRelation())
                .param("emergencyContactMobile", form.emergencyContactMobile())
                .param("projectId", "5").param("reportingAuthorityId", "6").param("reportingManager", "PM:7")
                .param("previousDesignationYear", "2025").param("previousDesignation", "Senior Analyst")
                .param("aadhaarEncrypted", "aadhaar-cipher").param("panEncrypted", "pan-cipher")
                .param("encryptionKeyId", "key").param("timestamp", "123").param("nonce", "nonce"))
                .andExpect(view().name("mahait-admin/employee-onboarded"))
                .andExpect(model().attribute("newEmployee", result))
                .andExpect(header().string("Cache-Control", "no-store"));
        verify(identity).validateUniqueGovernmentIds(null, "123456789012", "ABCDE1234F");
        verify(service).onboardMahaitEmployee(form, "123456789012", "ABCDE1234F");
    }

    @Test
    void invalidFormShowsErrorsWithoutCreatingEmployee() throws Exception {
        mvc.perform(post("/mahait-admin/employees/new").param("mobile", "123"))
                .andExpect(view().name("mahait-admin/employee-onboarding"))
                .andExpect(model().attributeHasFieldErrors("onboardingForm", "fullName", "mobile", "joiningDate",
                        "gender", "bloodGroup", "address", "emergencyContactName", "emergencyContactRelation",
                        "emergencyContactMobile"));
        verifyNoInteractions(decryptor, identity);
    }
}
