package com.maharecruitment.gov.in.recruitment.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import com.maharecruitment.gov.in.auth.entity.User;
import com.maharecruitment.gov.in.auth.repository.RoleRepository;
import com.maharecruitment.gov.in.auth.repository.UserRepository;
import com.maharecruitment.gov.in.master.entity.ManpowerDesignationMaster;
import com.maharecruitment.gov.in.master.entity.ProjectMst;
import com.maharecruitment.gov.in.master.entity.ProjectScopeType;
import com.maharecruitment.gov.in.master.repository.ManpowerDesignationMasterRepository;
import com.maharecruitment.gov.in.master.repository.CellMasterRepository;
import com.maharecruitment.gov.in.master.repository.ProjectMstRepository;
import com.maharecruitment.gov.in.master.service.ManpowerDesignationMasterService;
import com.maharecruitment.gov.in.master.service.ManpowerDesignationRateService;
import com.maharecruitment.gov.in.recruitment.entity.InternalVacancyHiringRequestType;
import com.maharecruitment.gov.in.recruitment.entity.InternalVacancyInterviewAuthorityEntity;
import com.maharecruitment.gov.in.recruitment.entity.InternalVacancyLevelTwoAuthorityEntity;
import com.maharecruitment.gov.in.recruitment.entity.InternalVacancyOpeningStatus;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;
import com.maharecruitment.gov.in.recruitment.entity.InternalVacancyOpeningEntity;
import com.maharecruitment.gov.in.recruitment.entity.InternalVacancyOpeningRequirementEntity;
import com.maharecruitment.gov.in.recruitment.exception.RecruitmentNotificationException;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;
import com.maharecruitment.gov.in.recruitment.repository.InternalVacancyOpeningRepository;
import com.maharecruitment.gov.in.recruitment.repository.InternalVacancyPanelAssessmentRepository;
import com.maharecruitment.gov.in.recruitment.repository.RecruitmentAssessmentFeedbackRepository;
import com.maharecruitment.gov.in.recruitment.repository.RecruitmentInternalLevelTwoFeedbackRepository;
import com.maharecruitment.gov.in.recruitment.repository.RecruitmentInternalLevelTwoScheduleRepository;
import com.maharecruitment.gov.in.recruitment.service.InternalVacancyApprovalDocumentStorageService;
import com.maharecruitment.gov.in.recruitment.service.InternalVacancyJobDescriptionStorageService;
import com.maharecruitment.gov.in.recruitment.service.RecruitmentNotificationService;
import com.maharecruitment.gov.in.recruitment.service.RecruitmentRequestIdGenerator;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyInterviewAuthorityUserOptionView;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyOpeningCommand;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyOpeningDetailsView;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyRequirementCommand;

class InternalVacancyOpeningServiceImplTest {

    private ProjectMstRepository projectRepository;
    private EmployeeRepository employeeRepository;
    private UserRepository userRepository;
    private InternalVacancyOpeningRepository internalVacancyOpeningRepository;
    private InternalVacancyPanelAssessmentRepository panelAssessmentRepository;
    private RecruitmentAssessmentFeedbackRepository assessmentFeedbackRepository;
    private RecruitmentInternalLevelTwoFeedbackRepository levelTwoFeedbackRepository;
    private RecruitmentInternalLevelTwoScheduleRepository levelTwoScheduleRepository;
    private InternalVacancyOpeningServiceImpl service;

    @BeforeEach
    void setUp() {
        projectRepository = mock(ProjectMstRepository.class);
        employeeRepository = mock(EmployeeRepository.class);
        userRepository = mock(UserRepository.class);
        internalVacancyOpeningRepository = mock(InternalVacancyOpeningRepository.class);
        panelAssessmentRepository = mock(InternalVacancyPanelAssessmentRepository.class);
        assessmentFeedbackRepository = mock(RecruitmentAssessmentFeedbackRepository.class);
        levelTwoFeedbackRepository = mock(RecruitmentInternalLevelTwoFeedbackRepository.class);
        levelTwoScheduleRepository = mock(RecruitmentInternalLevelTwoScheduleRepository.class);
        service = new InternalVacancyOpeningServiceImpl(
                internalVacancyOpeningRepository,
                projectRepository,
                mock(CellMasterRepository.class),
                mock(ManpowerDesignationMasterRepository.class),
                mock(ManpowerDesignationMasterService.class),
                mock(ManpowerDesignationRateService.class),
                mock(RoleRepository.class),
                userRepository,
                employeeRepository,
                mock(RecruitmentRequestIdGenerator.class),
                mock(RecruitmentNotificationService.class),
                mock(InternalVacancyApprovalDocumentStorageService.class),
                mock(InternalVacancyJobDescriptionStorageService.class),
                panelAssessmentRepository,
                assessmentFeedbackRepository,
                levelTwoFeedbackRepository,
                levelTwoScheduleRepository);

        when(projectRepository.findByProjectIdAndProjectScopeType(10L, ProjectScopeType.INTERNAL))
                .thenReturn(Optional.of(mock(ProjectMst.class)));
    }

