# Project-BLACKOUT

An interactive teaching simulator for network connectivity and capacity. The sample contains two sources, four transformers, twelve consumer areas and twenty-three lines, including seven normally open ties.

## Run Core

Use a Java 21 JDK and Maven 3.9.16 or later. Set `JAVA_HOME` to the JDK directory and run these commands from the repository root.

```sh
mvn clean verify
mvn javafx:run
```

The build pins JavaFX 21.0.6, JUnit 5.11.4 and JaCoCo 0.8.14. Verification checks the engine package boundaries and an 85% line coverage minimum per non-UI package. Open `target/site/jacoco/index.html` for the report.

## Try a transformer failure

1. Select **G1 · Transformer T2** and press **Load**. Four areas lose power. The current supply drops to 14.8 MW.
2. Press **Recover** or Space. The blue routes show three proposed tie closures. T3 would carry exactly 10.5 MW. R4 needs 1.2 MW when just 1.0 MW remains.
3. Inspect **Recovery** and **Unrestorable**. Current KPIs stay unchanged during the preview. Export the proposal with **Ctrl+E**.
4. Select T2 and press **R** to restore it. Use **F** to fail a selected line or node. Several faults can coexist. Each change discards the previous preview and recomputes supply.
5. Load **G5** to compare overloads on T1 and T2, or **G6** to see how loss of both sources affects every area.

The full G0–G6 scenarios are available in the selector. **Reset** returns to G0. Core stops at recovery preview. Applying plans, undo history, N−1 scans and other Phase 4 features are outside this version.

## Evidence and design

[Decisions](docs/decisions.md) · [Phase checkpoints](docs/checkpoints.md) · [Verification](docs/verification.md) · [G1 dashboard](docs/recovery.png) · [Example export](docs/G1.txt)

The UI sends commands through the application controller. The simulator runs graph analysis on immutable state. Only the UI uses JavaFX scene classes. The recovery planner filters candidates by available source and transformer capacity and checks each proposed closure against a fresh allocation.

**Teaching simulator, not for real grid operation.** Recovery is a priority-first greedy heuristic. A large critical load can block smaller ones. Core displays line ratings and enforces transformer and source ratings during planning. BLACKOUT does not calculate voltage, frequency or electrical load flow and provides no operational safety advice.
