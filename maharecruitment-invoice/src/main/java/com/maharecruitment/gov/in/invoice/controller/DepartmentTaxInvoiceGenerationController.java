package com.maharecruitment.gov.in.invoice.controller;

import java.time.LocalDate;
import java.time.Month;
import java.time.format.TextStyle;
import java.security.Principal;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.IntStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceBillingDetails;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceGenerationFilter;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceView;
import com.maharecruitment.gov.in.invoice.exception.TaxInvoiceException;
import com.maharecruitment.gov.in.invoice.proforma.ProformaActor;
import com.maharecruitment.gov.in.invoice.proforma.ProformaActorResolver;
import com.maharecruitment.gov.in.invoice.proforma.ProformaStatus;
import com.maharecruitment.gov.in.invoice.proforma.ProformaInvoiceService;
import com.maharecruitment.gov.in.invoice.proforma.ProformaPdfWriter;
import com.maharecruitment.gov.in.invoice.repository.EmployeeTaxInvoiceRepository.WorkflowRecord;
import com.maharecruitment.gov.in.invoice.service.DepartmentTaxInvoiceGenerationService;
import com.maharecruitment.gov.in.invoice.service.EmployeeTaxInvoiceService;
import com.maharecruitment.gov.in.invoice.service.TaxInvoiceQrCodeGenerator;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

@Controller
@RequestMapping("/invoice/tax-invoices/generate")
public class DepartmentTaxInvoiceGenerationController {

    private static final Logger log = LoggerFactory.getLogger(DepartmentTaxInvoiceGenerationController.class);
    private static final String VIEW_NAME = "invoice/tax-invoice-generation";
    private static final String INVOICE_VIEW_NAME = "invoice/employee-tax-invoice-preview";

    private static final String DRAFT_SESSION_KEY = DepartmentTaxInvoiceGenerationController.class.getName() + ".draft";

    private static final String PROFORMA_PREVIEW_SESSION_KEY = DRAFT_SESSION_KEY + ".proforma";

    private final DepartmentTaxInvoiceGenerationService generationService;
    private final TaxInvoiceQrCodeGenerator qrCodeGenerator;
    private final EmployeeTaxInvoiceService employeeInvoiceService;
    private final ProformaActorResolver actorResolver;
    private final ProformaInvoiceService proformaInvoiceService;

    public DepartmentTaxInvoiceGenerationController(DepartmentTaxInvoiceGenerationService generationService,
            TaxInvoiceQrCodeGenerator qrCodeGenerator, EmployeeTaxInvoiceService employeeInvoiceService,
            ProformaActorResolver actorResolver, ProformaInvoiceService proformaInvoiceService) {
        this.actorResolver = actorResolver;
        this.proformaInvoiceService = proformaInvoiceService;
        this.generationService = generationService;
        this.qrCodeGenerator = qrCodeGenerator;
        this.employeeInvoiceService = employeeInvoiceService;
    }

    @GetMapping
    public String form(Authentication authentication, Model model) {
        actorResolver.requireTaxInvoiceAccess(authentication);
        TaxInvoiceGenerationFilter filter = new TaxInvoiceGenerationFilter();
        LocalDate today = LocalDate.now();
        filter.setStartDate(today.withDayOfMonth(1));
        filter.setEndDate(today);
        populateForm(model, filter, authentication);
        return VIEW_NAME;
    }

    @PostMapping("/from-proforma/preview")
    public String previewFromProforma(@RequestParam long proformaId, Authentication authentication,
            HttpSession session, Model model, RedirectAttributes redirectAttributes) {
        actorResolver.requireTaxInvoiceAccess(authentication);
        ProformaActor actor = actorResolver.tryResolve(authentication);
        session.removeAttribute(PROFORMA_PREVIEW_SESSION_KEY);
        try {
            TaxInvoiceView invoice = proformaInvoiceService.previewTaxInvoice(proformaId, actor);
            String token = UUID.randomUUID().toString();
            session.setAttribute(PROFORMA_PREVIEW_SESSION_KEY,
                    new ProformaPreview(token, proformaId, actor.loginId(), invoice.getTiDate()));
            model.addAttribute("invoice", invoice);
            model.addAttribute("conversionPreviewToken", token);
            model.addAttribute("docNumber", "Assigned on final approval");
            return INVOICE_VIEW_NAME;
        } catch (TaxInvoiceException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/invoice/tax-invoices/generate";
        }
    }

