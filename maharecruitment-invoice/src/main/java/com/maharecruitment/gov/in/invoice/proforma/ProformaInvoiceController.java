package com.maharecruitment.gov.in.invoice.proforma;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceBillingDetails;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceGenerationFilter;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceView;
import com.maharecruitment.gov.in.invoice.exception.TaxInvoiceException;
import com.maharecruitment.gov.in.invoice.service.DepartmentTaxInvoiceGenerationService;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

/** Auditor screens to generate, review, approve and correct proforma invoices (PI). */
@Controller
@RequestMapping("/invoice/proforma")
public class ProformaInvoiceController {

    private static final String DRAFT_KEY = ProformaInvoiceController.class.getName() + ".draft";
    private static final String BASE = "/invoice/proforma";
    private static final String GENERATE_VIEW = "invoice/tax-invoice-generation";
    private static final String DOCUMENT_VIEW = "invoice/employee-tax-invoice-preview";
    private static final String LIST_VIEW = "invoice/proforma-list";
    private static final int MAX_SETTINGS_LEVEL = 3;
    private static final String SETTINGS_VIEW = "invoice/proforma-settings";

    private final DepartmentTaxInvoiceGenerationService generationService;
    private final ProformaInvoiceService proformaService;
    private final ProformaActorResolver actorResolver;
    private final ProformaLevelStageService levelService;

    public ProformaInvoiceController(DepartmentTaxInvoiceGenerationService generationService,
            ProformaInvoiceService proformaService, ProformaActorResolver actorResolver,
            ProformaLevelStageService levelService) {
        this.generationService = generationService;
        this.proformaService = proformaService;
        this.actorResolver = actorResolver;
        this.levelService = levelService;
    }

    // ---- list -------------------------------------------------------------------------------------------

    private static final List<Integer> PAGE_SIZES = List.of(10, 25, 50, 100);

    @GetMapping
    public String list(@RequestParam(required = false) ProformaStatus status,
            @RequestParam(required = false) String month, @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate, @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size,
            Authentication authentication, Model model, jakarta.servlet.http.HttpServletRequest request) {
        ProformaActor actor = actor(authentication);
        ProformaStatus awaiting = actor.canApprove() ? ProformaStatus.PENDING_APPROVAL
                : actor.canReview() ? ProformaStatus.PENDING_REVIEW : null;
        if (status == null && request.getParameter("status") == null && awaiting != null) {
            status = awaiting;
        }
        ProformaInvoiceFilter filter = filter(status, month, fromDate, toDate, search);
        int pageSize = PAGE_SIZES.contains(size) ? size : 25;
        org.springframework.data.domain.Page<ProformaInvoiceListItem> result = proformaService.list(actor, filter,
                org.springframework.data.domain.PageRequest.of(Math.max(page, 0), pageSize));
        if (result.getTotalPages() > 0 && result.getNumber() >= result.getTotalPages()) {
            result = proformaService.list(actor, filter,
                    org.springframework.data.domain.PageRequest.of(result.getTotalPages() - 1, pageSize));
        }
        model.addAttribute("actor", actor);
        model.addAttribute("awaiting", awaiting);
        model.addAttribute("awaitingCount", awaiting == null ? 0L : proformaService.list(actor,
                filter(awaiting, month, fromDate, toDate, search), org.springframework.data.domain.PageRequest.of(0, 1))
                .getTotalElements());
        model.addAttribute("status", status);
        model.addAttribute("statuses", List.of(ProformaStatus.PENDING_REVIEW, ProformaStatus.PENDING_APPROVAL,
                ProformaStatus.RETURNED, ProformaStatus.APPROVED));
        model.addAttribute("proformas", result.getContent());
        model.addAttribute("page", result);
        model.addAttribute("month", blankToNull(month));
        // Show the effective date range even when opened from a month-specific link.
        model.addAttribute("fromDate", filter.fromDate());
        model.addAttribute("toDate", filter.toDate());
        model.addAttribute("search", filter.search());
        model.addAttribute("size", pageSize);
        model.addAttribute("pageSizes", PAGE_SIZES);
        model.addAttribute("stages", levelService.stages());
        return LIST_VIEW;
    }

