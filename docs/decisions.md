# BLACKOUT  |  Engineering decisions

1. **D1** — Failure and switch position are independent. Closed supply uses healthy closed edges. Recovery may also consider healthy open edges. A failed endpoint disables an edge without changing its switch.
2. **D2** — Topology and state are immutable. Each transition returns a new snapshot, including the open switches and demand multiplier. Analyses are pure.
3. **D3** — Allocate once on the shortest closed route by km. Charge every transformer, line and the terminating source. Resolve distances within 1e-9 km by source ID, consumer-to-source node sequence, then line IDs. Display the nearest transformer.
4. **D4** — Use whole kW, rounding scaled demand once per area. Display MW. A load equal to its rating is allowed.
5. **D5** — Consumers are terminals. A search from a consumer may leave its origin. Sources terminate supply routes.
6. **D6** — Recover by priority ascending, scaled demand descending, then ID. Iterate sorted collections and break queue ties deterministically.
7. **D7** — Reanalyse trial switch closures. Reject any proposal that changes an existing allocation, violates a rating or fails to deliver the reserved route. Repeat on the accepted set. Reject unexpected extra consumers energizing without reservations.
8. **D8** — Invalid inputs raise domain exceptions. A blocked area returns a reason and detail.
9. **D9** — Failed consumers have NODE_FAILED. Zero weighted demand scores 100. Reject redundant restores and closure of failed lines without mutation.
10. **D10** — Compare the proposal snapshot to current state. Reject repeats and stale plans. Apply only closes healthy switches. Restore is explicit.

## Team conventions

Java 21, Maven, JavaFX 21.0.6, package `et.edu.aau.blackout`. Use four spaces, descriptive names and Javadoc for public contracts. Use `feature/<area>-<name>` branches and `type(scope): summary` commits. Include intent, tests and UI screenshots in pull requests. Require a second reviewer and green verification before merging. Reviewers and repository ownership require team assignment.

## Core clarifications

G3 lists the blocked areas in prose. D6 determines display order, so R1 (2,000 kW) precedes R4 (1,200 kW) among residential areas. The expected reasons are unchanged. The example fixes endpoint pairs and distance ranges. SampleGridFactory chooses explicit lengths within those ranges, gives each trunk 12,000 kW and all other edges 6,000 kW. D7 uses ALLOCATION_CONFLICT for a proposed closure that would invalidate the reserved allocation. Each candidate is replayed before reservation. This guards every accepted prefix and keeps rejected capacity available to later areas.