    @Test
    void onlyApplicationOwnerCanViewDetails() {
        when(internalVacancyOpeningRepository
                .findDetailedByInternalVacancyOpeningIdAndCreatedByEmailIgnoreCase(7L, "other@example.com"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getOpeningDetailsForOwner(7L, "other@example.com"))
                .isInstanceOf(RecruitmentNotificationException.class)
                .hasMessage("Internal vacancy application is unavailable.");
    }

    @Test
    void applicationDetailsIncludeRequestAndRequirementSummary() {
        ProjectMst project = new ProjectMst();
        project.setProjectId(10L);
        project.setProjectName("Citizen Services");
        ManpowerDesignationMaster designation = ManpowerDesignationMaster.builder()
                .designationId(5L)
                .designationName("Developer")
                .build();
        InternalVacancyOpeningRequirementEntity requirement = new InternalVacancyOpeningRequirementEntity();
        requirement.setDesignationMst(designation);
        requirement.setLevelCode("L2");
        requirement.setNumberOfVacancy(3L);

        InternalVacancyOpeningEntity opening = new InternalVacancyOpeningEntity();
        opening.setInternalVacancyOpeningId(7L);
        opening.setRequestId("REQ-7");
        opening.setCreatedByEmail("owner@example.com");
        opening.setProjectMst(project);
        opening.setHiringRequestType(InternalVacancyHiringRequestType.NEW_CANDIDATE);
        opening.setStatus(InternalVacancyOpeningStatus.OPEN);
        opening.addRequirement(requirement);
        when(internalVacancyOpeningRepository
                .findDetailedByInternalVacancyOpeningIdAndCreatedByEmailIgnoreCase(7L, "owner@example.com"))
                .thenReturn(Optional.of(opening));

        InternalVacancyOpeningDetailsView details = service.getOpeningDetailsForOwner(
                7L,
                " OWNER@example.com ");

        assertThat(details.getRequestId()).isEqualTo("REQ-7");
        assertThat(details.getProjectName()).isEqualTo("Citizen Services");
        assertThat(details.getTotalVacancies()).isEqualTo(3L);
        assertThat(details.getRequirements())
                .singleElement()
                .satisfies(view -> {
                    assertThat(view.getDesignationName()).isEqualTo("Developer");
                    assertThat(view.getLevelName()).isEqualTo("L2");
                    assertThat(view.getNumberOfVacancy()).isEqualTo(3L);
                });
    }

    @Test
    void legacyNullEnumsHaveSafeReadOnlyDisplayValues() {
        InternalVacancyOpeningDetailsView details = InternalVacancyOpeningDetailsView.builder().build();

        assertThat(details.getStatusLabel()).isEqualTo("UNKNOWN");
        assertThat(details.getStatusCssClass()).isEqualTo("status-unknown");
        assertThat(details.getHiringRequestTypeLabel()).isEqualTo("NEW CANDIDATE");
        assertThat(details.isNewCandidate()).isTrue();
        assertThat(details.isEmployeeReplacement()).isFalse();
        assertThat(details.isEditable()).isFalse();
    }

    @Test
    void requiresEOfficeApprovalWhenSubmittingNewCandidateRequest() {
        InternalVacancyOpeningCommand command = baseCommand()
                .hiringRequestType(InternalVacancyHiringRequestType.NEW_CANDIDATE)
                .build();

        assertThatThrownBy(() -> service.saveOpening(command))
                .isInstanceOf(RecruitmentNotificationException.class)
                .hasMessage("E-office approval document is required for a new candidate request.");
    }

    @Test
    void requiresEmployeeSelectionWhenSubmittingReplacementRequest() {
        InternalVacancyOpeningCommand command = baseCommand()
                .hiringRequestType(InternalVacancyHiringRequestType.EMPLOYEE_REPLACEMENT)
                .build();

        assertThatThrownBy(() -> service.saveOpening(command))
                .isInstanceOf(RecruitmentNotificationException.class)
                .hasMessage("Select at least one employee to be replaced.");
    }

    @Test
    void rejectsInactiveReplacementEmployee() {
        EmployeeEntity inactiveEmployee = new EmployeeEntity();
        inactiveEmployee.setEmployeeId(99L);
        inactiveEmployee.setStatus("INACTIVE");
        when(employeeRepository.findReplacementEmployeesByEmployeeIdIn(anyCollection()))
                .thenReturn(List.of(inactiveEmployee));

        InternalVacancyOpeningCommand command = baseCommand()
                .hiringRequestType(InternalVacancyHiringRequestType.EMPLOYEE_REPLACEMENT)
                .replacementEmployeeIds(List.of(99L))
                .build();

        assertThatThrownBy(() -> service.saveOpening(command))
                .isInstanceOf(RecruitmentNotificationException.class)
                .hasMessage("Selected replacement employees must be active.");
    }

    @Test
    @SuppressWarnings("unchecked")
    void groupsReplacementVacanciesByDesignationAndLevel() {
        ManpowerDesignationMaster developer = ManpowerDesignationMaster.builder()
                .designationId(1L)
                .designationName("Developer")
                .build();
        ManpowerDesignationMaster tester = ManpowerDesignationMaster.builder()
                .designationId(2L)
                .designationName("Tester")
                .build();

        List<EmployeeEntity> employees = List.of(
                replacementEmployee(11L, developer, "L1"),
                replacementEmployee(12L, developer, "l1"),
                replacementEmployee(13L, developer, "L2"),
                replacementEmployee(14L, tester, "L1"));

        List<InternalVacancyRequirementCommand> requirements = ReflectionTestUtils.invokeMethod(
                service,
                "buildReplacementRequirements",
                employees);

        assertThat(requirements)
                .extracting(
                        InternalVacancyRequirementCommand::getDesignationId,
                        InternalVacancyRequirementCommand::getLevelCode,
                        InternalVacancyRequirementCommand::getNumberOfVacancy)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(1L, "L1", 2L),
                        org.assertj.core.groups.Tuple.tuple(1L, "L2", 1L),
                        org.assertj.core.groups.Tuple.tuple(2L, "L1", 1L));
    }

