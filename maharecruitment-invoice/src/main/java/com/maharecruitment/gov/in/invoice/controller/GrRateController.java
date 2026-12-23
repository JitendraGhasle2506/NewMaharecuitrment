package com.maharecruitment.gov.in.invoice.controller;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.invoice.service.GrRateService;

@Controller
@RequestMapping("/admin/gr-rates")
public class GrRateController {
    private final GrRateService rates;

    public GrRateController(GrRateService rates) {
        this.rates = rates;
    }

    @GetMapping
    public String show(Model model) {
        var schedule = rates.schedule();
        model.addAttribute("config", schedule.config());
        model.addAttribute("rows", rates.rows(schedule));
        model.addAttribute("modes", Arrays.stream(RoundingMode.values())
                .filter(mode -> mode != RoundingMode.UNNECESSARY).toList());
        return "invoice/gr-rates";
    }

    @PostMapping
    public String save(@RequestParam BigDecimal salary, @RequestParam BigDecimal agency,
            @RequestParam BigDecimal mahaIt, @RequestParam BigDecimal gst, @RequestParam int scale,
            @RequestParam RoundingMode mode, RedirectAttributes flash) {
        try {
            rates.save(new GrRateService.Config(salary, agency, mahaIt, gst, scale, mode));
            flash.addFlashAttribute("success", "GR settings saved for new invoices.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/gr-rates";
    }

    @PostMapping("/approval")
    public String approval(@RequestParam long id, @RequestParam(required = false) BigDecimal amount,
            @RequestParam(defaultValue = "false") boolean override, RedirectAttributes flash) {
        try {
            rates.approve(id, amount, override);
            flash.addFlashAttribute("success", amount == null ? "Approved rate removed." : "Approved rate saved.");
        } catch (IllegalArgumentException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/gr-rates#rate-" + id;
    }
}
