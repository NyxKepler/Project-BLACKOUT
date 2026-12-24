# BLACKOUT

A JavaFX project for a first-year object-oriented programming course. The sample grid has 2 sources, 4 transformers, 12 consumer areas and 23 lines. This classroom model studies connectivity and capacity. It cannot simulate real electrical load flow or guide real switching.

## Try a fault

1. On **Home**, load **G1**. Transformer T2 is offline, cutting power to four areas.
2. Click **Recover**. The planner considers the hospital first, then the water pump and the residential areas. It checks capacity before accepting each connection.
3. Click **Preview after**. T3 reaches its 10.5 MW limit. R4 still needs 1.2 MW and only 1.0 MW was available when it was considered.
4. Click **Apply plan** to restore 5.5 MW. Eleven areas now have power. Use **Ctrl+Z** to undo.
5. Return to **Home** to see the updated grid. The sun or moon button switches between dark and light mode across Home, Grid and Builder.

## Controls

- **Grid** lets you select equipment, fail it with F or restore it with R. Click a dashed tie to close it. Space previews priority-first recovery. The manual demand slider scales the whole grid. An optional simulated trip after three overload ticks can transfer demand to other transformers. It pauses outside Grid.
- **Builder** edits a draft. Add a component, select a line tool and click two nodes. Use Validate and Run to start the edited grid. Save and Open use JSON for the grid itself.
- **Export** saves the displayed diagram as PNG or a table of consumer demand and supply as CSV. Ctrl+E saves CSV from Grid.

## How the classes fit together

- `PowerSource`, `Transformer` and `ConsumerArea` implement `GridNode`. A `PowerLine` connects two nodes.
- `PowerGrid` stores the connections. `GridState` stores failures, open switches and the demand multiplier.
- `GridSimulator` calculates which areas have power. `RecoveryPlanner` tries the highest priorities first, with larger loads first within a priority. It keeps a proposed change only if it preserves existing routes and respects equipment ratings. This simple rule does not guarantee the most MW restored.
- `AppController` handles user actions. The JavaFX views share that controller.

## Run

For the portable Windows version, extract the entire ZIP and open BLACKOUT.exe. Keep the app and runtime folders together.

For the source project use JDK 21 or newer and Maven. Run `mvn clean verify` then `mvn javafx:run`. On Windows the optional `scripts/walkthrough.ps1` checks the interface after the build. The files under docs record the original 1.0 project and may show previous controls.