    @Test
    void replacementEmployeeLabelDoesNotExposeEmployeeCode() {
        ManpowerDesignationMaster developer = ManpowerDesignationMaster.builder()
                .designationId(1L)
                .designationName("Developer")
                .build();
        EmployeeEntity employee = replacementEmployee(11L, developer, "L1");
        employee.setFullName("Employee Name");
        employee.setEmployeeCode("MahaIT3286");

        String label = ReflectionTestUtils.invokeMethod(service, "buildReplacementEmployeeLabel", employee);

        assertThat(label)
                .isEqualTo("Employee Name - Developer - L1")
                .doesNotContain("MahaIT3286");
    }

    @Test
    void returnsAllMixedAuthorityOptionsForUnpagedEditFormRequest() {
        User user = new User();
        user.setId(503L);
        user.setName("Role Authority");
        EmployeeEntity employee = new EmployeeEntity();
        employee.setEmployeeId(1199L);
        employee.setFullName("Employee Authority");

        when(userRepository.findByRolesAndSearch(List.of(17L), null, Pageable.unpaged()))
                .thenReturn(new PageImpl<>(List.of(user)));
        when(employeeRepository.findActiveWithSearch(null, Pageable.unpaged()))
                .thenReturn(new PageImpl<>(List.of(employee)));

        List<InternalVacancyInterviewAuthorityUserOptionView> options =
                service.getAvailableInterviewAuthorities(List.of(17L, -100L));

        assertThat(options)
                .extracting(
                        InternalVacancyInterviewAuthorityUserOptionView::getUserId,
                        InternalVacancyInterviewAuthorityUserOptionView::getType)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(503L, "USER"),
                        org.assertj.core.groups.Tuple.tuple(1199L, "EMPLOYEE"));
    }

    @Test
    void editFormLoadsBothAuthorityRoundsAndLocksThemIndependently() {
        ProjectMst project = new ProjectMst();
        project.setProjectId(10L);
        User levelOneUser = new User();
        levelOneUser.setId(101L);
        User levelTwoUser = new User();
        levelTwoUser.setId(202L);

        InternalVacancyOpeningEntity opening = new InternalVacancyOpeningEntity();
        opening.setInternalVacancyOpeningId(7L);
        opening.setProjectMst(project);
        opening.setStatus(InternalVacancyOpeningStatus.OPEN);
        InternalVacancyInterviewAuthorityEntity levelOneAuthority =
                new InternalVacancyInterviewAuthorityEntity();
        levelOneAuthority.setUser(levelOneUser);
        opening.addInterviewAuthority(levelOneAuthority);
        InternalVacancyLevelTwoAuthorityEntity levelTwoAuthority =
                new InternalVacancyLevelTwoAuthorityEntity();
        levelTwoAuthority.setUser(levelTwoUser);
        opening.replaceLevelTwoInterviewAuthorities(List.of(levelTwoAuthority));

        when(internalVacancyOpeningRepository.findDetailedByInternalVacancyOpeningId(7L))
                .thenReturn(Optional.of(opening));
        when(panelAssessmentRepository.existsSubmittedByInternalVacancyOpeningId(7L)).thenReturn(true);
        when(levelTwoFeedbackRepository.existsByInternalVacancyOpeningId(7L)).thenReturn(false);

        var form = service.getOpeningForEdit(7L);

        assertThat(form.getInterviewAuthorityUserIds()).containsExactly(101L);
        assertThat(form.getLevelTwoInterviewAuthorityUserIds()).containsExactly(202L);
        assertThat(form.isLevelOneInterviewAuthorityLocked()).isTrue();
        assertThat(form.isLevelTwoInterviewAuthorityLocked()).isFalse();
    }

    @Test
    void rejectsChangingOnlyTheRoundThatAlreadyHasFeedback() {
        User levelOneUser = new User();
        levelOneUser.setId(101L);
        User levelTwoUser = new User();
        levelTwoUser.setId(202L);
        InternalVacancyOpeningEntity opening = new InternalVacancyOpeningEntity();
        InternalVacancyInterviewAuthorityEntity levelOneAuthority =
                new InternalVacancyInterviewAuthorityEntity();
        levelOneAuthority.setUser(levelOneUser);
        opening.addInterviewAuthority(levelOneAuthority);
        InternalVacancyLevelTwoAuthorityEntity levelTwoAuthority =
                new InternalVacancyLevelTwoAuthorityEntity();
        levelTwoAuthority.setUser(levelTwoUser);
        opening.replaceLevelTwoInterviewAuthorities(List.of(levelTwoAuthority));

        InternalVacancyOpeningCommand changedLevelOne = InternalVacancyOpeningCommand.builder()
                .interviewAuthorityRoleIds(List.of())
                .interviewAuthorityUserIds(List.of(999L))
                .interviewAuthorityEmployeeIds(List.of())
                .levelTwoInterviewAuthorityUserIds(List.of(202L))
                .build();
        assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(
                service,
                "validateLockedAuthoritySelections",
                opening,
                changedLevelOne,
                true,
                false))
                .isInstanceOf(RecruitmentNotificationException.class)
                .hasMessageContaining("Round L1 interview authorities cannot be changed");

        InternalVacancyOpeningCommand changedLevelTwo = InternalVacancyOpeningCommand.builder()
                .interviewAuthorityRoleIds(List.of())
                .interviewAuthorityUserIds(List.of(101L))
                .interviewAuthorityEmployeeIds(List.of())
                .levelTwoInterviewAuthorityUserIds(List.of(999L))
                .build();
        assertThatThrownBy(() -> ReflectionTestUtils.invokeMethod(
                service,
                "validateLockedAuthoritySelections",
                opening,
                changedLevelTwo,
                false,
                true))
                .isInstanceOf(RecruitmentNotificationException.class)
                .hasMessageContaining("Round L2 interview authorities cannot be changed");
    }

    private EmployeeEntity replacementEmployee(
            Long employeeId,
            ManpowerDesignationMaster designation,
            String levelCode) {
        EmployeeEntity employee = new EmployeeEntity();
        employee.setEmployeeId(employeeId);
        employee.setDesignation(designation);
        employee.setLevelCode(levelCode);
        return employee;
    }

    private InternalVacancyOpeningCommand.InternalVacancyOpeningCommandBuilder baseCommand() {
        return InternalVacancyOpeningCommand.builder()
                .projectId(10L)
                .actorEmail("hod@example.com")
                .targetStatus(InternalVacancyOpeningStatus.PENDING_HR_APPROVAL)
                .requirements(List.of(InternalVacancyRequirementCommand.builder()
                        .designationId(1L)
                        .levelCode("L1")
                        .numberOfVacancy(1L)
                        .build()))
                .interviewAuthorityRoleIds(List.of())
                .interviewAuthorityUserIds(List.of())
                .interviewAuthorityEmployeeIds(List.of());
    }
}
