package com.maharecruitment.gov.in.recruitment.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.maharecruitment.gov.in.auth.entity.User;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;
import com.maharecruitment.gov.in.recruitment.entity.InternalVacancyInterviewAuthorityEntity;
import com.maharecruitment.gov.in.recruitment.entity.InternalVacancyInterviewEmployeeEntity;
import com.maharecruitment.gov.in.recruitment.entity.InternalVacancyPanelAssessmentEntity;
import com.maharecruitment.gov.in.recruitment.entity.RecruitmentCandidateStatus;
import com.maharecruitment.gov.in.recruitment.entity.InternalVacancyOpeningEntity;
import com.maharecruitment.gov.in.recruitment.entity.RecruitmentInterviewDetailEntity;
import com.maharecruitment.gov.in.recruitment.entity.RecruitmentNotificationEntity;
import com.maharecruitment.gov.in.recruitment.exception.RecruitmentNotificationException;
import com.maharecruitment.gov.in.recruitment.repository.InternalVacancyPanelAssessmentRepository;
import com.maharecruitment.gov.in.recruitment.repository.RecruitmentInterviewDetailRepository;
import com.maharecruitment.gov.in.recruitment.repository.RecruitmentNotificationRepository;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyCandidateListView;

class InternalVacancyCandidateReviewServiceImplTest {

    @Test
    void hrCountsDistinctAuthoritiesAndRequiresFeedbackToConfirmAnInterview() {
        var notifications = mock(RecruitmentNotificationRepository.class);
        var interviews = mock(RecruitmentInterviewDetailRepository.class);
        var panels = mock(InternalVacancyPanelAssessmentRepository.class);
        var service = new InternalVacancyCandidateReviewServiceImpl(notifications, interviews, panels);
        var notification = mock(RecruitmentNotificationEntity.class);
        var opening = new InternalVacancyOpeningEntity();
        when(notifications.findByRequestIdIgnoreCase("REQ-23")).thenReturn(Optional.of(notification));
        when(notification.getInternalVacancyOpening()).thenReturn(opening);
        var first = mock(User.class);
        when(first.getEmail()).thenReturn("First@example.com");
        var assignment = new InternalVacancyInterviewAuthorityEntity();
        assignment.setUser(first);
        opening.addInterviewAuthority(assignment);
        for (String email : List.of("first@example.com", "second@example.com")) {
            var employee = mock(EmployeeEntity.class);
            when(employee.getEmail()).thenReturn(email);
            var member = new InternalVacancyInterviewEmployeeEntity();
            member.setEmployee(employee);
            opening.addInterviewEmployee(member);
        }
        var conducted = mock(RecruitmentInterviewDetailEntity.class);
        var unconfirmed = mock(RecruitmentInterviewDetailEntity.class);
        when(conducted.getRecruitmentInterviewDetailId()).thenReturn(72L);
        when(unconfirmed.getRecruitmentInterviewDetailId()).thenReturn(73L);
        for (var candidate : List.of(conducted, unconfirmed)) {
            when(candidate.getCandidateStatus()).thenReturn(RecruitmentCandidateStatus.INTERVIEW_SCHEDULED_BY_AGENCY);
            when(candidate.getInterviewDateTime()).thenReturn(LocalDateTime.now().minusDays(1));
        }
        when(interviews.findActiveCandidatesForInternalVacancyByRequestId("REQ-23"))
                .thenReturn(List.of(conducted, unconfirmed));
        var submission = new InternalVacancyPanelAssessmentEntity();
        submission.setInterviewDetail(conducted);
        submission.setAssessorUser(first);
        submission.setTotalScore(java.math.BigDecimal.valueOf(16));
        when(panels.findSubmittedForCandidates(List.of(72L, 73L))).thenReturn(List.of(submission, submission));

        var result = service.getSubmittedCandidatesByRequestId("REQ-23");
        assertThat(result.getFeedbackSubmittedCandidates()).isEqualTo(1L);
        assertThat(result.getInterviewScheduledCandidates()).isEqualTo(1L);
        var reviewed = result.getCandidates().getFirst();
        assertThat(reviewed.isInterviewConducted()).isTrue();
        assertThat(reviewed.getAssignedAuthorityCount()).isEqualTo(2);
        assertThat(reviewed.getSubmittedAssessmentCount()).isEqualTo(1L);
        assertThat(reviewed.getRemainingFeedbackCount()).isEqualTo(1);
        assertThat(reviewed.getAveragePanelScore()).isEqualByComparingTo("16");
        var pending = result.getCandidates().getLast();
        assertThat(pending.isInterviewConducted()).isFalse();
        assertThat(pending.isScheduledTimePassed()).isTrue();
        assertThat(pending.getRemainingFeedbackCount()).isEqualTo(2);
    }