    @PostMapping("/from-proforma")
    public String generateFromProforma(@RequestParam String previewToken, Authentication authentication,
            HttpSession session, RedirectAttributes redirectAttributes) {
        actorResolver.requireTaxInvoiceAccess(authentication);
        ProformaActor actor = actorResolver.tryResolve(authentication);
        var preview = (ProformaPreview) session.getAttribute(PROFORMA_PREVIEW_SESSION_KEY);
        if (preview == null || !preview.token().equals(previewToken)
                || actor == null || !preview.loginId().equals(actor.loginId())) {
            redirectAttributes.addFlashAttribute("errorMessage", "Preview the proforma tax invoice before generating it.");
            return "redirect:/invoice/tax-invoices/generate";
        }
        try {
            long id = proformaInvoiceService.generateTaxInvoice(preview.proformaId(), actor, preview.invoiceDate());
            redirectAttributes.addFlashAttribute("successMessage", "Opened the tax invoice for the approved proforma.");
            return savedInvoiceRedirect(id);
        } catch (TaxInvoiceException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/invoice/tax-invoices/generate";
        }
    }

    private record ProformaPreview(String token, long proformaId, String loginId, LocalDate invoiceDate) { }

    @PostMapping("/preview")
    public String preview(
            @ModelAttribute("invoiceFilter") TaxInvoiceGenerationFilter filter,
            Authentication authentication, Model model) {
        actorResolver.requireTaxInvoiceAccess(authentication);
        try {
            model.addAttribute("preview", generationService.preview(filter));
            model.addAttribute("previewReady", true);
        } catch (RuntimeException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
        }
        populateForm(model, filter, authentication);
        return VIEW_NAME;
    }

    @PostMapping("/load")
    public String load(
            @ModelAttribute("invoiceFilter") TaxInvoiceGenerationFilter filter,
            BindingResult bindingResult, HttpSession session,
            Authentication authentication, Model model) {
        actorResolver.requireTaxInvoiceAccess(authentication);
        session.removeAttribute(DRAFT_SESSION_KEY);
        try {
            if (bindingResult.hasErrors()) {
                throw new IllegalArgumentException("Enter a valid department, project and billing dates.");
            }
            model.addAttribute("employees", generationService.loadProjectEmployees(filter));
            model.addAttribute("employeesLoaded", true);
            Draft draft = new Draft(UUID.randomUUID().toString(), Selection.from(filter), null, null);
            session.setAttribute(DRAFT_SESSION_KEY, draft);
            model.addAttribute("loadToken", draft.token());
        } catch (RuntimeException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
        }
        populateForm(model, filter, authentication);
        return VIEW_NAME;
    }

    @PostMapping("/employee-preview")
    public String employeePreview(
            @ModelAttribute("invoiceFilter") TaxInvoiceGenerationFilter filter,
            BindingResult bindingResult,
            @RequestParam(required = false) String loadToken, HttpSession session,
            Authentication authentication, Model model) {
        actorResolver.requireTaxInvoiceAccess(authentication);
        try {
            Draft draft = (Draft) session.getAttribute(DRAFT_SESSION_KEY);
            if (bindingResult.hasErrors() || draft == null || !Objects.equals(loadToken, draft.token())
                    || !draft.selection().equals(Selection.from(filter))) {
                throw new IllegalArgumentException("The selection has changed or expired. Load employees again before Preview.");
            }
            if (draft.savedInvoiceId() != null) {
                return savedInvoiceRedirect(draft.savedInvoiceId());
            }
            TaxInvoiceView invoice = generationService.buildEmployeeInvoice(filter);
            invoice.setQrCodeDataUrl(qrCodeGenerator.generateDataUrl(invoice));
            draft = new Draft(draft.token(), draft.selection(), invoice, null);
            session.setAttribute(DRAFT_SESSION_KEY, draft);
            model.addAttribute("billingDetails", TaxInvoiceBillingDetails.from(invoice));
            return renderEmployeePreview(draft, model);
        } catch (RuntimeException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
        }
        populateForm(model, filter, authentication);
        return VIEW_NAME;
    }

