# Campus Energy Load Balancer: Architecture Guide

Spring Boot 3.2.5 / Java 17 web application that simulates a campus microgrid (solar, wind, battery, grid)
and compares two dispatch strategies. Layered architecture: Controller -> Service -> Repository -> Database.

How to run: `java -jar energy-load-balancer-1.0.0.jar`, then open http://localhost:8080 (admin / admin123, viewer / viewer123).
How to build from source: `mvn clean package` (runs 38 tests, produces the JAR).

## Where to look first

| If you want to see...                | Open this file |
| ------------------------------------ | -------------- |
| The core algorithm (strategy 1)      | `src/main/java/com/campus/energy/service/dispatch/RenewableFirstStrategy.java` |
| The core algorithm (strategy 2)      | `src/main/java/com/campus/energy/service/dispatch/CostMinimizingStrategy.java` |
| Strategy pattern interface / lookup  | `.../service/dispatch/DispatchStrategy.java`, `DispatchEngine.java` |
| How a simulation is run and saved    | `.../service/simulation/SimulationService.java` |
| Synthetic weather, load and tariff   | `.../service/timeseries/SyntheticDataGenerator.java` |
| Database tables (JPA entities)       | `.../entity/` (6 entities + 4 enums) |
| Database queries                     | `.../repository/` (6 Spring Data interfaces) |
| Login, roles, access rules           | `.../config/SecurityConfig.java` |
| Web pages (controllers)              | `.../controller/` |
| REST API (29 endpoints under /api)   | `.../controller/api/` and `SimulationReplayApiController.java` |
| Error handling                       | `.../exception/GlobalExceptionHandler.java` |
| Demo data loaded at startup          | `.../util/SampleDataSeeder.java` |
| HTML pages (Thymeleaf)               | `src/main/resources/templates/` |
| JavaScript and CSS                   | `src/main/resources/static/js/app.js`, `static/css/app.css` |
| Database and profile settings        | `src/main/resources/application*.properties` |
| Automated tests (38)                 | `src/test/java/` |
| Dependencies and build               | `pom.xml` |

## Layers

```
Browser (Thymeleaf pages, Chart.js, vanilla JS)
   |  HTTP
Controllers  (6 page controllers, 7 REST controllers)      package controller, controller.api
   |  DTOs (request/response objects)                      package dto
Services     (business logic)                              package service, service.dispatch,
   |                                                       service.simulation, service.timeseries
Repositories (Spring Data JPA interfaces)                  package repository
   |  Hibernate / JPA
Database     H2 in memory (dev profile) or MySQL (prod profile)
```

Cross-cutting: `config.SecurityConfig` (Spring Security, BCrypt, roles ADMIN/VIEWER), `exception.GlobalExceptionHandler`.

## Request flow: "run a simulation"

1. Browser POSTs the form to `/simulations/run` (admin only).
2. `SimulationViewController` validates the `SimulationRequestDto`.
3. `SimulationService.runSimulation()` calls `simulate()`.
4. `SyntheticDataGenerator` creates one time step per hour (solar, wind, loads, tariff).
5. For each step `DispatchEngine` picks the strategy and calls `dispatchStep()`; battery charge carries to the next step.
6. Results are saved as `simulation_runs` -> `simulation_steps` -> `step_allocations`.
7. The browser is redirected to the run page, which loads charts from `/api/replay/{id}/steps`.

## Package sizes

55 main Java classes (about 3,600 lines), 7 test classes (38 tests), 11 HTML templates, 1 JS file, 1 CSS file.
The Scenario Lab and sweeps use `SimulationService.simulate()` only: nothing is written to the database.
