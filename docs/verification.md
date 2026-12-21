# BLACKOUT 1.0 verification

Run `mvn clean verify` to execute the suite. The Windows development run used JDK 25 with compiler release 21 and Maven 3.10.2. The hosted workflow uses Temurin 21. The [Phase 4 CI run](https://github.com/NyxKepler/Project-BLACKOUT/actions/runs/50751225702) verified the enhanced engine on Java 21.

The local build passed all 76 JUnit cases. JaCoCo measured 765 of 767 non-UI lines, or 99.7%. Each non-UI package exceeded the 85% threshold. The seeded property check runs 1,000 trials inside one JUnit case.

| Measure | Observed evidence |
| --- | --- |
| Validated topology and state | DomainTest covers invalid constructors, duplicate IDs, references, independent switches, immutable copies and the sample totals. GridJson rejects invalid documents without replacing the active grid. |
| Fault analysis | AnalysisTest checks all 41 individual faults and G0–G6. G6 has 12 affected areas and no invented recovery route. |
| Accurate load accounting | GraphTest covers terminal consumers, cascaded transformers, cycles and equal-distance choices. G5 flags T1 and T2. Exact ratings are allowed. |
| Priority and feasibility | PlannerTest, RecoveryTest and LineTest check alternative paths, source and line reservations, replay stability, blocked reasons and ordered golden files. Seed 20261221 checks repeatability and insertion order. |
| Interactive controls | EnhancedTest and the headed Walkthrough exercise projections, Apply, stale and repeated proposals, history, scaling, the G2 advisory, dark mode, heat and the inspector. The headed run used 1340 × 850 and 1040 × 669 scenes. |
| Export and persistence | ControllerTest checks a current UTF-8 G1 proposal, fresh output after restore, cancellation and write failure. EnhancedTest checks JSON round trips, missing files, malformed fields and imported-grid undo. |

## Golden results

| Scenario | Expected and observed |
| --- | --- |
| G0 | 12 served, 21.5 MW and no overload |
| G1 | TL1, TL2 and TL3 restore 5.5 MW. T3 reaches 10.5 MW. R4 remains offline. |
| G2 | SC1 uses TL7. H2 lacks 1.2 MW at T2. R1 has no healthy path. |
| G3 | H1, W1, SC1 and R3 reconnect. S2 reaches 15.8 MW. |
| G4 | H1 has no route. T3 reaches 8.7 MW. |
| G5 | At 1.4 times demand, T1 reaches 8.4 MW and T2 reaches 9.38 MW. |
| G6 | All areas lack supply. Each receives NO_PATH. |

## Coverage and human review

The headed walkthrough runs real JavaFX controls and exercises export through the controller. Native file dialogs and the confirmation prompt still need a human walkthrough. The package smoke check launches the executable, applies G1, asserts 20.3 MW supplied and exercises JSON encoding. Peer review, team explanations and timed classroom rehearsals require the presenters. No human sign-off is implied.
