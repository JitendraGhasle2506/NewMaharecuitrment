package com.maharecruitment.gov.in.web.invoice;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.flywaydb.core.api.migration.Context;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;

import com.fasterxml.jackson.databind.json.JsonMapper;
import com.maharecruitment.gov.in.invoice.dto.*;
import com.maharecruitment.gov.in.invoice.exception.TaxInvoiceException;
import com.maharecruitment.gov.in.invoice.exception.TaxInvoiceNotFoundException;
import com.maharecruitment.gov.in.invoice.repository.EmployeeTaxInvoiceRepository;
import com.maharecruitment.gov.in.invoice.service.EmployeeTaxInvoiceService;
import com.maharecruitment.gov.in.invoice.service.TaxInvoiceNumberGenerator;
import db.postmigration.V128__employee_tax_invoice_storage;
import db.postmigration.V129__employee_tax_invoice_line;

/** Run against an isolated PostgreSQL instance with -Dinvoice.test.databaseUrl=jdbc:postgresql://... . */
@EnabledIfSystemProperty(named = "invoice.test.databaseUrl", matches = ".+")
class EmployeeTaxInvoicePersistenceTest {
    private JdbcTemplate admin;
    private JdbcTemplate jdbc;
    private String schema;
    private EmployeeTaxInvoiceService service;
    private TaxInvoiceNumberGenerator numbers;
    private TaxInvoiceView preview;
    private TaxInvoiceBillingDetails details;
    private TaxInvoiceGenerationFilter filter;
    private final AtomicInteger sequence = new AtomicInteger();

    @BeforeEach
    void setup() throws Exception {
        String url = System.getProperty("invoice.test.databaseUrl");
        String user = System.getProperty("invoice.test.databaseUser", "invoice_test");
        String password = System.getProperty("invoice.test.databasePassword", "");
        DriverManagerDataSource dataSource = new DriverManagerDataSource(url, user, password);
        admin = new JdbcTemplate(new DriverManagerDataSource(url, user, password));
        schema = "invoice_test_" + UUID.randomUUID().toString().replace("-", "");
        admin.execute("create schema " + schema);
        Properties properties = new Properties();
        properties.setProperty("currentSchema", schema);
        dataSource.setConnectionProperties(properties);
        jdbc = new JdbcTemplate(dataSource);
        try (Connection connection = dataSource.getConnection()) {
            Context context = mock(Context.class);
            when(context.getConnection()).thenReturn(connection);
            V128__employee_tax_invoice_storage migration = new V128__employee_tax_invoice_storage();
            migration.migrate(context);
            migration.migrate(context);
            V129__employee_tax_invoice_line lineMigration = new V129__employee_tax_invoice_line();
            lineMigration.migrate(context);
            lineMigration.migrate(context);
            new db.postmigration.V174__employee_tax_invoice_workflow().migrate(context);
            new db.postmigration.V176__employee_tax_invoice_delete_log().migrate(context);
            try (var statement = connection.createStatement()) {
                statement.execute("""
                        create table employee_proforma_invoice (
                            project_id bigint, period_start date, period_end date, invoice_snapshot text,
                            id bigint primary key, pi_number varchar(30) not null, tax_invoice_id bigint,
                            status varchar(30) not null default 'APPROVED',
                            generated_by varchar(255) not null default 'auditor@example.com',
                            project_name text, billed_to text, pi_date date, last_action_on timestamp
                        )
                        """);
            }
            var proformaLinkMigration = new db.postmigration.V178__preserve_proforma_tax_invoice_link();
            proformaLinkMigration.migrate(context);
            proformaLinkMigration.migrate(context);
            new db.postmigration.V179__employee_tax_invoice_deletion_token_length().migrate(context);
            new db.postmigration.V193__defer_employee_invoice_number().migrate(context);
        }
        numbers = mock(TaxInvoiceNumberGenerator.class);
        when(numbers.generate(any())).thenAnswer(call -> "TI-2026-27-" + sequence.incrementAndGet());
        EmployeeTaxInvoiceService target = new EmployeeTaxInvoiceService(
                new EmployeeTaxInvoiceRepository(new NamedParameterJdbcTemplate(dataSource)), numbers,
                JsonMapper.builder().findAndAddModules().build(),
                mock(com.maharecruitment.gov.in.invoice.service.InvoiceGstService.class));
        ProxyFactory proxy = new ProxyFactory(target);
        proxy.addAdvice(new TransactionInterceptor(new DataSourceTransactionManager(dataSource),
                new AnnotationTransactionAttributeSource()));
        service = (EmployeeTaxInvoiceService) proxy.getProxy();
        preview = TaxInvoiceView.builder().tiNumber("DRAFT").projectName("Project 100%_done")
                .tiDate(LocalDate.now()).deptRefDate(LocalDate.of(2026, 9, 1)).billedTo("Department")
                .billingAddress("Billing address").requestId("REQ-1").placeOfSupply("Maharashtra")
                .totalAmount(new BigDecimal("1180.00")).totalAmountDisplay("1,180.00")
                .lineItems(List.of(TaxInvoiceLineItemView.builder().lineNumber(1)
                        .description("Employee One - Developer").totalAmount(new BigDecimal("1000.00"))
                        .ratePerMonth(new BigDecimal("1000.00")).employeeCode("EMP-1").employeeName("Employee One")
                        .designationName("Developer").levelCode("L1")
                        .billedFrom(LocalDate.of(2026, 9, 1)).billedTo(LocalDate.of(2026, 9, 30)).build()))
                .build();
        details = TaxInvoiceBillingDetails.from(preview);
        filter = new TaxInvoiceGenerationFilter();
        filter.setDepartmentId(1L);
        filter.setProjectId(2L);
        filter.setStartDate(LocalDate.of(2026, 9, 1));
        filter.setEndDate(LocalDate.of(2026, 9, 30));
    }

