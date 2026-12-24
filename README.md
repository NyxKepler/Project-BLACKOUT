# BLACKOUT 2.0 · JavaFX preview

[![Java verification](https://github.com/NyxKepler/Project-BLACKOUT/actions/workflows/verify.yml/badge.svg?branch=feature%2Fblackout-2.0)](https://github.com/NyxKepler/Project-BLACKOUT/actions/workflows/verify.yml)

This branch adds the Home, Grid, Builder, Compare, Training, Reports and Presenter screens. The [1.0 release](https://github.com/NyxKepler/Project-BLACKOUT/releases/tag/v1.0) remains separate. The PDF, slides and earlier verification notes under docs describe 1.0.

**Educational graph simulation only.** Allocated kW and directional markers describe chosen supply routes. The simulator omits real electrical power flow, voltage, frequency, protection settings and physical timing. Never use it to operate a grid.

## Run this preview

On Windows x64 extract the entire portable ZIP, keep its folders together and open BLACKOUT.exe. For a source build use JDK 21 or newer, then run `mvn clean verify` and `mvn javafx:run`. No account is required. The current sample includes 2 sources, 4 transformers, 12 areas and 23 lines including 7 ties.

[2.0 walkthrough and limitations](docs/preview-2.md) · [Sample grid](examples/AAU-grid.json)

## First experiment

1. Choose **G1** and press **Load**. Transformer T2 fails. Four areas lose power.
2. Press **Space**. The planner reserves the remaining 5.5 MW at T3 for H1, W1 and R3. Review the numbered routes and R4's explanation. Press **Ctrl+E** to save the preview.
3. Select **Preview after** to inspect the projection. **Apply plan** changes the simulated switch positions, leaving T2 failed. T3 reaches its exact rating and 11 areas have power.
4. Compare with **Show before**, return to **Show current**, or use **Ctrl+Z** and **Ctrl+Y** to undo and redo. A later fault invalidates the previous proposal.
5. Try **G2** for a hypothetical load-shedding advisory, **G5** for overloads and **G0** for the 41-case N−1 ranking. The **Heat** overlay shows higher residual weighted demand in red.

Select any node or line with the mouse or list. Use **F** to fail and **R** to restore only the selected element. Open **Inspector** to see connections. Change demand with the 0.8–1.5 slider. Use **File** to save or open JSON. The file contains the topology and current simulated state. Undo history, mission progress, recent files, theme and scans are session-only. Save an event log from Reports to replay the simulation later.

## Build from source

Use JDK 21 and Maven 3.9.16 or later with JAVA_HOME pointing to a full JDK. Run from the repository root.

```sh
mvn clean verify
mvn javafx:run
```

On Windows, after the Maven build, run the following PowerShell scripts to generate API docs and test the portable application.

```powershell
./scripts/api-docs.ps1
./scripts/package-windows.ps1
./scripts/check-package.ps1
```

The build pins JavaFX 21.0.6, Gson 2.13.2, JUnit 5.11.4 and JaCoCo 0.8.14. Verification checks package boundaries and an 85% minimum per non-UI package. View coverage in `target/site/jacoco/index.html` and API docs in `target/api/index.html`.

[Architecture and OOP](docs/architecture.md) · [Design decisions](docs/decisions.md) · [Verification](docs/verification.md) · [Checkpoints](docs/checkpoints.md)