    @PostMapping({"/invoice", "/generate"})
    public String employeeInvoice(
            @Valid @ModelAttribute("billingDetails") TaxInvoiceBillingDetails details,
            BindingResult bindingResult,
            @RequestParam(required = false) String loadToken, HttpSession session, Model model,
            Principal principal, RedirectAttributes redirectAttributes) {
        Authentication authentication = principal instanceof Authentication auth ? auth : null;
        actorResolver.requireTaxInvoiceAccess(authentication);
        Draft draft = (Draft) session.getAttribute(DRAFT_SESSION_KEY);
        if (draft == null || draft.invoice() == null || !Objects.equals(loadToken, draft.token())) {
            model.addAttribute("errorMessage", "Load employees and preview the invoice before generating it.");
            populateForm(model, new TaxInvoiceGenerationFilter(), authentication);
            return VIEW_NAME;
        }
        if (draft.savedInvoiceId() != null) {
            return savedInvoiceRedirect(draft.savedInvoiceId());
        }
        if (bindingResult.hasErrors()) {
            return renderEmployeePreview(draft, model);
        }
        try {
            // Only billing fields are posted; rows, amounts and selection come from the server-side draft.
            long id = employeeInvoiceService.generate(draft.token(), draft.selection().toFilter(), draft.invoice(),
                    details, principal == null ? null : principal.getName());
            session.setAttribute(DRAFT_SESSION_KEY, new Draft(draft.token(), draft.selection(), draft.invoice(), id));
            redirectAttributes.addFlashAttribute("successMessage", "Tax invoice submitted for review. The TI number will be assigned on final approval.");
            return savedInvoiceRedirect(id);
        } catch (TaxInvoiceException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            return renderEmployeePreview(draft, model);
        } catch (RuntimeException ex) {
            log.error("Failed to save employee tax invoice for projectId={}", draft.selection().projectId(), ex);
            model.addAttribute("errorMessage", "Unable to save the tax invoice. Your preview and billing details have been retained. Please try again.");
            return renderEmployeePreview(draft, model);
        }
    }

    @GetMapping("/invoices")
    public String generatedInvoices(@RequestParam(defaultValue = "") String search,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year,
            @RequestParam(defaultValue = "0") int page, @RequestParam(required = false) ProformaStatus status,
            @RequestParam(defaultValue = "false") boolean deleted,
            Authentication authentication, Model model, jakarta.servlet.http.HttpServletRequest request) {
        if (deleted) {
            return "redirect:/invoice/tax-invoices/generate/invoices";
        }
        model.addAttribute("canCreateInvoice", actorResolver.canGenerateTaxInvoice(authentication));
        ProformaActor actor = actorResolver.tryResolve(authentication);
        ProformaStatus awaiting = actor == null ? null : actor.canApprove() ? ProformaStatus.PENDING_APPROVAL
                : actor.canReview() ? ProformaStatus.PENDING_REVIEW : null;
        if (status == null && request.getParameter("status") == null && awaiting != null) {
            status = awaiting;
        }
        String owner = actor != null && actor.canGenerate() ? actor.loginId() : null;
        model.addAttribute("canCancel", actor != null && actor.canApprove());
        model.addAttribute("status", status);
        model.addAttribute("awaiting", awaiting);
        model.addAttribute("awaitingCount", awaiting == null ? 0L : employeeInvoiceService.countAwaiting(awaiting));
        Integer validMonth = month != null && month >= 1 && month <= 12 ? month : null;
        int currentYear = LocalDate.now().getYear();
        List<Integer> years = IntStream.rangeClosed(0, 5).mapToObj(offset -> currentYear - offset).toList();
        Integer validYear = years.contains(year) ? year : null;
        model.addAttribute("invoices", employeeInvoiceService.list(search, departmentId, validMonth, validYear, status, owner, page));
        model.addAttribute("search", search.trim());
        model.addAttribute("departmentId", departmentId);
        model.addAttribute("month", validMonth);
        model.addAttribute("year", validYear);
        model.addAttribute("departments", generationService.getDepartmentOptions());
        model.addAttribute("months", Arrays.stream(Month.values())
                .map(value -> Map.entry(value.getValue(), value.getDisplayName(TextStyle.FULL, Locale.ENGLISH)))
                .toList());
        model.addAttribute("years", years);
        return "invoice/employee-tax-invoice-list";
    }

