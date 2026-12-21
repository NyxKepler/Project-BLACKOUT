# Architecture and model assumptions

The JavaFX dashboard reads a single observable application state. It forwards clicks and keyboard commands to the controller. The simulator has no UI dependencies.

```text
ui             Dashboard, GridCanvas, ResultsPane
                       ↓
application    AppController, CommandHistory, immutable snapshots
                  ↓             ↓                ↓
services       ReportService    simulation       io
                                GridSimulator    GridJson, SampleGridFactory
                                ContingencyAnalyzer
                                     ↓
algorithms     BfsConnectivity, SupplyAllocator, RouteFinder, RecoveryPlanner
                                     ↓
network        PowerGrid, GridBuilder, GridState, WorkingGraph
                                     ↓
model          GridNode subclasses, PowerLine, categories, validation
```

## Analysis and recovery

Supply follows healthy closed lines in an undirected graph. Multi-source breadth-first search finds all reached nodes and stops at demand terminals. A positive-length shortest-path search then allocates each served area exactly once to its source, every upstream transformer and every traversed line. The nearest transformer is also recorded for display. All demands are rounded to integer kW after scaling. Equality with a rating is feasible.

Recovery considers healthy open switches. Areas sort by priority, descending scaled demand and ID. The planner filters by available transformer, source and line capacity. It tests each proposed closure on a separate snapshot and rejects it if the allocation differs, another area unexpectedly reconnects or any rating would be exceeded. The planner can therefore reject a route even when a different switching sequence might work. The advisory considers lower-priority loads on a blocking transformer, minimises the count and prefers lower service priority. It never applies shedding.

Resilience is 100 times served weighted demand divided by total weighted demand. Each kW has weight 6 minus priority. Zero total demand scores 100. The background scan tests one additional failure per healthy element, ranks residual weighted kW, and reports P1 and P2 areas still offline. Results from an earlier grid revision are discarded.

## Costs

Let V denote nodes, E lines, C consumers and A affected consumers. Conventional BFS takes O(V + E) with constant-time lookups. Sorted maps and sets add logarithmic lookup costs here. A heap-based Dijkstra search normally takes O((V + E) log V). This implementation also copies path labels and compares ID sequences for deterministic ties, adding up to a path length per comparison or copy. Equal-distance label improvements may requeue a vertex. Allocation runs one search per served area. Recovery can run several searches per affected area and replay allocation after each tentative success. A scan repeats recovery for up to V + E faults. These choices suit small teaching examples.

## OOP evidence

| Concept | Implementation |
| --- | --- |
| Abstraction and inheritance | Sealed GridNode with PowerSource, Transformer and ConsumerArea |
| Polymorphism | describe() provides per-type details. Exhaustive pattern switches select icons and ratings. |
| Encapsulation | Constructors validate fields. Immutable state and copied results isolate simulations. |
| Strategy | RouteFinder and RouteConstraint separate the search from capacity policy. |
| Command | FaultCommand and ApplyPlanCommand return new states. CommandHistory retains 100 snapshots. |
| Observer | AppController publishes AppState through a read-only JavaFX property. |
| Facade and construction | GridSimulator exposes analyze, recover and project. GridBuilder validates references and SampleGridFactory builds G0. |
| Normal failures and exceptions | Unrestorable holds reason, blocking ID and detail. Invalid input raises InvalidGridException. |

## JSON input

Start from the supplied version 1 file. Coordinates are fixed on an 1100 × 620 canvas. The reader checks file size up to 2 MB, 1–250 nodes, up to 1,000 lines, valid references and a demand scale from 0.8 to 1.5. Supply lines carry an initial switch position. The saved open and failed ID sets define the current state independently. Imports replace the live grid only after validation. Dense layouts may overlap. The element list and Inspector remain available.
