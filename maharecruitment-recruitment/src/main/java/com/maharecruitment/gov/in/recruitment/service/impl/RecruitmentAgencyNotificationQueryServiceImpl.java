package com.maharecruitment.gov.in.recruitment.service.impl;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import com.maharecruitment.gov.in.recruitment.repository.projection.AgencyVacancySummary;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.maharecruitment.gov.in.master.entity.ResourceLevelExperience;
import com.maharecruitment.gov.in.master.repository.ResourceLevelExperienceRepository;
import com.maharecruitment.gov.in.master.repository.AgencyMasterRepository;
import com.maharecruitment.gov.in.recruitment.entity.AgencyNotificationTrackingEntity;
import com.maharecruitment.gov.in.recruitment.entity.AgencyNotificationTrackingStatus;
import com.maharecruitment.gov.in.recruitment.entity.RecruitmentDesignationVacancyEntity;
import com.maharecruitment.gov.in.recruitment.entity.RecruitmentNotificationEntity;
import com.maharecruitment.gov.in.recruitment.entity.RecruitmentNotificationStatus;
import com.maharecruitment.gov.in.recruitment.exception.RecruitmentNotificationException;
import com.maharecruitment.gov.in.recruitment.repository.AgencyGlobalRankRepository;
import com.maharecruitment.gov.in.recruitment.repository.AgencyNotificationTrackingRepository;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;
import com.maharecruitment.gov.in.recruitment.repository.RecruitmentDesignationVacancyRepository;
import com.maharecruitment.gov.in.recruitment.repository.RecruitmentNotificationRepository;
import com.maharecruitment.gov.in.recruitment.repository.projection.AgencyVisibleNotificationMetricsProjection;
import com.maharecruitment.gov.in.recruitment.repository.projection.AgencyVisibleNotificationProjection;
import com.maharecruitment.gov.in.recruitment.service.InternalVacancyJobDescriptionStorageService;
import com.maharecruitment.gov.in.recruitment.service.RecruitmentAgencyNotificationQueryService;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyApprovalDocumentView;
import com.maharecruitment.gov.in.recruitment.service.model.AgencyNotificationDetailView;
import com.maharecruitment.gov.in.recruitment.service.model.AgencyNotificationDetailView.DesignationVacancyView;
import com.maharecruitment.gov.in.recruitment.service.model.AgencyVisibleNotificationListMetricsView;
import com.maharecruitment.gov.in.recruitment.service.model.AgencyVisibleNotificationView;

@Service
@Transactional(readOnly = true)
public class RecruitmentAgencyNotificationQueryServiceImpl implements RecruitmentAgencyNotificationQueryService {

        private static final Set<AgencyNotificationTrackingStatus> VISIBLE_TRACKING_STATUSES = Set.of(
                        AgencyNotificationTrackingStatus.RELEASED,
                        AgencyNotificationTrackingStatus.READ,
                        AgencyNotificationTrackingStatus.RESPONDED);

        private static final Set<RecruitmentNotificationStatus> VISIBLE_NOTIFICATION_STATUSES = Set.of(
                        RecruitmentNotificationStatus.PENDING_ALLOCATION,
                        RecruitmentNotificationStatus.IN_PROGRESS);

        private final AgencyNotificationTrackingRepository trackingRepository;
        private final AgencyMasterRepository agencyRepository;
        private final RecruitmentNotificationRepository notificationRepository;
        private final ResourceLevelExperienceRepository resourceLevelExperienceRepository;
        private final EmployeeRepository employeeRepository;
        private final AgencyGlobalRankRepository agencyGlobalRankRepository;
        private final RecruitmentDesignationVacancyRepository designationVacancyRepository;
        private final InternalVacancyJobDescriptionStorageService jobDescriptionStorageService;