    @GetMapping("/invoices/{invoiceId}")
    public String savedInvoice(@PathVariable long invoiceId, Authentication authentication, Model model) {
        ProformaActor actor = actorResolver.tryResolve(authentication);
        WorkflowRecord record = requireInvoiceView(invoiceId, actor);
        model.addAttribute("taxWorkflow", record);
        model.addAttribute("taxStatus", record.status());
        model.addAttribute("taxHistory", employeeInvoiceService.history(invoiceId));
        model.addAttribute("canForward", actor != null && actor.canReview() && record.status() == ProformaStatus.PENDING_REVIEW);
        model.addAttribute("canApprove", actor != null && actor.canApprove() && record.status() == ProformaStatus.PENDING_APPROVAL);
        model.addAttribute("canReturn", actor != null && ((actor.canReview() && record.status() == ProformaStatus.PENDING_REVIEW)
                || (actor.canApprove() && record.status() == ProformaStatus.PENDING_APPROVAL)));
        model.addAttribute("canCancel", actor != null && actor.canApprove() && record.status() == ProformaStatus.APPROVED);
        model.addAttribute("canResubmit", actor != null && actor.canGenerate() && record.status() == ProformaStatus.RETURNED
                && actor.loginId().equalsIgnoreCase(record.generatedBy()));
        TaxInvoiceView invoice = employeeInvoiceService.getInvoice(invoiceId);
        invoice.setQrCodeDataUrl(qrCodeGenerator.generateDataUrl(invoice));
        model.addAttribute("invoice", invoice);
        model.addAttribute("employeeInvoiceDocument", true);
        return INVOICE_VIEW_NAME;
    }

    @GetMapping("/invoices/{invoiceId}/pdf")
    public ResponseEntity<byte[]> downloadPdf(@PathVariable long invoiceId, Authentication authentication) {
        WorkflowRecord record = requireInvoiceView(invoiceId, actorResolver.tryResolve(authentication));
        if (record.status() != ProformaStatus.APPROVED) {
            throw new AccessDeniedException("Only approved tax invoices can be downloaded.");
        }
        TaxInvoiceView invoice = employeeInvoiceService.getInvoice(invoiceId);
        invoice.setQrCodeDataUrl(qrCodeGenerator.generateDataUrl(invoice));
        String filename = invoice.getTiNumber().replaceAll("[^A-Za-z0-9._-]", "_") + ".pdf";
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .body(ProformaPdfWriter.writeTaxInvoice(invoice));
    }

    private WorkflowRecord requireInvoiceView(long invoiceId, ProformaActor actor) {
        WorkflowRecord record = employeeInvoiceService.workflow(invoiceId);
        if (!employeeInvoiceService.canView(actor, record)) {
            throw new AccessDeniedException("You can open only the tax invoices you generated.");
        }
        return record;
    }

    @PostMapping("/invoices/{invoiceId}/forward")
    public String forward(@PathVariable long invoiceId, @RequestParam(required = false) String remark,
            Authentication authentication, RedirectAttributes redirectAttributes) {
        ProformaActor actor = actorResolver.tryResolve(authentication);
        return act(invoiceId, redirectAttributes, "Tax invoice forwarded for approval.",
                () -> employeeInvoiceService.forward(invoiceId, actor, remark));
    }

    @PostMapping("/invoices/{invoiceId}/approve")
    public String approve(@PathVariable long invoiceId, @RequestParam(required = false) String remark,
            Authentication authentication, RedirectAttributes redirectAttributes) {
        ProformaActor actor = actorResolver.tryResolve(authentication);
        return act(invoiceId, redirectAttributes, "Tax invoice approved.",
                () -> employeeInvoiceService.approve(invoiceId, actor, remark));
    }

    @PostMapping("/invoices/{invoiceId}/return")
    public String returnInvoice(@PathVariable long invoiceId, @RequestParam(required = false) String remark,
            Authentication authentication, RedirectAttributes redirectAttributes) {
        ProformaActor actor = actorResolver.tryResolve(authentication);
        return act(invoiceId, redirectAttributes, "Tax invoice returned to the generator with your remark.",
                () -> employeeInvoiceService.returnToGenerator(invoiceId, actor, remark));
    }

    @PostMapping("/invoices/{invoiceId}/resubmit")
    public String resubmit(@PathVariable long invoiceId, @RequestParam(required = false) String remark,
            Authentication authentication, RedirectAttributes redirectAttributes) {
        ProformaActor actor = actorResolver.tryResolve(authentication);
        return act(invoiceId, redirectAttributes, "Tax invoice sent for review again.",
                () -> employeeInvoiceService.resubmit(invoiceId, actor, remark));
    }

