# Milestones audit, round 1

Auditor: separate agent. Scope: [index](../milestones/index.md) and Milestones 1 to 13, against the brief (Phase 2,
"The overriding priority: runtime speed", "How I envision systems"), the [vision](../vision.md), the decision records
and the round-1 milestone reviews (resolved findings not re-raised).

**Verdict.** The set can be implemented in order as written: every milestone depends only on earlier ones, Milestone 1
is an end-to-end slice (processor → generated system → `tick`) with the JMH harness and the exact zero-allocation
test, each of the brief's 17 features lands in exactly one milestone, and every rule of vision §3–§8 has a home. The
shared rules (`Commands` final, provisional handles with never-reset sequences, tick/flush points, change windows
`since < stamp < start`, per-chunk buffers, notes never warnings, `EngineConfig` as an immutable value with copy
methods, the observer guard) are stated the same way wherever they recur. No blocker. The majors are cross-milestone
seams the per-milestone reviews could not see: the SPI that observers and change-filtered queries need is not
extended (`EngineContext` is typed on `SystemInfo`), members are identified by method name although a system and an
observer may share one, non-regression gates use four different rules, one example states an order the tie-break
contradicts, another allocates per call on the hot path, a few component names mean different things in different
milestones, and two rules (provisional handles in template values, vision §8.5's per-hardware idiomatic reporting) do
not reach every milestone that needs them. **0 blockers, 10 majors, 13 minors.**

## Coverage: the brief's required features

| Required feature (brief) | Milestone | Notes |
|---|---|---|
| Systems activated and deactivated at runtime | 5 | handles, `HostHandle`, `commands.activate`; parallel scheduler completes inactive nodes in 11 |
| Cache-friendly component storage | 1 | archetype SoA tables; `World.trim()` in 2 |
| Safe structural changes | 2 | `Commands`, frozen structure, `@Flush`; between-tick cursor freeze and `world.commands()` in 3, as an extension |
| Aspect definitions for entity filtering | 3 | `@Changed`/`@Added` as aspect parts in 7, on observers in 8 |
| Querying | 3 | change-filtered queries in 7 |
| Several system types (per-entity, no-entity, interval) | 4 | per-entity systems are Milestone 1's base slice; standalone in 5 |
| Lifecycle events and observers | 8 | policy events in 9, spawn events in 10, load events in 12 |
| Change detection | 7 | observer batches as starts in 8 |
| Scheduling and ordering control | 4 | provider edges in 6, conflict edges in 11 |
| Entity relationships | 9 | |
| Entity templates | 10 | template serialization in 12 |
| Tag components | 2 | |
| Serialization | 12 | |
| Parallelism inside a system and between systems | 11 | |
| Low allocation and low garbage pressure | 1 | harness and exact test; every milestone extends both |
| Dependency injection through inject | 1 | `@PreDestroy` in 11; conditions copied and `ecs-testing` in 13 |
| Modularity | 13 | |

Nothing is missing and nothing is delivered twice.

## Coverage: vision §3–§8

| Vision | Milestone(s) |
|---|---|
| §3.2 components, field rules, defaults, shallow copies | 1 (restrictions open at its gate) |
| §3.2 groups; phases and shipped `@Update`/`@Render` | 1; 4 |
| §3.2 `@Standalone`, unique names per class | 5; 4 (standalone and observers extend it in 5, 8) |
| §3.2 provided values; §7.19 | 6 (observer consumers in 8, worker visibility in 11) |
| §3.2 parameter table | 1 (`World`, `@Delta`, `@EntityId`), 2 (`Commands`, `Store`), 3 (`@Nullable`, `Query`), 6 (values), 9 (`RelationStore`) |
| §3.2 system kinds, interval rule; defined order | 1, 3 (aspect-only), 4; 4 |
| §4.1 descriptors, stores, system classes, observer classes, contributions, phase/value descriptors, checks | 1, 2, 1, 8, 1 (+13 conditions), 4/6, every milestone |
| §4.2 engine build, `EngineConfig`, `@PreDestroy` | 1, 11 |
| §4.3 hot path, reference compare, latest stamps, failures | 1, 7, 1/2/8/11 |
| §5 modules, `ecs-processor` on `ecs`, `ecs-testing` | 1, 4, 13 |
| §6 storage, recycling, transitions, matching, capacity | 1, `trim` in 2, template tables in 10 |
| §7.1 handles, toggling, own tick, `systems()` rules; required groups | 5, 4; 13 |
| §7.3 recording, applying, provisional handles, `@Flush`, between-ticks freeze, values note | 2, 3 (freeze), 9 (`@EntityRef` remap), 10 (spawn) |
| §7.4–§7.5 aspects, queries, cursors, pools | 3 (per-worker pools 11) |
| §7.7 change detection | 7 |
| §7.8 observers | 8 |
| §7.9 ordering, phases, providers before consumers | 4, 6 |
| §7.10 relationships | 9 |
| §7.11 access, graph, workers, `@Parallel`, false sharing | 11 |
| §7.12 templates | 10 |
| §7.13 tags | 2 |
| §7.14 serialization | 12 |
| §7.16–§7.17 low allocation, DI | 1 and every milestone; 1, 13 |
| §7.18 separate compilation, several engines, module path, composition | 13 |
| §8 performance principles, two baselines, scaling | 1 (harness), 11 (scaling); §8.5 per-hardware reporting: see #10 |

## Findings

| # | Severity | Milestones / sections | Finding | Suggested fix |
|---|---|---|---|---|
| 1 | major | M8 Scope "Generated observer classes"; M6 `ValueUse`; M13 `MemberInfo`, `LayoutUse`, `EngineContext.builds(String)` | Milestone 8 lets a system and an observer of one class share a name ("`$$System` and `$$Observer` classes differ"), but every later identification of a member is by method name alone: `builds(String method)`, `LayoutUse.method`, `ValueUse.method` ("may name an observer method"). With a system `x` in a filtered-out group and an observer `x` of the same host, `builds("x")` must answer both true and false, and the layout and value uses of the two cannot be told apart. | Simplest, and in line with vision §3.2 ("a class and a method name identify one system"): make names unique across systems and observers of a class (a compile error, added to Milestone 8's checks). Otherwise key every use by (method, observer flag): `builds(String method, boolean observer)`, an `observer` component in `ValueUse` and `LayoutUse`. |
| 2 | major | M2 API (`EngineContext.commands(SystemInfo)`); M3 (`EngineContext.query(SystemInfo, …)`); M8 SPI | Observers take `Commands`, `Store<C>` and `Query` parameters (Milestone 8 scope), and their generated classes hold "their command buffer and query pools as fields", but the only ways a contribution obtains a buffer or a query are `context.commands(SystemInfo)` and `context.query(SystemInfo, …)`; observers have an `ObserverInfo`. Milestone 8 does not extend `EngineContext`, so its own observer classes cannot be generated against the sketched SPI, nor can the flush order "observer buffers in observer order" be keyed. | Sketch the additions in Milestone 8: `Commands commands(ObserverInfo)` and `Query query(ObserverInfo, …)`, or a common supertype of `SystemInfo` and `ObserverInfo` taken by both methods. |
| 3 | major | M3 `EngineContext.query`, `Queries.begin`; M7 Scope "Queries", SPI additions | Milestone 7 puts `@Changed`/`@Added` on `Query` parameters, using the system's window so that `count()`, `contains()` and cursors agree within a run. Milestone 3's `EngineContext.query(SystemInfo, String[] all, none, any)` has no changed/added arrays, and `Queries.begin(Query)` passes no `since`/`start`. Milestone 7's SPI sketch extends `Table`, `GeneratedSystem` and the generated stores, but neither of these, so a change-filtered `Query` parameter can be neither created nor given its window. | Add to Milestone 7's SPI sketch: `query(…, String[] changed, String[] added)` and `Queries.begin(Query, int since, int start)` (or a `stamp`-like call after `begin()`, as for stores), and the matching processor test. |
| 4 | major | Vision §3.2 / M4 usage (`aim(Targeting targeting, …)`); M1 usage (`Targeting.forget`); M7 usage (`Targeting.retarget`) | `Targeting` is a component in Milestone 4 (and the vision's `Combat.aim`) and a host class in Milestones 1 and 7. A host class as a parameter is a compile error under Milestone 1's checks, so the examples contradict each other and the Milestone 4 end-to-end test "the vision's `Movement`/`Combat`/`Effects` example" cannot share fixtures with Milestone 1's. | Rename the hosts in Milestones 1 and 7 (`Forgetting`, `Hunting`), or the component in Milestone 4 (`Aim`), and keep the vision in step at the next vision edit. |
| 5 | major | M1, M6, M10 vs M12 (`Sprite`); M7 vs M12 (`Body`); M2 vs M11 (`Decay`) | Component and host declarations conflict across milestones. `Sprite` is `layer`/`name`/`frame`/`visible` in Milestone 1 (Milestone 6 writes `sprite.visible`), but `atlasKey`/`transient texture` in Milestone 12. `Body` is a component with `radius` in Milestone 7 (`@Added(Body.class)`, `@Read Body body`) and a non-component engine object in Milestone 12 (`PhysicsBody { Body body; }`); one name cannot be both. `Decay.decay` is `@Simulation decay(Health)` in Milestone 2 and `@Update @Parallel decay(Health, @EntityId long, Commands)` in Milestone 11. Shared test fixtures in `ecs-tests` cannot follow all of them. | Use distinct names for distinct declarations (Milestone 12: `TexturedSprite` or keep Milestone 1's `Sprite` and add a `transient` field to a new `SpriteTexture` component; `PhysicsHandle` holding a `RigidBody`; Milestone 11: `ParallelDecay`), or state that a later declaration replaces an earlier one. |
| 6 | major | M11 usage "Resources for state the engine cannot see" | The comment says `ScorePublishing.publish` is "ordered after score (write/read conflict)". Conflict edges follow the defined order (vision §7.9, §7.11), whose tie-break is the host binary name: `…ScorePublishing` sorts before `…Scoring` (`'P'` < `'i'`), so the edge runs publish → score and `publish` runs first. An end-to-end test written from the example would expect the wrong order. | Add `@After(Scoring.class)` to `publish` (and say that conflicts never reorder, they only follow the defined order), or rename the hosts so the names sort as described. |
| 7 | major | M8 usage `Freeze.freeze`; M5 API ("a lookup returns a new view … allocates") | The observer calls `engine.get().system(Movement.class, "move")` on every batch. Milestone 5 states that a lookup allocates a view and that handles are looked up once and kept (its own `Pause` example caches the handle). The example therefore allocates on the hot path whenever `Frozen` is added, contradicting vision §8.1 and the zero-allocation tests it teaches users to pass. | Cache the handle in a field on first use, as in Milestone 5's `Pause`. |
| 8 | major | M3 Performance "Non-regression"; M7 last bullet; M11 "Sequential paths unchanged"; M13 Performance | Non-regression across builds uses four rules: Milestone 3 "≥ 0.95 of its Milestone 2 score on the same machine" (no protocol), Milestone 7 "keeps its ratio to the flyweight baseline within 2 %", Milestone 11 "after / before ≥ 0.95, forks of the two builds alternating in one session", Milestone 13 "at least 0.98 × its result before this milestone" (no protocol). Comparisons across separate sessions without alternation pick up thermal and turbo drift of several percent on the gating laptop, so 0.98 and "within 2 %" are below the measurement's resolution and can fail on a sound implementation. | Define one non-regression rule in Milestone 1's harness rules (Milestone 11's alternating-forks protocol, one threshold such as 0.95, the error propagation and rerun rule) and reference it from Milestones 3, 7, 11 and 13. |
| 9 | major | M9 Scope "Provisional handles in values"; M10 Scope "Spawns and relationships", API `Builder.with` | Milestone 9 rejects a provisional handle in any `@EntityRef` field outside buffers (`world.add`, immediate `Store.add`). Milestone 10's `with` rejects provisional (and dead) targets only for relationship values; a plain `@EntityRef` field (Milestone 9's `Owner`) holding a provisional handle is copied into the template and from there into every spawned row, where it stays provisional forever and is never remapped (template rows are not in any flush). | Apply Milestone 9's rule to every `@EntityRef` column in `Template.Builder.with` (IAE for a provisional handle), and add the test. |
| 10 | major | M1 Performance "Harness rules"; vision §8.5 | Vision §8.5 requires the ratio to the idiomatic loop to be "reported as the cost of plain classes, separately for vectorizing and non-vectorizing hardware when they differ". Milestone 1's harness rules gate on the aarch64 machine and report other machines "without a gate", but require no x86-64 (AVX2) run of the library benchmarks; only the spike measures it. The rule therefore lands in no milestone. | Add to the harness rules: the library benchmarks' idiomatic ratios are also reported on the x86-64 machine of the spike when available (or state that the spike's numbers serve as this report, and amend §8.5 accordingly). |
| 11 | minor | M4, M5, M6, M7, M8, M9 Performance preambles | These milestones restate the harness ("ratios against the flyweight-structured baseline … reported with JVM, CPU and core count") instead of citing Milestone 1's harness rules as Milestones 2, 3, 10, 11, 12 and 13 do, and omit the OS that Milestone 1 requires in reports. | Open each Performance section with "Milestone 1's harness rules apply", as the others do. |
| 12 | minor | M1 API sketch comments | The forward notes are incomplete: `EngineContext` lists Milestones 6 and 13 but not 2 (`stores`, `commands`) and 3 (`query`); `GeneratedSystem` lists 5 and 7 but not 11 (padding, `openNode`, `prepareChunks`, chunk `run`, `newWorkerInstance`); `SystemInfo` lists only Milestone 2. Milestone 3's sketch never shows the `SystemInfo` aspect members that Milestone 4 calls "Milestone 3's aspects". | Complete the comments or drop them in favour of "later milestones extend these"; add the aspect members to Milestone 3's sketch. |
| 13 | minor | M6 "Refinement of the vision's slot creation" | It says the vision has the engine create the slots; vision §4.2 step 1 and §7.19 "Storage" already place each slot in its `@Singleton` value descriptor. The paragraph describes a difference that no longer exists. | Reword as the rationale for the vision's choice, or remove it. |
| 14 | minor | M8 Scope "The observer guard"; M11 API (`Engine.close()`); M3, M7 | The guard's list forward-references Milestones 10 and 12 but not Milestone 11's `Engine.close()`. It also leaves `world.query`, `world.store` and `World.trim()` legal from an observer between ticks (they throw during a tick), so an observer can build a change-filtered query mid-flush, which allocates stamp columns (Milestone 7) while rounds are being applied. | Add `close()` to the forward list, and state whether `world.query`/`world.store`/`trim` from an observer throw (simplest: all setup calls throw from observers). |
| 15 | minor | M5 Scope (`hasSystem`); M13 Scope "hasSystem for optional features" | `hasSystem` is delivered and tested in Milestone 5; Milestone 13's bullet adds no behaviour, only a usage (the `DebugOverlay` example), which reads as a second delivery. | Drop the scope bullet in Milestone 13 or reword it as "tests `hasSystem` with conditional hosts". |
| 16 | minor | M12 Dependencies | Milestone 12's examples and tests use `@Update` and `@Added` systems (Milestones 4 and 7) and a second engine's handles; the list names 7 but not 4. Milestone 6's list omits Milestone 2 although its tests run in groups with flushes. | Add Milestone 4 to Milestone 12's list (and 2 to Milestone 6's if its tests need `Commands`). |
| 17 | minor | M2 usage ("`Decay` runs first") | In the `@Simulation` group of that page, `Chase` sorts before `Decay`; `Decay` runs before `Respawn` only. | "`Decay` runs before `Respawn`". |
| 18 | minor | M10 usage (`new Bow(5)`); vision §7.12 (`new Health(30)`) | Components need an accessible no-argument constructor (§3.2); a constructor with arguments is allowed beside it, but `Bow` is declared nowhere, and the vision's `new Health(30)` contradicts Milestone 2's `Health` (no such constructor). | Declare `Bow` with both constructors, or set the field as Milestone 10 does for `Health`. |
| 19 | minor | M11 usage `Scoring`, `ScorePublishing` | `private final ScoreBoard board;` without a constructor does not compile, unlike the other hosts of the set, which show their `@Inject` constructors. | Add the constructors or a `...` comment. |
| 20 | minor | M1 Prerequisites "Missing"; vision §9; index | Prerequisites are recorded consistently where they arise (Milestone 13's per-injector properties has what, why, proposed API and workaround), but the gaia candidate of Milestone 1 (primitive `int`→`int` map) has no proposed API, and nothing outside Milestone 13 says a prerequisite exists (vision §9 still reads "None known"; the index lists none). | Give the map's proposed API (`be.imgn.gaia.core.collect.IntIntMap` with `get`, `put`, `getOrDefault`), and list prerequisites in the index (one line pointing to Milestone 13). |
| 21 | minor | M1 Scope; index | For a "thin" slice, Milestone 1 carries much more than the path processor → system → `tick`: all eight primitive column kinds plus enum and reference columns, index retirement, a two-machine spike, six library benchmarks and the Checkstyle suppression. Each item is a foundation later milestones use, so the order holds, but the milestone is the largest of the set. | Either accept it and say why in the index, or move `FieldKindsBenchmark`, `EntityIdBenchmark` and the reference/enum columns to Milestone 2. |
| 22 | minor | M1 Performance "Decision rule"; index footnote | If accessors win, Milestone 1 says "the vision, the records and Milestones 1–3 are revised", the index says later milestones are "updated before their plans are written". Milestones 7, 8 and 11 hard-code flyweight shapes (`storeChanged`, batch loops, per-worker flyweights, padded-flyweight remedy). The two statements are compatible only when read together. | State the same rule in both places: Milestones 1–3 revised at the spike's gate, Milestones 4–13 before their plans. |
| 23 | minor | M12 API (`writeSnapshot` "throw … while a cursor is open") | Writing a snapshot reads the world; Milestone 3 keeps reads legal while a between-ticks cursor freezes the structure. Throwing is safe but stricter than the freeze rule, and unexplained. | Say why (a consistent snapshot while `world.commands()` is pending), or allow writes under an open cursor. |