        public RecruitmentAgencyNotificationQueryServiceImpl(
                        AgencyNotificationTrackingRepository trackingRepository,
                        AgencyMasterRepository agencyRepository,
                        RecruitmentNotificationRepository notificationRepository,
                        ResourceLevelExperienceRepository resourceLevelExperienceRepository,
                        EmployeeRepository employeeRepository,
                        AgencyGlobalRankRepository agencyGlobalRankRepository,
                        RecruitmentDesignationVacancyRepository designationVacancyRepository,
                        InternalVacancyJobDescriptionStorageService jobDescriptionStorageService) {
                this.jobDescriptionStorageService = jobDescriptionStorageService;
                this.trackingRepository = trackingRepository;
                this.agencyRepository = agencyRepository;
                this.notificationRepository = notificationRepository;
                this.resourceLevelExperienceRepository = resourceLevelExperienceRepository;
                this.employeeRepository = employeeRepository;
                this.agencyGlobalRankRepository = agencyGlobalRankRepository;
                this.designationVacancyRepository = designationVacancyRepository;
        }

        @Override
        public Page<AgencyVisibleNotificationView> getVisibleNotifications(
                        Long agencyId,
                        String searchText,
                        Pageable pageable) {
                if (agencyId == null) {
                        throw new RecruitmentNotificationException("Agency id is required.");
                }

                if (!agencyRepository.existsById(agencyId)) {
                        throw new RecruitmentNotificationException("Agency not found for id: " + agencyId);
                }

                Page<AgencyVisibleNotificationProjection> notificationPage = trackingRepository
                                .findVisibleNotificationPageByAgency(
                                agencyId,
                                VISIBLE_TRACKING_STATUSES,
                                VISIBLE_NOTIFICATION_STATUSES,
                                buildSearchPattern(searchText),
                                pageable);

                List<Long> ids = notificationPage.stream()
                                .map(AgencyVisibleNotificationProjection::getRecruitmentNotificationId).toList();
                Set<Long> fullyFilledNotificationIds = ids.isEmpty() ? Set.of()
                                : Set.copyOf(designationVacancyRepository.findFullyFilledNotificationIds(ids));
                Set<String> categories = ids.isEmpty() ? Set.of() : agencyCategories(agencyId);
                Map<Long, List<AgencyVacancySummary>> vacancies = categories.isEmpty() ? Map.of()
                                : designationVacancyRepository.findAgencyVacancies(ids, categories).stream()
                                                .collect(Collectors.groupingBy(AgencyVacancySummary::getNotificationId));

                return notificationPage.map(projection -> toView(
                                projection,
                                vacancies.getOrDefault(projection.getRecruitmentNotificationId(), List.of()),
                                fullyFilledNotificationIds.contains(projection.getRecruitmentNotificationId())));
        }

        @Override
        public AgencyVisibleNotificationListMetricsView getVisibleNotificationMetrics(Long agencyId, String searchText) {
                if (agencyId == null) {
                        throw new RecruitmentNotificationException("Agency id is required.");
                }

                if (!agencyRepository.existsById(agencyId)) {
                        throw new RecruitmentNotificationException("Agency not found for id: " + agencyId);
                }

                AgencyVisibleNotificationMetricsProjection metrics = trackingRepository
                                .summarizeVisibleNotificationMetricsByAgency(
                                                agencyId,
                                                VISIBLE_TRACKING_STATUSES,
                                                VISIBLE_NOTIFICATION_STATUSES,
                                                buildSearchPattern(searchText));

                return AgencyVisibleNotificationListMetricsView.builder()
                                .totalNotifications(toSafeLong(metrics != null ? metrics.getTotalNotifications() : null))
                                .releasedNotifications(
                                                toSafeLong(metrics != null ? metrics.getReleasedNotifications() : null))
                                .readNotifications(toSafeLong(metrics != null ? metrics.getReadNotifications() : null))
                                .respondedNotifications(
                                                toSafeLong(metrics != null ? metrics.getRespondedNotifications() : null))
                                .build();
        }

