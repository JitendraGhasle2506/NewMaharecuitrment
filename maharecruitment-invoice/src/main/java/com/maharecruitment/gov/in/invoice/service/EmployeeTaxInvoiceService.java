package com.maharecruitment.gov.in.invoice.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.maharecruitment.gov.in.invoice.dto.EmployeeTaxInvoiceListItem;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceBillingDetails;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceGenerationFilter;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceLineItemView;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceView;
import com.maharecruitment.gov.in.invoice.exception.TaxInvoiceException;
import com.maharecruitment.gov.in.invoice.exception.TaxInvoiceNotFoundException;
import com.maharecruitment.gov.in.invoice.repository.EmployeeTaxInvoiceRepository;
import com.maharecruitment.gov.in.invoice.repository.EmployeeTaxInvoiceRepository.InvoicedEmployee;
import com.maharecruitment.gov.in.invoice.repository.EmployeeTaxInvoiceRepository.WorkflowRecord;
import com.maharecruitment.gov.in.invoice.proforma.ProformaActionView;
import com.maharecruitment.gov.in.invoice.proforma.ProformaActor;
import com.maharecruitment.gov.in.invoice.proforma.ProformaStatus;

@Service
@Transactional(readOnly = true)
public class EmployeeTaxInvoiceService {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private final EmployeeTaxInvoiceRepository repository;
    private final TaxInvoiceNumberGenerator numberGenerator;
    private final ObjectMapper objectMapper;
    private final InvoiceGstService gstService;

    public EmployeeTaxInvoiceService(EmployeeTaxInvoiceRepository repository,
            TaxInvoiceNumberGenerator numberGenerator, ObjectMapper objectMapper, InvoiceGstService gstService) {
        this.repository = repository;
        this.numberGenerator = numberGenerator;
        this.objectMapper = objectMapper;
        this.gstService = gstService;
    }

    @Transactional
    public long generate(String token, TaxInvoiceGenerationFilter selection, TaxInvoiceView preview,
            TaxInvoiceBillingDetails details, String actor) {
        return generate(token, selection, preview, details, actor, false);
    }

    @Transactional
    public long generateFromProforma(String token, TaxInvoiceGenerationFilter selection, TaxInvoiceView preview,
            TaxInvoiceBillingDetails details, String actor) {
        return generate(token, selection, preview, details, actor, true);
    }

    private long generate(String token, TaxInvoiceGenerationFilter selection, TaxInvoiceView preview,
            TaxInvoiceBillingDetails details, String actor, boolean converting) {
        Long existingId = repository.findIdByGenerationToken(token).orElse(null);
        if (existingId != null) {
            return existingId;
        }
        if (preview == null || preview.getLineItems() == null || preview.getLineItems().isEmpty()
                || preview.getTotalAmount() == null || preview.getTotalAmount().signum() <= 0) {
            throw new TaxInvoiceException("Preview an invoice with billable employees before generating it.");
        }
        List<TaxInvoiceLineItemView> lines = preview.getLineItems();
        lockBillingLines(lines);
        existingId = repository.findIdByGenerationToken(token).orElse(null);
        if (existingId != null) {
            return existingId;
        }
        checkBillingDays(selection.getProjectId(), lines, converting);
        // Copy the trusted preview so a failed save or concurrent request cannot change the session draft.
        TaxInvoiceView invoice = objectMapper.convertValue(preview, TaxInvoiceView.class);
        details.applyTo(invoice);
        recalculateGst(invoice);
        invoice.setDocumentTitle("TAX INVOICE");
        invoice.setTiNumber(null); // A submission reserves employee days, not an invoice number.
        invoice.setGeneratedOn(LocalDateTime.now());
        invoice.setGeneratedByLoginId(actor == null || actor.isBlank() ? "SYSTEM" : actor);
        invoice.setQrCodeDataUrl(null); // Regenerated from the saved document when it is opened.
        try {
            long id = repository.save(token, selection, invoice, objectMapper.writeValueAsString(invoice));
            if (repository.history(id).isEmpty()) {
                repository.addAction(id, "SUBMITTED", ProformaStatus.PENDING_REVIEW, invoice.getGeneratedByLoginId(),
                        null, null);
            }
            return id;
        } catch (JsonProcessingException ex) {
            throw new TaxInvoiceException("Unable to save the invoice document. Please try again.", ex);
        }
    }

    public void recalculateGst(TaxInvoiceView invoice) {
        gstService.recalculate(invoice);
    }

