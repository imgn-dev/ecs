# Milestones audit, round 3

Auditor: separate agent. Scope: [index](../milestones/index.md) and Milestones 1 to 13, against the brief (Phase 2,
"The overriding priority: runtime speed", "How I envision systems"), the [vision](../vision.md), the decision records,
the [round-1](milestones-audit-1.md) and [round-2](milestones-audit-2.md) audits and the round-3 reviews of Milestones
2, 7, 8 and 11 (resolved findings not re-raised).

**Verdict.** The set can be implemented in order as written: every milestone depends only on earlier ones, Milestone 1
is the end-to-end slice (processor → generated system → `tick`) with the JMH harness and the exact zero-allocation
test, each of the brief's 17 features lands in exactly one milestone, and every rule of vision §3–§8 has a home. The
round-1 and round-2 audit resolutions and the round-3 review resolutions hold in the text. The shared rules read the
same wherever they recur: provisional handles accepted by the creating buffer's apply position, with range,
resolution array and apply position reset together at flush end or discard and fresh ids taken only there (Milestones
2, 8, 9, 10, 11); the `recording` flag on every kind of buffer; the tick check order delta, closed, tick running,
observer, open cursor (Milestones 1, 3, 5, 8, 11); the clamp after every tick check, at `world.query` pass starts and
at between-ticks round starts, first on the loop thread in Milestone 11; the counter advanced at the end of every
tick, completed or failed (Milestone 7), and by `end()` in the `finally` of every begun observer batch (Milestone 8).
No blocker. One major: Milestone 2 makes a parameter `Store` retained by its host legal between ticks and in later
systems, but Milestone 7 has every parameter store stamp the start its owner last carried, so such a write is stamped
too old and later systems silently miss it, against vision §7.7. The minors are restatements in Milestone 11 that omit
the failed-tick counter advance and the `finally` around a chunk's latest-stamp raise, one Milestone 7 test that needs
Milestone 8, stale forward notes on `tick`/`activate` exception lists, an undefined error for one difference-based gate,
and wording. **0 blockers, 1 major, 10 minors.**

## Coverage: the brief's required features

| Required feature (brief) | Milestone | Extended by (not a second delivery) |
|---|---|---|
| Systems activated and deactivated at runtime | 5 | observers toggle through `Commands` (8); inactive nodes complete at once, toggles after `close()` (11) |
| Cache-friendly component storage | 1 | `World.trim()` (2); `Columns` holder (3); stamp columns (7); template tables kept apart (10) |
| Safe structural changes | 2 | between-ticks freeze and `world.commands()` (3); `@Flush` barrier node (4); observer passes (8); `@EntityRef` remap (9); spawns (10); chunk buffers (11) |
| Aspect definitions for entity filtering | 3 | `@Changed`/`@Added` as aspect parts (7); aspects on observers (8) |
| Querying | 3 | `Query` in no-entity systems (4); change-filtered queries and passes (7); per-participant queries (11) |
| Several system types (per-entity, no-entity, interval) | 4 | per-entity systems are Milestone 1's slice; standalone variants (5) |
| Lifecycle events and observers | 8 | policy events (9); spawn events (10); flushes on workers (11); load events (12) |
| Change detection | 7 | observer starts and `end()` (8); re-targeting (9); spawns (10); per-chunk stamps (11); loads (12) |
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
| §3.1 restated model: methods, inject hosts, user loop, `@Standalone`, handles, graph, shipped lifecycle, values | 1, 1, 1, 5, 5, 4/11, 4, 6 |
| §3.2 components and field rules; groups and phases; standalone and unique names; values; parameter table; kinds; defined order | 1; 1/4; 5, 4 (+5, 8); 6; 1, 2, 3, 6, 9; 1, 3, 4; 4 |
| §4.1 descriptors, stores, system and observer classes, contributions, phase/value descriptors, processor checks | 1, 2, 1, 8, 1 (+13), 4/6, every milestone |
| §4.2 engine build steps 1–5, `@PreDestroy`/`close()` | 4/6, 1, 5/6, 4/11, 11; 11 |
| §4.3 hot path, reference compare, latest stamps, failures | 1, 1, 7, 1/2/7/8/11 |
| §5 modules | 1, 4 (`ecs-processor` on `ecs`), 13 (`ecs-testing`) |
| §6 storage, handles, transitions, matching, capacity | 1, 1, 1, 1/3/10, 1/2 |
| §7.1 handles, toggling, own tick, `systems()` rules; required groups | 5, 4/5; 13 |
| §7.3 recording, applying, provisional handles, `@Flush`, freeze, values note | 2 (+3, 4, 8, 9, 10, 11) |
| §7.4–§7.5 aspects, queries, cursors, pools | 3 (+7, 8, 11) |
| §7.6; §7.7; §7.8 | 4; 7 (+8 observers, clamp rounds); 8 |
| §7.9 ordering, phases, providers first | 4, 4, 6 |
| §7.10; §7.11; §7.12; §7.13; §7.14 | 9; 11; 10; 2; 12 |
| §7.16–§7.19 low allocation, DI, modularity, provided values | 1 and every milestone; 1/13; 13; 6 |
| §8 principles, two baselines, vectorizing hardware, scaling | 1 (harness, noise and non-regression rules), 1 (§8.5), 11 |

