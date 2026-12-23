package com.maharecruitment.gov.in.invoice.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.maharecruitment.gov.in.invoice.repository.EmployeeTaxInvoiceRepository;
import com.maharecruitment.gov.in.invoice.proforma.ProformaActor;
import com.maharecruitment.gov.in.invoice.proforma.ProformaActorResolver;
import com.maharecruitment.gov.in.invoice.proforma.ProformaInvoiceRepository.ApprovedProformaOption;
import com.maharecruitment.gov.in.invoice.proforma.ProformaInvoiceService;
import com.maharecruitment.gov.in.invoice.proforma.ProformaStage;
import com.maharecruitment.gov.in.invoice.proforma.ProformaStatus;
import com.maharecruitment.gov.in.invoice.exception.TaxInvoiceExceptionHandler;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.view.ThymeleafViewResolver;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.maharecruitment.gov.in.invoice.dto.*;
import com.maharecruitment.gov.in.invoice.service.*;

class DepartmentTaxInvoiceGenerationControllerTest {
    private static final String URL = "/invoice/tax-invoices/generate";
    private final DepartmentTaxInvoiceGenerationService service = mock(DepartmentTaxInvoiceGenerationService.class);
    private final DepartmentTaxInvoiceService referenceService = mock(DepartmentTaxInvoiceService.class);
    private final ProformaActorResolver actors = mock(ProformaActorResolver.class);
    private final ProformaInvoiceService proformas = mock(ProformaInvoiceService.class);
    private final DepartmentBillingMaster billingMaster = mock(DepartmentBillingMaster.class);
    private MockMvc mvc;
    private MockHttpSession session;
    private TaxInvoiceView invoice;
    private String savedSnapshot;
    private final TaxInvoiceNumberGenerator numbers = mock(TaxInvoiceNumberGenerator.class);
    private EmployeeTaxInvoiceService employeeInvoices;
    private final EmployeeTaxInvoiceRepository savedInvoices = mock(EmployeeTaxInvoiceRepository.class);