    @AfterEach
    void cleanup() {
        if (admin != null && schema != null) {
            admin.execute("drop schema " + schema + " cascade");
        }
    }

    /** Each token bills its own employee so tests that save many invoices do not overlap. */
    private long generate(String token) {
        return generate(token, Math.floorMod(token.hashCode(), 1_000_000L) + 1);
    }

    private long generate(String token, long employeeId) {
        preview.getLineItems().getFirst().setEmployeeId(employeeId);
        return service.generate(token, filter, preview, details, "hr@example.com");
    }

    private void bill(LocalDate from, LocalDate to) {
        preview.getLineItems().getFirst().setBilledFrom(from);
        preview.getLineItems().getFirst().setBilledTo(to);
    }

    @Test
    void savesOneLinePerBilledEmployeeInItsOwnTable() {
        long id = generate(UUID.randomUUID().toString(), 500L);
        var line = jdbc.queryForMap("select * from employee_tax_invoice_line where employee_tax_invoice_id = ?", id);
        assertThat(line).containsEntry("employee_id", 500L).containsEntry("employee_code", "EMP-1")
                .containsEntry("employee_name", "Employee One").containsEntry("designation_name", "Developer")
                .containsEntry("level_code", "L1")
                .containsEntry("billed_from", java.sql.Date.valueOf(LocalDate.of(2026, 9, 1)))
                .containsEntry("billed_to", java.sql.Date.valueOf(LocalDate.of(2026, 9, 30)));
        assertThat((BigDecimal) line.get("amount")).isEqualByComparingTo("1000.00");
    }

