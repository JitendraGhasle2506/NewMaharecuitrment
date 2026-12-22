package com.maharecruitment.gov.in.invoice.proforma;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.invoice.service.InvoiceGstService;

import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
@RequestMapping("/auditor/gst-master")
public class InvoiceGstMasterController {
    private final ProformaActorResolver actors;
    private final InvoiceGstService gst;

    @GetMapping
    public String show(Authentication authentication, Model model,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate edit) {
        actors.requireLevelOne(authentication);
        var savedRates = gst.savedRates();
        model.addAttribute("savedRates", savedRates);
        var selected = savedRates.stream().filter(row -> row.start().equals(edit)).findFirst();
        model.addAttribute("editing", selected.isPresent());
        if (selected.isPresent()) {
            model.addAttribute("gstRate", selected.get().total());
            model.addAttribute("effectiveFrom", selected.get().start());
        } else {
            model.addAttribute("gstRate", gst.currentRate().stripTrailingZeros().toPlainString());
        }
        if (!model.containsAttribute("effectiveFrom")) {
            model.addAttribute("effectiveFrom", gst.today());
        }
        return "invoice/gst-master";
    }

    @PostMapping
    public String save(Authentication authentication, @RequestParam String rate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate effectiveFrom,
            RedirectAttributes redirect) {
        actors.requireLevelOne(authentication);
        try {
            gst.updateRate(new BigDecimal(rate.trim()), effectiveFrom);
            redirect.addFlashAttribute("successMessage", "GST rate saved with effective start date " + effectiveFrom + ".");
        } catch (NumberFormatException ex) {
            redirect.addFlashAttribute("errorMessage",
                    "Enter a GST rate from 0 to 100 with up to three decimal places.");
            redirect.addFlashAttribute("effectiveFrom", effectiveFrom);
        } catch (IllegalArgumentException ex) {
            redirect.addFlashAttribute("errorMessage", ex.getMessage());
            redirect.addFlashAttribute("effectiveFrom", effectiveFrom);
        }
        return "redirect:/auditor/gst-master";
    }
}
