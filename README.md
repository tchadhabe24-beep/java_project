# Campus Energy Load-Balancing Dashboard

A web dashboard that simulates how a campus microgrid (solar, wind, battery storage and the
utility grid) supplies campus buildings, using priority-based dispatch. You can run
simulations, replay them step by step, and compare strategies on cost, grid dependence,
renewable share and CO₂.

## Requirements

- Java 17 or newer ([Adoptium Temurin](https://adoptium.net) is a free download)

## Run it

- **Windows:** double-click `run.cmd`
- **macOS / Linux:** `sh run.sh`
- **Any OS:** `java -jar energy-load-balancer-1.0.0.jar`

Then open <http://localhost:8080> in a browser.

### Demo accounts

| Role   | Username | Password    | Can do                                             |
|--------|----------|-------------|----------------------------------------------------|
| Admin  | `admin`  | `admin123`  | Everything: manage sources/loads, run and delete simulations |
| Viewer | `viewer` | `viewer123` | Read-only: dashboard, run details, replay, compare |

The login page has one-click buttons for both.

## Features

- **Dashboard:** live KPIs from the latest run, supply-vs-demand chart, energy mix, battery
  state of charge, generation fleet and recent runs.
- **Simulations:** launch runs with date presets, choose 15- or 60-minute steps, or run
  *both* strategies at once and jump straight to the comparison. Search, filter and sort history.
- **Dispatch replay:** play / pause / step through a run and see which source fed which building.
- **Compare:** plain-English verdict, metric-by-metric table and comparison charts.
- **Sources & loads (admin):** manage generation units, battery parameters, load priorities and curtailability.
- **Scenario Lab (digital twin):** drag sliders for solar, wind, battery size, campus demand and grid
  tariff; the dispatch engine re-runs the whole window in milliseconds and shows the change against the baseline.
  Admins can save any scenario as a real run.
- **Sensitivity analysis:** sweep one parameter (e.g. battery ×0 → ×3) under both strategies to find
  the cheapest setup and where extra investment stops paying off.
- **Live power-flow diagram:** animated flows from each source through the microgrid bus to each
  building, with thickness and speed driven by the replayed kW.
- **Auto-insights:** peak grid draw, off-grid hours, energy bought at peak tariff, battery cycles,
  curtailment and the costliest step, generated from each run.
- **Command palette:** press `Ctrl+K` to jump to any page, run or action.
- **Live status bar:** system health, current tariff band (peak / shoulder / off-peak), JVM memory,
  uptime and stack info from `/api/system/status`.
- **CSV export** of any run, and a dark "control room" theme (light mode available).

## Suggested 3-minute demo

1. Sign in as **admin** and open the **Dashboard**. Point out the live status bar and the KPIs.
2. Open a run and press **Play** in *Dispatch replay*. Watch power flow from solar into buildings at midday, and from the grid at night.
3. Read the **Auto-insights** panel.
4. Open **Scenario Lab**. Set *Battery size* to ×2 and *Solar* to ×1.5 and watch cost and CO₂ fall live.
5. Click **Run sweep** on *Battery size* to show where a bigger battery stops paying off.
6. Press **Ctrl+K**, type a run name and press Enter.

## REST API (JSON)

| Endpoint | Purpose |
|----------|---------|
| `GET /api/simulations` | All saved runs |
| `GET /api/replay/{runId}/steps` | Time series for one run |
| `GET /api/replay/{runId}/step/{i}` | One step with source→load allocations |
| `POST /api/lab/simulate` | What-if simulation (not saved) |
| `POST /api/lab/sweep` | Sensitivity sweep across both strategies |
| `GET /api/system/status` | Health and telemetry |

## Options

| What                    | How                                                         |
|-------------------------|-------------------------------------------------------------|
| Use a different port    | `java -jar energy-load-balancer-1.0.0.jar --server.port=9090` |
| Use MySQL (persistent)  | add `--spring.profiles.active=prod` and set `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` |

By default the app uses an in-memory H2 database seeded with sample data, so everything
resets when it stops.

> **Security note:** the demo accounts and the H2 console (`/h2-console`) are meant for local
> demos. Change the seeded passwords and use the `prod` profile before exposing this on a network.
