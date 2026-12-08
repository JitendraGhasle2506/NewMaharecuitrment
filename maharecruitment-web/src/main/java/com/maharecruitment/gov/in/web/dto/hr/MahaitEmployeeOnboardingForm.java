package com.maharecruitment.gov.in.web.dto.hr;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record MahaitEmployeeOnboardingForm(
        @Size(max = 50) String employeeCode,
        @NotBlank @Size(max = 150) String fullName,
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Pattern(regexp = "[0-9]{10}") String mobile,
        @NotNull @Past @DateTimeFormat(iso = ISO.DATE) LocalDate dateOfBirth,
        @NotNull @DateTimeFormat(iso = ISO.DATE) LocalDate joiningDate,
        @NotNull @DateTimeFormat(iso = ISO.DATE) LocalDate onboardingDate,
        @NotNull @Positive Long designationId,
        @NotBlank @Pattern(regexp = "Male|Female|Other") String gender,
        @NotBlank @Pattern(regexp = "(?:A|B|AB|O)[+-]") String bloodGroup,
        @NotBlank @Size(max = 1000) String address,
        @NotBlank @Size(max = 100) String emergencyContactName,
        @NotBlank @Size(max = 50) String emergencyContactRelation,
        @NotBlank @Pattern(regexp = "[0-9]{10}") String emergencyContactMobile,
        @Pattern(regexp = "[0-9]{10}|") String emergencyContactAltMobile,
        @Positive Long projectId,
        @Positive Long reportingAuthorityId,
        @Pattern(regexp = "(?:HOD|STM|PM|OTHER):[1-9][0-9]{0,18}|") String reportingManager,
        @Min(1900) Integer previousDesignationYear,
        @Size(max = 200) String previousDesignation) {
}