    @Transactional
    public void lockBillingLines(List<TaxInvoiceLineItemView> lines) {
        if (lines.stream().anyMatch(line -> line.getEmployeeId() == null || line.getBilledFrom() == null
                || line.getBilledTo() == null || line.getBilledTo().isBefore(line.getBilledFrom()))) {
            throw new TaxInvoiceException("The preview is out of date. Load employees and preview the invoice again.");
        }
        repository.lockEmployeesForInvoicing(lines.stream().map(TaxInvoiceLineItemView::getEmployeeId).toList());
    }

    public void checkProformaDays(Long projectId, List<TaxInvoiceLineItemView> lines) {
        checkBillingDays(projectId, lines, false);
    }

    private void checkBillingDays(Long projectId, List<TaxInvoiceLineItemView> lines, boolean converting) {
        var requested = lines.stream().collect(java.util.stream.Collectors.groupingBy(TaxInvoiceLineItemView::getEmployeeId));
        for (var employeeLines : requested.values()) {
            employeeLines.sort(java.util.Comparator.comparing(TaxInvoiceLineItemView::getBilledFrom));
            for (int i = 1; i < employeeLines.size(); i++) {
                if (!employeeLines.get(i).getBilledFrom().isAfter(employeeLines.get(i - 1).getBilledTo())) {
                    throw new TaxInvoiceException("The same employee has overlapping billing dates in this invoice.");
                }
            }
        }
        for (TaxInvoiceLineItemView line : lines) {
            List<InvoicedEmployee> invoiced = repository.findInvoicedEmployees(
                    List.of(line.getEmployeeId()), line.getBilledFrom(), line.getBilledTo());
            if (!invoiced.isEmpty()) {
                InvoicedEmployee existing = invoiced.getFirst();
                throw new TaxInvoiceException(line.getEmployeeName() + " is already invoiced in "
                        + existing.tiNumber() + " for " + DATE_FORMAT.format(existing.billedFrom()) + " to "
                        + DATE_FORMAT.format(existing.billedTo())
                        + ". Load employees and preview the invoice again.");
            }
        }
        // Conversion consumes an existing reservation. The tax-line check above still applies.
        if (converting) {
            return;
        }
        LocalDate from = lines.stream().map(TaxInvoiceLineItemView::getBilledFrom).min(LocalDate::compareTo).orElseThrow();
        LocalDate to = lines.stream().map(TaxInvoiceLineItemView::getBilledTo).max(LocalDate::compareTo).orElseThrow();
        for (String snapshot : repository.overlappingProformas(projectId, from, to)) {
            TaxInvoiceView saved = readInvoice(snapshot);
            for (var prior : saved.getLineItems()) {
                for (var line : requested.getOrDefault(prior.getEmployeeId(), List.of())) {
                    if ((prior.getBilledFrom() == null || !prior.getBilledFrom().isAfter(line.getBilledTo()))
                            && (prior.getBilledTo() == null || !prior.getBilledTo().isBefore(line.getBilledFrom()))) {
                        throw new TaxInvoiceException(line.getEmployeeName() + " is already included in proforma "
                                + saved.getTiNumber() + " for overlapping dates. Use the existing proforma.");
                    }
                }
            }
        }
    }

    /** Employees of the given list already billed for any day between from and to, keyed by employee ID. */
    public Map<Long, InvoicedEmployee> findInvoicedEmployees(Collection<Long> employeeIds, LocalDate from,
            LocalDate to) {
        Map<Long, InvoicedEmployee> invoiced = new LinkedHashMap<>();
        repository.findInvoicedEmployees(employeeIds, from, to)
                .forEach(existing -> invoiced.putIfAbsent(existing.employeeId(), existing));
        return invoiced;
    }

    public TaxInvoiceView getInvoice(long id) {
        String snapshot = repository.findSnapshotById(id)
                .orElseThrow(() -> new TaxInvoiceNotFoundException("Generated tax invoice was not found."));
        return readInvoice(snapshot);
    }

    private TaxInvoiceView readInvoice(String snapshot) {
        try {
            return objectMapper.readValue(snapshot, TaxInvoiceView.class);
        } catch (JsonProcessingException ex) {
            throw new TaxInvoiceException("Unable to read the saved invoice document.", ex);
        }
    }

    public Page<EmployeeTaxInvoiceListItem> list(String search, Long departmentId, Integer month, Integer year,
            int page) {
        return list(search, departmentId, month, year, null, null, page);
    }

    /** Status and generator are optional; a generator passes their own login so they see only their invoices. */
    public Page<EmployeeTaxInvoiceListItem> list(String search, Long departmentId, Integer month, Integer year,
            ProformaStatus status, String generatedBy, int page) {
        return repository.findAll(search == null ? "" : search.trim(), departmentId, month, year, status, generatedBy,
                PageRequest.of(Math.max(0, page), 20));
    }

