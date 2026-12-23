package com.maharecruitment.gov.in.invoice.proforma;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceBillingDetails;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceGenerationFilter;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceLineItemView;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceView;
import com.maharecruitment.gov.in.invoice.exception.TaxInvoiceException;
import com.maharecruitment.gov.in.invoice.service.EmployeeTaxInvoiceService;

class ProformaInvoiceServiceTest {

    private static final ProformaActor GENERATOR = new ProformaActor("gen@x.org", 3, ProformaStage.GENERATE);
    private static final ProformaActor REVIEWER = new ProformaActor("rev@x.org", 2, ProformaStage.REVIEW);
    private static final ProformaActor APPROVER = new ProformaActor("app@x.org", 1, ProformaStage.APPROVE);

    private ProformaInvoiceRepository repository;
    private ProformaInvoiceService service;
    private EmployeeTaxInvoiceService taxInvoices;
    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @BeforeEach
    void setUp() {
        repository = mock(ProformaInvoiceRepository.class);
        taxInvoices = mock(EmployeeTaxInvoiceService.class);
        service = new ProformaInvoiceService(repository, mapper, taxInvoices);
    }

    @Test
    void numberIsMonthYearAndFiveDigitSequence() {
        assertThat(ProformaInvoiceService.formatNumber(LocalDate.of(2026, 12, 8), 1)).isEqualTo("PI-1226-00001");
        assertThat(ProformaInvoiceService.formatNumber(LocalDate.of(2027, 1, 2), 42)).isEqualTo("PI-0127-00042");
    }

    @Test
    void sequenceIsRequestedPerCalendarYearOfTheInvoiceDate() {
        when(repository.findIdByToken("t")).thenReturn(Optional.empty());
        when(repository.nextSequence(2027)).thenReturn(1);
        when(repository.insert(any(), any(), any(), anyInt(), anyInt(), any(), any())).thenReturn(5L);

        long id = service.create("t", new TaxInvoiceGenerationFilter(), preview(), details(LocalDate.of(2027, 1, 5)),
                GENERATOR);

        assertThat(id).isEqualTo(5L);
        verify(repository).nextSequence(2027);
        verify(repository).insert(eq("t"), any(), any(TaxInvoiceView.class), eq(2027), eq(1), eq("gen@x.org"), any());
        verify(repository).addAction(5L, "SUBMITTED", ProformaStatus.PENDING_REVIEW, "gen@x.org", 3, null);
    }

    @Test
    void onlyGeneratorsCanCreate() {
        assertThatThrownBy(() -> service.create("t", new TaxInvoiceGenerationFilter(), preview(),
                details(LocalDate.now()), REVIEWER)).isInstanceOf(TaxInvoiceException.class);
        verify(repository, never()).nextSequence(anyInt());
    }

    @Test
    void reviewerForwardsAndApproverApproves() {
        when(repository.findById(7L)).thenReturn(Optional.of(record(ProformaStatus.PENDING_REVIEW)));
        when(repository.transition(7L, ProformaStatus.PENDING_REVIEW, ProformaStatus.PENDING_APPROVAL, null))
                .thenReturn(true);
        service.forward(7L, REVIEWER, " ");
        verify(repository).addAction(7L, "FORWARDED", ProformaStatus.PENDING_APPROVAL, "rev@x.org", 2, null);

        assertThatThrownBy(() -> service.forward(7L, APPROVER, null)).isInstanceOf(TaxInvoiceException.class);
        assertThatThrownBy(() -> service.approve(7L, REVIEWER, null)).isInstanceOf(TaxInvoiceException.class);
    }

    @Test
    void returnNeedsARemarkAndUsesTheActorsOwnStage() {
        assertThatThrownBy(() -> service.returnToGenerator(7L, REVIEWER, "  "))
                .isInstanceOf(TaxInvoiceException.class).hasMessageContaining("remark");

        when(repository.findById(7L)).thenReturn(Optional.of(record(ProformaStatus.PENDING_APPROVAL)));
        when(repository.transition(7L, ProformaStatus.PENDING_APPROVAL, ProformaStatus.RETURNED, "Fix GST"))
                .thenReturn(true);
        service.returnToGenerator(7L, APPROVER, " Fix GST ");
        verify(repository).addAction(7L, "RETURNED", ProformaStatus.RETURNED, "app@x.org", 1, "Fix GST");
    }