    @Test
    void employeeCannotBeInvoicedTwiceForOverlappingDaysButCanForNextPeriod() {
        generate(UUID.randomUUID().toString(), 500L);
        bill(LocalDate.of(2026, 9, 15), LocalDate.of(2026, 10, 15));
        assertThatThrownBy(() -> generate(UUID.randomUUID().toString(), 500L))
                .isInstanceOf(TaxInvoiceException.class)
                .hasMessageContaining("Employee One is already invoiced in a pending tax invoice for 01-09-2026 to 30-09-2026");
        assertThat(service.findInvoicedEmployees(List.of(500L, 501L), LocalDate.of(2026, 9, 30),
                LocalDate.of(2026, 9, 30))).containsOnlyKeys(500L);

        bill(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31));
        generate(UUID.randomUUID().toString(), 500L);
        assertThat(jdbc.queryForObject("select count(*) from employee_tax_invoice_line where employee_id = 500",
                Long.class)).isEqualTo(2L);
    }

    @Test
    void numberingWaitsForApprovalAndUpdatesBothSnapshotAndList() {
        long id = generate(UUID.randomUUID().toString());
        var reviewer = new com.maharecruitment.gov.in.invoice.proforma.ProformaActor("reviewer", 2,
                com.maharecruitment.gov.in.invoice.proforma.ProformaStage.REVIEW);
        var approver = new com.maharecruitment.gov.in.invoice.proforma.ProformaActor("approver", 1,
                com.maharecruitment.gov.in.invoice.proforma.ProformaStage.APPROVE);
        service.forward(id, reviewer, null);
        assertThat(sequence.get()).isZero();
        assertThat(service.getInvoice(id).getTiNumber()).isNull();
        service.approve(id, approver, null);
        assertThat(service.getInvoice(id).getTiNumber()).isEqualTo("TI-2026-27-1");
        assertThat(jdbc.queryForObject("select ti_number from employee_tax_invoice where id = ?", String.class, id))
                .isEqualTo("TI-2026-27-1");
        assertThatThrownBy(() -> service.approve(id, approver, null)).isInstanceOf(TaxInvoiceException.class);
        assertThat(sequence.get()).isOne();
    }

    @Test
    void savesSnapshotListsItAndReopensWithoutOriginalPreview() {
        details.setBillingAddress("Line one\nLine two");
        long id = generate(UUID.randomUUID().toString());
        preview.getLineItems().getFirst().setDescription("Changed after generation");
        preview.setTotalAmount(BigDecimal.ONE);
        TaxInvoiceView saved = service.getInvoice(id);
        assertThat(saved.getTotalAmount()).isEqualByComparingTo("1180.00");
        assertThat(saved.getBillingAddress()).isEqualTo("Line one\nLine two");
        assertThat(saved.getLineItems().getFirst().getDescription()).isEqualTo("Employee One - Developer");
        assertThat(saved.getGeneratedByLoginId()).isEqualTo("hr@example.com");
        assertThat(saved.getTiNumber()).isNull();
        assertThat(service.list("", null, null, null, 0).getContent()).extracting(EmployeeTaxInvoiceListItem::id).containsExactly(id);
        assertThat(service.list("100%_", null, null, null, 0).getTotalElements()).isEqualTo(1);
        assertThat(service.list("missing", null, null, null, 0).getContent()).isEmpty();
        assertThatThrownBy(() -> service.getInvoice(-1L)).isInstanceOf(TaxInvoiceNotFoundException.class);
    }

    @Test
    void failedNumberingRollsBackApproval() {
        long id = generate(UUID.randomUUID().toString());
        service.forward(id, new com.maharecruitment.gov.in.invoice.proforma.ProformaActor("reviewer", 2,
                com.maharecruitment.gov.in.invoice.proforma.ProformaStage.REVIEW), null);
        var approver = new com.maharecruitment.gov.in.invoice.proforma.ProformaActor("approver", 1,
                com.maharecruitment.gov.in.invoice.proforma.ProformaStage.APPROVE);
        when(numbers.generate(any())).thenThrow(new TaxInvoiceException("Sequence unavailable"));
        assertThatThrownBy(() -> service.approve(id, approver, null)).hasMessage("Sequence unavailable");
        assertThat(service.workflow(id).status()).isEqualTo(
                com.maharecruitment.gov.in.invoice.proforma.ProformaStatus.PENDING_APPROVAL);
        assertThat(service.getInvoice(id).getTiNumber()).isNull();
        assertThat(service.history(id)).noneMatch(action -> "APPROVED".equals(action.action()));
    }

    @Test
    void duplicateSubmissionReturnsOriginalInvoiceWithoutOverwritingBillingDetails() {
        String token = UUID.randomUUID().toString();
        long id = generate(token);
        details.setBilledTo("Changed recipient");
        assertThat(generate(token)).isEqualTo(id);
        assertThat(service.getInvoice(id).getBilledTo()).isEqualTo("Department");
        assertThat(service.list("", null, null, null, 0).getTotalElements()).isEqualTo(1);
        verifyNoInteractions(numbers);
    }

    @Test
    void concurrentSubmissionsSaveExactlyOneInvoice() throws Exception {
        // The per-employee lock makes the second request wait, then return the invoice the first one saved.
        CyclicBarrier bothReady = new CyclicBarrier(2);
        String token = UUID.randomUUID().toString();
        preview.getLineItems().getFirst().setEmployeeId(700L);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> {
                bothReady.await(10, TimeUnit.SECONDS);
                return service.generate(token, filter, preview, details, "hr@example.com");
            });
            var second = executor.submit(() -> {
                bothReady.await(10, TimeUnit.SECONDS);
                return service.generate(token, filter, preview, details, "hr@example.com");
            });
            assertThat(first.get(15, TimeUnit.SECONDS)).isEqualTo(second.get(15, TimeUnit.SECONDS));
        }
        assertThat(jdbc.queryForObject("select count(*) from employee_tax_invoice", Long.class)).isEqualTo(1L);
        assertThat(jdbc.queryForObject("select count(*) from employee_tax_invoice_line", Long.class)).isEqualTo(1L);
    }

    @Test
    void concurrentDifferentPreviewsCannotBothBillTheSameEmployee() throws Exception {
        CyclicBarrier bothReady = new CyclicBarrier(2);
        preview.getLineItems().getFirst().setEmployeeId(800L);
        try (var executor = Executors.newFixedThreadPool(2)) {
            List<java.util.concurrent.Future<Long>> results = List.of(
                    executor.submit(() -> {
                        bothReady.await(10, TimeUnit.SECONDS);
                        return service.generate(UUID.randomUUID().toString(), filter, preview, details, "a@example.com");
                    }),
                    executor.submit(() -> {
                        bothReady.await(10, TimeUnit.SECONDS);
                        return service.generate(UUID.randomUUID().toString(), filter, preview, details, "b@example.com");
                    }));
            long failures = results.stream().filter(result -> {
                try {
                    result.get(15, TimeUnit.SECONDS);
                    return false;
                } catch (java.util.concurrent.ExecutionException ex) {
                    return ex.getCause() instanceof TaxInvoiceException;
                } catch (Exception ex) {
                    throw new IllegalStateException(ex);
                }
            }).count();
            assertThat(failures).isEqualTo(1);
        }
        assertThat(jdbc.queryForObject("select count(*) from employee_tax_invoice_line where employee_id = 800",
                Long.class)).isEqualTo(1L);
    }

    @Test
    void failedSaveRollsBackAndSameDraftCanBeRetried() {
        String token = UUID.randomUUID().toString();
        details.setBilledTo("x".repeat(256));
        assertThatThrownBy(() -> generate(token)).isInstanceOf(org.springframework.dao.DataAccessException.class);
        assertThat(service.list("", null, null, null, 0).getTotalElements()).isZero();
        assertThat(preview.getBilledTo()).isEqualTo("Department");
        details.setBilledTo("Corrected recipient");
        assertThat(service.getInvoice(generate(token)).getBilledTo()).isEqualTo("Corrected recipient");
    }

    @Test
    void listsNewestInvoicesInBoundedPagesAndDoesNotTreatSearchWildcardsAsPatterns() {
        for (int i = 0; i < 21; i++) {
            generate(UUID.randomUUID().toString());
        }
        assertThat(service.list("", null, null, null, 0).getNumberOfElements()).isEqualTo(20);
        assertThat(service.list("", null, null, null, 1).getNumberOfElements()).isEqualTo(1);
        assertThat(service.list("100%_", null, null, null, 0).getTotalElements()).isEqualTo(21);
        assertThat(service.list("100%Z", null, null, null, 0).getTotalElements()).isZero();
        assertThat(service.list("", null, null, null, -1).getNumber()).isZero();
    }

    @Test
    void cancelsApprovedDirectInvoiceAndReleasesEmployeeBillingDays() {
        String token = UUID.randomUUID().toString();
        long id = generate(token, 500L);
        var approver = new com.maharecruitment.gov.in.invoice.proforma.ProformaActor(
                "auditor@example.com", 1, com.maharecruitment.gov.in.invoice.proforma.ProformaStage.APPROVE);

        jdbc.update("update employee_tax_invoice set status = 'APPROVED' where id = ?", id);
        service.cancel(id, approver, "Billing correction");

        assertThat(jdbc.queryForObject("select generation_token from employee_tax_invoice where id = ?",
                String.class, id)).isEqualTo(token);
        assertThat(service.workflow(id).status()).isEqualTo(
                com.maharecruitment.gov.in.invoice.proforma.ProformaStatus.CANCELLED);
        assertThat(service.history(id)).anyMatch(action -> "CANCELLED".equals(action.action()));
        assertThat(generate(UUID.randomUUID().toString(), 500L)).isNotEqualTo(id);
    }

    @Test
    void cancellationMakesProformaAvailableForReplacement() {
        long converted = generate("PI-7", 500L);
        long direct = generate(UUID.randomUUID().toString(), 501L);
        jdbc.update("insert into employee_proforma_invoice (id, pi_number, tax_invoice_id) values (7, ?, ?)",
                "PI-1226-00007", converted);

        var sources = service.list("", null, null, null, 0).getContent();
        assertThat(sources).filteredOn(item -> item.id().equals(converted))
                .extracting(EmployeeTaxInvoiceListItem::proformaNumber).containsExactly("PI-1226-00007");
        assertThat(sources).filteredOn(item -> item.id().equals(direct))
                .extracting(EmployeeTaxInvoiceListItem::proformaNumber).containsExactly((String) null);

        var template = new NamedParameterJdbcTemplate(jdbc);
        var proformas = new com.maharecruitment.gov.in.invoice.proforma.ProformaInvoiceRepository(template);
        assertThat(proformas.findAvailableForTaxInvoice(null)).isEmpty();
        jdbc.update("update employee_tax_invoice set status = 'APPROVED' where id = ?", converted);
        var approver = new com.maharecruitment.gov.in.invoice.proforma.ProformaActor(
                "auditor@example.com", 1, com.maharecruitment.gov.in.invoice.proforma.ProformaStage.APPROVE);
        service.cancel(converted, approver, "Billing correction");
        assertThat(jdbc.queryForObject("select tax_invoice_id from employee_proforma_invoice where id = 7",
                Long.class)).isEqualTo(converted);
        assertThat(proformas.findAvailableForTaxInvoice(null)).hasSize(1);
        long replacement = generate("PI-7-after-" + converted, 500L);
        assertThat(replacement).isNotEqualTo(converted);
        assertThat(proformas.linkTaxInvoice(7L, replacement)).isTrue();
        assertThat(proformas.findAvailableForTaxInvoice(null)).isEmpty();
        assertThat(proformas.linkTaxInvoice(7L, direct)).isFalse();
    }

    @Test
    void proformaReservesEmployeeDaysUntilConversion() throws Exception {
        var line = preview.getLineItems().getFirst();
        line.setEmployeeId(501L);
        line.setBilledTo(LocalDate.of(2026, 9, 15));
        jdbc.update("""
                insert into employee_proforma_invoice
                    (id, pi_number, project_id, period_start, period_end, invoice_snapshot)
                values (7, 'PI-7', 2, date '2026-09-01', date '2026-09-30', ?)
                """, JsonMapper.builder().findAndAddModules().build().writeValueAsString(preview));
        line.setBilledFrom(LocalDate.of(2026, 9, 15));
        assertThatThrownBy(() -> service.checkProformaDays(2L, preview.getLineItems()))
                .isInstanceOf(TaxInvoiceException.class).hasMessageContaining("proforma");
        assertThatThrownBy(() -> generate(UUID.randomUUID().toString(), 501L))
                .isInstanceOf(TaxInvoiceException.class).hasMessageContaining("proforma");
        service.checkProformaDays(3L, preview.getLineItems());
        line.setBilledFrom(LocalDate.of(2026, 9, 16));
        line.setBilledTo(LocalDate.of(2026, 9, 30));
        service.checkProformaDays(2L, preview.getLineItems());
        line.setBilledFrom(LocalDate.of(2026, 9, 1));
        line.setBilledTo(LocalDate.of(2026, 9, 15));
        service.generateFromProforma("PI-7", filter, preview, details, "auditor@example.com");
        assertThatThrownBy(() -> service.generateFromProforma("PI-8", filter, preview, details, "auditor@example.com"))
                .isInstanceOf(TaxInvoiceException.class).hasMessageContaining("already invoiced");
    }

    @Test
    void rejectsUnbillablePreviewWithoutWritingAnInvoice() {
        preview.setLineItems(List.of());
        assertThatThrownBy(() -> service.generate(UUID.randomUUID().toString(), filter, preview, details,
                "hr@example.com")).isInstanceOf(TaxInvoiceException.class);
        assertThat(service.list("", null, null, null, 0).getTotalElements()).isZero();
        verifyNoInteractions(numbers);
    }
}
