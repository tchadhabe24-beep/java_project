package com.campus.energy.dto.response;

/**
 * Top dashboard KPI metrics and headline indicators.
 */
public class DashboardKpiDto {

    private double totalDemandKwh;
    private double renewableSharePct;
    private double gridDependencePct;
    private double totalCost;
    private double totalCo2SavedKg;
    private double unmetDemandKwh;
    private double totalCurtailmentKwh;
    private double batteryCapacityKwh;
    private double currentBatterySocPct;

    public DashboardKpiDto() {}

    public double getTotalDemandKwh() { return totalDemandKwh; }
    public void setTotalDemandKwh(double totalDemandKwh) { this.totalDemandKwh = totalDemandKwh; }

    public double getRenewableSharePct() { return renewableSharePct; }
    public void setRenewableSharePct(double renewableSharePct) { this.renewableSharePct = renewableSharePct; }

    public double getGridDependencePct() { return gridDependencePct; }
    public void setGridDependencePct(double gridDependencePct) { this.gridDependencePct = gridDependencePct; }

    public double getTotalCost() { return totalCost; }
    public void setTotalCost(double totalCost) { this.totalCost = totalCost; }

    public double getTotalCo2SavedKg() { return totalCo2SavedKg; }
    public void setTotalCo2SavedKg(double totalCo2SavedKg) { this.totalCo2SavedKg = totalCo2SavedKg; }

    public double getUnmetDemandKwh() { return unmetDemandKwh; }
    public void setUnmetDemandKwh(double unmetDemandKwh) { this.unmetDemandKwh = unmetDemandKwh; }

    public double getTotalCurtailmentKwh() { return totalCurtailmentKwh; }
    public void setTotalCurtailmentKwh(double totalCurtailmentKwh) { this.totalCurtailmentKwh = totalCurtailmentKwh; }

    public double getBatteryCapacityKwh() { return batteryCapacityKwh; }
    public void setBatteryCapacityKwh(double batteryCapacityKwh) { this.batteryCapacityKwh = batteryCapacityKwh; }

    public double getCurrentBatterySocPct() { return currentBatterySocPct; }
    public void setCurrentBatterySocPct(double currentBatterySocPct) { this.currentBatterySocPct = currentBatterySocPct; }
}
