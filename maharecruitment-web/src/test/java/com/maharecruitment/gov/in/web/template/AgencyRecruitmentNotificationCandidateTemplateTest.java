package com.maharecruitment.gov.in.web.template;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class AgencyRecruitmentNotificationCandidateTemplateTest {

    @Test
    void listShowsVacanciesAndLinksProjectsWithoutDisplayingRequestIds() throws IOException {
        String template = new ClassPathResource("templates/agency/recruitment-notification-list.html")
                .getContentAsString(StandardCharsets.UTF_8);

        assertThat(template)
                .containsSubsequence("data-label=\"Project\"", "item.recruitmentNotificationId", "item.projectName",
                        "data-label=\"Designation\"", "v.designationName",
                        "data-label=\"Level\"", "v.levelName",
                        "data-label=\"Vacancies\"", "v.numberOfVacancy",
                        "data-label=\"Submitted\"", "v.submittedApplicantCount",
                        "data-label=\"Rejected\"", "v.rejectedCount",
                        "data-label=\"In Process\"", "v.inProcessCount")
                .doesNotContain("item.requestId");
    }

    @Test
    void candidateFormCollectsCtcAndConditionalResignationDetails() throws IOException {
        String template = new ClassPathResource("templates/agency/recruitment-notification-detail.html")
                .getContentAsString(StandardCharsets.UTF_8);
        String script = new ClassPathResource("static/js/agency-notification-candidates.js")
                .getContentAsString(StandardCharsets.UTF_8);

        assertThat(template)
                .contains("Current CTC (₹)")
                .contains("].currentCtc}")
                .contains("].resigned}")
                .contains("].lastWorkingDay}")
                .contains("class=\"form-control last-working-day-input\"")
                .contains("th:disabled=\"${candidateRow.resigned != true}\"")
                .contains("Min Exp: ")
                .contains("+ yrs")
                .contains("sweetalert2/sweetalert2.min.css")
                .contains("sweetalert2/sweetalert2.all.min.js")
                .contains("pageSuccessMessage")
                .contains("pageErrorMessage")
                .contains("agency-notification-candidates.js(v=7)")
                .contains("name=\"interviewTimeSlot\" required")
                .contains("Select Time Slot")
                .contains("th:each=\"timeSlot : ${interviewTimeSlots}\"")
                .contains("th:value=\"${timeSlot.displayValue}\"")
                .doesNotContain("placeholder=\"Time slot")
                .doesNotContain("data-max-exp");
        assertThat(script)
                .contains("name=\"candidates[' + index + '].currentCtc\"")
                .contains("name=\"candidates[' + index + '].resigned\"")
                .contains("name=\"candidates[' + index + '].lastWorkingDay\"")
                .contains("lastWorkingDayInput.required = resigned")
                .contains("lastWorkingDayInput.disabled = !resigned")
                .contains("Minimum total experience: ")
                .contains("Candidates with higher experience are allowed.")
                .contains("window.Swal.fire")
                .contains("showValidationAlert(\"Please select designation.\")")
                .doesNotContain("window.alert(")
                .doesNotContain("must not exceed")
                .doesNotContain("data-max-exp");
    }
}
