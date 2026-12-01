package com.maharecruitment.gov.in.recruitment.dto.hr;

import java.util.ArrayList;
import java.util.List;

import org.springframework.web.multipart.MultipartFile;

import com.maharecruitment.gov.in.recruitment.entity.InternalVacancyHiringRequestType;
import com.maharecruitment.gov.in.recruitment.entity.InternalVacancyOpeningStatus;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class InternalVacancyOpeningForm {

    private Long internalVacancyOpeningId;

    private InternalVacancyOpeningStatus currentStatus = InternalVacancyOpeningStatus.DRAFT;

    private Long projectId;
    private Long cellId;

    public String getVacancyTarget() {
        if (cellId != null) {
            return "cell:" + cellId;
        }
        return projectId == null ? "" : "project:" + projectId;
    }

    public void setVacancyTarget(String target) {
        projectId = null;
        cellId = null;
        if (target == null || target.isBlank()) {
            return;
        }
        if (target.startsWith("cell:")) {
            cellId = Long.valueOf(target.substring("cell:".length()));
        } else if (target.startsWith("project:")) {
            projectId = Long.valueOf(target.substring("project:".length()));
        } else {
            throw new IllegalArgumentException("Select a cell or project.");
        }
    }

    @NotNull(message = "Hiring request type is required.")
    private InternalVacancyHiringRequestType hiringRequestType = InternalVacancyHiringRequestType.NEW_CANDIDATE;

    private List<Long> replacementEmployeeIds = new ArrayList<>();

    private MultipartFile eOfficeApprovalDocument;

    private String existingEOfficeApprovalFileName;

    /** Optional job description (PDF, DOC or DOCX) visible to HR and agencies. */
    private MultipartFile jobDescriptionDocument;

    private String existingJobDescriptionFileName;

    /** Session tokens for documents retained after a failed server-side validation. */
    private String pendingEOfficeToken;

    private String pendingEOfficeFileName;

    private String pendingJobDescriptionToken;

    private String pendingJobDescriptionFileName;

    @Size(max = 1000, message = "Remarks must not exceed 1000 characters.")
    private String remarks;

    @Valid
    private List<InternalVacancyRequirementForm> requirements = new ArrayList<>();

    private List<Long> interviewAuthorityRoleIds = new ArrayList<>();

    private List<Long> interviewAuthorityUserIds = new ArrayList<>();

    private List<Long> interviewAuthorityEmployeeIds = new ArrayList<>();

    @Size(max = 5, message = "A maximum of five Round L2 interview authorities can be selected.")
    private List<Long> levelTwoInterviewAuthorityUserIds = new ArrayList<>();

    private boolean levelOneInterviewAuthorityLocked;

    private boolean levelTwoInterviewAuthorityLocked;
}