    /** Downloads every proforma invoice matching the same filters as the list, as a spreadsheet-friendly CSV. */
    @GetMapping("/export")
    public org.springframework.http.ResponseEntity<byte[]> export(
            @RequestParam(required = false) ProformaStatus status, @RequestParam(required = false) String month,
            @RequestParam(required = false) String fromDate, @RequestParam(required = false) String toDate,
            @RequestParam(required = false) String search, Authentication authentication) {
        ProformaActor actor = actor(authentication);
        List<ProformaInvoiceListItem> rows = proformaService.export(actor,
                filter(status, month, fromDate, toDate, search));
        byte[] body = ProformaCsvWriter.write(rows);
        return org.springframework.http.ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"proforma-invoices-" + LocalDate.now() + ".csv\"")
                .contentType(org.springframework.http.MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .contentLength(body.length).body(body);
    }

    private static ProformaInvoiceFilter filter(ProformaStatus status, String month, String fromDate, String toDate,
            String search) {
        return ProformaInvoiceFilter.of(status, parseMonth(month), parseDate(fromDate), parseDate(toDate), search);
    }

    private static java.time.YearMonth parseMonth(String value) {
        try {
            return blankToNull(value) == null ? null : java.time.YearMonth.parse(value.trim());
        } catch (java.time.format.DateTimeParseException ex) {
            return null;
        }
    }