    @Test
    void staleActionIsRejected() {
        when(repository.findById(7L)).thenReturn(Optional.of(record(ProformaStatus.APPROVED)));
        when(repository.transition(anyLong(), any(), any(), any())).thenReturn(false);
        assertThatThrownBy(() -> service.forward(7L, REVIEWER, null)).isInstanceOf(TaxInvoiceException.class);
        verify(repository, never()).addAction(anyLong(), any(), any(), any(), anyInt(), any());
    }

    @Test
    void onlyTheOriginalGeneratorResubmits() throws Exception {
        TaxInvoiceView saved = preview();
        saved.setTiNumber("PI-1226-00001");
        ProformaInvoiceRecord record = new ProformaInvoiceRecord(7L, "PI-1226-00001", ProformaStatus.RETURNED,
                "gen@x.org", BigDecimal.TEN, "Fix", mapper.writeValueAsString(saved), null);
        when(repository.findById(7L)).thenReturn(Optional.of(record));
        when(repository.resubmit(anyLong(), any(), any())).thenReturn(true);

        assertThatThrownBy(() -> service.resubmit(7L, details(LocalDate.now()), new ProformaActor("other@x.org", 3, ProformaStage.GENERATE), null))
                .isInstanceOf(TaxInvoiceException.class);

        service.resubmit(7L, details(LocalDate.now()), GENERATOR, "Fixed");
        verify(repository).addAction(7L, "RESUBMITTED", ProformaStatus.PENDING_REVIEW, "gen@x.org", 3, "Fixed");
    }

    @Test
    void generatorsSeeOnlyTheirOwnInvoices() {
        ProformaInvoiceFilter pending = new ProformaInvoiceFilter(ProformaStatus.PENDING_REVIEW, null, null, null);
        org.springframework.data.domain.Pageable first = org.springframework.data.domain.PageRequest.of(0, 25);
        when(repository.count("gen@x.org", ProformaInvoiceFilter.NONE)).thenReturn(1L);
        when(repository.count(null, pending)).thenReturn(1L);
        service.list(GENERATOR, ProformaInvoiceFilter.NONE, first);
        service.list(REVIEWER, pending, first);
        verify(repository).list("gen@x.org", ProformaInvoiceFilter.NONE, 25, 0);
        verify(repository).list(null, pending, 25, 0);
    }

    @Test
    void approvedProformaGeneratesTheTaxInvoiceFromItsApprovedData() throws Exception {
        TaxInvoiceView saved = preview();
        saved.setTiNumber("PI-1226-00001");
        saved.setDocumentTitle("PROFORMA INVOICE");
        saved.setPlaceOfSupply("Pune");
        saved.setDeptRefNumber("WO-1");
        saved.setDeptRefDate(LocalDate.of(2026, 8, 15));
        saved.setBilledTo("Dept");
        saved.setBillingAddress("Addr");
        when(repository.lockById(7L)).thenReturn(Optional.of(approved(mapper.writeValueAsString(saved), null)));
        TaxInvoiceGenerationFilter selection = new TaxInvoiceGenerationFilter();
        selection.setProjectId(2L);
        when(repository.findSelection(7L)).thenReturn(Optional.of(selection));
        when(taxInvoices.generateFromProforma(eq("PI-7"), eq(selection), any(TaxInvoiceView.class),
                any(TaxInvoiceBillingDetails.class), eq("gen@x.org"))).thenReturn(42L);
        when(repository.linkTaxInvoice(7L, 42L)).thenReturn(true);

        assertThat(service.generateTaxInvoice(7L, GENERATOR)).isEqualTo(42L);

        org.mockito.ArgumentCaptor<TaxInvoiceView> view = org.mockito.ArgumentCaptor.forClass(TaxInvoiceView.class);
        org.mockito.ArgumentCaptor<TaxInvoiceBillingDetails> details =
                org.mockito.ArgumentCaptor.forClass(TaxInvoiceBillingDetails.class);
        verify(taxInvoices).generateFromProforma(eq("PI-7"), eq(selection), view.capture(), details.capture(), eq("gen@x.org"));
        assertThat(view.getValue().getDocumentTitle()).isEqualTo("TAX INVOICE");
        assertThat(view.getValue().getLineItems()).hasSize(1);
        assertThat(details.getValue().getDeptRefNumber()).isEqualTo("WO-1");
        assertThat(details.getValue().getInvoiceDate()).isEqualTo(LocalDate.now());
        verify(repository).addAction(7L, "TAX_INVOICE_GENERATED", ProformaStatus.APPROVED, "gen@x.org", 3, null);
    }

