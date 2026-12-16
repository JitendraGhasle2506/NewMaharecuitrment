package com.maharecruitment.gov.in.web.controller.agency;

import java.security.Principal;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.recruitment.exception.RecruitmentNotificationException;
import com.maharecruitment.gov.in.recruitment.service.model.AgencyShortlistedCandidateProjectView;
import com.maharecruitment.gov.in.recruitment.service.model.AgencyShortlistedCandidateView;
import com.maharecruitment.gov.in.web.dto.agency.AgencyInterviewScheduleForm;
import com.maharecruitment.gov.in.web.dto.agency.AgencyInterviewTimeSlot;
import com.maharecruitment.gov.in.web.service.agency.AgencyRecruitmentNotificationPageService;

@Controller
@RequestMapping("/agency/shortlisted-candidates")
public class AgencyShortlistedCandidatePageController {

    private final AgencyRecruitmentNotificationPageService pageService;

    public AgencyShortlistedCandidatePageController(AgencyRecruitmentNotificationPageService pageService) {
        this.pageService = pageService;
    }

    @ModelAttribute("interviewTimeSlots")
    public AgencyInterviewTimeSlot[] interviewTimeSlots() {
        return AgencyInterviewTimeSlot.values();
    }

    @GetMapping
    public String shortlistedCandidateProjects(
            @RequestParam(name = "open", required = false) Long openRecruitmentNotificationId,
            @RequestParam(name = "vacancyId", required = false) Long vacancyId,
            @RequestParam(name = "scheduled", required = false) Boolean scheduled,
            @RequestParam(name = "levelTwo", defaultValue = "false") boolean levelTwo,
            @RequestParam(name = "stage", defaultValue = "ALL") String stage,
            @RequestParam(name = "search", required = false) String search,
            @PageableDefault(size = 10) Pageable pageable,
            Principal principal,
            Model model) {
        String actorEmail = resolveActorEmail(principal);
        List<AgencyShortlistedCandidateProjectView> shortlistedProjects = pageService
                .getShortlistedCandidateProjects(actorEmail);
        
        var selected = openRecruitmentNotificationId == null ? null : shortlistedProjects.stream()
                .filter(project -> project.getNotificationIds().contains(openRecruitmentNotificationId))
                .findFirst().orElse(null);
        if (levelTwo) {
            stage = "L2";
        } else if (scheduled != null) {
            stage = scheduled ? "SCHEDULED" : "SHORTLISTED";
        } else if (!List.of("SELECTED", "REJECTED", "IN_PROCESS", "L2_SCHEDULED").contains(stage)) {
            stage = "ALL";
        }
        model.addAttribute("stage", stage);
        boolean l2Scheduled = "L2_SCHEDULED".equals(stage);
        boolean filterL2 = levelTwo || l2Scheduled;
        List<Long> levelTwoIds = List.of();
        if (selected != null) {
            levelTwoIds = filterL2 ? selected.levelTwoIds(l2Scheduled)
                    : List.copyOf(selected.getLevelTwoCandidates().keySet());
        }
        Page<AgencyShortlistedCandidateView> candidatePage = selected == null ? Page.empty()
                : pageService.getShortlistedCandidates(actorEmail, selected.getNotificationIds(), vacancyId,
                        filterL2 ? "L2" : stage, levelTwoIds, search, pageable);
        model.addAttribute("levelTwo", levelTwo);
        model.addAttribute("vacancyId", vacancyId);
        model.addAttribute("scheduled", scheduled);

        model.addAttribute("shortlistedProjects", shortlistedProjects);
        model.addAttribute("expandedShortlistedCandidates", candidatePage.getContent());
        model.addAttribute("candidatePage", candidatePage);
        model.addAttribute("selectedProject", selected);
        model.addAttribute("searchTerm", search != null ? search : "");
        return "agency/shortlisted-candidate-project-list";
    }

    @GetMapping("/{recruitmentNotificationId}")
    public String shortlistedCandidatesByProject(
            @PathVariable Long recruitmentNotificationId) {
        return "redirect:/agency/shortlisted-candidates?open=" + recruitmentNotificationId;
    }

    @PostMapping("/{recruitmentNotificationId}/candidates/{recruitmentInterviewDetailId}/schedule-interview")
    public String scheduleInterview(
            @PathVariable Long recruitmentNotificationId,
            @PathVariable Long recruitmentInterviewDetailId,
            @ModelAttribute AgencyInterviewScheduleForm interviewScheduleForm,
            Principal principal,
            RedirectAttributes redirectAttributes) {
        String actorEmail = resolveActorEmail(principal);

        try {
            pageService.scheduleInterview(
                    actorEmail,
                    recruitmentNotificationId,
                    recruitmentInterviewDetailId,
                    interviewScheduleForm);
            redirectAttributes.addFlashAttribute("successMessage", "Interview details saved successfully.");
        } catch (RecruitmentNotificationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }

        return "redirect:/agency/shortlisted-candidates?open=" + recruitmentNotificationId;
    }

    private String resolveActorEmail(Principal principal) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            throw new RecruitmentNotificationException("Authenticated user is required.");
        }
        return principal.getName().trim();
    }
}
