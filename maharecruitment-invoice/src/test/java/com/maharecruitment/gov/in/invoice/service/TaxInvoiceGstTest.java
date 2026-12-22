package com.maharecruitment.gov.in.invoice.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.maharecruitment.gov.in.department.entity.DepartmentTaxRateMasterEntity;
import com.maharecruitment.gov.in.department.repository.DepartmentTaxRateMasterRepository;

class TaxInvoiceGstTest {
    private final TaxInvoiceAmountCalculator calculator = new TaxInvoiceAmountCalculator();

    @Test
    void maharashtraUsesTwoEqualComponentsFromTheMaster() {
        var result = calculator.calculateGst(new BigDecimal("399349.00"), "27AABCM3129H1DW",
                List.of(rate("CGST", "9"), rate("SGST", "9")));

        assertEquals(new BigDecimal("9.0000"), result.sgstRate());
        assertEquals(new BigDecimal("35941.41"), result.sgstAmount());
        assertEquals(result.sgstRate(), result.cgstRate());
        assertEquals(result.sgstAmount(), result.cgstAmount());
        assertNull(result.igstRate());
    }

    @Test
    void interstateCombinesTheConfiguredRatesBeforeRounding() {
        var result = calculator.calculateGst(new BigDecimal("100.05"), "29AABCM3129H1DW",
                List.of(rate("CGST", "6"), rate("SGST", "6")));

        assertEquals(new BigDecimal("12.0000"), result.igstRate());
        assertEquals(new BigDecimal("12.01"), result.igstAmount());
        assertEquals(new BigDecimal("112.06"), result.totalAmount());
        assertEquals(new BigDecimal("0.00"), result.cgstAmount());
        assertEquals(new BigDecimal("0.00"), result.sgstAmount());
    }

    @Test
    void missingGstinUsesTheDefaultMaharashtraSplit() {
        var result = calculator.calculateGst(new BigDecimal("100.00"), null, List.of());

        assertEquals(new BigDecimal("9.0000"), result.sgstRate());
        assertEquals(new BigDecimal("9.0000"), result.cgstRate());
        assertEquals(new BigDecimal("118.00"), result.totalAmount());
        assertNull(result.igstRate());
    }

    @Test
    void scheduledRateFitsBetweenExistingEffectiveDates() {
        var repository = mock(DepartmentTaxRateMasterRepository.class);
        var service = new InvoiceGstService(repository, calculator, new TaxInvoiceDisplayFormatter(),
                new IndianCurrencyToWordsConverter());
        var start = LocalDate.of(2027, 1, 15);
        var nextStart = LocalDate.of(2027, 4, 1);
        var currentCgst = rate("CGST", "9");
        var currentSgst = rate("SGST", "9");
        var nextCgst = rate("CGST", "7");
        var nextSgst = rate("SGST", "7");
        for (var current : List.of(currentCgst, currentSgst)) {
            current.setEffectiveFrom(start.minusMonths(1));
            current.setEffectiveTo(nextStart.minusDays(1));
        }
        nextCgst.setEffectiveFrom(nextStart);
        nextSgst.setEffectiveFrom(nextStart);
        when(repository.findAll()).thenReturn(List.of(currentCgst, currentSgst, nextCgst, nextSgst));

        service.updateRate(new BigDecimal("12"), start);

        assertEquals(start.minusDays(1), currentCgst.getEffectiveTo());
        assertEquals(start.minusDays(1), currentSgst.getEffectiveTo());
        var saved = ArgumentCaptor.forClass(DepartmentTaxRateMasterEntity.class);
        verify(repository, times(2)).save(saved.capture());
        when(repository.findAll()).thenReturn(saved.getAllValues());
        assertEquals(List.of(new InvoiceGstService.SavedRate(start, "12")), service.savedRates());
        for (var component : saved.getAllValues()) {
            assertEquals(start, component.getEffectiveFrom());
            assertEquals(nextStart.minusDays(1), component.getEffectiveTo());
            assertEquals(new BigDecimal("6"), component.getRatePercentage());
        }
    }

    private DepartmentTaxRateMasterEntity rate(String code, String rate) {
        var row = new DepartmentTaxRateMasterEntity();
        row.setTaxCode(code);
        row.setRatePercentage(new BigDecimal(rate));
        return row;
    }
}
