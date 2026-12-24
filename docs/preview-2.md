# BLACKOUT 2.0 preview

## Explore the grid

Choose Continue simulation. Hover over the left rail for workspace names. Ctrl+K searches equipment IDs. Click a source, transformer, consumer or line to inspect it. Use the wheel to zoom the schematic, right-drag to pan and Fit to reset. Click a dashed tie to close it or the same line to reopen it. The Windows menu also switches a selected tie. Manual actions can cause overloads. Animated dots follow assigned supply routes.

Choose G1 then Load. Locate jumps to an offline hospital. Hover over an unserved consumer to trace its usual route toward the fault if a route is known. Recover previews closures. Preview after shows the projected state and highlights restored areas. Apply changes the simulated switches. Ctrl+Z and Ctrl+Y step through snapshots. Undo also crosses grid loads. The overview charts show the last 100 live transitions.

## Time and overloads

Play advances an illustrative day by one hour every five seconds. Scrub between 00 and 23. The curve is a common multiplier for all users. It ranges from 0.80 to 1.36. Manual scaling remains available up to 1.50. A new time selection replaces the manual multiplier.

Cascade is off by default. At G0 set demand to 1.25 and enable Cascade. After three consecutive one-second overload ticks T2 trips. The teaching model tries healthy open ties in ID order to pick up newly disconnected areas, even when this overloads T3. After three more ticks overloaded T3 trips. Only transformers trip. The regular recovery planner still enforces ratings. Switch off Cascade before undoing to avoid another trip. The clock pauses outside Grid and in comparison view.

## Compare and train

At G1 choose 1.20 demand. Compare shows priority-first recovery, maximum restored kW and balanced margin. The latter two test subsets of at most ten healthy open ties. They keep already powered consumers supplied and reject overloads. Balanced margin uses resilience percentage minus 25 times the square of peak transformer utilization as a fraction. An earlier analysis cannot be applied after changing the grid.

Open Training to try six scored tie-switching missions. Each starts at T2 failure. Closures count even after reopening. Click Submit after switching. Your score is 100 times the resilience percentage rounded to an integer, less the number of newly closed ties. Overloads score zero. The goal and move budget also apply. Changing the underlying scenario or applying an automatic plan leaves training.

## Build a network

Builder initializes a private draft on first use. Use live grid copies the current topology, ignoring transient faults. Blank clears the draft with undo available. Click or drag a palette item to add equipment. Drag equipment to move. For a line or tie select its tool then two nodes. Choose Select to inspect and change ratings or remove components. Deleting a node removes its wires. Use the builder’s own undo and redo. Validate checks source, load and incident connections. It permits separate islands. Save and Open use the versioned grid JSON format. Run starts the topology with its initial switches at normal demand.

## Present and export

In Grid → Windows open live telemetry, history, city, inspector, recovery details or comparison on a separate window. In Presenter, use Audience window or Full screen to project city, schematic or split view. Only the operator sees notes and the timer. Start demo resets to G0. Next step runs G1, preview and Apply. The city is a stylized live view, with scrolling to zoom, dragging to pan and double-click to fit.

Reports shows a grid snapshot and event list. Save log writes the simulation snapshots from this session. Open log loads an external recording for playback. Double-click an event, step or play every two seconds. Playback updates the live grid without recursively recording its own steps. A recording holds up to 10,000 frames or 16 MB. Reopening Reports returns to the session recording.

PNG captures a double-resolution schematic. HTML embeds that image with the analysis, newly computed single-fault ranking and event list. Use the browser print dialog to save a PDF. CSV contains the numerical summary, ranking and events. Ctrl+E on Grid still exports the original text report.

## Verification

Run `mvn clean verify` for the JUnit suite and coverage gates. The optional JavaFX walkthrough uses a real display. On Windows run `./scripts/walkthrough.ps1` after verification. It exercises navigation, manual switching, a timed trip, comparison, draft edits, reports, pop-outs and presenter controls. Native file pickers and projection onto a separate physical monitor require a manual check.