    @Test
    void taxInvoiceIsNotGeneratedBeforeApprovalOrByAnotherUserAndIsNotDuplicated() throws Exception {
        when(repository.lockById(7L)).thenReturn(Optional.of(record(ProformaStatus.PENDING_APPROVAL)));
        assertThatThrownBy(() -> service.generateTaxInvoice(7L, GENERATOR)).isInstanceOf(TaxInvoiceException.class)
                .hasMessageContaining("approved");

        when(repository.lockById(7L)).thenReturn(Optional.of(approved("{}", null)));
        assertThatThrownBy(() -> service.generateTaxInvoice(7L, new ProformaActor("other@x.org", 3, ProformaStage.GENERATE)))
                .isInstanceOf(TaxInvoiceException.class);
        assertThatThrownBy(() -> service.generateTaxInvoice(7L, new ProformaActor("rev@x.org", 2, ProformaStage.REVIEW, false))).isInstanceOf(TaxInvoiceException.class);

        when(repository.lockById(7L)).thenReturn(Optional.of(approved("{}", 99L)));
        assertThat(service.generateTaxInvoice(7L, GENERATOR)).isEqualTo(99L);
        verify(taxInvoices, never()).generateFromProforma(any(), any(), any(), any(), any());
    }

    @Test
    void inactiveTaxInvoiceCanBeReplacedAndRetriesReturnTheReplacement() {
        when(repository.lockById(7L)).thenReturn(
                Optional.of(new ProformaInvoiceRecord(7L, "PI-1226-00001", ProformaStatus.APPROVED,
                        "gen@x.org", BigDecimal.TEN, null, "{}", 99L, true)),
                Optional.of(approved("{}", 42L)));
        var selection = new TaxInvoiceGenerationFilter();
        when(repository.findSelection(7L)).thenReturn(Optional.of(selection));
        when(taxInvoices.generateFromProforma(eq("PI-7-after-99"), eq(selection), any(), any(), eq("gen@x.org"))).thenReturn(42L);
        when(repository.linkTaxInvoice(7L, 42L)).thenReturn(true);

        assertThat(service.generateTaxInvoice(7L, GENERATOR)).isEqualTo(42L);
        assertThat(service.generateTaxInvoice(7L, GENERATOR)).isEqualTo(42L);
        verify(taxInvoices).generateFromProforma(eq("PI-7-after-99"), eq(selection), any(), any(), eq("gen@x.org"));
        verify(repository).addAction(7L, "TAX_INVOICE_GENERATED", ProformaStatus.APPROVED, "gen@x.org", 3,
                "Replaced tax invoice ID 99 with tax invoice ID 42");
    }

    private static ProformaInvoiceRecord approved(String snapshot, Long taxInvoiceId) {
        return new ProformaInvoiceRecord(7L, "PI-1226-00001", ProformaStatus.APPROVED, "gen@x.org",
                BigDecimal.TEN, null, snapshot, taxInvoiceId);
    }

    private static ProformaInvoiceRecord record(ProformaStatus status) {
        return new ProformaInvoiceRecord(7L, "PI-1226-00001", status, "gen@x.org", BigDecimal.TEN, null, "{}", null);
    }

    private static TaxInvoiceView preview() {
        TaxInvoiceView view = new TaxInvoiceView();
        view.setTotalAmount(new BigDecimal("1180.00"));
        view.setProjectName("Project");
        view.setBilledTo("Dept");
        TaxInvoiceLineItemView line = new TaxInvoiceLineItemView();
        line.setDesignationName("Developer");
        view.setLineItems(new java.util.ArrayList<>(List.of(line)));
        return view;
    }

    private static TaxInvoiceBillingDetails details(LocalDate invoiceDate) {
        TaxInvoiceBillingDetails details = new TaxInvoiceBillingDetails();
        details.setPlaceOfSupply("Pune");
        details.setDeptRefNumber("WO-1");
        details.setWorkOrderDate(LocalDate.of(2026, 8, 15));
        details.setInvoiceDate(invoiceDate);
        details.setBilledTo("Dept");
        details.setBillingAddress("Addr");
        return details;
    }
}