        @Override
        public AgencyNotificationDetailView getNotificationDetail(Long recruitmentNotificationId, Long agencyId) {
                if (recruitmentNotificationId == null) {
                        throw new RecruitmentNotificationException("Recruitment notification id is required.");
                }
                if (agencyId == null) {
                        throw new RecruitmentNotificationException("Agency id is required.");
                }

                // Verify agency has access — a tracking record must exist for this agency
                AgencyNotificationTrackingEntity tracking = trackingRepository
                                .findByRecruitmentNotificationRecruitmentNotificationIdAndAgencyAgencyId(
                                                recruitmentNotificationId,
                                                agencyId)
                                .orElseThrow(() -> new RecruitmentNotificationException(
                                                "Notification not released to this agency or not found."));

                RecruitmentNotificationEntity notification = notificationRepository
                                .findWithVacanciesById(recruitmentNotificationId)
                                .orElseThrow(() -> new RecruitmentNotificationException(
                                                "Recruitment notification not found for id: "
                                                                + recruitmentNotificationId));
                if (!VISIBLE_NOTIFICATION_STATUSES.contains(notification.getStatus())) {
                        throw new RecruitmentNotificationException("Notification is no longer active for this agency.");
                }

                String projectName = notification.getVacancyTargetName();
                Long projectId = notification.getProjectMst() != null
                                ? notification.getProjectMst().getProjectId()
                                : null;

                Set<String> agencyCategories = agencyCategories(agencyId);

                List<DesignationVacancyView> vacancies = notification.getDesignationVacancies().stream()
                                .filter(v -> {
                                        String cat = v.getDesignationMst().getCategory();
                                        return cat != null && agencyCategories.contains(cat.trim().toUpperCase(Locale.ROOT));
                                })
                                .map(this::toVacancyView)
                                .toList();

                return AgencyNotificationDetailView.builder()
                                .recruitmentNotificationId(notification.getRecruitmentNotificationId())
                                .requestId(notification.getRequestId())
                                .departmentRegistrationId(notification.getDepartmentRegistrationId())
                                .departmentProjectApplicationId(notification.getDepartmentProjectApplicationId())
                                .projectId(projectId)
                                .projectName(projectName)
                                .internalNotification(notification.getInternalVacancyOpening() != null)
                                .jobDescriptionFileName(notification.getInternalVacancyOpening() != null
                                                && StringUtils.hasText(notification.getInternalVacancyOpening()
                                                                .getJobDescriptionFilePath())
                                                                                ? notification.getInternalVacancyOpening()
                                                                                                .getJobDescriptionFileName()
                                                                                : null)
                                .notificationStatus(notification.getStatus())
                                .releasedRank(tracking.getReleasedRank())
                                .notifiedAt(tracking.getNotifiedAt())
                                .trackingStatus(tracking.getStatus())
                                .designationVacancies(vacancies)
                                .build();
        }

        @Override
        public InternalVacancyApprovalDocumentView getJobDescriptionDocument(
                        Long recruitmentNotificationId,
                        Long agencyId) {
                if (recruitmentNotificationId == null || agencyId == null) {
                        throw new RecruitmentNotificationException("Job description document is unavailable.");
                }

                // The agency must have been released this notification
                trackingRepository
                                .findByRecruitmentNotificationRecruitmentNotificationIdAndAgencyAgencyId(
                                                recruitmentNotificationId,
                                                agencyId)
                                .orElseThrow(() -> new RecruitmentNotificationException(
                                                "Notification not released to this agency or not found."));

                RecruitmentNotificationEntity notification = notificationRepository
                                .findById(recruitmentNotificationId)
                                .orElseThrow(() -> new RecruitmentNotificationException(
                                                "Recruitment notification not found for id: "
                                                                + recruitmentNotificationId));
                var opening = notification.getInternalVacancyOpening();
                if (opening == null
                                || !StringUtils.hasText(opening.getJobDescriptionFilePath())
                                || !StringUtils.hasText(opening.getJobDescriptionFileName())) {
                        throw new RecruitmentNotificationException("Job description document is unavailable.");
                }

                return InternalVacancyApprovalDocumentView.builder()
                                .originalFileName(opening.getJobDescriptionFileName())
                                .contentType(opening.getJobDescriptionContentType())
                                .fileSize(opening.getJobDescriptionFileSize())
                                .resource(jobDescriptionStorageService.loadAsResource(opening.getJobDescriptionFilePath()))
                                .build();
        }

