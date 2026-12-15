package com.maharecruitment.gov.in.recruitment.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.util.StringUtils;

import com.maharecruitment.gov.in.auth.entity.User;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;
import com.maharecruitment.gov.in.recruitment.entity.InternalVacancyOpeningEntity;
import com.maharecruitment.gov.in.recruitment.entity.InternalVacancyPanelAssessmentEntity;

record PanelFeedback(int remaining, BigDecimal average) {
    static PanelFeedback summarize(Set<String> assigned, Map<String, InternalVacancyPanelAssessmentEntity> feedback) {
        var scores = feedback.values().stream().map(InternalVacancyPanelAssessmentEntity::getTotalScore)
                .filter(java.util.Objects::nonNull).toList();
        BigDecimal average = scores.isEmpty() ? BigDecimal.ZERO : scores.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(scores.size()), 2, RoundingMode.HALF_UP);
        int remaining = (int) assigned.stream().filter(key -> !feedback.containsKey(key)).count();
        return new PanelFeedback(remaining, average);
    }

    static Set<String> assignedAuthorities(InternalVacancyOpeningEntity opening) {
        if (opening == null) return Set.of();
        Set<String> assigned = new HashSet<>();
        opening.getInterviewAuthorities().forEach(a -> assigned.add(authorityKey(a.getUser(), null)));
        opening.getInterviewEmployees().forEach(a -> assigned.add(authorityKey(null, a.getEmployee())));
        assigned.remove(null);
        return assigned;
    }

    private static String authorityKey(User user, EmployeeEntity employee) {
        User account = user != null || employee == null ? user : employee.getUser();
        if (account != null && StringUtils.hasText(account.getEmail())) {
            return account.getEmail().trim().toLowerCase(Locale.ROOT);
        }
        if (account != null && account.getId() != null) {
            return "user:" + account.getId();
        }
        if (employee == null) {
            return null;
        }
        return StringUtils.hasText(employee.getEmail()) ? employee.getEmail().trim().toLowerCase(Locale.ROOT)
                : "employee:" + employee.getEmployeeId();
    }

    static Map<Long, Map<String, InternalVacancyPanelAssessmentEntity>> byCandidate(
            List<InternalVacancyPanelAssessmentEntity> submissions) {
        Map<Long, Map<String, InternalVacancyPanelAssessmentEntity>> feedback = new LinkedHashMap<>();
        for (var assessment : submissions) {
            String key = authorityKey(assessment.getAssessorUser(), assessment.getAssessorEmployee());
            if (key == null) {
                key = "assessment:" + assessment.getInternalVacancyPanelAssessmentId();
            }
            // Newest record first, so an updated submission only counts once.
            feedback.computeIfAbsent(assessment.getInterviewDetail().getRecruitmentInterviewDetailId(),
                    id -> new LinkedHashMap<>()).putIfAbsent(key, assessment);
        }
        return feedback;
    }
}
