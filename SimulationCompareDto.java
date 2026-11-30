package com.campus.energy.dto.response;

import com.campus.energy.entity.SimulationRun;

/**
 * Side-by-side comparison payload between two simulation runs (Run A vs Run B).
 */
public class SimulationCompareDto {

    private SimulationRun runA;
    private SimulationRun runB;

    // Comparative Deltas (Run B minus Run A)
    private double deltaGridImportKwh;
    private double deltaGridImportPct;
    private double deltaCost;
    private double deltaCostPct;
    private double deltaRenewableSharePct;
    private double deltaCo2Kg;

    public SimulationCompareDto() {}

    public SimulationCompareDto(SimulationRun runA, SimulationRun runB) {
        this.runA = runA;
        this.runB = runB;

        this.deltaGridImportKwh = runB.getTotalGridImportKwh() - runA.getTotalGridImportKwh();
        this.deltaGridImportPct = runA.getTotalGridImportKwh() > 0
                ? (this.deltaGridImportKwh / runA.getTotalGridImportKwh()) * 100.0 : 0.0;

        this.deltaCost = runB.getTotalCost() - runA.getTotalCost();
        this.deltaCostPct = runA.getTotalCost() > 0
                ? (this.deltaCost / runA.getTotalCost()) * 100.0 : 0.0;

        this.deltaRenewableSharePct = runB.getRenewableSharePct() - runA.getRenewableSharePct();
        this.deltaCo2Kg = runB.getTotalCo2Kg() - runA.getTotalCo2Kg();
    }

    public SimulationRun getRunA() { return runA; }
    public SimulationRun getRunB() { return runB; }
    public double getDeltaGridImportKwh() { return deltaGridImportKwh; }
    public double getDeltaGridImportPct() { return deltaGridImportPct; }
    public double getDeltaCost() { return deltaCost; }
    public double getDeltaCostPct() { return deltaCostPct; }
    public double getDeltaRenewableSharePct() { return deltaRenewableSharePct; }
    public double getDeltaCo2Kg() { return deltaCo2Kg; }
}