        private AgencyVisibleNotificationView toView(AgencyNotificationTrackingEntity tracking) {
                String projectName = tracking.getRecruitmentNotification().getVacancyTargetName();
                Long projectId = tracking.getRecruitmentNotification().getProjectMst() != null
                                ? tracking.getRecruitmentNotification().getProjectMst().getProjectId()
                                : null;

                return AgencyVisibleNotificationView.builder()
                                .recruitmentNotificationId(
                                                tracking.getRecruitmentNotification().getRecruitmentNotificationId())
                                .requestId(tracking.getRecruitmentNotification().getRequestId())
                                .departmentRegistrationId(
                                                tracking.getRecruitmentNotification().getDepartmentRegistrationId())
                                .departmentProjectApplicationId(
                                                tracking.getRecruitmentNotification()
                                                                .getDepartmentProjectApplicationId())
                                .projectId(projectId)
                                .projectName(projectName)
                                .releasedRank(tracking.getReleasedRank())
                                .notifiedAt(tracking.getNotifiedAt())
                                .trackingStatus(tracking.getStatus())
                                .notificationStatus(tracking.getRecruitmentNotification().getStatus())
                                .build();
        }

        private Set<String> agencyCategories(Long agencyId) {
                return agencyGlobalRankRepository.findByAgencyAgencyId(agencyId)
                                .map(rank -> rank.getMappedCategories())
                                .stream()
                                .flatMap(value -> java.util.Arrays.stream(value.split(",")))
                                .filter(StringUtils::hasText)
                                .map(value -> value.trim().toUpperCase(Locale.ROOT))
                                .collect(Collectors.toSet());
        }

        private AgencyVisibleNotificationView toView(
                        AgencyVisibleNotificationProjection projection,
                        List<AgencyVacancySummary> vacancies,
                        boolean allPostsFilled) {
                return AgencyVisibleNotificationView.builder()
                                .vacancies(vacancies)
                                .submittedApplicantCount(projection.getSubmittedApplicantCount())
                                .recruitmentNotificationId(projection.getRecruitmentNotificationId())
                                .requestId(projection.getRequestId())
                                .departmentRegistrationId(projection.getDepartmentRegistrationId())
                                .departmentProjectApplicationId(projection.getDepartmentProjectApplicationId())
                                .projectId(projection.getProjectId())
                                .projectName(projection.getProjectName())
                                .releasedRank(projection.getReleasedRank())
                                .notifiedAt(projection.getNotifiedAt())
                                .trackingStatus(projection.getTrackingStatus())
                                .notificationStatus(allPostsFilled
                                                ? RecruitmentNotificationStatus.CLOSED
                                                : projection.getNotificationStatus())
                                .build();
        }

        private DesignationVacancyView toVacancyView(RecruitmentDesignationVacancyEntity vacancy) {
                String designationName = vacancy.getDesignationMst() != null
                                ? vacancy.getDesignationMst().getDesignationName()
                                : "-";
                ResourceLevelExperience levelExperience = vacancy.getLevelCode() == null
                                ? null
                                : resourceLevelExperienceRepository
                                                .findByLevelCodeIgnoreCaseAndActiveFlagIgnoreCase(
                                                                vacancy.getLevelCode(), "Y")
                                                .orElse(null);
                long onboardedCount = vacancy.getRecruitmentDesignationVacancyId() == null
                                ? 0L
                                : employeeRepository
                                                .countByPreOnboardingInterviewDetailDesignationVacancyRecruitmentDesignationVacancyIdAndStatusIgnoreCase(
                                                                vacancy.getRecruitmentDesignationVacancyId(),
                                                                "ACTIVE");
                return DesignationVacancyView.builder()
                                .vacancyId(vacancy.getRecruitmentDesignationVacancyId())
                                .designationName(designationName)
                                .levelCode(vacancy.getLevelCode())
                                .numberOfVacancy(vacancy.getNumberOfVacancy())
                                .filledPost(onboardedCount)
                                .minExperience(levelExperience != null ? levelExperience.getMinExperience() : null)
                                .maxExperience(levelExperience != null ? levelExperience.getMaxExperience() : null)
                                .jobDescription(vacancy.getJobDescription())
                                .build();
        }

        private long toSafeLong(Long value) {
                return value == null ? 0L : value;
        }

        private String buildSearchPattern(String value) {
                if (!StringUtils.hasText(value)) {
                        return null;
                }
                return "%" + value.trim().toUpperCase(Locale.ROOT) + "%";
        }
}
