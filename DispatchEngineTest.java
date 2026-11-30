package com.campus.energy.service;

import com.campus.energy.entity.*;
import com.campus.energy.service.dispatch.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DispatchEngineTest {

    private DispatchEngine dispatchEngine;
    private RenewableFirstStrategy renewableFirstStrategy;
    private CostMinimizingStrategy costMinimizingStrategy;

    private EnergySource solar;
    private EnergySource wind;
    private EnergySource battery;
    private EnergySource grid;

    private LoadConsumer criticalLab;
    private LoadConsumer standardHostel;
    private LoadConsumer curtailableAcademic;

    @BeforeEach
    void setUp() {
        renewableFirstStrategy = new RenewableFirstStrategy();
        costMinimizingStrategy = new CostMinimizingStrategy();
        dispatchEngine = new DispatchEngine(List.of(renewableFirstStrategy, costMinimizingStrategy));

        // Sources
        solar = new EnergySource("Solar Rooftop", SourceType.SOLAR, 100.0, 0.02, 1, true);
        solar.setId(1L);

        wind = new EnergySource("Wind Turbine", SourceType.WIND, 50.0, 0.03, 2, true);
        wind.setId(2L);

        battery = new EnergySource("Battery Bank", SourceType.BATTERY, 60.0, 0.01, 3, true);
        battery.setId(3L);
        battery.setBatteryCapacityKwh(200.0);
        battery.setInitialSocPct(50.0);
        battery.setMaxChargeRateKw(60.0);
        battery.setMaxDischargeRateKw(60.0);
        battery.setRoundTripEfficiency(0.90);
        battery.setMinSocPct(10.0);
        battery.setMaxSocPct(95.0);

        grid = new EnergySource("Utility Grid", SourceType.GRID, 200.0, 0.14, 4, true);
        grid.setId(4L);

        // Loads (Priority 1 = highest)
        criticalLab = new LoadConsumer("Server Lab", LoadCategory.LAB, 40.0, 1, false, "LAB", true);
        criticalLab.setId(101L);

        standardHostel = new LoadConsumer("Hostels", LoadCategory.HOSTEL, 60.0, 2, false, "HOSTEL", true);
        standardHostel.setId(102L);

        curtailableAcademic = new LoadConsumer("Academic Block", LoadCategory.ACADEMIC, 50.0, 3, true, "ACADEMIC", true);
        curtailableAcademic.setId(103L);
    }

    @Test
    @DisplayName("Edge Case 1: No Sun (Night time / Zero Solar)")
    void testEdgeCaseNoSun() {
        // Solar: 0 kW, Wind: 30 kW
        // Total Demand: 40 + 60 + 50 = 150 kW
        // Battery (50% SoC) should discharge up to 60 kW
        // Grid covers remainder: 150 - 30 - 60 = 60 kW
        StepDispatchInput input = new StepDispatchInput(
                LocalDateTime.of(2026, 6, 15, 23, 0),
                1.0, // 1 hour step
                0.14,
                List.of(solar, wind, battery, grid),
                List.of(criticalLab, standardHostel, curtailableAcademic),
                Map.of(101L, 40.0, 102L, 60.0, 103L, 50.0),
                Map.of(1L, 0.0, 2L, 30.0, 3L, 60.0, 4L, 200.0),
                50.0 // 50% SoC
        );

        StepDispatchResult result = dispatchEngine.dispatch(StrategyType.RENEWABLE_FIRST, input);

        assertEquals(0.0, result.getSolarGenKw(), 0.001);
        assertEquals(30.0, result.getWindGenKw(), 0.001);
        assertEquals(60.0, result.getBatteryDischargeKw(), 0.001);
        assertEquals(60.0, result.getGridImportKw(), 0.001);
        assertEquals(0.0, result.getUnmetDemandKw(), 0.001);
        assertEquals(0.0, result.getCurtailedKw(), 0.001);
        assertTrue(result.getEndingBatterySocPct() < 50.0, "Battery SoC should decrease after discharge");
    }

    @Test
    @DisplayName("Edge Case 2: Empty Battery (SoC at minimum threshold)")
    void testEdgeCaseEmptyBattery() {
        // Battery SoC at 10% (minSocPct is 10%). Zero discharge allowed!
        // Solar: 20 kW, Wind: 0 kW. Total demand: 40 kW (critical lab only).
        // 20 kW covered by solar, remaining 20 kW must come from Grid, not battery!
        StepDispatchInput input = new StepDispatchInput(
                LocalDateTime.of(2026, 6, 15, 8, 0),
                1.0,
                0.14,
                List.of(solar, wind, battery, grid),
                List.of(criticalLab),
                Map.of(101L, 40.0),
                Map.of(1L, 20.0, 2L, 0.0, 3L, 60.0, 4L, 200.0),
                10.0 // Exactly at min SoC!
        );

        StepDispatchResult result = dispatchEngine.dispatch(StrategyType.RENEWABLE_FIRST, input);

        assertEquals(0.0, result.getBatteryDischargeKw(), 0.001, "Empty battery cannot discharge");
        assertEquals(20.0, result.getGridImportKw(), 0.001, "Grid must cover remainder");
        assertEquals(10.0, result.getEndingBatterySocPct(), 0.001, "Battery SoC remains at minimum floor");
    }

    @Test
    @DisplayName("Edge Case 3: Full Battery (SoC at maximum threshold)")
    void testEdgeCaseFullBattery() {
        // Battery SoC at 95% (maxSocPct is 95%). Zero charge room!
        // Demand: 40 kW. Solar: 100 kW. Surplus: 60 kW.
        // Full battery cannot absorb charge, so surplus 60 kW is curtailed!
        StepDispatchInput input = new StepDispatchInput(
                LocalDateTime.of(2026, 6, 15, 12, 0),
                1.0,
                0.14,
                List.of(solar, wind, battery, grid),
                List.of(criticalLab),
                Map.of(101L, 40.0),
                Map.of(1L, 100.0, 2L, 0.0, 3L, 60.0, 4L, 200.0),
                95.0 // Exactly at max SoC!
        );

        StepDispatchResult result = dispatchEngine.dispatch(StrategyType.RENEWABLE_FIRST, input);

        assertEquals(0.0, result.getBatteryChargeKw(), 0.001, "Full battery cannot accept charge");
        assertEquals(60.0, result.getCurtailedKw(), 0.001, "All 60 kW surplus must be curtailed");
        assertEquals(95.0, result.getEndingBatterySocPct(), 0.001, "Battery SoC stays at 95%");
        assertEquals(0.0, result.getGridImportKw(), 0.001);
    }

    @Test
    @DisplayName("Edge Case 4: Demand Exceeds All Supply (Blackout / Deficit Stress)")
    void testEdgeCaseDemandExceedsAllSupply() {
        // Total Supply: Solar 10 kW + Wind 0 kW + Max Battery Dis 20 kW + Grid Max 50 kW = 80 kW
        // Total Demand: Critical Lab 60 kW (non-curtailable) + Academic 50 kW (curtailable) = 110 kW
        // Deficit: 110 - 80 = 30 kW
        // Expected:
        // Priority 1 Critical Lab (60 kW): Fully served by 10 kW solar + 20 kW battery + 30 kW grid.
        // Priority 2 Academic (50 kW): Gets remaining 20 kW grid. Remaining 30 kW is curtailable!
        // So curtailedKw should include the 30 kW load shed, and unmetDemandKw = 0 (critical load served).
        EnergySource limitedGrid = new EnergySource("Constrained Grid", SourceType.GRID, 50.0, 0.14, 4, true);
        limitedGrid.setId(4L);

        EnergySource smallBattery = new EnergySource("Small Battery", SourceType.BATTERY, 20.0, 0.01, 3, true);
        smallBattery.setId(3L);
        smallBattery.setBatteryCapacityKwh(100.0);
        smallBattery.setMaxDischargeRateKw(20.0);
        smallBattery.setRoundTripEfficiency(0.90);
        smallBattery.setMinSocPct(10.0);
        smallBattery.setMaxSocPct(95.0);

        StepDispatchInput input = new StepDispatchInput(
                LocalDateTime.of(2026, 6, 15, 14, 0),
                1.0,
                0.14,
                List.of(solar, smallBattery, limitedGrid),
                List.of(criticalLab, curtailableAcademic),
                Map.of(101L, 60.0, 103L, 50.0),
                Map.of(1L, 10.0, 3L, 20.0, 4L, 50.0),
                60.0 // SoC
        );

        StepDispatchResult result = dispatchEngine.dispatch(StrategyType.RENEWABLE_FIRST, input);

        assertEquals(10.0, result.getSolarGenKw(), 0.001);
        assertEquals(20.0, result.getBatteryDischargeKw(), 0.001);
        assertEquals(50.0, result.getGridImportKw(), 0.001);
        assertEquals(30.0, result.getCurtailedKw(), 0.001, "30 kW of curtailable academic load was shed");
        assertEquals(0.0, result.getUnmetDemandKw(), 0.001, "Critical lab was protected");
    }

    @Test
    @DisplayName("Edge Case 4b: Extreme Demand Causes Unmet Critical Demand")
    void testEdgeCaseExtremeDemandUnmetCritical() {
        // Critical Lab needs 100 kW. Total available from all sources is only 60 kW (10 solar + 50 grid).
        // Unmet demand must be 40 kW!
        EnergySource limitedGrid = new EnergySource("Constrained Grid", SourceType.GRID, 50.0, 0.14, 4, true);
        limitedGrid.setId(4L);

        StepDispatchInput input = new StepDispatchInput(
                LocalDateTime.of(2026, 6, 15, 14, 0),
                1.0,
                0.14,
                List.of(solar, limitedGrid),
                List.of(criticalLab),
                Map.of(101L, 100.0),
                Map.of(1L, 10.0, 4L, 50.0),
                10.0
        );

        StepDispatchResult result = dispatchEngine.dispatch(StrategyType.RENEWABLE_FIRST, input);
        assertEquals(40.0, result.getUnmetDemandKw(), 0.001, "40 kW unmet critical load tracked");
    }

    @Test
    @DisplayName("Edge Case 5: Zero-Capacity or Disabled Energy Source")
    void testEdgeCaseZeroCapacitySource() {
        EnergySource zeroSolar = new EnergySource("Zero Solar", SourceType.SOLAR, 0.0, 0.02, 1, true);
        zeroSolar.setId(1L);

        EnergySource disabledWind = new EnergySource("Disabled Wind", SourceType.WIND, 100.0, 0.03, 2, false);
        disabledWind.setId(2L);

        StepDispatchInput input = new StepDispatchInput(
                LocalDateTime.of(2026, 6, 15, 10, 0),
                1.0,
                0.14,
                List.of(zeroSolar, disabledWind, grid),
                List.of(criticalLab),
                Map.of(101L, 30.0),
                Map.of(1L, 0.0, 2L, 100.0, 4L, 200.0),
                50.0
        );

        StepDispatchResult result = dispatchEngine.dispatch(StrategyType.RENEWABLE_FIRST, input);

        assertEquals(0.0, result.getSolarGenKw(), 0.001);
        assertEquals(0.0, result.getWindGenKw(), 0.001, "Disabled wind generator produces 0");
        assertEquals(30.0, result.getGridImportKw(), 0.001, "Grid covers full demand");
    }

    @Test
    @DisplayName("Cost-Minimising Strategy: Off-Peak Grid Pre-Charges Battery")
    void testCostMinimizingOffPeakArbitrage() {
        // Off-peak tariff: $0.06/kWh (below 0.09 threshold)
        // Battery SoC at 40% (below 85% target)
        // Load: 20 kW. Renewables: 0.
        // Engine should serve 20 kW load from grid AND pre-charge battery from cheap grid!
        StepDispatchInput input = new StepDispatchInput(
                LocalDateTime.of(2026, 6, 15, 2, 0), // 2 AM off-peak
                1.0,
                0.06, // Cheap off-peak tariff
                List.of(battery, grid),
                List.of(criticalLab),
                Map.of(101L, 20.0),
                Map.of(3L, 60.0, 4L, 200.0),
                40.0 // 40% SoC
        );

        StepDispatchResult result = dispatchEngine.dispatch(StrategyType.COST_MINIMIZING, input);

        assertTrue(result.getBatteryChargeKw() > 0, "Battery should pre-charge during cheap off-peak hours");
        assertTrue(result.getEndingBatterySocPct() > 40.0, "Battery SoC should increase from off-peak grid charging");
        assertEquals(0.0, result.getBatteryDischargeKw(), 0.001, "Discharge withheld during cheap off-peak");
    }

    @Test
    @DisplayName("Cost-Minimising Strategy: Peak Tariff Aggressively Discharges Battery")
    void testCostMinimizingPeakTariffDischarge() {
        // Peak tariff: $0.28/kWh (above 0.18 threshold)
        // Load: 40 kW. Renewables: 0.
        // Battery at 60% SoC. Battery should fully discharge to shield from expensive peak grid!
        StepDispatchInput input = new StepDispatchInput(
                LocalDateTime.of(2026, 6, 15, 18, 0), // 6 PM peak
                1.0,
                0.28, // Expensive peak tariff
                List.of(battery, grid),
                List.of(criticalLab),
                Map.of(101L, 40.0),
                Map.of(3L, 60.0, 4L, 200.0),
                60.0
        );

        StepDispatchResult result = dispatchEngine.dispatch(StrategyType.COST_MINIMIZING, input);

        assertEquals(40.0, result.getBatteryDischargeKw(), 0.001, "Battery fully covers peak load");
        assertEquals(0.0, result.getGridImportKw(), 0.001, "Zero grid import during peak");
    }
}