    @Test
    void ownerScopedCandidateListLoadsOnlyAfterOwnershipCheck() {
        RecruitmentNotificationRepository notificationRepository = mock(RecruitmentNotificationRepository.class);
        RecruitmentInterviewDetailRepository interviewDetailRepository = mock(RecruitmentInterviewDetailRepository.class);
        InternalVacancyPanelAssessmentRepository assessmentRepository = mock(InternalVacancyPanelAssessmentRepository.class);
        RecruitmentNotificationEntity notification = mock(RecruitmentNotificationEntity.class);
        InternalVacancyOpeningEntity opening = mock(InternalVacancyOpeningEntity.class);
        RecruitmentInterviewDetailEntity candidate = mock(RecruitmentInterviewDetailEntity.class);
        when(notificationRepository.findInternalVacancyForOwnerByRequestId("REQ-23", "hod@example.com"))
                .thenReturn(Optional.of(notification));
        when(notification.getRecruitmentNotificationId()).thenReturn(31L);
        when(notification.getRequestId()).thenReturn("REQ-23");
        when(notification.getInternalVacancyOpening()).thenReturn(opening);
        when(opening.getInternalVacancyOpeningId()).thenReturn(23L);
        when(candidate.getDepartmentShortlistRemarks()).thenReturn("Strong profile");
        when(interviewDetailRepository.findActiveCandidatesForInternalVacancyByRequestId("REQ-23"))
                .thenReturn(List.of(candidate));
        InternalVacancyCandidateReviewServiceImpl service = new InternalVacancyCandidateReviewServiceImpl(
                notificationRepository,
                interviewDetailRepository,
                assessmentRepository);

        InternalVacancyCandidateListView result = service.getSubmittedCandidatesByRequestIdForOwner(
                " req-23 ",
                " hod@example.com ");

        assertThat(result.getRequestId()).isEqualTo("REQ-23");
        assertThat(result.getInternalVacancyOpeningId()).isEqualTo(23L);
        assertThat(result.getCandidates()).hasSize(1);
        assertThat(result.getCandidates().getFirst().getDepartmentShortlistRemarks()).isEqualTo("Strong profile");
        verify(notificationRepository).findInternalVacancyForOwnerByRequestId("REQ-23", "hod@example.com");
        verify(interviewDetailRepository).findActiveCandidatesForInternalVacancyByRequestId("REQ-23");
        verifyNoInteractions(assessmentRepository);
    }

    @Test
    void nonOwnerCannotLoadCandidateApplications() {
        RecruitmentNotificationRepository notificationRepository = mock(RecruitmentNotificationRepository.class);
        RecruitmentInterviewDetailRepository interviewDetailRepository = mock(RecruitmentInterviewDetailRepository.class);
        InternalVacancyPanelAssessmentRepository assessmentRepository = mock(InternalVacancyPanelAssessmentRepository.class);
        when(notificationRepository.findInternalVacancyForOwnerByRequestId("REQ-23", "other@example.com"))
                .thenReturn(Optional.empty());
        InternalVacancyCandidateReviewServiceImpl service = new InternalVacancyCandidateReviewServiceImpl(
                notificationRepository,
                interviewDetailRepository,
                assessmentRepository);

        assertThatThrownBy(() -> service.getSubmittedCandidatesByRequestIdForOwner(
                "REQ-23",
                "other@example.com"))
                .isInstanceOf(RecruitmentNotificationException.class)
                .hasMessageContaining("not allowed");

        verify(interviewDetailRepository, never()).findActiveCandidatesForInternalVacancyByRequestId("REQ-23");
    }
}
