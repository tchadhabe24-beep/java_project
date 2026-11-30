package com.campus.energy.service;

import com.campus.energy.dto.request.SimulationRequestDto;
import com.campus.energy.dto.response.DashboardKpiDto;
import com.campus.energy.dto.response.SimulationCompareDto;
import com.campus.energy.entity.SimulationRun;
import com.campus.energy.entity.StrategyType;
import com.campus.energy.repository.SimulationRunRepository;
import com.campus.energy.repository.SimulationStepRepository;
import com.campus.energy.service.simulation.CsvExportService;
import com.campus.energy.service.simulation.SimulationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class SimulationServiceTest {

    @Autowired
    private SimulationService simulationService;

    @Autowired
    private SimulationRunRepository runRepository;

    @Autowired
    private SimulationStepRepository stepRepository;

    @Autowired
    private CsvExportService csvExportService;

    @Test
    @DisplayName("Run 24-hour simulation, persist results, and verify KPI totals")
    void testExecuteSimulation() {
        SimulationRequestDto request = new SimulationRequestDto();
        request.setName("Integration Test 24h Run");
        request.setScenarioName("Test Scenario");
        request.setStrategy(StrategyType.RENEWABLE_FIRST);
        request.setStepDurationMinutes(60);

        LocalDateTime start = LocalDateTime.of(2026, 6, 15, 0, 0);
        request.setStartTime(start);
        request.setEndTime(start.plusDays(1).minusHours(1)); // 24 hours (00:00 to 23:00)

        SimulationRun run = simulationService.runSimulation(request);

        assertNotNull(run.getId(), "Simulation run must have generated ID");
        assertEquals("COMPLETED", run.getStatus());
        assertTrue(run.getTotalDemandKwh() > 0, "Total demand must be positive");
        assertTrue(run.getTotalCost() > 0, "Total cost must be positive");

        long stepCount = stepRepository.countByRunId(run.getId());
        assertEquals(24, stepCount, "Should persist exactly 24 simulation steps");

        DashboardKpiDto kpi = simulationService.getKpiMetricsForRun(run.getId());
        assertNotNull(kpi);
        assertEquals(run.getTotalDemandKwh(), kpi.getTotalDemandKwh(), 0.01);
    }

    @Test
    @DisplayName("Compare two simulation runs side-by-side")
    void testCompareRuns() {
        LocalDateTime start = LocalDateTime.of(2026, 6, 15, 0, 0);
        LocalDateTime end = start.plusDays(1).minusHours(1);

        SimulationRequestDto reqA = new SimulationRequestDto();
        reqA.setName("Run A");
        reqA.setStrategy(StrategyType.RENEWABLE_FIRST);
        reqA.setStartTime(start);
        reqA.setEndTime(end);
        SimulationRun runA = simulationService.runSimulation(reqA);

        SimulationRequestDto reqB = new SimulationRequestDto();
        reqB.setName("Run B");
        reqB.setStrategy(StrategyType.COST_MINIMIZING);
        reqB.setStartTime(start);
        reqB.setEndTime(end);
        SimulationRun runB = simulationService.runSimulation(reqB);

        SimulationCompareDto comparison = simulationService.compareRuns(runA.getId(), runB.getId());
        assertNotNull(comparison);
        assertEquals(runA.getId(), comparison.getRunA().getId());
        assertEquals(runB.getId(), comparison.getRunB().getId());
    }

    @Test
    @DisplayName("Deleting a run removes its steps and allocations without FK errors")
    void testDeleteRunRemovesSteps() {
        SimulationRequestDto request = new SimulationRequestDto();
        request.setName("Delete Me");
        request.setStrategy(StrategyType.RENEWABLE_FIRST);
        request.setStartTime(LocalDateTime.of(2026, 6, 15, 0, 0));
        request.setEndTime(LocalDateTime.of(2026, 6, 15, 5, 0));
        SimulationRun run = simulationService.runSimulation(request);
        assertTrue(stepRepository.countByRunId(run.getId()) > 0);

        simulationService.deleteRun(run.getId());
        runRepository.flush();

        assertFalse(runRepository.existsById(run.getId()));
        assertEquals(0, stepRepository.countByRunId(run.getId()));
    }

    private SimulationRequestDto dayRequest(StrategyType strategy) {
        SimulationRequestDto r = new SimulationRequestDto();
        r.setName("What-if");
        r.setStrategy(strategy);
        r.setStartTime(LocalDateTime.of(2026, 6, 15, 0, 0));
        r.setEndTime(LocalDateTime.of(2026, 6, 15, 23, 0));
        return r;
    }

    @Test
    @DisplayName("In-memory simulate() is deterministic and persists nothing")
    void testSimulateIsPureAndDeterministic() {
        long runsBefore = runRepository.count();
        var a = simulationService.simulate(dayRequest(StrategyType.RENEWABLE_FIRST));
        var b = simulationService.simulate(dayRequest(StrategyType.RENEWABLE_FIRST));
        assertEquals(runsBefore, runRepository.count(), "simulate() must not persist runs");
        assertEquals(24, a.steps().size());
        assertEquals(a.totalCost(), b.totalCost(), 1e-9, "Same window must give identical results");
    }

    @Test
    @DisplayName("What-if multipliers change the outcome in the expected direction")
    void testWhatIfMultipliers() {
        var base = simulationService.simulate(dayRequest(StrategyType.RENEWABLE_FIRST));

        SimulationRequestDto moreSolar = dayRequest(StrategyType.RENEWABLE_FIRST);
        moreSolar.setSolarScale(2.0);
        var solar2 = simulationService.simulate(moreSolar);
        assertTrue(solar2.totalSolarKwh() > base.totalSolarKwh(), "Doubling solar must yield more solar energy");
        assertTrue(solar2.totalGridImportKwh() <= base.totalGridImportKwh() + 1e-6, "More solar must not increase grid import");

        SimulationRequestDto noBattery = dayRequest(StrategyType.RENEWABLE_FIRST);
        noBattery.setBatteryScale(0.0);
        assertEquals(0.0, simulationService.simulate(noBattery).totalBatteryDischargeKwh(), 1e-6,
                "A zero-size battery cannot discharge");

        SimulationRequestDto moreDemand = dayRequest(StrategyType.RENEWABLE_FIRST);
        moreDemand.setDemandScale(1.5);
        assertEquals(base.totalDemandKwh() * 1.5, simulationService.simulate(moreDemand).totalDemandKwh(), 0.5);
    }

    @Test
    @DisplayName("Sensitivity sweep returns one point per value per strategy")
    void testSweep() {
        var points = simulationService.sweep(dayRequest(StrategyType.RENEWABLE_FIRST),
                SimulationService.SweepParameter.BATTERY, 0.0, 2.0, 5);
        assertEquals(5 * StrategyType.values().length, points.size());
        assertEquals(0.0, points.get(0).value(), 1e-9);
        assertEquals(2.0, points.get(points.size() - 1).value(), 1e-9);
    }

    @Test
    @DisplayName("Saved what-if runs record their scenario parameters")
    void testWhatIfRunPersistsParams() {
        SimulationRequestDto r = dayRequest(StrategyType.COST_MINIMIZING);
        r.setBatteryScale(2.0);
        SimulationRun run = simulationService.runSimulation(r);
        assertEquals("battery×2", run.getScenarioParams());
        assertEquals(24, stepRepository.countByRunId(run.getId()));
    }

    @Test
    @DisplayName("Export simulation results as RFC-4180 CSV")
    void testExportCsv() {
        SimulationRequestDto request = new SimulationRequestDto();
        request.setName("CSV Export Test");
        request.setStrategy(StrategyType.RENEWABLE_FIRST);
        request.setStartTime(LocalDateTime.of(2026, 6, 15, 0, 0));
        request.setEndTime(LocalDateTime.of(2026, 6, 15, 5, 0)); // 6 hours
        SimulationRun run = simulationService.runSimulation(request);

        String csv = csvExportService.exportRunToCsv(run);
        assertNotNull(csv);
        assertTrue(csv.contains("step_index,timestamp,total_demand_kw,solar_gen_kw"));
        assertTrue(csv.contains("#0,2026-06-15T00:00:00") || csv.contains("0,2026-06-15T00:00:00"));
    }
}
