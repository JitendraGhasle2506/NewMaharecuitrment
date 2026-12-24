package com.maharecruitment.gov.in.web.service.hr.impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeRelievingEntity;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRelievingRepository;
import com.maharecruitment.gov.in.recruitment.dto.employee.EmployeeRelievingDto;
import com.maharecruitment.gov.in.web.service.hr.EmployeeRelievingService;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class EmployeeRelievingServiceImpl implements EmployeeRelievingService {
    private final EmployeeRelievingRepository relievingRepository;
    private final EmployeeRepository employeeRepository;

    public EmployeeRelievingServiceImpl(EmployeeRelievingRepository relievingRepository, EmployeeRepository employeeRepository) {
        this.relievingRepository = relievingRepository;
        this.employeeRepository = employeeRepository;
    }

    @Override
    public List<EmployeeRelievingDto> getAllRelievingRecords() {
        return relievingRepository.findAll().stream().map(this::mapToDto).collect(Collectors.toList());
    }

    @Override
    public List<EmployeeRelievingDto> getRelievingRecordsByAgency(Long agencyId) {
        return relievingRepository.findByEmployee_Agency_AgencyId(agencyId)
                .stream().map(this::mapToDto).collect(Collectors.toList());
    }

    @Override
    public org.springframework.data.domain.Page<EmployeeRelievingDto> getRelievingRecordsByAgency(Long agencyId, org.springframework.data.domain.Pageable pageable) {
        return relievingRepository.findByEmployee_Agency_AgencyId(agencyId, pageable)
                .map(this::mapToDto);
    }

    @Override
    public List<EmployeeRelievingDto> getRelievingRecordsByDepartment(Long departmentId) {
        return relievingRepository.findByEmployee_DepartmentRegistration_DepartmentRegistrationId(departmentId)
                .stream().map(this::mapToDto).collect(Collectors.toList());
    }

    @Override
    public EmployeeRelievingDto getRelievingById(Long relievingId) {
        return relievingRepository.findById(relievingId).map(this::mapToDto).orElse(null);
    }

    @Override
    @Transactional
    public void saveRelieving(EmployeeRelievingDto dto) {
        rejectLegacyPip(dto.getReasonOfRelieving());
        EmployeeRelievingEntity entity;
        if (dto.getRelievingId() != null) {
            entity = relievingRepository.findById(dto.getRelievingId())
                .orElse(new EmployeeRelievingEntity());
        } else {
            List<EmployeeRelievingEntity> existingRecords = relievingRepository.findByEmployee_EmployeeId(dto.getEmployeeId());
            boolean hasActiveRecord = existingRecords.stream()
                .anyMatch(record -> record.getStatus() != null && !record.getStatus().equalsIgnoreCase("Cancelled"));
            if (hasActiveRecord) {
                throw new IllegalArgumentException("This employee already has an active relieving process.");
            }
            entity = new EmployeeRelievingEntity();
        }

        rejectLegacyPip(entity.getReasonOfRelieving());
        EmployeeEntity employee = employeeRepository.findById(dto.getEmployeeId())
            .orElseThrow(() -> new IllegalArgumentException("Invalid Employee ID"));
        entity.setEmployee(employee);

        entity.setReasonOfRelieving(dto.getReasonOfRelieving());
        entity.setExitDate(dto.getExitDate());
        entity.setResignDate(dto.getResignDate());
        entity.setPipStartDate(dto.getPipStartDate());
        entity.setPipDuration(dto.getPipDuration());
        entity.setHandoverGivenToId(dto.getHandoverGivenToId());
        entity.setStatus(dto.getStatus() == null ? "INITIATED" : dto.getStatus());
        entity.setRemarks(dto.getRemarks());
        
        entity.setDetailedReason(dto.getDetailedReason());
        entity.setRequestedLastWorkingDate(dto.getRequestedLastWorkingDate());
        entity.setNoticePeriodShortfall(dto.getNoticePeriodShortfall());
        entity.setActiveProjectsHandover(dto.getActiveProjectsHandover());
        entity.setPersonalEmail(dto.getPersonalEmail());
        entity.setAlternateMobile(dto.getAlternateMobile());
        entity.setExitFeedback(dto.getExitFeedback());
        entity.setForwardingAddress(dto.getForwardingAddress());

        relievingRepository.save(entity);
        
        // If status is completed or exit date is passed, we can optionally update employee status to INACTIVE.
        if (!"RESIGNED".equalsIgnoreCase(employee.getStatus())
                && ("COMPLETED".equalsIgnoreCase(dto.getStatus()) || "Relieved".equalsIgnoreCase(dto.getStatus()))) {
            employee.setStatus("INACTIVE");
            employeeRepository.save(employee);
        }
    }

    @Override
    @Transactional
    public void markExitDate(Long relievingId, java.time.LocalDate exitDate) {
        EmployeeRelievingEntity entity = relievingRepository.findById(relievingId)
            .orElseThrow(() -> new IllegalArgumentException("Invalid relieving ID"));
        rejectLegacyPip(entity.getReasonOfRelieving());
        entity.setExitDate(exitDate);
        entity.setStatus("Exit Date Marked");
        relievingRepository.save(entity);
    }

    @Override
    @Transactional
    public void cancelResignation(Long relievingId) {
        EmployeeRelievingEntity entity = relievingRepository.findById(relievingId)
            .orElseThrow(() -> new IllegalArgumentException("Invalid relieving ID"));
        rejectLegacyPip(entity.getReasonOfRelieving());
            
        if ("COMPLETED".equalsIgnoreCase(entity.getStatus()) || "Relieved".equalsIgnoreCase(entity.getStatus())) {
            throw new IllegalStateException("Cannot cancel an already completed relieving record.");
        }
        if (entity.getEmployee() != null && "RESIGNED".equalsIgnoreCase(entity.getEmployee().getStatus())) {
            throw new IllegalStateException("HR has already recorded this employee's exit. Cancelling a resignation cannot reactivate them.");
        }
        
        entity.setStatus("Cancelled");
        relievingRepository.save(entity);
        
        EmployeeEntity employee = entity.getEmployee();
        if (employee != null) {
            employee.setStatus("ACTIVE");
            employeeRepository.save(employee);
        }
    }

    @Override
    @Transactional
    public void updatePip(Long relievingId, java.time.LocalDate pipStartDate, String pipDuration) {
        throw new IllegalArgumentException("PIP must be managed from Performance Reviews by an authorised reporting manager.");
    }

    private void rejectLegacyPip(String reason) {
        if (reason != null && "PIP".equalsIgnoreCase(reason.trim())) {
            throw new IllegalArgumentException("PIP must be managed from Performance Reviews by an authorised reporting manager.");
        }
    }

    private EmployeeRelievingDto mapToDto(EmployeeRelievingEntity entity) {
        EmployeeRelievingDto dto = new EmployeeRelievingDto();
        dto.setRelievingId(entity.getRelievingId());
        if (entity.getEmployee() != null) {
            dto.setEmployeeId(entity.getEmployee().getEmployeeId());
            dto.setEmployeeName(entity.getEmployee().getFullName());
            dto.setEmployeeCode(entity.getEmployee().getEmployeeCode());
            EmployeeEntity emp = entity.getEmployee();
            String agencyName = (emp.getAgency() != null) ? emp.getAgency().getAgencyName() : "N/A";
            String projectName = "N/A";
            if (emp.getPreOnboarding() != null
                    && emp.getPreOnboarding().getInterviewDetail() != null
                    && emp.getPreOnboarding().getInterviewDetail().getRecruitmentNotification() != null
                    && emp.getPreOnboarding().getInterviewDetail().getRecruitmentNotification().getProjectMst() != null
                    && org.springframework.util.StringUtils.hasText(emp.getPreOnboarding().getInterviewDetail().getRecruitmentNotification()
                            .getProjectMst().getProjectName())) {
                projectName = emp.getPreOnboarding().getInterviewDetail().getRecruitmentNotification().getProjectMst()
                        .getProjectName();
            }
            dto.setCompanyName(agencyName);
            dto.setProjectName(projectName);
        }
        dto.setReasonOfRelieving(entity.getReasonOfRelieving());
        dto.setExitDate(entity.getExitDate());
        dto.setResignDate(entity.getResignDate());
        dto.setPipStartDate(entity.getPipStartDate());
        dto.setPipDuration(entity.getPipDuration());
        dto.setHandoverGivenToId(entity.getHandoverGivenToId());
        
        if (entity.getHandoverGivenToId() != null) {
            employeeRepository.findById(entity.getHandoverGivenToId())
                .ifPresent(e -> dto.setHandoverGivenToName(e.getFullName()));
        }
        
        dto.setStatus(entity.getStatus());
        dto.setRemarks(entity.getRemarks());
        
        dto.setDetailedReason(entity.getDetailedReason());
        dto.setRequestedLastWorkingDate(entity.getRequestedLastWorkingDate());
        dto.setNoticePeriodShortfall(entity.getNoticePeriodShortfall());
        dto.setActiveProjectsHandover(entity.getActiveProjectsHandover());
        dto.setPersonalEmail(entity.getPersonalEmail());
        dto.setAlternateMobile(entity.getAlternateMobile());
        dto.setExitFeedback(entity.getExitFeedback());
        dto.setForwardingAddress(entity.getForwardingAddress());
        dto.setApprovedLastWorkingDate(entity.getApprovedLastWorkingDate());
        dto.setAuthorityRemarks(entity.getAuthorityRemarks());
        dto.setAuthorityDecidedAt(entity.getAuthorityDecidedAt());
        
        return dto;
    }
}
