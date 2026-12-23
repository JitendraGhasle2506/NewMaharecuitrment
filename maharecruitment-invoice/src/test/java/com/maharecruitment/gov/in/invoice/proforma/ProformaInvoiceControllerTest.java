package com.maharecruitment.gov.in.invoice.proforma;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.view.ThymeleafViewResolver;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import com.fasterxml.jackson.databind.json.JsonMapper;
import com.maharecruitment.gov.in.auth.entity.User;
import com.maharecruitment.gov.in.auth.repository.UserRepository;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceLineItemView;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceView;
import com.maharecruitment.gov.in.invoice.service.DepartmentTaxInvoiceGenerationService;

class ProformaInvoiceControllerTest {

    private static final String URL = "/invoice/proforma";
    private final DepartmentTaxInvoiceGenerationService generation = mock(DepartmentTaxInvoiceGenerationService.class);
    private final ProformaInvoiceRepository repository = mock(ProformaInvoiceRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final ProformaLevelStageRepository levelRepository = mock(ProformaLevelStageRepository.class);
    private final JsonMapper mapper = JsonMapper.builder().findAndAddModules().build();
    private MockMvc mvc;
    private MockHttpSession session;
    private TaxInvoiceView invoice;

    @BeforeEach
    void setUp() {
        ClassLoaderTemplateResolver templates = new ClassLoaderTemplateResolver();
        templates.setPrefix("templates/");
        templates.setSuffix(".html");
        templates.setTemplateMode("HTML");
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(templates);
        ThymeleafViewResolver views = new ThymeleafViewResolver();
        views.setTemplateEngine(engine);
        mvc = MockMvcBuilders.standaloneSetup(new ProformaInvoiceController(generation,
                new ProformaInvoiceService(repository, mapper, mock(com.maharecruitment.gov.in.invoice.service.EmployeeTaxInvoiceService.class)), new ProformaActorResolver(users, new ProformaLevelStageService(levelRepository, users)),
                new ProformaLevelStageService(levelRepository, users))).setViewResolvers(views).build();
        session = new MockHttpSession();
        invoice = TaxInvoiceView.builder().tiNumber("EMP-1").tiDate(LocalDate.of(2026, 12, 8))
                .deptRefDate(LocalDate.of(2026, 12, 1)).clientGstinAvailable(false).placeOfSupply("Maharashtra")
                .billedTo("Original department").billingAddress("Original address")
                .baseAmount(new BigDecimal("1000")).totalAmount(new BigDecimal("1180"))
                .totalAmountDisplay("1,180.00").baseAmountDisplay("1,000.00").sgstRateDisplay("9")
                .sgstAmountDisplay("90.00").cgstRateDisplay("9").cgstAmountDisplay("90.00")
                .amountInWords("One Thousand").companyName("MahaIT").panNumber("ABCDE1545T")
                .gstNumber("27ABCDE1545TK1Z7").build();
        invoice.setProjectName("Test Project");
        invoice.setLineItems(List.of(TaxInvoiceLineItemView.builder().description("Alex - Developer").quantity(1)
                .totalAmount(new BigDecimal("1000")).ratePerMonth(new BigDecimal("1000"))
                .requiredPeriodDisplay("01-12-2026 to 08-12-2026").designationName("Developer").levelCode("L1")
                .ratePerMonthDisplay("1,000.00").totalAmountDisplay("1,000.00").employeeId(1L)
                .billedFrom(LocalDate.of(2026, 12, 1)).billedTo(LocalDate.of(2026, 12, 8)).build()));
        when(generation.buildProformaInvoice(any())).thenReturn(invoice);
        when(generation.loadProjectEmployees(any())).thenReturn(List.of());
        when(repository.history(7L)).thenReturn(List.of(new ProformaActionView("SUBMITTED", "gen@x.org", 3, null,
                java.time.LocalDateTime.of(2026, 12, 8, 18, 0), ProformaStatus.PENDING_REVIEW)));
    }

    private UsernamePasswordAuthenticationToken auditor(String login, Integer level) {
        User user = new User();
        user.setAuditorLevel(level);
        when(users.findByEmailIgnoreCaseAndActiveTrue(login)).thenReturn(Optional.of(user));
        return new UsernamePasswordAuthenticationToken(login, "x", List.of(new SimpleGrantedAuthority("ROLE_FINANCE")));
    }

    private Long taxInvoiceId;

    private void stored(ProformaStatus status, String remark) throws Exception {
        invoice.setTiNumber("PI-1226-00001");
        when(repository.findById(7L)).thenReturn(Optional.of(new ProformaInvoiceRecord(7L, "PI-1226-00001", status,
                "gen@x.org", new BigDecimal("1180"), remark, mapper.writeValueAsString(invoice), taxInvoiceId)));
    }

    @Test
    void generatorFlowCreatesTheProformaAndRedirectsToIt() throws Exception {
        var generator = auditor("gen@x.org", 3);
        String form = mvc.perform(get(URL + "/generate").principal(generator)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(form).contains("Generate Proforma Invoice", URL + "/generate/load", "Proforma Invoices");

        var load = mvc.perform(post(URL + "/generate/load").principal(generator).session(session)
                .param("departmentId", "1").param("projectId", "2").param("startDate", "2026-12-01")
                .param("endDate", "2026-12-08")).andReturn();
        String token = (String) load.getModelAndView().getModel().get("loadToken");

        String preview = mvc.perform(post(URL + "/generate/preview").principal(generator).session(session)
                .param("departmentId", "1").param("projectId", "2").param("startDate", "2026-12-01")
                .param("endDate", "2026-12-08").param("loadToken", token)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(preview).contains(">PROFORMA INVOICE</h3>", "PI No.:", "Assigned when submitted",
                URL + "/generate/submit", "Generate and send for review").doesNotContain("TAX INVOICE");

        when(repository.findIdByToken(token)).thenReturn(Optional.empty());
        when(repository.nextSequence(2026)).thenReturn(1);
        when(repository.insert(any(), any(), any(), anyInt(), anyInt(), any(), any())).thenReturn(7L);
        mvc.perform(post(URL + "/generate/submit").principal(generator).session(session).param("loadToken", token)
                .param("placeOfSupply", "Pune").param("deptRefNumber", "WO-1").param("workOrderDate", "2026-12-01")
                .param("billedTo", "Dept").param("billingAddress", "Address"))
                .andExpect(redirectedUrl(URL + "/7"));
    }

    @Test
    void reviewerSeesForwardAndReturnButNotApprove() throws Exception {
        stored(ProformaStatus.PENDING_REVIEW, null);
        String html = mvc.perform(get(URL + "/7").principal(auditor("rev@x.org", 2))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("PI-1226-00001", "Available for review", "Forward for approval",
                "Return to generator", "SUBMITTED").doesNotContain(">Approve</button>");
    }

    @Test
    void approverSeesApproveWhenPendingApproval() throws Exception {
        stored(ProformaStatus.PENDING_APPROVAL, null);
        String html = mvc.perform(get(URL + "/7").principal(auditor("app@x.org", 1))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("Available for approval", ">Approve</button>", "Return to generator")
                .doesNotContain("Forward for approval");
    }

    @Test
    void generatorSeesReturnRemarkAndCanCorrectAndResubmit() throws Exception {
        stored(ProformaStatus.RETURNED, "Please fix the GST number");
        String html = mvc.perform(get(URL + "/7").principal(auditor("gen@x.org", 3))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("Returned for correction", "Please fix the GST number", "Resubmit for review",
                URL + "/7/resubmit", "name=\"remark\"").doesNotContain("Forward for approval");
    }

    @Test
    void approvedProformaOffersTheTaxInvoiceToItsGeneratorOnlyUntilOneExists() throws Exception {
        stored(ProformaStatus.APPROVED, null);
        String html = mvc.perform(get(URL + "/7").principal(auditor("gen@x.org", 3))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("Approved", URL + "/7/tax-invoice", ">Generate Tax Invoice</button>",
                "Generate Tax Invoices").doesNotContain("View tax invoice");

        when(levelRepository.findAll()).thenReturn(java.util.Map.of(2, new ProformaLevelStageRepository.StoredLevel("REVIEW", false)));
        String reviewer = mvc.perform(get(URL + "/7").principal(auditor("rev@x.org", 2))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(reviewer).doesNotContain(URL + "/7/tax-invoice");

        when(levelRepository.findAll()).thenReturn(java.util.Map.of());
        taxInvoiceId = 42L;
        stored(ProformaStatus.APPROVED, null);
        String linked = mvc.perform(get(URL + "/7").principal(auditor("gen@x.org", 3))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(linked).contains("View tax invoice", "/invoice/tax-invoices/generate/invoices/42")
                .doesNotContain(URL + "/7/tax-invoice");
    }

    @Test
    void levelOneSeesAndSavesTheLevelSettingsOthersAreDenied() throws Exception {
        String page = mvc.perform(get(URL + "/settings").principal(auditor("app@x.org", 1))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(page).contains("Proforma Invoice Level Settings", "stage_2", "stage_3", "No access",
                "Level 1 always approves").doesNotContain("stage_4", "stage_5", "Level 4", "Level 5");

        mvc.perform(post(URL + "/settings").principal(auditor("app@x.org", 1)).param("stage_1", "APPROVE")
                .param("stage_2", "REVIEW").param("stage_3", "REVIEW")
                .param("tax_1", "true")).andExpect(redirectedUrl(URL + "/settings"));
        org.mockito.Mockito.verify(levelRepository).upsert(3, ProformaStage.REVIEW, false, "app@x.org");

        String invalid = mvc.perform(post(URL + "/settings").principal(auditor("app@x.org", 1))
                .param("stage_1", "APPROVE").param("stage_2", "GENERATE").param("stage_3", "GENERATE")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(invalid).contains("At least one level must review");

        try {
            mvc.perform(get(URL + "/settings").principal(auditor("rev@x.org", 2)));
            throw new AssertionError("expected access denied");
        } catch (jakarta.servlet.ServletException ex) {
            assertThat(ex.getCause()).isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        }
    }

    @Test
    void aLevelSetToNoAccessCannotOpenProformaInvoices() throws Exception {
        when(levelRepository.findAll()).thenReturn(java.util.Map.of(5, new ProformaLevelStageRepository.StoredLevel("NONE", true)));
        try {
            mvc.perform(get(URL).principal(auditor("low@x.org", 5)));
            throw new AssertionError("expected access denied");
        } catch (jakarta.servlet.ServletException ex) {
            assertThat(ex.getCause()).isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        }
    }

    @Test
    void financeSettingsAreNotDuplicatedOnTheList() throws Exception {
        when(repository.count(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any())).thenReturn(0L);
        String html = mvc.perform(get(URL).principal(auditor("app@x.org", 1))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).doesNotContain(URL + "/settings", "/auditor/gst-master", "Level settings", "GST Master");
        String reviewer = mvc.perform(get(URL).principal(auditor("rev@x.org", 2))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(reviewer).doesNotContain(URL + "/settings");
    }

    @Test
    void otherGeneratorsCanReadApprovedProformasWithoutConvertingThem() throws Exception {
        stored(ProformaStatus.APPROVED, null);
        String html = mvc.perform(get(URL + "/7").principal(auditor("other@x.org", 4)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(html).contains("Approved").doesNotContain(URL + "/7/tax-invoice");
    }

    @Test
    void otherGeneratorsCannotOpenSomeoneElsesPendingProforma() throws Exception {
        stored(ProformaStatus.PENDING_REVIEW, null);
        var other = auditor("other@x.org", 4);
        try {
            mvc.perform(get(URL + "/7").principal(other));
            throw new AssertionError("expected access denied");
        } catch (jakarta.servlet.ServletException ex) {
            assertThat(ex.getCause()).isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        }
    }

    @Test
    void approvedListShowsGenerationDetails() throws Exception {
        var filter = new ProformaInvoiceFilter(ProformaStatus.APPROVED, null, null, null);
        when(repository.count(null, filter)).thenReturn(1L);
        when(repository.list(null, filter, 25, 0)).thenReturn(List.of(new ProformaInvoiceListItem(
                7L, "PI-1226-00001", LocalDate.of(2026, 12, 8), "Project", "Dept", LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 8), BigDecimal.TEN, ProformaStatus.APPROVED, "other@x.org",
                java.time.LocalDateTime.of(2026, 12, 8, 14, 35), null)));
        String html = mvc.perform(get(URL + "?status=APPROVED&month=&fromDate=&toDate=&search=&size=25")
                .principal(auditor("gen@x.org", 3))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("Approved invoices from all users", "PI-1226-00001",
                "Generated by other@x.org", "08 Dec 2026, 14:35");
    }

    @Test
    void listRendersForEachRole() throws Exception {
        when(repository.count(org.mockito.ArgumentMatchers.eq("gen@x.org"), org.mockito.ArgumentMatchers.any())).thenReturn(1L);
        when(repository.list(org.mockito.ArgumentMatchers.eq("gen@x.org"), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyInt())).thenReturn(List.of(new ProformaInvoiceListItem(7L, "PI-1226-00001",
                LocalDate.of(2026, 12, 8), "Test Project", "Dept", LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 8), new BigDecimal("1180"), ProformaStatus.RETURNED, "gen@x.org", null,
                "Fix GST")));
        String html = mvc.perform(get(URL).principal(auditor("gen@x.org", 3))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("name=\"search\"", "name=\"fromDate\"", "name=\"toDate\"", "name=\"size\"",
                URL + "/export", "PI-1226-00001", "Returned for correction", "Remark: Fix GST", "Correct",
                URL + "/7/pdf", "aria-label=\"Download PDF\" data-app-loader=\"off\"",
                "Generate Proforma Invoice");
        String reviewerHtml = mvc.perform(get(URL).principal(auditor("rev@x.org", 2))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(reviewerHtml).doesNotContain("Generate Proforma Invoice");
    }
}
