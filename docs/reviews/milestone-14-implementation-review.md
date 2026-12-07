# Milestone 14: guide review

A separate agent reviewed the guide (skeleton 75fbb96, pages ab59e1f, b6ac15e, 3292c11) against
[the plan](../plans/milestone-14.md), [the milestone](../milestones/milestone-14.md) and the library. No blocker.

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | major | templates.md: a buffered spawn's extra add doesn't cost a move. | Fixed: the sentence is gone. |
| 2 | major | aspects-and-queries.md: `count()` isn't constant time. | Fixed: one step per matching table, per row with change filters. |
| 3 | major | structural-changes.md: `world.store` reads and writes throw during a tick. | Fixed: values stay writable between ticks; during a tick, through the systems' parameters only. |
| 4 | major | change-detection.md: every system writing a tracked component compares it; `world.query` filters switch tracking on. | Fixed. |
| 5 | major | components.md and performance.md use Milestone 4's run 1, not the latest report. | Fixed in the final pass: every number comes from the latest report and names it (Milestone 4 run 2, Milestones 5–10 runs 2 to 4, Milestones 11–13 and its sweep), Milestones 5–13 included; `CoverageTest` fails on any placeholder left. |
| 6 | major | index.md's module setup omits the `provides` directives inject needs. | Fixed: the setup states them and links the module path section. |
| 7 | major | `ModularityExamplesTest` compiles but doesn't run the module, and doesn't check that dropping `transitive` fails. | Fixed: the module runs in a `ModuleLayer` with its `provides`, and a plain `requires` fails to compile. |
| 8 | major | serialization.md: an initializing `@OnAdd` observer overwrites loaded values. | Fixed: stated, with the guard. |
| 9–21 | minor | Harness (`text` message blocks; generator: two level-1 headings, `http://`, empty links); systems.md and parallelism.md parameter lists; components.md layout order wording; untested claims (transient not serialized, "once", `Power`, filtered hosts' bindings); performance.md member count and "measured on every change"; modularity.md's `transitive` reason; questions.md's no-entity case; snippets missing context (`Radar`, `Wrecks`, `children`, `Census`). | Fixed, each with a test where it was a claim: `text` message blocks required; the generator reports a second title, `http://` and empty links; parameter lists and layout wording corrected; transient fields round-tripped through a snapshot; `@Added` seen once over two ticks; an earlier-flush deactivation tested (`Breaker`, `Lamp`); excluded hosts never created; performance.md corrected; full `Radar`, `Power`, `Wrecks`, `Census` and `recruit` sources shown. |
