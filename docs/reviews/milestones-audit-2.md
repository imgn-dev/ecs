# Milestones audit, round 2

Auditor: separate agent. Scope: [index](../milestones/index.md) and Milestones 1 to 13, against the brief (Phase 2,
"The overriding priority: runtime speed", "How I envision systems"), the [vision](../vision.md), the decision records,
the [round-1 audit](milestones-audit-1.md) and the round-2 milestone reviews (resolved findings not re-raised).

**Verdict.** The set can still be implemented in order as written: every milestone depends only on earlier ones,
Milestone 1 is the end-to-end slice with the JMH harness and the exact zero-allocation test, each of the brief's 17
features lands in exactly one milestone, and every rule of vision §3–§8 has a home. All 23 round-1 audit resolutions
and the round-2 review resolutions hold in the text. The shared rules are stated the same way wherever they recur:
the observer guard (with its forward list matching Milestones 9 to 12), the tick check order (delta, tick running,
observer, open cursor), the `recording` flag on every kind of buffer, provisional handles with never-reset sequences,
change windows `since < stamp < start`, per-chunk buffers sized by the node's total, the `Columns` holder, notes
never warnings, `EngineConfig` as an immutable value with copy methods, and `MemberInfo` in every SPI call that hands
a member its state. No blocker. The two majors are seams that only show when observers are put next to rules written
before them. First, Milestone 2's argument that every provisional handle is resolved before use holds only for
system buffers: observer buffers are applied in an order other than the one in which observers run, so a handle
passed between two observers can silently resolve to an unrelated entity. Second, Milestone 8 makes observer batches
change-detection starts but gives observers neither the counter hook nor a place in Milestone 7's wrap-around clamp,
which vision §7.7 applies to every last start. The minors are forward notes, undeclared or unannotated example types,
two under-specified edges in Milestones 11 and 12, and two gates finer than the harness can resolve. **0 blockers,
2 majors, 10 minors.**

## Coverage: the brief's required features

| Required feature (brief) | Milestone | Extended by (not a second delivery) |
|---|---|---|
| Systems activated and deactivated at runtime | 5 | observers toggle through `Commands` (8); inactive nodes complete at once (11) |
| Cache-friendly component storage | 1 | `World.trim()` (2); `Columns` holder (3); stamp columns (7); template tables kept apart (10) |
| Safe structural changes | 2 | between-tick freeze and `world.commands()` (3); `@Flush` barrier node (4); `@EntityRef` remap (9); spawns (10); chunk buffers (11) |
| Aspect definitions for entity filtering | 3 | `@Changed`/`@Added` as aspect parts (7); aspects on observers (8) |
| Querying | 3 | `Query` in no-entity systems (4); change-filtered queries and passes (7); per-participant queries (11) |
| Several system types (per-entity, no-entity, interval) | 4 | per-entity systems are Milestone 1's slice; standalone variants (5) |
| Lifecycle events and observers | 8 | policy events (9); spawn events (10); flushes on workers (11); load events (12) |
| Change detection | 7 | observer starts (8); re-targeting (9); spawns (10); per-chunk stamps (11); loads (12) |
| Scheduling and ordering control | 4 | standalone targets (5); provider edges (6); conflict edges (11); filtered targets (13) |
| Entity relationships | 9 | template relationships (10); load linking and remap (12) |
| Entity templates | 10 | template serialization (12) |
| Tag components | 2 | tracked tags (7) |
| Serialization | 12 | |
| Parallelism inside a system and between systems | 11 | |
| Low allocation and low garbage pressure | 1 | every milestone extends the harness and the exact test; workers (11); two engines (13) |
| Dependency injection through inject | 1 | `Provider<Engine>` hosts (5); value descriptors as singletons (6); `@PreDestroy` (11); conditions copied, `ecs-testing` (13) |
| Modularity | 13 | |

Nothing is missing and nothing is delivered twice.

## Coverage: vision §3–§8

