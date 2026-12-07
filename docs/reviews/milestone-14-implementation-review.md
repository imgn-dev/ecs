# Milestone 14: guide review

A separate agent reviewed the guide (skeleton 75fbb96, pages ab59e1f, b6ac15e, 3292c11) against
[the plan](../plans/milestone-14.md), [the milestone](../milestones/milestone-14.md) and the library. No blocker.

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | major | templates.md: a buffered spawn's extra add doesn't cost a move. | Pending. |
| 2 | major | aspects-and-queries.md: `count()` isn't constant time. | Pending. |
| 3 | major | structural-changes.md: `world.store` reads and writes throw during a tick. | Pending. |
| 4 | major | change-detection.md: every system writing a tracked component compares it; `world.query` filters switch tracking on. | Pending. |
| 5 | major | components.md and performance.md use Milestone 4's run 1, not the latest report. | Pending: the final pass. |
| 6 | major | index.md's module setup omits the `provides` directives inject needs. | Pending. |
| 7 | major | `ModularityExamplesTest` compiles but doesn't run the module, and doesn't check that dropping `transitive` fails. | Pending. |
| 8 | major | serialization.md: an initializing `@OnAdd` observer overwrites loaded values. | Pending. |
| 9–21 | minor | Harness (`text` message blocks; generator: two level-1 headings, `http://`, empty links); systems.md and parallelism.md parameter lists; components.md layout order wording; untested claims (transient not serialized, "once", `Power`, filtered hosts' bindings); performance.md member count and "measured on every change"; modularity.md's `transitive` reason; questions.md's no-entity case; snippets missing context (`Radar`, `Wrecks`, `children`, `Census`). | Pending. |
