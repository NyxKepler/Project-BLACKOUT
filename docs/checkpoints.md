# Delivery checkpoints

Each line is a separate work item for the team. Local verification and team review are tracked independently.

## 0 · Foundation

- [x] Connect a local Maven project to the existing repository.
- [x] Record D1–D10, code conventions and package contracts.
- [x] Configure JavaFX, JUnit, JaCoCo and push / pull request CI.
- [ ] Team owners assign reviewers and enable required reviews on main.
- [ ] Each team member launches the shell and contributes their own commit.

## 1 · Domain and network

- [x] Validate sealed nodes, lines and graph invariants.
- [x] Exercise immutable state transitions and both graph views.
- [x] Display the 18-node sample and check hand-computed G0–G6 fixtures.
- [x] Verify model and network tests before starting Phase 2.

Local evidence — 7 JUnit tests passed. JaCoCo showed 100% line coverage in model and network. The JavaFX smoke check counted 18 labels on the visible stage.

## 2 · Analysis

- [x] Check multi-source BFS and shortest supply allocations.
- [x] Check every single fault and the G0 and G5 loads.
- [x] Exercise live selection, failure and restoration on the canvas.

Local evidence — clean Maven verification passed 58 tests, including 41 individual faults. The JavaFX smoke check selected T2, failed it, checked the four affected IDs, restored it and selected the S1-T1 line.

## 3 · Core

- [x] Verify deterministic recovery, explanations and stability.
- [x] Check G1–G4 and G6 and test report export.
- [x] Exercise dashboard controls, presets, highlighted routes and keyboard commands.
- [x] Record local evidence and distinguish remaining team checks.

Local evidence — 70 JUnit tests passed, including 1,000 seeded fault combinations. The headed walkthrough passed. See [verification](verification.md) for coverage, environment and remaining independent checks.

Phases 4 and 5 are outside this delivery.
