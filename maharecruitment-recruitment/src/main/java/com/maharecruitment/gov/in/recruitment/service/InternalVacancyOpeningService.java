package com.maharecruitment.gov.in.recruitment.service;

import java.util.List;

import com.maharecruitment.gov.in.master.entity.CellMaster;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.maharecruitment.gov.in.master.dto.ManpowerDesignationMasterResponse;
import com.maharecruitment.gov.in.recruitment.dto.hr.InternalVacancyOpeningForm;
import com.maharecruitment.gov.in.recruitment.entity.InternalVacancyOpeningStatus;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyInterviewAuthorityRoleOptionView;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyInterviewAuthorityUserOptionView;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyInterviewEmployeeOptionView;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyApprovalDocumentView;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyOpeningListMetricsView;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyOpeningDetailsView;
import com.maharecruitment.gov.in.recruitment.service.model.InternalProjectOptionView;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyOpeningCommand;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyOpeningLevelOptionView;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyOpeningResult;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyOpeningSummaryView;

public interface InternalVacancyOpeningService {

    InternalVacancyOpeningResult saveOpening(InternalVacancyOpeningCommand command);

    InternalVacancyOpeningResult changeOpeningStatus(
            Long internalVacancyOpeningId,
            String actorEmail,
            InternalVacancyOpeningStatus targetStatus);

    Page<InternalVacancyOpeningSummaryView> getOpeningPage(
            String searchText,
            String actorEmail,
            List<InternalVacancyOpeningStatus> excludedStatuses,
            Pageable pageable);

    InternalVacancyOpeningListMetricsView getOpeningListMetrics(
            String searchText,
            String actorEmail,
            List<InternalVacancyOpeningStatus> excludedStatuses);

    InternalVacancyOpeningForm getOpeningForEdit(Long internalVacancyOpeningId);

    InternalVacancyOpeningDetailsView getOpeningDetailsForOwner(
            Long internalVacancyOpeningId,
            String actorEmail);

    InternalVacancyApprovalDocumentView getApprovalDocument(Long internalVacancyOpeningId);

    InternalVacancyApprovalDocumentView getApprovalDocumentForOwner(
            Long internalVacancyOpeningId,
            String actorEmail);

    /** Job description document of an opening; throws when none is attached. */
    InternalVacancyApprovalDocumentView getJobDescriptionDocument(Long internalVacancyOpeningId);

    InternalVacancyApprovalDocumentView getJobDescriptionDocumentForOwner(
            Long internalVacancyOpeningId,
            String actorEmail);

    List<InternalProjectOptionView> getAvailableInternalProjects();

    List<CellMaster> getAvailableCells(Long selectedCellId);

    List<ManpowerDesignationMasterResponse> getAvailableDesignations();

    List<InternalVacancyOpeningLevelOptionView> getLevelsByDesignation(Long designationId);

    List<InternalVacancyInterviewAuthorityRoleOptionView> getAvailableInterviewAuthorityRoles();

    List<InternalVacancyInterviewAuthorityUserOptionView> getAvailableInterviewAuthorities(List<Long> roleIds);

    Page<InternalVacancyInterviewAuthorityUserOptionView> getAvailableInterviewAuthoritiesPage(
            List<Long> roleIds,
            String search,
            Pageable pageable);

    List<InternalVacancyInterviewAuthorityUserOptionView> getAvailableLevelTwoInterviewAuthorities();

    Page<InternalVacancyInterviewAuthorityUserOptionView> getAvailableLevelTwoInterviewAuthoritiesPage(
            String search,
            Pageable pageable);

    List<InternalVacancyInterviewEmployeeOptionView> getAvailableInterviewEmployees();

    List<InternalVacancyInterviewEmployeeOptionView> getAvailableReplacementEmployees();
}
