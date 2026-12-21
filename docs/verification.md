# Core verification

This record covers the local Phase 3 build. GitHub CI, review by a second team member and checks on other machines are separate.

## Reproduce

Run `mvn clean verify` with a Java 21 JDK. Maven generates test reports in `target/surefire-reports` and line coverage in `target/site/jacoco`. The observed Windows run used Maven 3.10.2, JDK 25.0.4.1 with compiler release 21, and JavaFX 21.0.6. The Java 21 runtime check remains outstanding.

All 70 JUnit cases passed. JaCoCo recorded 526 of 529 non-UI lines (99.4%). Every non-UI package exceeded the 85% threshold. The seeded test exercises 1,000 fault combinations inside a single JUnit case.

| Core behavior | Evidence |
| --- | --- |
| Validated grid and transitions | DomainTest checks invalid input, independent switch and fault flags, immutable views and sample totals. |
| Connectivity under faults | AnalysisTest checks all 41 single faults, isolated and failed areas, source loss and expected loads. |
| Deterministic load accounting | GraphTest checks terminal consumers, equal-length paths, cycles, upstream transformers and shortest kilometres. ContractTest checks the exact rating boundary. |
| Constrained priority recovery | PlannerTest and RecoveryTest check capacity reservations, the next feasible route, ordered plans, G0–G6 and replay of closures. Seed 20261221 checks identical answers after insertion-order changes. |
| JavaFX interaction | Walkthrough checks a line hit, F and R, G1, Space, plan counts, export through the controller, restoration, reset and G5. The map and legend were visually checked at 1340 × 850 and 1040 × 669. |
| Latest-state UTF-8 export | ControllerTest checks the G1 proposal and projected rating, fresh output after restore, cancellation and an unwritable destination. |

## Independent walkthrough still to perform

Use `mvn javafx:run`. Select a node and a line in turn. Stack failures and restore just one. Load G1, press Space and compare the blue links and blocked R4 with [the example](G1.txt). Choose Export report and cancel the native dialog, then save successfully and open the text. Check that cancelling Reset preserves the current faults and confirming it returns to G0. Ask a second reviewer to record the result.

The automated walkthrough does not drive native file dialogs or confirmation prompts. Core offers hypothetical previews only. No team approval or independent review is implied.
