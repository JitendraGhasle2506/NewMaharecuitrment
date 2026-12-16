package com.maharecruitment.gov.in.web.controller.agency;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.maharecruitment.gov.in.recruitment.service.RecruitmentAgencyCandidateService;
import com.maharecruitment.gov.in.web.service.agency.AgencyAccessService;

@Controller
public class AgencyPreOnboardingListController {
    private final AgencyAccessService accessService;
    private final RecruitmentAgencyCandidateService candidateService;

    public AgencyPreOnboardingListController(AgencyAccessService accessService,
            RecruitmentAgencyCandidateService candidateService) {
        this.accessService = accessService;
        this.candidateService = candidateService;
    }

    @GetMapping("/agency/onboarding/pre")
    public String list(Principal principal, Model model) {
        var agency = accessService.requireActiveAgencyContext(principal.getName());
        model.addAttribute("candidates", candidateService.getSelectedCandidates(agency.agencyId()));
        return "agency/pre-onboarding-list";
    }
}