    public long countAwaiting(ProformaStatus status) {
        return repository.countByStatus(status);
    }

    public WorkflowRecord workflow(long id) {
        return repository.findWorkflow(id)
                .orElseThrow(() -> new TaxInvoiceNotFoundException("Generated tax invoice was not found."));
    }

    public List<ProformaActionView> history(long id) {
        return repository.history(id);
    }

    /** A generator sees only their own invoices; reviewers, approvers and other roles see all of them. */
    public boolean canView(ProformaActor actor, WorkflowRecord record) {
        return actor == null || !actor.canGenerate() || actor.loginId().equalsIgnoreCase(record.generatedBy());
    }

    @Transactional
    public void forward(long id, ProformaActor actor, String remark) {
        requireRole(actor != null && actor.canReview(), "Only the reviewer can forward a tax invoice for approval.");
        move(id, ProformaStatus.PENDING_REVIEW, ProformaStatus.PENDING_APPROVAL, "FORWARDED", actor, trim(remark));
    }

    @Transactional
    public void approve(long id, ProformaActor actor, String remark) {
        requireRole(actor != null && actor.canApprove(), "Only the approver can approve a tax invoice.");
        move(id, ProformaStatus.PENDING_APPROVAL, ProformaStatus.APPROVED, "APPROVED", actor, trim(remark));
        // The conditional transition holds the row lock until this transaction commits.
        // Invoices submitted before deferred numbering already have a number. Keep it.
        TaxInvoiceView invoice = getInvoice(id);
        if (invoice.getTiNumber() == null) {
            String number = numberGenerator.generate(invoice.getTiDate());
            invoice.setTiNumber(number);
            try {
                if (!repository.assignNumber(id, number, objectMapper.writeValueAsString(invoice))) {
                    throw new TaxInvoiceException("Could not assign the tax invoice number. Approval was rolled back.");
                }
            } catch (JsonProcessingException ex) {
                throw new TaxInvoiceException("Unable to save the approved invoice document.", ex);
            }
        }
    }

    @Transactional
    public void returnToGenerator(long id, ProformaActor actor, String remark) {
        String text = trim(remark);
        if (text == null) {
            throw new TaxInvoiceException("Enter a remark so the generator knows what to correct.");
        }
        if (actor != null && actor.canReview()) {
            move(id, ProformaStatus.PENDING_REVIEW, ProformaStatus.RETURNED, "RETURNED", actor, text);
        } else if (actor != null && actor.canApprove()) {
            move(id, ProformaStatus.PENDING_APPROVAL, ProformaStatus.RETURNED, "RETURNED", actor, text);
        } else {
            throw new TaxInvoiceException("Only the reviewer or approver can return a tax invoice.");
        }
    }

    /** The generator sends a returned invoice back for review, with a note about what was corrected. */
    @Transactional
    public void resubmit(long id, ProformaActor actor, String remark) {
        WorkflowRecord record = workflow(id);
        if (actor == null || !actor.canGenerate() || !actor.loginId().equalsIgnoreCase(record.generatedBy())) {
            throw new TaxInvoiceException("Only the Finance user who generated this tax invoice can resubmit it.");
        }
        move(id, ProformaStatus.RETURNED, ProformaStatus.PENDING_REVIEW, "RESUBMITTED", actor, trim(remark));
    }

    @Transactional
    public void cancel(long id, ProformaActor actor, String reason) {
        requireRole(actor != null && actor.canApprove(), "Only the approver can cancel a tax invoice.");
        String text = trim(reason);
        if (text == null) {
            throw new TaxInvoiceException("Enter the reason for cancelling this tax invoice.");
        }
        if (text.length() > 1000) {
            throw new TaxInvoiceException("The cancellation reason must be 1,000 characters or fewer.");
        }
        move(id, ProformaStatus.APPROVED, ProformaStatus.CANCELLED, "CANCELLED", actor, text);
    }

    public Page<EmployeeTaxInvoiceRepository.DeletedInvoice> deleted(int page) {
        return repository.findDeleted(PageRequest.of(Math.max(0, page), 20));
    }

    private void move(long id, ProformaStatus from, ProformaStatus to, String action, ProformaActor actor,
            String remark) {
        workflow(id);
        if (!repository.transition(id, from, to, remark)) {
            throw new TaxInvoiceException("This tax invoice is no longer " + from.getLabel().toLowerCase(
                    java.util.Locale.ROOT) + ". Refresh the page to see its current status.");
        }
        repository.addAction(id, action, to, actor.loginId(), actor.level(), remark);
    }

    private static void requireRole(boolean allowed, String message) {
        if (!allowed) {
            throw new TaxInvoiceException(message);
        }
    }

    private static String trim(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