    private static LocalDate parseDate(String value) {
        try {
            return blankToNull(value) == null ? null : LocalDate.parse(value.trim());
        } catch (java.time.format.DateTimeParseException ex) {
            return null;
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    // ---- level settings (Level 1 only) ------------------------------------------------------------------

    @GetMapping("/settings")
    public String settings(Authentication authentication, Model model) {
        requireConfigurer(authentication);
        return settingsPage(model, levelService.settings());
    }

    @PostMapping("/settings")
    public String saveSettings(@RequestParam Map<String, String> params, Authentication authentication,
            Model model, RedirectAttributes redirectAttributes) {
        ProformaActor actor = requireConfigurer(authentication);
        Map<Integer, LevelSetting> requested = new LinkedHashMap<>(levelService.settings());
        for (int level = 1; level <= MAX_SETTINGS_LEVEL; level++) {
            String value = params.get("stage_" + level);
            ProformaStage stage;
            try {
                stage = value == null ? null : ProformaStage.valueOf(value);
            } catch (IllegalArgumentException ex) {
                stage = null;
            }
            requested.put(level, new LevelSetting(stage, params.containsKey("tax_" + level)));
        }
        Map<Long, Integer> userLevels = new LinkedHashMap<>();
        params.forEach((key, value) -> {
            if (key.startsWith("user_") && value != null && !value.isBlank()) {
                try {
                    userLevels.put(Long.parseLong(key.substring(5)), Integer.parseInt(value.trim()));
                } catch (NumberFormatException ex) {
                    userLevels.put(-1L, -1);
                }
            }
        });
        try {
            levelService.update(requested, actor);
            levelService.assignUserLevels(userLevels, actor);
            redirectAttributes.addFlashAttribute("successMessage", "Level settings saved. They apply immediately.");
            return "redirect:" + BASE + "/settings";
        } catch (TaxInvoiceException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            Map<Integer, LevelSetting> shown = new LinkedHashMap<>(levelService.settings());
            requested.forEach((level, setting) -> {
                if (setting.stage() != null) {
                    shown.put(level, setting);
                }
            });
            return settingsPage(model, shown);
        }
    }

    private String settingsPage(Model model, Map<Integer, LevelSetting> settings) {
        Map<Integer, LevelSetting> visible = new LinkedHashMap<>(settings);
        visible.keySet().removeIf(level -> level > MAX_SETTINGS_LEVEL);
        model.addAttribute("settings", visible);
        model.addAttribute("stageOptions", ProformaStage.values());
        model.addAttribute("settingsLevel", ProformaActor.SETTINGS_LEVEL);
        model.addAttribute("auditors", levelService.auditorUsers());
        model.addAttribute("levels", visible.keySet());
        return SETTINGS_VIEW;
    }

    private ProformaActor requireConfigurer(Authentication authentication) {
        ProformaActor actor = actor(authentication);
        if (!actor.canConfigure()) {
            throw new AccessDeniedException("Only the Level 1 Finance user can change the level settings.");
        }
        return actor;
    }

    // ---- generate ---------------------------------------------------------------------------------------

    @GetMapping("/generate")
    public String generateForm(Authentication authentication, Model model) {
        requireGenerator(authentication);
        TaxInvoiceGenerationFilter filter = new TaxInvoiceGenerationFilter();
        LocalDate today = LocalDate.now();
        filter.setStartDate(today.withDayOfMonth(1));
        filter.setEndDate(today);
        return selectionPage(model, filter);
    }

    @PostMapping("/generate/load")
    public String load(@ModelAttribute("invoiceFilter") TaxInvoiceGenerationFilter filter, BindingResult bindingResult,
            Authentication authentication, HttpSession session, Model model) {
        requireGenerator(authentication);
        session.removeAttribute(DRAFT_KEY);
        try {
            if (bindingResult.hasErrors()) {
                throw new IllegalArgumentException("Enter a valid department, project and billing dates.");
            }
            model.addAttribute("employees", generationService.loadProjectEmployees(filter));
            model.addAttribute("employeesLoaded", true);
            Draft draft = new Draft(UUID.randomUUID().toString(), Selection.from(filter), null);
            session.setAttribute(DRAFT_KEY, draft);
            model.addAttribute("loadToken", draft.token());
        } catch (RuntimeException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
        }
        return selectionPage(model, filter);
    }

    @PostMapping("/generate/preview")
    public String preview(@ModelAttribute("invoiceFilter") TaxInvoiceGenerationFilter filter, BindingResult bindingResult,
            @RequestParam(required = false) String loadToken, Authentication authentication, HttpSession session,
            Model model) {
        requireGenerator(authentication);
        try {
            Draft draft = (Draft) session.getAttribute(DRAFT_KEY);
            if (bindingResult.hasErrors() || draft == null || !Objects.equals(loadToken, draft.token())
                    || !draft.selection().equals(Selection.from(filter))) {
                throw new IllegalArgumentException(
                        "The selection has changed or expired. Load employees again before Preview.");
            }
            TaxInvoiceView invoice = generationService.buildProformaInvoice(filter);
            session.setAttribute(DRAFT_KEY, new Draft(draft.token(), draft.selection(), invoice));
            model.addAttribute("billingDetails", TaxInvoiceBillingDetails.from(invoice));
            return generationDocument(invoice, draft.token(), model);
        } catch (RuntimeException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
        }
        return selectionPage(model, filter);
    }

    @PostMapping("/generate/submit")
    public String submit(@Valid @ModelAttribute("billingDetails") TaxInvoiceBillingDetails details,
            BindingResult bindingResult, @RequestParam(required = false) String loadToken,
            Authentication authentication, HttpSession session, Model model, RedirectAttributes redirectAttributes) {
        ProformaActor actor = requireGenerator(authentication);
        Draft draft = (Draft) session.getAttribute(DRAFT_KEY);
        if (draft == null || draft.invoice() == null || !Objects.equals(loadToken, draft.token())) {
            model.addAttribute("errorMessage", "Load employees and preview the invoice before generating it.");
            return selectionPage(model, new TaxInvoiceGenerationFilter());
        }
        if (bindingResult.hasErrors()) {
            return generationDocument(draft.invoice(), draft.token(), model);
        }
        try {
            long id = proformaService.create(draft.token(), draft.selection().toFilter(), draft.invoice(), details,
                    actor);
            session.removeAttribute(DRAFT_KEY);
            redirectAttributes.addFlashAttribute("successMessage",
                    "Proforma invoice generated and sent for review.");
            return "redirect:" + BASE + "/" + id;
        } catch (TaxInvoiceException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            return generationDocument(draft.invoice(), draft.token(), model);
        }
    }

    // ---- view and workflow ------------------------------------------------------------------------------

    @GetMapping("/{id}")
    public String view(@PathVariable long id, Authentication authentication, Model model,
            RedirectAttributes redirectAttributes) {
        ProformaActor actor = actor(authentication);
        try {
            ProformaInvoiceRecord record = proformaService.get(id);
            if (!proformaService.canView(actor, record)) {
                throw new AccessDeniedException("You can open your own proformas and approved proformas.");
            }
            TaxInvoiceView invoice = proformaService.getInvoice(id);
            boolean canResubmit = record.status() == ProformaStatus.RETURNED && actor.canGenerate()
                    && actor.loginId().equalsIgnoreCase(record.generatedBy());
            documentAttributes(model, invoice, record.piNumber());
            model.addAttribute("proforma", record);
            model.addAttribute("history", proformaService.history(id));
            model.addAttribute("canForward", actor.canReview() && record.status() == ProformaStatus.PENDING_REVIEW);
            model.addAttribute("canApprove", actor.canApprove() && record.status() == ProformaStatus.PENDING_APPROVAL);
            model.addAttribute("canReturn",
                    (actor.canReview() && record.status() == ProformaStatus.PENDING_REVIEW)
                            || (actor.canApprove() && record.status() == ProformaStatus.PENDING_APPROVAL));
            model.addAttribute("canResubmit", canResubmit);
            boolean owner = actor.loginId().equalsIgnoreCase(record.generatedBy());
            model.addAttribute("canGenerateTaxInvoice",
                    owner && actor.canGenerateTaxInvoice() && record.status() == ProformaStatus.APPROVED
                            && !record.hasActiveTaxInvoice());
            model.addAttribute("taxInvoiceUrl", !record.hasActiveTaxInvoice() || (actor.canGenerate() && !owner) ? null
                    : "/invoice/tax-invoices/generate/invoices/" + record.taxInvoiceId());
            if (canResubmit) {
                model.addAttribute("billingDetails", TaxInvoiceBillingDetails.from(invoice));
                model.addAttribute("employeeBillingPreview", true);
                model.addAttribute("billingAction", BASE + "/" + id + "/resubmit");
                model.addAttribute("submitLabel", "Resubmit for review");
                model.addAttribute("previewTitle", "Correct and resubmit");
                model.addAttribute("previewText", "Update the billing details in the invoice below, add a note if "
                        + "needed, then resubmit it for review.");
                model.addAttribute("showChangeSelection", false);
            }
            return DOCUMENT_VIEW;
        } catch (TaxInvoiceException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:" + BASE;
        }
    }

    /** Downloads the proforma invoice as a PDF; the same people who may open it may download it. */
    @GetMapping("/{id}/pdf")
    public org.springframework.http.ResponseEntity<byte[]> pdf(@PathVariable long id,
            Authentication authentication) {
        ProformaActor actor = actor(authentication);
        ProformaInvoiceRecord record = proformaService.get(id);
        if (!proformaService.canView(actor, record)) {
            throw new AccessDeniedException("You can open your own proformas and approved proformas.");
        }
        byte[] body = ProformaPdfWriter.write(proformaService.getInvoice(id), record.piNumber());
        return org.springframework.http.ResponseEntity.ok()
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + record.piNumber().replaceAll("[^A-Za-z0-9._-]", "_") + ".pdf\"")
                .contentType(org.springframework.http.MediaType.APPLICATION_PDF).contentLength(body.length)
                .body(body);
    }

    @PostMapping("/{id}/tax-invoice")
    public String generateTaxInvoice(@PathVariable long id, Authentication authentication,
            RedirectAttributes redirectAttributes) {
        ProformaActor actor = actor(authentication);
        try {
            long taxInvoiceId = proformaService.generateTaxInvoice(id, actor);
            redirectAttributes.addFlashAttribute("successMessage", "Tax invoice generated from the proforma invoice.");
            return "redirect:/invoice/tax-invoices/generate/invoices/" + taxInvoiceId;
        } catch (TaxInvoiceException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:" + BASE + "/" + id;
        }
    }

    @PostMapping("/{id}/forward")
    public String forward(@PathVariable long id, @RequestParam(required = false) String remark,
            Authentication authentication, RedirectAttributes redirectAttributes) {
        ProformaActor actor = actor(authentication);
        return act(id, redirectAttributes, "Proforma invoice forwarded for approval.",
                () -> proformaService.forward(id, actor, remark));
    }

    @PostMapping("/{id}/approve")
    public String approve(@PathVariable long id, @RequestParam(required = false) String remark,
            Authentication authentication, RedirectAttributes redirectAttributes) {
        ProformaActor actor = actor(authentication);
        return act(id, redirectAttributes, "Proforma invoice approved.",
                () -> proformaService.approve(id, actor, remark));
    }

    @PostMapping("/{id}/return")
    public String returnToGenerator(@PathVariable long id, @RequestParam(required = false) String remark,
            Authentication authentication, RedirectAttributes redirectAttributes) {
        ProformaActor actor = actor(authentication);
        return act(id, redirectAttributes, "Proforma invoice returned to the generator with your remark.",
                () -> proformaService.returnToGenerator(id, actor, remark));
    }

    @PostMapping("/{id}/resubmit")
    public String resubmit(@PathVariable long id, @Valid @ModelAttribute("billingDetails") TaxInvoiceBillingDetails details,
            BindingResult bindingResult, @RequestParam(required = false) String remark,
            Authentication authentication, RedirectAttributes redirectAttributes) {
        ProformaActor actor = actor(authentication);
        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage",
                    bindingResult.getAllErrors().getFirst().getDefaultMessage());
            return "redirect:" + BASE + "/" + id;
        }
        return act(id, redirectAttributes, "Proforma invoice corrected and sent for review again.",
                () -> proformaService.resubmit(id, details, actor, remark));
    }

    private String act(long id, RedirectAttributes redirectAttributes, String success, Runnable action) {
        try {
            action.run();
            redirectAttributes.addFlashAttribute("successMessage", success);
        } catch (TaxInvoiceException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:" + BASE + "/" + id;
    }

    // ---- helpers ----------------------------------------------------------------------------------------

    private String selectionPage(Model model, TaxInvoiceGenerationFilter filter) {
        Long departmentId = filter.getDepartmentId();
        model.addAttribute("invoiceFilter", filter);
        model.addAttribute("departments", generationService.getDepartmentOptions());
        model.addAttribute("subDepartments", departmentId == null ? List.of()
                : generationService.getSubDepartmentOptions(departmentId));
        model.addAttribute("projects", departmentId == null ? List.of()
                : generationService.getProjectOptions(departmentId, filter.getSubDepartmentId()));
        model.addAttribute("activeMenu", "Proforma Invoices");
        model.addAttribute("pageTitle", "Generate Proforma Invoice");
        model.addAttribute("pageSubtitle", "Department, project and employee selection for a proforma invoice (PI).");
        model.addAttribute("loadAction", BASE + "/generate/load");
        model.addAttribute("previewAction", BASE + "/generate/preview");
        model.addAttribute("previewLabel", "Preview Proforma Invoice");
        model.addAttribute("listUrl", BASE);
        model.addAttribute("listLabel", "Proforma Invoices");
        model.addAttribute("selectionNote", "Select a department and project, then Load employees and Preview "
                + "Proforma Invoice. Enter billing details in the preview before sending it for review.");
        return GENERATE_VIEW;
    }

    private String generationDocument(TaxInvoiceView invoice, String loadToken, Model model) {
        documentAttributes(model, invoice, null);
        model.addAttribute("loadToken", loadToken);
        model.addAttribute("employeeBillingPreview", true);
        model.addAttribute("billingAction", BASE + "/generate/submit");
        model.addAttribute("submitLabel", "Generate and send for review");
        model.addAttribute("previewTitle", "Preview Proforma Invoice");
        model.addAttribute("changeSelectionUrl", BASE + "/generate");
        return DOCUMENT_VIEW;
    }

    private void documentAttributes(Model model, TaxInvoiceView invoice, String piNumber) {
        invoice.setDocumentTitle("PROFORMA INVOICE");
        model.addAttribute("invoice", invoice);
        model.addAttribute("employeeInvoiceDocument", true);
        model.addAttribute("docTitle", "PROFORMA INVOICE");
        model.addAttribute("docNoLabel", "PI No.");
        model.addAttribute("docNumber", piNumber != null ? piNumber : "Assigned when submitted");
        model.addAttribute("backUrl", BASE);
        model.addAttribute("backLabel", "Back to Proforma Invoices");
        model.addAttribute("activeMenu", "Proforma Invoices");
    }

    private ProformaActor requireGenerator(Authentication authentication) {
        ProformaActor actor = actor(authentication);
        if (!actor.canGenerate()) {
            throw new AccessDeniedException("Only Finance users at a generator level can generate proforma invoices.");
        }
        return actor;
    }

    private ProformaActor actor(Authentication authentication) {
        return actorResolver.resolve(authentication);
    }

    private record Selection(Long departmentId, Long subDepartmentId, Long projectId, LocalDate startDate,
            LocalDate endDate) {
        static Selection from(TaxInvoiceGenerationFilter filter) {
            return new Selection(filter.getDepartmentId(), filter.getSubDepartmentId(), filter.getProjectId(),
                    filter.getStartDate(), filter.getEndDate());
        }

        TaxInvoiceGenerationFilter toFilter() {
            TaxInvoiceGenerationFilter filter = new TaxInvoiceGenerationFilter();
            filter.setDepartmentId(departmentId);
            filter.setSubDepartmentId(subDepartmentId);
            filter.setProjectId(projectId);
            filter.setStartDate(startDate);
            filter.setEndDate(endDate);
            return filter;
        }
    }

    private record Draft(String token, Selection selection, TaxInvoiceView invoice) {
    }
}