    @BeforeEach
    void setup() {
        ClassLoaderTemplateResolver templates = new ClassLoaderTemplateResolver();
        templates.setPrefix("templates/");
        templates.setSuffix(".html");
        templates.setTemplateMode("HTML");
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(templates);
        ThymeleafViewResolver views = new ThymeleafViewResolver();
        views.setTemplateEngine(engine);

        when(numbers.generate(any())).thenReturn("TI-2026-27-00001");
        employeeInvoices = new EmployeeTaxInvoiceService(savedInvoices, numbers,
                JsonMapper.builder().findAndAddModules().build(),
                mock(com.maharecruitment.gov.in.invoice.service.InvoiceGstService.class));
        when(savedInvoices.save(any(), any(), any(), any())).thenAnswer(call -> {
            savedSnapshot = call.getArgument(3);
            return 42L;
        });
        when(savedInvoices.assignNumber(eq(42L), anyString(), anyString())).thenAnswer(call -> {
            savedSnapshot = call.getArgument(2);
            return true;
        });
        when(savedInvoices.findSnapshotById(42L)).thenAnswer(call -> Optional.ofNullable(savedSnapshot));
        when(savedInvoices.findWorkflow(42L)).thenReturn(Optional.of(new EmployeeTaxInvoiceRepository.WorkflowRecord(
                42L, com.maharecruitment.gov.in.invoice.proforma.ProformaStatus.APPROVED, "auditor@example.com", null)));
        mvc = MockMvcBuilders.standaloneSetup(new DepartmentTaxInvoiceGenerationController(service,
                new TaxInvoiceQrCodeGenerator(), employeeInvoices,
                actors, proformas), new TaxInvoiceController(referenceService, new TaxInvoiceQrCodeGenerator()),
                new DepartmentBillingMasterController(billingMaster, actors))
                .setControllerAdvice(new TaxInvoiceExceptionHandler())
                .setViewResolvers(views).build();
        session = new MockHttpSession();
        invoice = TaxInvoiceView.builder().tiNumber("EMP-1").tiDate(LocalDate.of(2026, 9, 21))
                .deptRefDate(LocalDate.of(2026, 9, 1)).requestId("OLD").deptRefNumber("OLD")
                .clientGstNumber("27AAKCM6988L1ZG").clientGstinAvailable(true).placeOfSupply("Maharashtra")
                .billedTo("Original department").billingAddress("Original address")
                .baseAmount(new BigDecimal("1000")).totalAmount(new BigDecimal("1180"))
                .totalAmountDisplay("1,180.00").companyName("MahaIT").documentTitle("TAX INVOICE")
                .panNumber("ABCDE1545T").gstNumber("27ABCDE1545TK1Z7").build();
        invoice.setProjectName("Test Project");
        invoice.setLineItems(List.of(TaxInvoiceLineItemView.builder().description("Alex - Developer")
                .lineNumber(1).quantity(1).totalAmount(new BigDecimal("1000"))
                .employeeId(1L).employeeCode("E1").employeeName("Alex").designationName("Developer").levelCode("L1")
                .billedFrom(LocalDate.of(2026, 9, 1)).billedTo(LocalDate.of(2026, 9, 30)).build()));
        when(service.buildEmployeeInvoice(any())).thenReturn(invoice);
        when(service.loadProjectEmployees(any())).thenReturn(List.of(new TaxInvoiceEmployeePreviewView(
                1L, "E1", "Alex", "", "Developer", "L1", "", "", "", "Project", null, null, 30, null)));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(ints = {1, 2, 3, 4, 5})
    void billingMasterLoadsSavedDetailsAndValidatesBeforeSaving(int level) throws Exception {
        String path = DepartmentBillingMasterController.PATH;
        var auditor = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                "auditor@example.com", "unused");
        when(service.getDepartmentOptions()).thenReturn(
                List.of(new TaxInvoiceGenerationOptionView(1L, "General Administration", null, 1L, null)));
        when(actors.requireFinanceLevel(auditor)).thenReturn(level);
        when(billingMaster.projects()).thenReturn(List.of(new DepartmentBillingMaster.Project(2L, "Project", "Public Works Department", 1L)));
        when(billingMaster.find(1L, 2L)).thenReturn(Optional.of(
                new DepartmentBillingMaster.BillingDetails("27AAKCM6988L1ZG", "Saved billing address", "Recipient", "ABCD12345E")));
        when(billingMaster.save(2L, new DepartmentBillingMaster.BillingDetails("PENDING", "Updated billing address", "Recipient", "ABCD12345E"), "auditor@example.com"))
                .thenReturn(true);

        mvc.perform(get(path).principal(auditor))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Public Works Department"))))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Search and select a project")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"billingAddress\"")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("disabled=\"disabled\"")));
        mvc.perform(get(path).principal(auditor).param("projectId", "2"))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("disabled=\"disabled\""))))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Public Works Department")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Save billing details")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Saved billing address")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Recipient")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("ABCD12345E")));
        mvc.perform(post(path).principal(auditor).param("projectId", "2").param("billName", "Recipient").param("tan", "ABCD12345E")
                        .param("gstin", "1234567890123456").param("billingAddress", "Updated billing address"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Public Works Department")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("GSTIN must be 15 characters or fewer")));
        verify(billingMaster, never()).save(anyLong(), any(), any());

        mvc.perform(post(path).principal(auditor).param("projectId", "2").param("billName", "Recipient").param("tan", "ABCD12345E")
                        .param("gstin", "PENDING").param("billingAddress", "Updated billing address"))
                .andExpect(redirectedUrl(path + "?projectId=2"));
        verify(actors, times(4)).requireFinanceLevel(auditor);
        verify(actors, never()).requireLevelOne(auditor);
    }

    @Test
    void billingMasterRejectsNonFinanceSave() {
        var employee = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                "employee", null, List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_EMPLOYEE")));
        var resolver = new ProformaActorResolver(mock(com.maharecruitment.gov.in.auth.repository.UserRepository.class),
                mock(com.maharecruitment.gov.in.invoice.proforma.ProformaLevelStageService.class));
        var controller = new DepartmentBillingMasterController(billingMaster, resolver);
        org.junit.jupiter.api.Assertions.assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> controller.save(null, null, employee, null, null));
        verify(billingMaster, never()).save(anyLong(), any(), any());
    }

    @Test
    void generationPageOffersApprovedProformasAlongsideDirectGeneration() throws Exception {
        var actor = new ProformaActor("auditor@example.com", 3, ProformaStage.GENERATE);
        when(actors.tryResolve(null)).thenReturn(actor);
        when(proformas.availableForTaxInvoice(actor)).thenReturn(
                List.of(new ApprovedProformaOption(7L, "PI-1226-00007", "Test Project", "Department")));
        when(proformas.previewTaxInvoice(7L, actor)).thenReturn(invoice);
        when(proformas.generateTaxInvoice(7L, actor, invoice.getTiDate())).thenReturn(42L);

        mvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("PI-1226-00007")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Generate a tax invoice directly")));
        mvc.perform(post(URL + "/from-proforma").session(session).param("previewToken", "missing"))
                .andExpect(redirectedUrl(URL));
        MvcResult preview = mvc.perform(post(URL + "/from-proforma/preview").session(session).param("proformaId", "7"))
                .andExpect(view().name("invoice/employee-tax-invoice-preview"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Assigned on final approval")))
                .andReturn();
        verify(proformas, never()).generateTaxInvoice(anyLong(), any(), any());

        String token = (String) preview.getModelAndView().getModel().get("conversionPreviewToken");
        mvc.perform(post(URL + "/from-proforma").session(session).param("previewToken", token))
                .andExpect(redirectedUrl(URL + "/invoices/42"));
        verify(proformas).generateTaxInvoice(7L, actor, invoice.getTiDate());
        verifyNoInteractions(savedInvoices);
    }

    @Test
    void approverCanCancelAnApprovedTaxInvoiceAndRecordTheReason() throws Exception {
        var approver = new ProformaActor("approver@example.com", 1, ProformaStage.APPROVE);
        when(actors.tryResolve(any())).thenReturn(approver);
        when(savedInvoices.transition(42L, ProformaStatus.APPROVED, ProformaStatus.CANCELLED, "Incorrect rates"))
                .thenReturn(true);

        mvc.perform(post(URL + "/invoices/42/cancel").param("reason", "  Incorrect rates  "))
                .andExpect(redirectedUrl(URL + "/invoices?status=CANCELLED"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(savedInvoices).addAction(42L, "CANCELLED", ProformaStatus.CANCELLED,
                "approver@example.com", 1, "Incorrect rates");
    }

    @Test
    void pendingInvoiceCannotBeCancelled() throws Exception {
        when(savedInvoices.findWorkflow(42L)).thenReturn(Optional.of(new EmployeeTaxInvoiceRepository.WorkflowRecord(
                42L, ProformaStatus.PENDING_APPROVAL, "auditor@example.com", null)));
        when(actors.tryResolve(any())).thenReturn(new ProformaActor("approver@example.com", 1, ProformaStage.APPROVE));

        mvc.perform(post(URL + "/invoices/42/cancel").param("reason", "Incorrect rates"))
                .andExpect(redirectedUrl(URL + "/invoices?status=APPROVED"))
                .andExpect(flash().attributeExists("errorMessage"));

        verify(savedInvoices, never()).addAction(anyLong(), any(), any(), any(), any(), any());
    }

    @Test
    void deletedLogUrlReturnsToTheRegularInvoiceList() throws Exception {
        mvc.perform(get(URL + "/invoices").param("deleted", "true"))
                .andExpect(redirectedUrl(URL + "/invoices"));
        verifyNoInteractions(savedInvoices);
    }

    private MockHttpServletRequestBuilder selection(String endpoint) {
        return post(URL + endpoint).session(session).param("departmentId", "1").param("projectId", "2")
                .param("startDate", "2026-09-01").param("endDate", "2026-09-30");
    }

    private String load() throws Exception {
        MvcResult result = mvc.perform(selection("/load")).andExpect(status().isOk()).andReturn();
        assertThat(result.getResponse().getContentAsString()).contains("Preview Tax Invoice")
                .doesNotContain("generate/invoice\"");
        return (String) result.getModelAndView().getModel().get("loadToken");
    }

    private void approveSubmittedInvoice() {
        assertThat(employeeInvoices.getInvoice(42L).getTiNumber()).isNull();
        when(savedInvoices.transition(42L, ProformaStatus.PENDING_REVIEW, ProformaStatus.PENDING_APPROVAL, null))
                .thenReturn(true);
        employeeInvoices.forward(42L, new ProformaActor("reviewer", 2, ProformaStage.REVIEW), null);
        verify(numbers, never()).generate(any());
        when(savedInvoices.transition(42L, ProformaStatus.PENDING_APPROVAL, ProformaStatus.APPROVED, null))
                .thenReturn(true, false);
        var approver = new ProformaActor("approver", 1, ProformaStage.APPROVE);
        employeeInvoices.approve(42L, approver, null);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> employeeInvoices.approve(42L, approver, null))
                .isInstanceOf(com.maharecruitment.gov.in.invoice.exception.TaxInvoiceException.class);
        verify(numbers, times(1)).generate(any());
    }

    private String preview() throws Exception {
        String token = load();
        MvcResult result = mvc.perform(selection("/employee-preview").param("loadToken", token))
                .andExpect(view().name("invoice/employee-tax-invoice-preview")).andReturn();
        assertThat(result.getResponse().getContentAsString()).contains("Assigned on final approval", "Generate Tax Invoice", "Original department",
                "Original address", "27AAKCM6988L1ZG", "billingDetailsForm", "Bank Account Details")
                .contains("employee-billing-preview", ">TAX INVOICE</h3>",
                        "Maharashtra Information Technology Corporation Limited.", "Shared navigation",
                        "alt=\"Tax Invoice QR Code\"", "data:image/png;base64,", "ABCDE1545T", "27ABCDE1545TK1Z7")
                .doesNotContain("id=\"printBtn\"", "PROFORMA INVOICE", ">MahaIT</h3>");
        return token;
    }

    private MockHttpServletRequestBuilder generate(String token) {
        return post(URL + "/invoice").session(session).param("loadToken", token)
                .param("clientGstNumber", "").param("placeOfSupply", "Pune")
                .param("deptRefNumber", "REQ-NEW").param("workOrderDate", "2026-08-15")
                .param("billedTo", "Entered recipient").param("billingAddress", "First line\nSecond line");
    }

    @Test
    void loadMarksAlreadyInvoicedEmployeesAndHidesPreviewWhenNobodyIsBillable() throws Exception {
        when(service.loadProjectEmployees(any())).thenReturn(List.of(new TaxInvoiceEmployeePreviewView(
                1L, "E1", "Alex", "", "Developer", "L1", "", "", "", "Project", null, null, 30,
                "TI-2026-27-00001, 01-09-2026 to 30-09-2026")));
        String html = mvc.perform(selection("/load")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("Already invoiced: TI-2026-27-00001, 01-09-2026 to 30-09-2026",
                "No employee can be billed for the selected period").doesNotContain("id=\"previewEmployeeInvoiceButton\"");
    }

    @Test
    void generateRejectsEmployeeInvoicedMeanwhileWithoutSaving() throws Exception {
        String token = preview();
        when(savedInvoices.findInvoicedEmployees(any(), any(), any())).thenReturn(List.of(
                new EmployeeTaxInvoiceRepository.InvoicedEmployee(1L, "TI-2026-27-00007",
                        LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30))));
        String html = mvc.perform(generate(token)).andExpect(status().isOk())
                .andExpect(view().name("invoice/employee-tax-invoice-preview"))
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("Alex is already invoiced in TI-2026-27-00007 for 01-09-2026 to 30-09-2026");
        verify(savedInvoices, never()).save(any(), any(), any(), any());
        verify(savedInvoices).lockEmployeesForInvoicing(List.of(1L));
    }

    @Test
    void generatesEnteredDetailsAndQrFromPreviewSnapshotWithOptionalGst() throws Exception {
        String token = preview();
        mvc.perform(generate(token).param("totalAmount", "1").param("projectId", "999").principal(() -> "hr@example.com"))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl(URL + "/invoices/42"))
                .andExpect(flash().attributeExists("successMessage"));
        MvcResult result = mvc.perform(get(URL + "/invoices/42")).andExpect(status().isOk()).andReturn();
        assertThat(result.getResponse().getContentAsString()).contains("Assigned on final approval");
        approveSubmittedInvoice();
        result = mvc.perform(get(URL + "/invoices/42")).andExpect(status().isOk()).andReturn();
        TaxInvoiceView finalInvoice = (TaxInvoiceView) result.getModelAndView().getModel().get("invoice");
        assertThat(result.getResponse().getContentAsString())
                .contains("<div class=\"to-name\">Entered recipient</div>",
                        "<div class=\"to-address\">First line\nSecond line</div>");
        assertThat(finalInvoice.getBilledTo()).isEqualTo("Entered recipient");
        assertThat(finalInvoice.getBillingAddress()).isEqualTo("First line\nSecond line");
        assertThat(finalInvoice.getDeptRefNumber()).isEqualTo("REQ-NEW");
        assertThat(finalInvoice.getDeptRefDate()).isEqualTo(LocalDate.of(2026, 8, 15));
        assertThat(finalInvoice.getPlaceOfSupply()).isEqualTo("Pune");
        assertThat(finalInvoice.isClientGstinAvailable()).isFalse();
        assertThat(finalInvoice.getClientGstNumber()).isNull();
        assertThat(finalInvoice.getTotalAmount()).isEqualByComparingTo("1180");
        assertThat(finalInvoice.getTiNumber()).isEqualTo("TI-2026-27-00001");
        assertThat(finalInvoice.getGeneratedByLoginId()).isEqualTo("hr@example.com");
        assertThat(invoice.getBilledTo()).isEqualTo("Original department");
        verify(savedInvoices).save(eq(token), argThat(filter -> filter.getProjectId().equals(2L)), any(), any());
        byte[] png = Base64.getDecoder().decode(finalInvoice.getQrCodeDataUrl().split(",", 2)[1]);
        // The generated PNG contains only the QR symbol, with no rotation or surrounding page.
        var bitmap = new BinaryBitmap(new HybridBinarizer(
                new BufferedImageLuminanceSource(ImageIO.read(new ByteArrayInputStream(png)))));
        String qr = new MultiFormatReader().decode(bitmap, java.util.Map.of(DecodeHintType.PURE_BARCODE, true)).getText();
        assertThat(qr).contains("MAHAIT TAX INVOICE", "REQUEST ID: REQ-NEW", "BILLED TO: Entered recipient", "TOTAL: INR 1180.00");
        assertThat(result.getResponse().getContentAsString()).contains("id=\"printBtn\"", "REQ-NEW")
                .contains(">TAX INVOICE</h3>", "Maharashtra Information Technology Corporation Limited.")
                .doesNotContain("PROFORMA INVOICE")
                .contains(">Back</a>", ">Print</button>")
                .doesNotContain("Generate Tax Invoice", "billingDetailsForm", "Create Another Invoice", "View Generated Invoices");
        verify(service, times(1)).buildEmployeeInvoice(any());
    }

    @Test
    void acceptsShortGstValueAtInvoiceSubmission() throws Exception {
        mvc.perform(generate(preview()).with(req -> {
            req.setParameter("clientGstNumber", "PENDING");
            return req;
        })).andExpect(redirectedUrl(URL + "/invoices/42"));
    }

    @ParameterizedTest
    @CsvSource({"clientGstNumber,1234567890123456", "workOrderDate,not-a-date", "workOrderDate,2026-02-30", "billedTo,' '", "deptRefNumber,' '", "billingAddress,' '", "placeOfSupply,' '"})
    void validationRetainsEnteredFieldsAndPreview(String field, String invalid) throws Exception {
        String token = preview();
        MockHttpServletRequestBuilder request = generate(token);
        request.with(req -> { req.setParameter(field, invalid); return req; });
        MvcResult result = mvc.perform(request).andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("billingDetails", field))
                .andExpect(model().attribute("employeeBillingPreview", true)).andReturn();
        TaxInvoiceBillingDetails retained = (TaxInvoiceBillingDetails) result.getModelAndView().getModel().get("billingDetails");
        if (!field.equals("billingAddress")) assertThat(retained.getBillingAddress()).isEqualTo("First line\nSecond line");
        assertThat(result.getResponse().getContentAsString()).contains("Generate Tax Invoice", "role=\"alert\"", "Shared navigation", "alt=\"Tax Invoice QR Code\"");
        verify(savedInvoices, never()).save(any(), any(), any(), any());
        mvc.perform(generate(token)).andExpect(redirectedUrl(URL + "/invoices/42"));
    }

    @ParameterizedTest
    @CsvSource({"departmentId,3", "subDepartmentId,4", "projectId,5", "startDate,2026-09-02", "endDate,2026-09-29"})
    void changedSelectionRequiresLoadAgain(String field, String changed) throws Exception {
        String token = load();
        mvc.perform(selection("/employee-preview").param("loadToken", token)
                .with(req -> { req.setParameter(field, changed); return req; }))
                .andExpect(view().name("invoice/tax-invoice-generation"))
                .andExpect(model().attributeExists("errorMessage"));
        verify(service, never()).buildEmployeeInvoice(any());
    }

    @Test
    void bypassAndStaleTokensCannotGenerate() throws Exception {
        mvc.perform(generate("missing")).andExpect(model().attributeExists("errorMessage"));
        String loaded = load();
        mvc.perform(generate(loaded)).andExpect(model().attributeExists("errorMessage"));
        String oldPreview = preview();
        load();
        mvc.perform(generate(oldPreview)).andExpect(model().attributeExists("errorMessage"));
        verify(savedInvoices, never()).save(any(), any(), any(), any());
    }

    @Test
    void suppliedGstIsPrintedAndLengthsAreValidated() throws Exception {
        String token = preview();
        mvc.perform(generate(token).with(req -> { req.setParameter("billedTo", "x".repeat(256)); return req; }))
                .andExpect(model().attributeHasFieldErrors("billingDetails", "billedTo"));
        mvc.perform(generate(token).with(req -> { req.setParameter("clientGstNumber", "27AAKCM6988L1ZG"); return req; }))
                .andExpect(redirectedUrl(URL + "/invoices/42"));
        assertThat(employeeInvoices.getInvoice(42L).isClientGstinAvailable()).isTrue();
        assertThat(employeeInvoices.getInvoice(42L).getClientGstNumber()).isEqualTo("27AAKCM6988L1ZG");
    }
    @Test
    void unregisteredDepartmentCanEnterRequiredBillingDetailsAndGenerate() throws Exception {
        invoice.setDepartmentRegistrationId(null);
        invoice.setBilledTo("");
        invoice.setBillingAddress("");
        invoice.setClientGstNumber(null);
        invoice.setClientGstinAvailable(false);
        String token = load();
        mvc.perform(selection("/employee-preview").param("loadToken", token))
                .andExpect(view().name("invoice/employee-tax-invoice-preview"))
                .andExpect(model().attribute("employeeBillingPreview", true));
        mvc.perform(generate(token).with(req -> { req.setParameter("billingAddress", ""); return req; }))
                .andExpect(model().attributeHasFieldErrors("billingDetails", "billingAddress"));
        mvc.perform(generate(token)).andExpect(redirectedUrl(URL + "/invoices/42"));
        TaxInvoiceView saved = employeeInvoices.getInvoice(42L);
        assertThat(saved.getDepartmentRegistrationId()).isNull();
        assertThat(saved.getBilledTo()).isEqualTo("Entered recipient");
        assertThat(saved.getBillingAddress()).isEqualTo("First line\nSecond line");
        assertThat(saved.isClientGstinAvailable()).isFalse();
    }

    @Test
    void repeatSubmissionRedirectsToSameInvoiceAndSavedInvoiceSurvivesSessionExpiry() throws Exception {
        String token = preview();
        mvc.perform(generate(token)).andExpect(redirectedUrl(URL + "/invoices/42"));
        mvc.perform(generate(token)).andExpect(redirectedUrl(URL + "/invoices/42"));
        verify(savedInvoices, times(1)).save(any(), any(), any(), any());
        session.invalidate();
        mvc.perform(get(URL + "/invoices/42")).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(">Back</a>")));
    }

    @Test
    void failedSaveRetainsBillingDetailsAndAllowsRetry() throws Exception {
        String token = preview();
        doThrow(new org.springframework.dao.DataAccessResourceFailureException("Database unavailable"))
                .doAnswer(call -> { savedSnapshot = call.getArgument(3); return 42L; })
                .when(savedInvoices).save(any(), any(), any(), any());
        MvcResult result = mvc.perform(generate(token)).andExpect(status().isOk())
                .andExpect(model().attributeExists("errorMessage"))
                .andExpect(view().name("invoice/employee-tax-invoice-preview")).andReturn();
        assertThat(result.getResponse().getContentAsString()).contains("Unable to save", "Entered recipient", "First line");
        assertThat(invoice.getBilledTo()).isEqualTo("Original department");
        mvc.perform(generate(token)).andExpect(redirectedUrl(URL + "/invoices/42"));
    }

    @Test
    void generatedListRendersSavedInvoiceLinksAndSearchPagination() throws Exception {
        EmployeeTaxInvoiceListItem item = new EmployeeTaxInvoiceListItem(42L, "TI-2026-27-00001",
                LocalDate.now(), "REQ-NEW", "Test Project", "Entered recipient", LocalDate.of(2026, 9, 1),
                LocalDate.of(2026, 9, 30), new BigDecimal("1180"), java.time.LocalDateTime.now());
        when(savedInvoices.findAll(eq("Test"), isNull(), isNull(), isNull(), isNull(), isNull(), any()))
                .thenReturn(new PageImpl<>(List.of(item), PageRequest.of(0, 20), 21));
        MvcResult result = mvc.perform(get(URL + "/invoices").param("search", " Test "))
                .andExpect(status().isOk()).andReturn();
        assertThat(result.getResponse().getContentAsString()).contains("Generated Tax Invoices", "TI-2026-27-00001",
                URL + "/invoices/42", URL + "/invoices/42/pdf", "1,180.00", "Next", "page=1", "search=Test",
                "aria-label=\"Download tax invoice PDF\" data-app-loader=\"off\"");
        when(savedInvoices.findAll(eq(""), isNull(), isNull(), isNull(), isNull(), isNull(), any())).thenReturn(new PageImpl<>(List.of()));
        mvc.perform(get(URL + "/invoices")).andExpect(content().string(
                org.hamcrest.Matchers.containsString("No tax invoices have been generated yet.")));
    }

    @Test
    void approvedTaxInvoiceDownloadsAsAnAttachmentWithItsTaxInvoiceNumber() throws Exception {
        String token = preview();
        mvc.perform(generate(token)).andExpect(redirectedUrl(URL + "/invoices/42"));

        approveSubmittedInvoice();
        byte[] bytes = mvc.perform(get(URL + "/invoices/42/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"TI-2026-27-00001.pdf\""))
                .andReturn().getResponse().getContentAsByteArray();
        var reader = new com.itextpdf.text.pdf.PdfReader(bytes);
        try {
            String page = com.itextpdf.text.pdf.parser.PdfTextExtractor.getTextFromPage(reader, 1);
            assertThat(page).contains("TAX INVOICE", "TI No.: TI-2026-27-00001");
        } finally {
            reader.close();
        }
    }

    @Test
    void generatedListFiltersByDepartmentAndGeneratedMonthAndYear() throws Exception {
        int year = LocalDate.now().getYear();
        EmployeeTaxInvoiceListItem item = new EmployeeTaxInvoiceListItem(42L, "TI-2026-27-00001",
                LocalDate.now(), "REQ-NEW", "Test Project", "Entered recipient", LocalDate.of(2026, 9, 1),
                LocalDate.of(2026, 9, 30), new BigDecimal("1180"), java.time.LocalDateTime.now());
        when(service.getDepartmentOptions()).thenReturn(List.of(new TaxInvoiceGenerationOptionView(7L, "Finance", null, null, null)));
        when(savedInvoices.findAll(eq(""), eq(7L), eq(9), eq(year), isNull(), isNull(), any()))
                .thenReturn(new PageImpl<>(List.of(item), PageRequest.of(0, 20), 21));
        String html = mvc.perform(get(URL + "/invoices").param("departmentId", "7").param("month", "9")
                .param("year", String.valueOf(year))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("TI-2026-27-00001", "Finance", "September",
                "departmentId=7", "month=9", "year=" + year);
        // Out-of-range month and year are ignored rather than failing the page.
        when(savedInvoices.findAll(eq(""), isNull(), isNull(), isNull(), isNull(), isNull(), any())).thenReturn(new PageImpl<>(List.of()));
        mvc.perform(get(URL + "/invoices").param("month", "13").param("year", "1900")).andExpect(status().isOk());
        verify(savedInvoices).findAll(eq(""), isNull(), isNull(), isNull(), isNull(), isNull(), any());
    }

    @Test
    void existingApplicationInvoiceKeepsItsCompanyHeadingAndDocumentTitle() throws Exception {
        invoice.setDocumentTitle("PROFORMA INVOICE");
        when(referenceService.getInvoiceByApplicationId(38L)).thenReturn(invoice);
        MvcResult result = mvc.perform(get("/invoice/tax-invoices/application/38/new"))
                .andExpect(view().name("invoice/tax-invoice-preview")).andReturn();
        assertThat(result.getResponse().getContentAsString()).contains(">MahaIT</h3>", "PROFORMA INVOICE")
                .doesNotContain("billingDetailsForm", "Generate Tax Invoice", "Shared navigation");
    }

}
