package com.maharecruitment.gov.in.web.service.hr;

import org.springframework.web.multipart.MultipartFile;

import com.maharecruitment.gov.in.web.dto.hr.EmployeeImportResult;
import com.maharecruitment.gov.in.web.dto.hr.EmployeeImportRowResult;
import com.maharecruitment.gov.in.web.dto.hr.MahaitEmployeeOnboardingForm;

public interface EmployeeImportService {

    EmployeeImportResult importCsv(MultipartFile file);

    EmployeeImportRowResult onboardMahaitEmployee(MahaitEmployeeOnboardingForm form, String aadhaar, String pan);

    byte[] buildCsvTemplate();

    String csvTemplateFileName();
}
