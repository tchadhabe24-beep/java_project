package com.campus.energy.service;

import com.campus.energy.service.timeseries.CsvProfileImportService;
import com.campus.energy.service.timeseries.TimeSeriesStep;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CsvProfileImportServiceTest {

    private CsvProfileImportService csvService;

    @BeforeEach
    void setUp() {
        csvService = new CsvProfileImportService();
    }

    @Test
    @DisplayName("Parse valid CSV profile stream")
    void testParseValidCsv() {
        String csv = "timestamp,solar_factor,wind_factor,academic_factor,hostel_factor,lab_factor,lighting_factor,utility_factor,grid_tariff\n" +
                "2026-06-15T12:00:00,0.85,0.40,0.90,0.45,0.80,0.02,0.50,0.14\n" +
                "2026-06-15T13:00:00,0.92,0.45,0.88,0.42,0.80,0.02,0.55,0.14\n";

        ByteArrayInputStream in = new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8));
        List<TimeSeriesStep> steps = csvService.parseCsv(in);

        assertEquals(2, steps.size());
        assertEquals(0.85, steps.get(0).getSolarGenerationFactor(), 0.001);
        assertEquals(0.92, steps.get(1).getSolarGenerationFactor(), 0.001);
        assertEquals(0.14, steps.get(0).getGridTariffPerKwh(), 0.001);
    }

    @Test
    @DisplayName("Generate sample CSV template contains valid header and rows")
    void testGenerateSampleTemplate() {
        String template = csvService.generateSampleCsvContent();
        assertNotNull(template);
        assertTrue(template.startsWith("timestamp,solar_factor,wind_factor"));

        // Verify template itself is self-validating and parseable
        ByteArrayInputStream in = new ByteArrayInputStream(template.getBytes(StandardCharsets.UTF_8));
        List<TimeSeriesStep> steps = csvService.parseCsv(in);
        assertEquals(24, steps.size(), "Template should have 24 hours of data");
    }

    @Test
    @DisplayName("Reject CSV with missing timestamp header")
    void testMissingTimestampHeader() {
        String csv = "solar_factor,wind_factor,academic_factor\n0.5,0.4,0.3\n";
        ByteArrayInputStream in = new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> csvService.parseCsv(in));
        assertTrue(ex.getMessage().contains("timestamp"));
    }

    @Test
    @DisplayName("Reject CSV with negative factor values")
    void testNegativeValueValidation() {
        String csv = "timestamp,solar_factor,wind_factor\n2026-06-15T12:00:00,-0.5,0.4\n";
        ByteArrayInputStream in = new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> csvService.parseCsv(in));
        assertTrue(ex.getMessage().contains("negative"));
    }

    @Test
    @DisplayName("Reject empty CSV file")
    void testEmptyCsvValidation() {
        ByteArrayInputStream in = new ByteArrayInputStream(new byte[0]);
        assertThrows(IllegalArgumentException.class, () -> csvService.parseCsv(in));
    }
}
