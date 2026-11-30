package com.campus.energy.service;

import com.campus.energy.entity.LoadCategory;
import com.campus.energy.service.timeseries.SyntheticDataGenerator;
import com.campus.energy.service.timeseries.TimeSeriesStep;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SyntheticDataGeneratorTest {

    private SyntheticDataGenerator generator;

    @BeforeEach
    void setUp() {
        generator = new SyntheticDataGenerator();
    }

    @Test
    @DisplayName("Solar generation is zero at night and positive during daytime")
    void testSolarDaytimeCurve() {
        LocalDateTime midnight = LocalDateTime.of(2026, 6, 15, 0, 0);
        LocalDateTime solarNoon = LocalDateTime.of(2026, 6, 15, 12, 30);
        LocalDateTime night = LocalDateTime.of(2026, 6, 15, 23, 0);

        assertEquals(0.0, generator.calculateSolarFactor(midnight), 0.001, "Solar must be 0 at midnight");
        assertEquals(0.0, generator.calculateSolarFactor(night), 0.001, "Solar must be 0 at night");

        double noonSolar = generator.calculateSolarFactor(solarNoon);
        assertTrue(noonSolar > 0.5, "Solar should be high at solar noon (got: " + noonSolar + ")");
        assertTrue(noonSolar <= 1.0, "Solar factor cannot exceed 1.0");
    }

    @Test
    @DisplayName("Wind factor respects cut-in, rated, and cut-out thresholds")
    void testWindPowerCurve() {
        assertEquals(0.0, generator.calculateWindFactor(2.0), "Below cut-in speed should be 0");
        assertEquals(1.0, generator.calculateWindFactor(12.0), "At rated speed should be 1.0");
        assertEquals(1.0, generator.calculateWindFactor(18.0), "Between rated and cut-out should be 1.0");
        assertEquals(0.0, generator.calculateWindFactor(25.0), "Above cut-out speed should be 0");

        double midWind = generator.calculateWindFactor(7.5);
        assertTrue(midWind > 0.0 && midWind < 1.0, "Moderate wind speed produces intermediate factor");
    }

    @Test
    @DisplayName("Campus lighting is active at night and inactive during day")
    void testLightingCurve() {
        LocalDateTime day = LocalDateTime.of(2026, 6, 15, 13, 0);
        LocalDateTime night = LocalDateTime.of(2026, 6, 15, 22, 0);

        Map<LoadCategory, Double> dayLoads = generator.calculateLoadFactors(day);
        Map<LoadCategory, Double> nightLoads = generator.calculateLoadFactors(night);

        assertTrue(dayLoads.get(LoadCategory.LIGHTING) < 0.1, "Day lighting should be minimal");
        assertTrue(nightLoads.get(LoadCategory.LIGHTING) > 0.85, "Night lighting should be near peak");
    }

    @Test
    @DisplayName("Academic load drops significantly on weekends")
    void testAcademicWeekdayVsWeekend() {
        // Monday 11:00 vs Sunday 11:00
        LocalDateTime monday = LocalDateTime.of(2026, 6, 15, 11, 0); // Monday
        assertEquals(DayOfWeek.MONDAY, monday.getDayOfWeek());

        LocalDateTime sunday = LocalDateTime.of(2026, 6, 21, 11, 0); // Sunday
        assertEquals(DayOfWeek.SUNDAY, sunday.getDayOfWeek());

        double weekdayAcademic = generator.calculateLoadFactors(monday).get(LoadCategory.ACADEMIC);
        double weekendAcademic = generator.calculateLoadFactors(sunday).get(LoadCategory.ACADEMIC);

        assertTrue(weekdayAcademic > 0.8, "Weekday academic load should be high (got: " + weekdayAcademic + ")");
        assertTrue(weekendAcademic < 0.3, "Weekend academic load should be low (got: " + weekendAcademic + ")");
    }

    @Test
    @DisplayName("Generate full day at 1-hour and 15-minute resolutions")
    void testGenerateTimeSeriesResolutions() {
        LocalDateTime start = LocalDateTime.of(2026, 6, 15, 0, 0);
        LocalDateTime end = LocalDateTime.of(2026, 6, 15, 23, 0);

        List<TimeSeriesStep> hourlySteps = generator.generateTimeSeries(start, end, 60);
        assertEquals(24, hourlySteps.size(), "24 hourly steps in 1 day");

        List<TimeSeriesStep> quarterHourSteps = generator.generateTimeSeries(start, end, 15);
        assertEquals(93, quarterHourSteps.size(), "Quarter-hourly steps between 00:00 and 23:00");
    }
}