## Findings

| # | Severity | Milestones / sections | Finding | Suggested fix | Resolution |
|---|---|---|---|---|---|
| 1 | major | M2 Scope 5 and Test requirements ("immediate `add`/`remove` on a system-parameter store … works when the retained store is used between ticks"); M3 Test requirements (a store "retained by its host" read by a later system of the same tick); M7 *Who stamps* ("A store handed to a system carries its start: the generated `run` calls the store's `stamp(int)` right after `begin()`"); M8 observer stores; M11 `prepareChunks`; vision §7.7 | Milestone 2 makes a parameter store retained by its host legal outside its system's run: between ticks, and (only `world.store` stores are refused during a tick) from a later system of the same tick. Unlike `Query` parameters (Milestone 3: ISE outside the run), nothing restricts a retained store's `write`. Milestone 7 stamps such a write with the start the store last carried, the owning system's start `s`, which is older than the starts of systems that ran after it. Example: `S` (start `s`) keeps its `Store<Health>`; a `@Changed(Health)` system `R` runs later in the same tick (start `r > s`); between ticks the loop writes through the kept store. The row gets `s`, and `R`'s next window `r < stamp < r'` excludes it, so `R` silently misses the change. Vision §7.7 requires "writes outside systems (between ticks …) stamp the current value" and that a change is never missed. The same holds for an observer's store (batch start), for a per-worker store, and for a write by a later system of the same tick, whose write also escapes that system's declared access. Adds are unaffected (they always stamp the current counter); only the comparing `write` is. | Pick one rule in Milestone 7 and test it. (a) After each run (and each batch, each node), in the `finally`, the generated code switches its writable stores back to "current counter" mode (`stamp` with a sentinel the store reads as `StoreSupport.counter()`), so writes outside the run stamp as `world.store` writes do; or (b) a parameter store's `write` outside its owner's run throws `IllegalStateException`, as a `Query` parameter does, with Milestone 2's retained-store tests restricted to the immediate structural calls. Add an end-to-end test: a write through a retained store between ticks is seen by a `@Changed` system that ran after the store's owner. State in Milestone 11 that using another system's store during a tick is undeclared access under the parallel contract. | Fixed, option (b): a parameter store writes only while its owner buffer records (M2 rule and tests, M7 rule and e2e test, M8, M9, M11) |
| 2 | minor | M11 *Failure* ("discards the buffers recorded since the last flush, resets the tick state and rethrows"); *Padding* ("the world's change counter (advanced at every system start, flush and observer batch …)"); M7 *The change counter* | Milestone 7 makes a failed tick advance the counter once on its failure path, between resetting the in-tick state and rethrowing. Milestone 11 spells out the parallel failure path step by step without that advance, and its list of advance points omits the end of a tick. Nothing in Milestone 11's *Failures* tests checks change detection after a failed parallel tick, so the gap that Milestone 8's round-3 major closed for observers could reappear here unnoticed. | Add the end-of-tick advance to *Failure* ("resets the tick state, advances the counter once (Milestone 7), and rethrows") and to the *Padding* list; extend the *Failures* e2e test with Milestone 7's failed-tick case run on a worker. | Fixed: M11 *Failure* and *Padding* list the failed-tick advance; *Failures* e2e runs M7's failed-tick case on a worker |
| 3 | minor | M11 *Chunks* ("Every chunk raises a table's latest stamp to the same start value"); M7 *Latest stamp per table* (raised "in a `finally`"); M7 e2e (writer throwing partway through a table) | Milestone 7 raises the latest stamp in a `finally` so rows written before a throwing user call stay visible to `@Changed` readers. Milestone 11's chunk `run`, a separate generated entry point, does not say so; a chunk that throws after stamping rows would leave the table's latest stamp low and readers would skip those rows. | State that the chunk `run` raises its tables' latest stamps in a `finally`, and add the chunk case to the generated-source test and the *Failures* e2e test. | Fixed: M11 chunk `run` raises latest stamps in a `finally`; generated-source and *Failures* e2e tests added |
| 4 | minor | M7 Test requirements, clamp bullet ("a rejected `tick` call (from a running system or an observer …)") | Observers arrive in Milestone 8, so this Milestone 7 test cannot be written in order. | In Milestone 7, use a running system and an open between-ticks cursor; Milestone 8 adds the observer case to the same test. | Fixed: M7 test uses a running system and an open cursor; M8 adds the observer case |
| 5 | minor | M1 API (`SystemGroup.tick` comment: "ISE: a tick of this engine is running, or called from an observer (Milestone 8)"); M5 API (`SystemHandle.tick`, `Activatable.activate`) | The forward notes of the exception lists are incomplete: `SystemGroup.tick` omits the open cursor (Milestone 3) and the closed engine (Milestone 11); `SystemHandle.tick` and `Activatable.activate`/`deactivate` omit the closed engine. Milestone 5's text and Milestone 11 state the rules correctly; only the sketches lag. | Complete the three comments, or reference Milestone 5's check order. | Fixed: M1 `SystemGroup.tick` and M5 `SystemHandle.tick`, `activate`/`deactivate` comments completed |
| 6 | minor | M5 Scope (own tick: "an inactive system makes `handle.tick` return without effect"); M7 *The change counter* ("at the end of every tick … of a group or of one system"), *Wrap-around and clamp* | Whether an own tick of an inactive system still runs the clamp check and the end-of-tick advance is unstated: "without effect" and "every tick" pull in opposite directions. Both readings are harmless, but tests written from one text contradict the other. | Say in Milestone 7 that an own tick of an inactive system returns before the clamp check, the flush and the end-of-tick advance (or that it makes them), and add it to the counter-advance unit test. | Fixed: M7 says an inactive own tick returns before clamp check, flush and advance; unit test added |
| 7 | minor | M11 *Per-chunk buffers* ("A buffer passed to another thread while its chunk runs … a documented misuse"); M2 Scope 1 | The same hole exists between whole systems: in a parallel group, a system recording into another system's buffer kept in a host field passes the `recording` check whenever that other system happens to run concurrently. Only the chunk case is documented. | Extend the documented-misuse sentence to buffers of systems that run concurrently in a parallel group. | Fixed: M11 documented misuse extended to buffers and writable stores of concurrent systems |
| 8 | minor | M5 Performance, `ActivationBenchmark` ("(tick with all 32 inactive − tick of an empty group) / 32 ≤ 2 ns"); M1 *Harness rules* | The gate is a difference of two scores, but Milestone 1's harness defines the error and the rerun rule only for ratios. | Give the difference's error (√(e₁² + e₂²) on the times) and apply the rerun rule to it, or restate the gate as a ratio. | Fixed: M5 gives the difference's error √(e₁²/s₁⁴ + e₂²/s₂⁴) / 32 and applies the rerun rule |
| 9 | minor | M7 API sketch, generated `runStamping` (`$Position$Component.load`, `$Velocity$Component.load`, `$Position$Component.storeChanged`) | The generated names lose a `$` (vision §4: `$Position$$Component`), unlike every other sketch of the set. | Write `$Position$$Component` and `$Velocity$$Component`. | Fixed: `$Position$$Component` and `$Velocity$$Component` |
| 10 | minor | M9 Scope *Provisional handles in values* ("and nothing of the round is applied"); Test requirements ("nothing of that buffer applied"); Performance `destroyAndRespawn` ("spawned in one buffer") | The record-time IAE is thrown inside the recording system, so the tick fails and every buffer since the last flush is discarded (Milestone 2's failure semantics); "the round" and "that buffer" both understate it. "Spawned" in `destroyAndRespawn` and the hierarchy test reads as templates, which arrive in Milestone 10; the text means `commands.create()` plus adds. | Say "the tick fails and the buffers recorded since the last flush are discarded (Milestone 2)", and "created" instead of "spawned" in both places. | Fixed: M9 says the tick fails and buffers since the last flush are discarded; "created (`commands.create()` plus adds)" replaces "spawned" |
| 11 | minor | M13 *Modules* ("Generated classes declare no static field other than `static final` primitive or `String` constants"), ArchUnit rule (static fields in `be.imgn.ecs..` of a primitive type, `String`, an enum, `Class` or `VarHandle`); M8 SPI (`observers` returns `NO_OBSERVERS`) | Milestone 8's default `observers` returns a shared empty `GeneratedObserver[]` constant of `SystemContribution`, an array-typed static field that the ArchUnit rule rejects unless listed. It is harmless (an empty array is immutable) but will fail the rule as written. | List empty-array constants in the rule with their reason, or have the default return `new GeneratedObserver[0]` (engine build only). | Fixed: M8 default `observers` returns `new GeneratedObserver[0]` (engine build only) |