| Vision | Milestone(s) |
|---|---|
| §3.1 restated model: annotated methods, inject hosts, groups ticked by the user's loop, `@Standalone`, handles by class and method, graph, shipped lifecycle, provided values | 1, 1, 1, 5, 5, 4/11, 4, 6 |
| §3.2 components, field rules, defaults, shallow copies | 1 (restrictions open at the Phase 2 gate) |
| §3.2 groups and phases; shipped `@Update`/`@Render` | 1; 4 |
| §3.2 standalone systems, names unique per class | 5; 4 (extended in 5 and 8) |
| §3.2 provided values; parameter table | 6; 1, 2, 3, 6, 9 |
| §3.2 system kinds, interval rule; defined order | 1, 3, 4; 4 |
| §4.1 descriptors, stores, system and observer classes, contributions, phase and value descriptors, processor checks | 1, 2, 1, 8, 1 (+13), 4/6, every milestone |
| §4.2 engine build steps 1–5 | 4/6, 1, 5/6, 4/11, 11 |
| §4.3 hot path, reference compare, latest stamps, failures | 1, 1, 7, 1/2/8/11 |
| §5 modules | 1 (`ecs`, `ecs-tests`, `ecs-benchmarks`), 4 (`ecs-processor` on `ecs`), 13 (`ecs-testing`) |
| §6 storage, handles, transitions, matching, capacity | 1, 1, 1, 1/3/10, 1/2 |
| §7.1 handles, toggling, own tick, `systems()` rules; required groups | 5, 4; 13 |
| §7.3 recording, applying, provisional handles, `@Flush`, freeze, values note | 2 (+3, 4, 9, 10, 11) |
| §7.4–§7.5 aspects, queries, cursors, pools | 3 (+7, 8, 11) |
| §7.6 kinds; §7.7 change detection; §7.8 observers | 4; 7 (observer clamp: see #2); 8 |
| §7.9 ordering, phases, providers first | 4, 4, 6 |
| §7.10 relationships; §7.11 parallelism; §7.12 templates; §7.13 tags; §7.14 serialization | 9; 11; 10; 2; 12 |
| §7.16–§7.19 low allocation, DI, modularity, provided values | 1 and every milestone; 1/13; 13; 6 |
| §8 performance principles, two baselines, scaling, vectorizing hardware | 1 (harness), 11 (scaling), 1 (§8.5 reporting) |

## Findings

| # | Severity | Milestones / sections | Finding | Suggested fix |
|---|---|---|---|---|
| 1 | major | M2 Scope 3 ("a provisional handle that passes the range check comes from the recording system's own buffer or from one of an earlier system of the same flush, so every handle is resolved when an operation using it is reached"); M8 *Dispatch*, *Timing and cascades* ("passes apply every observer buffer holding records, in observer order"); M11 *Per-chunk buffers*; vision §7.3 ("It can be used in any buffer of the same flush") | Milestone 2's resolution argument holds because systems run in the order their buffers are applied. Observers do not. They run per round in event order (`@OnRemove`, `@OnDestroy`, `@OnCreate`, `@OnAdd`), then by host and declaration, but their buffers are applied in observer order. Take two observers sharing state (the same host, or an injected registry): an `@OnRemove` observer of host `Z` creates `h` in its buffer, and an `@OnAdd` observer of host `A` records `h` in the same round. `A`'s buffer is applied first in the pass. `h` passes the record-time range check, because `Z`'s range is still open, so at the flush the per-buffer `long[]` lookup reads a slot left over from an earlier flush. That silently mutates an unrelated live entity: the failure that the round-2 Milestone 2 major closed for retained buffers, here reached through a retained handle. Vision §7.3 explicitly allows a handle "in any buffer of the same flush". The same hole exists between chunk buffers of one `@Parallel` node: a handle from chunk `j` used in chunk `i < j`. Milestone 8 neither restates nor enforces the invariant. | Make resolution independent of apply order, or detect the case. **Resolve:** at the start of each round or pass, create the real handles of every pending `create`/`spawn` in all buffers of the flush, in buffer order, which keeps the vision's determinism. **Detect:** a per-buffer "applied in this flush" mark, checked when an operation reaches a provisional operand from another buffer, throwing `IllegalStateException` rather than reading a stale slot. State the chosen rule in Milestone 8, and in Milestone 11 for chunk buffers. Add end-to-end tests: two observers in different events passing a handle through a shared service, and the chunk case (or a statement that it is detected). |
| 2 | major | M7 *Wrap-around and clamp* ("every system last start and query last start older than that to F - 1"), SPI (`GeneratedSystem.attach(StoreSupport)`, `clampStart(int)`); M8 *Change detection with observers*, `GeneratedObserver` sketch (`begin()`, `since()`, `end()` only); vision §7.7 *Wrap-around* ("clamps stamps and last-start values") | Milestone 8 makes an observer batch a start with its own last start and window, "as `GeneratedSystem.begin()`". But `GeneratedObserver` has no `attach(StoreSupport)`, which is how `begin()` reaches the world's counter (`advance()` is package-private on `StoreSupport`), and no `clampStart`. Milestone 7's clamp lists only system and query last starts, and Milestone 8 does not extend it. Observers with change filters typically fire on rare events, so they are exactly the members that stay idle for more than 2^29 advances. With wrap-around arithmetic, an unclamped `since` then compares wrongly: changes are missed or spurious, against vision §7.7. Separately, the clamp checks run only at tick starts and `world.query` pass starts. A world driven between ticks by `World`/`Store` calls whose observers begin and end batches, with no tick and no pass, never reaches one, although Milestone 7 claims that checking at pass starts bounds a world driven only between ticks. | Give `GeneratedObserver` the engine-only `attach(StoreSupport)` and `clampStart(int)` (or move `begin`/`since`/`end`/`attach`/`clampStart` into a shared package-private base of both generated classes). Add observer last starts to the clamp, at F - 1 like system starts, with never-run observers left alone. Add a clamp check at the start of each between-ticks round (or at each observer `begin()`), so that observer-only advances are bounded too. Extend Milestone 7's clamp unit test with an idle observer that has a `@Changed` filter. |
| 3 | minor | M1 API sketch forward notes; M2 Scope 1 | The forward notes are still incomplete. `ComponentDescriptor`'s list omits Milestone 12's `fillDefaults`. `Table`'s says only "Milestone 2 adds trim": it omits Milestone 3's `columns()`, Milestone 7's `changedStamps`/`addedStamps`/`latestStamp`/`raiseLatestStamp`, and the truncation Milestone 12's rollback needs. Milestone 2's list of buffers whose `recording` flag is set names those of Milestones 3 and 8 but not Milestone 11's chunk buffers and inert per-participant buffer. | Complete the three comments. |
| 4 | minor | M8 usage types (`public record Corpse() {}`, `public final class Exploding {}`); M9 (`public final class Leader {}`); M10 (`public final class Hull {}`) | These tags, added to resolve round-2 review findings, lack `@Component`, so the examples that use them (`Store<Corpse>`, `@OnAdd(Exploding.class)`, `Store<Leader>`, `@Added(Hull.class)`) are compile errors under the checks of Milestones 2, 7 and 8. Shared `ecs-tests` fixtures copied from them would fail. | Add `@Component` to the four declarations. |
| 5 | minor | M1 (`Layer`), M4 (`Targeting`, `Follower`), M5 (`Obstacle`), M6 (`Previous`), M7 (`Body`, `HealthBar`, `Hunter`, `Prey`); index one-meaning rule | Milestones 8 to 10 now declare their example types, as the round-2 reviews required. These types used in earlier milestones are declared nowhere in the set, so the shared fixtures are not fully fixed (for example, whether `Body` and `Prey` are tags or data components, or what `Layer`'s constants are). | Add a one-line declaration block to each milestone, as Milestones 8 to 10 do (`Prey` a tag, `Body { float radius; }`, `Layer { WORLD, UI }`, and so on). |
| 6 | minor | M1 usage (`Movement`, "no @Inject constructor: inject's default factory"); vision §3.2 (`@Inject Movement(PhysicsSettings)`); M13 `TestEngine` example (binds `PhysicsSettings`) | Under the index's one-meaning rule, a later milestone may add to a declaration but not take something away. Milestone 1's `Movement` explicitly has no constructor, while the vision's and later uses (Milestone 13 binding `PhysicsSettings`) have the injected one. | Give the default-factory role to `TargetCleanup`, which already has no constructor, and show Milestone 1's `Movement` as the vision's, reduced to `move` with its `@Inject` constructor (or say that the constructor is omitted for brevity). |
| 7 | minor | M1 usage (`Target { long entity; }`), M2 `Chase`; M9 *`@EntityRef`*; M12 type rules ("plain `long` ↔ `@EntityRef long`" is an error) | `Target.entity` holds another entity's handle in a plain `long`. From Milestone 9 it is neither remapped at flushes nor on loads into a non-empty world, and turning it into `@EntityRef` later breaks old snapshots. Nothing says whether this is deliberate. | In Milestone 9, either state that the shared `Target` gains `@EntityRef` (its fixture and Milestone 1's `forget` unchanged otherwise) or comment that it stays a plain `long` on purpose. |
| 8 | minor | M11 API sketch (`openNode`, `prepareChunks`, chunk `run`); M3 *Generated* (`Queries.begin`/`reset`/`end`); M7 windowed `Queries.begin` | Milestone 11 gives every participant its own `Query` instances, but it does not say when they are made usable and unusable around a node's chunks, or how a `@Changed` query of a worker instance gets the node's window. `prepareChunks` copies the delta, start, `since()` and value slots, and calls `stamp`, but not `Queries.begin`. Without that, the chunk `run` throws `IllegalStateException` on any `Query` use (Milestone 3: usable only during the run). | State it: `openNode` and `prepareChunks` call `Queries.begin(query[, since, start])` on their instance's queries, the chunk `run` calls `reset` after each user call, and the node's completion calls `end` on every participant's queries (or the same per chunk, with the window passed in). Name it in the processor test of generated `@Parallel` classes. |
| 9 | minor | M11 Test requirements ("`tick` after `close()` throws"); M5 Scope (check order fixed for both ticks); M8 observer check position | The closed-engine check has no exception type and no place in the check order that Milestone 5 fixes and Milestone 8 extends. `handle.tick`, `activate()` and `commands.activate` after `close()` are not specified either. | State `IllegalStateException` for `SystemGroup.tick`, `SystemHandle.tick` and toggles on a closed engine, after the delta check and before the tick-running check, and add it to Milestone 5's order test (run in Milestone 11). |
| 10 | minor | M2 `WorldChurnBenchmark` ("`typed` / `generic` ≥ 1.0"); M8 `churnUnobserved` ("≥ 0.97 of the same churn with no observers"); M1 *Noise rule* | Both gates sit at the measurement's resolution. Per operation, the typed and generic paths differ by one `ClassValue` lookup and a checked copy, inside a destroy, a create and several row moves, so the true ratio is close to 1.0 and the rerun rule makes the outcome a coin flip. 0.97 on a churn workload (allocation-free but branchy, with JMH errors of a few percent) is finer than the 0.95 that Milestone 1 allows between configurations. | Gate `typed` / `generic` at ≥ 0.95 (typed is never slower beyond noise) and report the ratio, and gate `churnUnobserved` at ≥ 0.95. Alternatively, show in Milestone 1's harness rules why a within-session ratio may go finer, and with what error. |
| 11 | minor | M12 usage ("restoring a save exactly … loaded before its first tick"), *Load semantics* *Observers*; M8 *Registration* | The restore pattern calls `injector.getInstance(SaveGame.class).load(...)`, and `SaveGame` depends only on `World`, so the engine need not be built yet. Observers are registered, and tracking starts, at engine build (Milestone 8), so `@OnCreate`/`@OnAdd` observers do not fire on this path, unlike the *Observers* bullet. | Obtain the `Engine` before the load in the example (`injector.getInstance(Engine.class)` first), or state that a load before engine build fires no observer, and test it. |
| 12 | minor | M9 API text ("`world.add(entity, value)` copies through `copyIn` (complete) and then checks and links like `addRelation`"); M9 *Adding with a dead target* (throws between ticks); `StoreSupport.addRelation` ("checked before anything changes") | "Copies, then checks" reads as the row moving and the value being written before the dead or provisional target is rejected. That leaves the entity in the relationship's table with an unlinked target, contrary to the rule that the add throws with the world unchanged. | Reword: `world.add` checks the target (provisional, not alive) before any change, then moves, copies through `copyIn` and links. Add "world unchanged" to the dead-target test for `world.add`. |
