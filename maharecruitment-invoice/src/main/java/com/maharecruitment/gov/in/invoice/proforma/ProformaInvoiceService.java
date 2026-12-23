package com.maharecruitment.gov.in.invoice.proforma;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceBillingDetails;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceGenerationFilter;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceView;
import com.maharecruitment.gov.in.invoice.exception.TaxInvoiceException;
import com.maharecruitment.gov.in.invoice.service.EmployeeTaxInvoiceService;

/**
 * Proforma invoice workflow. A generator (level 3 and below) submits it, the reviewer (level 2) forwards it for
 * approval or returns it, and the approver (level 1) approves or returns it. A returned invoice goes back to its
 * generator with the remark, who corrects the billing details and resubmits it for review.
 */
@Service
public class ProformaInvoiceService {

    private static final int MAX_SEQUENCE_PER_YEAR = 99_999;
    private static final String TITLE = "PROFORMA INVOICE";

    private final ProformaInvoiceRepository repository;
    private final ObjectMapper objectMapper;
    private final EmployeeTaxInvoiceService taxInvoiceService;

    public ProformaInvoiceService(ProformaInvoiceRepository repository, ObjectMapper objectMapper,
            EmployeeTaxInvoiceService taxInvoiceService) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.taxInvoiceService = taxInvoiceService;
    }

    /** PI-MMYY-NNNNN: month and year of the invoice date, sequence restarting at 1 every year. */
    static String formatNumber(LocalDate date, int sequence) {
        return String.format(Locale.ROOT, "PI-%02d%02d-%05d", date.getMonthValue(), date.getYear() % 100, sequence);
    }

    @Transactional
    public long create(String token, TaxInvoiceGenerationFilter selection, TaxInvoiceView preview,
            TaxInvoiceBillingDetails details, ProformaActor actor) {
        if (!actor.canGenerate()) {
            throw new TaxInvoiceException("Only a Finance user at a generator level can generate a proforma invoice.");
        }
        Long existing = repository.findIdByToken(token).orElse(null);
        if (existing != null) {
            return existing;
        }
        if (preview == null || preview.getLineItems() == null || preview.getLineItems().isEmpty()
                || preview.getTotalAmount() == null || preview.getTotalAmount().signum() <= 0) {
            throw new TaxInvoiceException("Preview an invoice with billable employees before generating it.");
        }
        taxInvoiceService.lockBillingLines(preview.getLineItems());
        existing = repository.findIdByToken(token).orElse(null);
        if (existing != null) {
            return existing;
        }
        taxInvoiceService.checkProformaDays(selection.getProjectId(), preview.getLineItems());
        TaxInvoiceView invoice = objectMapper.convertValue(preview, TaxInvoiceView.class);
        details.applyTo(invoice);
        taxInvoiceService.recalculateGst(invoice);
        invoice.setDocumentTitle(TITLE);
        invoice.setQrCodeDataUrl(null);
        int year = invoice.getTiDate().getYear();
        int sequence = repository.nextSequence(year);
        if (sequence > MAX_SEQUENCE_PER_YEAR) {
            throw new TaxInvoiceException("Proforma invoice sequence limit reached for " + year + ".");
        }
        invoice.setTiNumber(formatNumber(invoice.getTiDate(), sequence));
        long id = repository.insert(token, selection, invoice, year, sequence, actor.loginId(), toJson(invoice));
        repository.addAction(id, "SUBMITTED", ProformaStatus.PENDING_REVIEW, actor.loginId(), actor.level(), null);
        return id;
    }

    @Transactional(readOnly = true)
    public TaxInvoiceView getInvoice(long id) {
        return read(find(id).snapshot());
    }

    @Transactional(readOnly = true)
    public ProformaInvoiceRecord get(long id) {
        return find(id);
    }

    @Transactional(readOnly = true)
    public List<ProformaActionView> history(long id) {
        return repository.history(id);
    }

    public static final int EXPORT_LIMIT = 10_000;

    private String ownerFilter(ProformaActor actor, ProformaInvoiceFilter filter) {
        return actor.canGenerate() && filter.status() != ProformaStatus.APPROVED ? actor.loginId() : null;
    }

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<ProformaInvoiceListItem> list(ProformaActor actor,
            ProformaInvoiceFilter filter, org.springframework.data.domain.Pageable pageable) {
        String owner = ownerFilter(actor, filter);
        long total = repository.count(owner, filter);
        List<ProformaInvoiceListItem> items = total == 0 ? List.of()
                : repository.list(owner, filter, pageable.getPageSize(), (int) pageable.getOffset());
        return new org.springframework.data.domain.PageImpl<>(items, pageable, total);
    }

    /** Everything matching the filter, up to the export limit, for download. */
    @Transactional(readOnly = true)
    public List<ProformaInvoiceListItem> export(ProformaActor actor, ProformaInvoiceFilter filter) {
        return repository.list(ownerFilter(actor, filter), filter, EXPORT_LIMIT, 0);
    }

    /** Whether this actor may open the invoice. */
    public boolean canView(ProformaActor actor, ProformaInvoiceRecord record) {
        return record.status() == ProformaStatus.APPROVED || !actor.canGenerate()
                || actor.loginId().equalsIgnoreCase(record.generatedBy());
    }

    @Transactional
    public void forward(long id, ProformaActor actor, String remark) {
        requireRole(actor.canReview(), "Only the reviewer can forward a proforma invoice for approval.");
        move(id, ProformaStatus.PENDING_REVIEW, ProformaStatus.PENDING_APPROVAL, "FORWARDED", actor, trim(remark));
    }

    @Transactional
    public void approve(long id, ProformaActor actor, String remark) {
        requireRole(actor.canApprove(), "Only the approver can approve a proforma invoice.");
        move(id, ProformaStatus.PENDING_APPROVAL, ProformaStatus.APPROVED, "APPROVED", actor, trim(remark));
    }

    @Transactional
    public void returnToGenerator(long id, ProformaActor actor, String remark) {
        String text = trim(remark);
        if (text == null) {
            throw new TaxInvoiceException("Enter a remark so the generator knows what to correct.");
        }
        ProformaStatus from;
        if (actor.canReview()) {
            from = ProformaStatus.PENDING_REVIEW;
        } else if (actor.canApprove()) {
            from = ProformaStatus.PENDING_APPROVAL;
        } else {
            throw new TaxInvoiceException("Only the reviewer or approver can return a proforma invoice.");
        }
        move(id, from, ProformaStatus.RETURNED, "RETURNED", actor, text);
    }

    @Transactional
    public void resubmit(long id, TaxInvoiceBillingDetails details, ProformaActor actor, String remark) {
        ProformaInvoiceRecord record = find(id);
        if (!actor.canGenerate() || !actor.loginId().equalsIgnoreCase(record.generatedBy())) {
            throw new TaxInvoiceException("Only the Finance user who generated this proforma invoice can resubmit it.");
        }
        TaxInvoiceView invoice = read(record.snapshot());
        details.applyTo(invoice);
        taxInvoiceService.recalculateGst(invoice);
        invoice.setDocumentTitle(TITLE);
        invoice.setQrCodeDataUrl(null);
        if (!repository.resubmit(id, invoice, toJson(invoice))) {
            throw new TaxInvoiceException("This proforma invoice is no longer waiting for correction.");
        }
        repository.addAction(id, "RESUBMITTED", ProformaStatus.PENDING_REVIEW, actor.loginId(), actor.level(),
                trim(remark));
    }

    public List<ProformaInvoiceRepository.ApprovedProformaOption> availableForTaxInvoice(ProformaActor actor) {
        if (actor == null || !actor.canGenerateTaxInvoice()) {
            return List.of();
        }
        return repository.findAvailableForTaxInvoice(actor.canGenerate() ? actor.loginId() : null);
    }

    @Transactional(readOnly = true)
    public TaxInvoiceView previewTaxInvoice(long id, ProformaActor actor) {
        ProformaInvoiceRecord record = find(id);
        requireConversionAccess(actor, record);
        requireRole(!record.hasActiveTaxInvoice(), "This proforma already has an active tax invoice.");
        TaxInvoiceView invoice = taxInvoiceDraft(record);
        invoice.setTiDate(LocalDate.now());
        invoice.setTiNumber(null);
        taxInvoiceService.recalculateGst(invoice);
        return invoice;
    }

    /**
     * Converts an approved proforma using its saved employees and billing details.
     * Repeating the call returns the existing active tax invoice.
     */
    @Transactional
    public long generateTaxInvoice(long id, ProformaActor actor) {
        return generateTaxInvoice(id, actor, LocalDate.now());
    }

    @Transactional
    public long generateTaxInvoice(long id, ProformaActor actor, LocalDate invoiceDate) {
        ProformaInvoiceRecord record = repository.lockById(id)
                .orElseThrow(() -> new TaxInvoiceException("Proforma invoice was not found."));
        requireConversionAccess(actor, record);
        if (record.hasActiveTaxInvoice()) {
            return record.taxInvoiceId();
        }
        TaxInvoiceGenerationFilter selection = repository.findSelection(id)
                .orElseThrow(() -> new TaxInvoiceException("Proforma invoice was not found."));
        TaxInvoiceView invoice = taxInvoiceDraft(record);
        TaxInvoiceBillingDetails details = TaxInvoiceBillingDetails.from(invoice);
        details.setInvoiceDate(invoiceDate);
        String token = "PI-" + id;
        if (record.taxInvoiceInactive()) {
            token += "-after-" + record.taxInvoiceId();
        }
        long taxInvoiceId = taxInvoiceService.generateFromProforma(token, selection, invoice, details, actor.loginId());
        if (!repository.linkTaxInvoice(id, taxInvoiceId)) {
            throw new TaxInvoiceException("Unable to link the tax invoice to its approved proforma invoice.");
        }
        String remark = record.taxInvoiceInactive()
                ? "Replaced tax invoice ID " + record.taxInvoiceId() + " with tax invoice ID " + taxInvoiceId
                : null;
        repository.addAction(id, "TAX_INVOICE_GENERATED", ProformaStatus.APPROVED, actor.loginId(), actor.level(),
                remark);
        return taxInvoiceId;
    }

    private void requireConversionAccess(ProformaActor actor, ProformaInvoiceRecord record) {
        requireRole(actor != null && actor.canGenerateTaxInvoice(),
                "Your Finance level is not allowed to generate tax invoices.");
        requireRole(actor.loginId().equalsIgnoreCase(record.generatedBy()),
                "Only the original generator can convert this proforma into a tax invoice.");
        requireRole(record.status() == ProformaStatus.APPROVED,
                "The tax invoice can be generated only after the proforma invoice is approved.");
    }

    private TaxInvoiceView taxInvoiceDraft(ProformaInvoiceRecord record) {
        TaxInvoiceView invoice = read(record.snapshot());
        invoice.setDocumentTitle("TAX INVOICE");
        invoice.setQrCodeDataUrl(null);
        return invoice;
    }

    private void move(long id, ProformaStatus from, ProformaStatus to, String action, ProformaActor actor,
            String remark) {
        find(id);
        if (!repository.transition(id, from, to, remark)) {
            throw new TaxInvoiceException("This proforma invoice is no longer " + from.getLabel().toLowerCase(Locale.ROOT)
                    + ". Refresh the page to see its current status.");
        }
        repository.addAction(id, action, to, actor.loginId(), actor.level(), remark);
    }

    private ProformaInvoiceRecord find(long id) {
        return repository.findById(id)
                .orElseThrow(() -> new TaxInvoiceException("Proforma invoice was not found."));
    }

    private static void requireRole(boolean allowed, String message) {
        if (!allowed) {
            throw new TaxInvoiceException(message);
        }
    }

    private static String trim(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String toJson(TaxInvoiceView invoice) {
        try {
            return objectMapper.writeValueAsString(invoice);
        } catch (JsonProcessingException ex) {
            throw new TaxInvoiceException("Unable to save the invoice document. Please try again.", ex);
        }
    }

    private TaxInvoiceView read(String snapshot) {
        try {
            return objectMapper.readValue(snapshot, TaxInvoiceView.class);
        } catch (JsonProcessingException ex) {
            throw new TaxInvoiceException("The saved proforma invoice could not be read.", ex);
        }
    }
}