    @PostMapping("/invoices/{invoiceId}/cancel")
    public String cancel(@PathVariable long invoiceId, @RequestParam(required = false) String reason,
            Authentication authentication, RedirectAttributes redirectAttributes) {
        ProformaActor actor = actorResolver.tryResolve(authentication);
        try {
            employeeInvoiceService.cancel(invoiceId, actor, reason);
            redirectAttributes.addFlashAttribute("successMessage", "Tax invoice cancelled. The billing period is available for regeneration.");
            return "redirect:/invoice/tax-invoices/generate/invoices?status=CANCELLED";
        } catch (TaxInvoiceException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        } catch (DataAccessException ex) {
            log.error("Failed to cancel tax invoice {}", invoiceId, ex);
            redirectAttributes.addFlashAttribute("errorMessage", "Unable to cancel the tax invoice. Please try again.");
        }
        return "redirect:/invoice/tax-invoices/generate/invoices?status=APPROVED";
    }

    private String act(long invoiceId, RedirectAttributes redirectAttributes, String success, Runnable action) {
        try {
            action.run();
            redirectAttributes.addFlashAttribute("successMessage", success);
        } catch (TaxInvoiceException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return savedInvoiceRedirect(invoiceId);
    }

    private String savedInvoiceRedirect(long id) {
        return "redirect:/invoice/tax-invoices/generate/invoices/" + id;
    }

    private String renderEmployeePreview(Draft draft, Model model) {
        model.addAttribute("invoice", draft.invoice());
        model.addAttribute("docNumber", "Assigned on final approval");
        model.addAttribute("loadToken", draft.token());
        model.addAttribute("employeeBillingPreview", true);
        model.addAttribute("employeeInvoiceDocument", true);
        return "invoice/employee-tax-invoice-preview";
    }

    private record Selection(Long departmentId, Long subDepartmentId, Long projectId,
            LocalDate startDate, LocalDate endDate) {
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

    private record Draft(String token, Selection selection, TaxInvoiceView invoice, Long savedInvoiceId) { }

    @GetMapping(value = "/options/sub-departments", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<?> subDepartmentOptions(
            @RequestParam(value = "departmentId", required = false) Long departmentId) {
        if (departmentId == null) {
            return ResponseEntity.ok(List.of());
        }
        try {
            return ResponseEntity.ok(generationService.getSubDepartmentOptions(departmentId));
        } catch (RuntimeException ex) {
            log.error("Failed to load sub-department options for departmentId={}", departmentId, ex);
            return optionLoadFailure("Unable to load subdepartments.");
        }
    }

    @GetMapping(value = "/options/projects", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<?> projectOptions(
            @RequestParam(value = "departmentId", required = false) Long departmentId,
            @RequestParam(value = "subDepartmentId", required = false) Long subDepartmentId) {
        if (departmentId == null) {
            return ResponseEntity.ok(List.of());
        }
        try {
            return ResponseEntity.ok(generationService.getProjectOptions(departmentId, subDepartmentId));
        } catch (RuntimeException ex) {
            log.error("Failed to load project options for departmentId={} subDepartmentId={}",
                    departmentId, subDepartmentId, ex);
            return optionLoadFailure("Unable to load projects.");
        }
    }

    private ResponseEntity<Map<String, String>> optionLoadFailure(String message) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("message", message));
    }

    private void populateForm(Model model, TaxInvoiceGenerationFilter filter, Authentication authentication) {
        ProformaActor actor = actorResolver.tryResolve(authentication);
        if (actor != null && actor.canGenerateTaxInvoice()) {
            model.addAttribute("approvedProformas", proformaInvoiceService.availableForTaxInvoice(actor));
        }
        TaxInvoiceGenerationFilter resolvedFilter = filter == null ? new TaxInvoiceGenerationFilter() : filter;
        Long departmentId = resolvedFilter.getDepartmentId();
        model.addAttribute("invoiceFilter", resolvedFilter);
        model.addAttribute("departments", generationService.getDepartmentOptions());
        // Dependent dropdowns start scoped to the current selection; the page reloads them via the options endpoints.
        model.addAttribute("subDepartments", departmentId == null
                ? List.of()
                : generationService.getSubDepartmentOptions(departmentId));
        model.addAttribute("projects", departmentId == null
                ? List.of()
                : generationService.getProjectOptions(departmentId, resolvedFilter.getSubDepartmentId()));
    }
}
