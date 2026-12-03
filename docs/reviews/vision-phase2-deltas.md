# Phase 2 vision changes awaiting the owner's decision

During Phase 2 (writing the milestone documents), `docs/vision.md` was edited without the owner's approval. Commit
`03ada01` ("docs: restore approved vision") put back the text the owner approved, but the milestone documents
(`docs/milestones/milestone-*.md`) still rely on those Phase 2 edits. Each item below is one Phase 2 edit (taken from
`git diff 03ada01 03ada01^ -- docs/vision.md`; dependency version changes excluded): where it sits, what the approved
vision says, what Phase 2 made it say, why the edit was made, which milestones rely on it, and what they would have to
change if it is rejected. Line numbers and approved text are those of `docs/vision.md` at `62dd7a7` ("docs: vision
for components of any shape"), which rewrote §3.2 after the restore; items 2 and 19 note where it changed the
picture.

Answer each item with accept or reject.

---

## 1. Parameterized component fields

- **Vision section:** §3.2 Elaborated, line 134.
- **Approved text:** "Stored members are of a primitive, enum or reference type; …"
- **Phase 2 text:** "Fields must be non-private and non-final, of a primitive, enum or reference type (parameterized
  ones such as `List<Item>` included)."
- **Why it was made:** Milestone 1 review 1, finding 6 (the draft rejected parameterized field types, which §3.2
  allows); then listed as an owner answer at the milestones gate: "component fields of parameterized types accepted"
  (`docs/PROGRESS.md` in commit `95927e5`).
- **Milestones relying on it:** 1 (l.17, l.176, l.341, l.362).
- **If rejected:** none if §3.2's "reference type" is read as already including them; otherwise Milestone 1 must reject
  non-reifiable field types (and item 23 falls with it).

## 2. Component superclass must be `Object`

- **Vision section:** §3.2 Elaborated, lines 135–136.
- **Approved text:** "A component that extends or implements another component, or a generic, inner, local or anonymous
  component type, is a compile error." (other supertypes allowed)
- **Phase 2 text:** "The class extends `Object` directly and needs an accessible no-argument constructor, …"
- **Why it was made:** Milestone 1 review 1, finding 6 (restriction absent from §3.2); recorded as an owner answer at
  the milestones gate, "superclass `Object` only" (`docs/PROGRESS.md` in `95927e5`). Milestone 1 l.186 gives the
  reason: inherited fields may be inaccessible from the descriptor's package, and the layout would depend on another
  class. Since `62dd7a7`, the vision follows [component-shapes](../decisions/component-shapes.md) (accepted
  2026-12-03): supertypes that are not components are allowed and their fields stored, which this edit contradicts.
- **Milestones relying on it:** 1 (l.18, l.186, l.348).
- **If rejected:** Milestone 1 drops the compile error for a superclass other than `Object` and must store inherited
  fields.

## 3. Value slots held by value descriptors

- **Vision section:** §3.2 Elaborated, line 262; §4.2 Engine build, lines 456–457; §7.19 Provided values, line 1165.
- **Approved text:** "The value lives in a typed slot owned by the engine, …"; step 1 "creates one slot per value";
  "The engine owns one slot per value, created at engine build".
- **Phase 2 text:** "… a typed slot held by the value's descriptor (an inject singleton), …"; "each value's slot is a
  field of its descriptor, a `@Singleton` bean created by inject during engine build".
- **Why it was made:** Milestone 6 review 1, finding 4 (descriptor-held slots avoid an unchecked cast); milestones
  audit 1, finding 13; rationale in Milestone 6 l.45–49. Commits `eb9153b`, `2eb9cfb`.
- **Milestones relying on it:** 6 (l.45, l.128–139, l.146), 8 (l.34), 11 (l.402).
- **If rejected:** Milestone 6 must have the engine create the slots and hand out typed slots some other way (the
  review notes this needs an unchecked cast); Milestones 8 and 11 follow.

## 4. Contributions take a `Provider` of the host

- **Vision section:** §4.1 Compile time, lines 417–421.
- **Approved text:** "an `@Inject` constructor taking the host, `@IntoSet(SystemContribution.class)`, and a factory
  method …"
- **Phase 2 text:** "… taking a `Provider` of the host … The factory method obtains the host once, when the first of
  its members passes the engine's filters (section 7.18), … so a host whose members are all filtered out is never
  created; …"
- **Why it was made:** Milestone 13 review 1, finding 7 (filtered hosts are still created with all their
  dependencies); offered to the owner at the gate (`docs/PROGRESS.md` in `805432c`) and recorded as an owner answer,
  "contributions take `Provider<Host>`" (`95927e5`).
- **Milestones relying on it:** 1 (l.197), 13 (l.32, l.360, l.369).
- **If rejected:** Milestone 1's contribution takes the host itself; Milestone 13 drops "never created" and documents
  that filtered hosts are still constructed.

## 5. `@Aspect` renamed `@AspectAnnotation`

- **Vision section:** §4.1 Compile time, line 440; §7.4 Aspect definitions, lines 701–704; §9 What ecs needs, line 1212.
- **Approved text:** "Reusable aspects are annotations marked `@Aspect`:" / `@Aspect(with = Enemy.class, …)`
- **Phase 2 text:** "Reusable aspects are annotations marked `@AspectAnnotation` (not `@Aspect`, which would clash
  with the `Aspect` value type of `world.query`, …)"
- **Why it was made:** [aspect-annotation-name](../decisions/aspect-annotation-name.md): `@Aspect` and the `Aspect`
  value type would share a name in `be.imgn.ecs`. Commit `ee7b203`.
- **Milestones relying on it:** 3 (l.9, l.85, l.184), 4 (l.76), 6 (l.13), 8 (l.8).
- **If rejected:** Milestones 3, 4, 6, 8 use `@Aspect`, and the `world.query` value type `Aspect` needs another name or
  package (the decision record and its index entry go too).

## 6. Engine depends on phase and value descriptor sets

- **Vision section:** §4.2 Engine build, lines 450–454.
- **Approved text:** "`Engine` depends on `World`, the set of `SystemContribution`s and `EngineConfig`; … the two sets
  have `@Default` empty providers, so an application with no systems or no components still builds."
- **Phase 2 text:** "… the sets of `SystemContribution`s, phase descriptors and value descriptors, … the component,
  contribution and value-descriptor sets have `@Default` empty providers, … (the phase set needs none: `ecs` always
  contributes its shipped phases)."
- **Why it was made:** Milestone 4 review 1, finding 8 and Milestone 6 review 2, finding 1 (how engine build receives
  the descriptors, and whether each set needs a default). Commit `79b70bf`.
- **Milestones relying on it:** 4 (l.82), 6 (l.20, l.74, l.117–118, l.299), 13 (l.73).
- **If rejected:** Milestones 4 and 6 must name another way for engine build to obtain phase and value descriptors.

## 7. One command buffer per chunk for `@Parallel`

- **Vision section:** §4.1 line 415; §7.3 Safe structural changes, lines 674, 676; §7.11 Parallelism, lines 935, 976.
- **Approved text:** "one instance of the system class per worker, each with its own `$C$$Impl` instances, stores
  and command buffer"; "(one per worker for `@Parallel` systems)"; "worker buffers in chunk order".
- **Phase 2 text:** "… its own flyweights and stores, and one command buffer per chunk"; "(one per chunk for
  `@Parallel` systems)"; "chunk buffers in chunk order".
- **Why it was made:** Milestone 11 review 1, finding 5 (per-worker buffers grow at random ticks because chunks are
  claimed dynamically, so the zero-allocation test fails at random). Commit `805432c` (also edited
  `decisions/deferred-commands.md`).
- **Milestones relying on it:** 2 (l.18), 11 (l.36, l.212–223, l.229, l.409).
- **If rejected:** Milestone 11 returns to per-worker buffers and needs another answer to review 1's finding 5;
  Milestone 2's buffer ownership follows.

## 8. Worker tick protocol (join and leave)

- **Vision section:** §4.3 Hot path, "Failures", lines 522–523; §7.11 Parallelism, "Running the graph", lines 964–965.
- **Approved text:** "workers catch the `Throwable` … and still arrive at the barrier"; "an atomic head that workers
  take from, waiting (spin, then park) on a slot not yet published: no lock and no allocation."
- **Phase 2 text:** "… and still leave the tick they joined"; "an atomic head that workers advance only over
  published slots (spinning, then parking, while none is): … A counter of remaining nodes ends the tick, and a tick
  waits only for the workers that joined it (Milestone 11 specifies the protocol)."
- **Why it was made:** Milestone 11 review 1, finding 2 (with inline completions fewer slots are published than
  claimed, so a worker can wait forever) and finding 7 (each tick waits for the slowest wake-up). Commit `805432c`.
- **Milestones relying on it:** 11 (l.42, l.170–177, l.189, l.255).
- **If rejected:** Milestone 11 must use a barrier every worker arrives at and the claim-a-head-index queue, and solve
  review 1's finding 2 another way.

## 9. Where a provisional handle may be used

- **Vision section:** §7.3 Safe structural changes, lines 668–669.
- **Approved text:** "It can be used in any buffer of the same flush, including as a value: …"
- **Phase 2 text:** "It can be used, including as a value, in any buffer of the same flush that is applied after the
  one that created it, or later in that same buffer; any other use throws at the flush (one compare per handle): …"
- **Why it was made:** Milestones audit 2, finding 1 (observer buffers, and chunk buffers, applied before the creating
  buffer read a stale slot and silently mutate an unrelated entity). Commit `2dbf9ad`.
- **Milestones relying on it:** 2 (l.33–37), 8 (l.83–84, l.106), 9 (l.15–16), 10 (l.38), 11 (l.229).
- **If rejected:** Milestone 2 must resolve handles from any buffer of the flush (e.g. resolve all creates first), and
  Milestones 8–11 drop the "throws at the flush" rule.

## 10. Store-and-parameter diagnostic is a note

- **Vision section:** §7.3 Safe structural changes, "Values", lines 685–686.
- **Approved text:** "the processor warns when a system has both a writable `C` parameter and a writable `Store<C>`."
- **Phase 2 text:** "the processor emits a note (never a warning, which would fail builds under `-Werror`) when …"
- **Why it was made:** Milestone 2 review 1, finding 3 (a processor warning fails every `-Werror` build and
  `@SuppressWarnings` does not silence it). Commit `eb9153b`.
- **Milestones relying on it:** 2 (l.79, l.296, l.323), 11 (l.73, l.426, same rule for another diagnostic).
- **If rejected:** Milestones 2 and 11 emit warnings, which break `-Werror` builds unless a suppression mechanism is
  specified.

## 11. Counter advances after failed ticks and observer batches

- **Vision section:** §7.7 Change detection, "Counter", lines 785–786.
- **Approved text:** "… and at the end of every tick, of a group or of one system."
- **Phase 2 text:** "… of a group or of one system, completed or failed; an observer batch advances it after its
  batch, even when the batch throws."
- **Why it was made:** Milestone 8 review 3, finding 1 (a throwing observer batch never advances the counter, so later
  writes carry its start; the resolution extends this to failed ticks). Commit `46d8ed6`.
- **Milestones relying on it:** 7 (l.24, l.28, l.387, l.424), 8 (l.118, l.207), 11 (l.273).
- **If rejected:** Milestones 7, 8 and 11 drop the failure-path advance and must accept or otherwise handle missed
  changes after a failure.

## 12. Change window `since < stamp < start`

- **Vision section:** §7.7 Change detection, "Seeing changes", line 791.
- **Approved text:** "A system sees rows stamped after its previous start."
- **Phase 2 text:** "A system sees rows stamped after its previous start and before its current one
  (`since < stamp < start`), so it never sees its own writes, even within a run."
- **Why it was made:** Milestone 7 review 1, finding 4 (a lower bound alone lets writes made during a run or pass be
  seen twice); listed as a shared rule in milestones audit 1. Commit `93a1bf1`.
- **Milestones relying on it:** 7 (l.39–40, l.155, l.406), 8 (l.116, l.421).
- **If rejected:** Milestones 7 and 8 use a lower bound only and must define what a system sees of its own writes.

## 13. `world.query` change-detection passes

- **Vision section:** §7.7 Change detection, "Seeing changes", lines 791–792.
- **Approved text:** (absent; the bullet speaks of systems only)
- **Phase 2 text:** "A query built with `world.query` sees changes in passes: a pass starts when a cursor opens while
  none of that query's cursors is open, … building the query advances the counter, so its first pass sees earlier
  writes."
- **Why it was made:** Milestone 7 review 1, findings 3 (first pass missed earlier writes) and 4 (pass window).
  Commit `93a1bf1`.
- **Milestones relying on it:** 7 (l.25, l.94–96, l.325, l.430–432).
- **If rejected:** Milestone 7 needs another definition of what a change-filtered `world.query` sees.

## 14. Several components in one `@Changed`/`@Added` mean any

- **Vision section:** §7.7 Change detection, "Seeing changes", lines 791–792.
- **Approved text:** (absent; §7.7 speaks of a single component)
- **Phase 2 text:** "Within one `@Changed({A, B})` or `@Added({A, B})`, an entity passes when any listed component
  changed (or was added), as with `@WithAny`; separate annotations must all pass."
- **Why it was made:** Milestone 7 review 1, finding 10 (OR undocumented in the vision); offered to the owner at the
  gate (`805432c`) and recorded as an owner answer, "`@Changed({A, B})` means any of them" (`95927e5`). Vision edit in
  `93a1bf1`.
- **Milestones relying on it:** 7 (l.6–8, l.66).
- **If rejected:** Milestone 7 must use AND within one annotation (or a single component per annotation).

## 15. System stores write only during their run

- **Vision section:** §7.7 Change detection, "Who stamps", lines 795–796.
- **Approved text:** "the engine gives each system (and each worker) its own store instances, which carry the system's
  start value, and `world.store(...)` returns stores that stamp the current value."
- **Phase 2 text:** "the engine gives each system and observer its own store instances, which carry its start value and
  write only during its run (`IllegalStateException` otherwise; reads stay allowed), … for code outside systems."
- **Why it was made:** Milestones audit 3, finding 1 (a retained parameter store written outside its run stamps the
  owner's old start, so changes are lost). Commit `5414420`.
- **Milestones relying on it:** 2 (l.56–58, l.123), 7 (l.53), 8 (l.71–73).
- **If rejected:** Milestones 2, 7, 8 allow writes through retained stores and must fix the stale-stamp problem another
  way.

## 16. Clamp at every single-threaded check point

- **Vision section:** §7.7 Change detection, "Wrap-around", lines 797–799.
- **Approved text:** "the next `tick` first clamps stamps and last-start values older than 2^29 steps …"
- **Phase 2 text:** "the next single-threaded check point (the start of a `tick`, of a `world.query` pass, or of a
  between-ticks round) first clamps stamps and the last-start values of systems, queries and observers …"
- **Why it was made:** Milestone 7 review 1, finding 14 (a world driven only between ticks never clamps) and
  milestones audit 2, finding 2 (observers missing from the clamp). Commit `2dbf9ad`.
- **Milestones relying on it:** 7 (l.76–85, l.380–381), 8 (l.123–126, l.422–424), 11 (l.169, l.198).
- **If rejected:** Milestones 7 and 8 clamp only at `tick` and must bound or document between-ticks-only use.

## 17. `@Flush` systems sorted by their own key

- **Vision section:** §7.9 Scheduling and ordering control, "The defined order", lines 888–889.
- **Approved text:** "the graph's barrier nodes (section 7.11) carry no key and are released as soon as they are
  ready."
- **Phase 2 text:** "the graph's phase entry and exit nodes (section 7.11) carry no key and are released as soon as they
  are ready; a `@Flush` system is sorted by its own key like any system, and its barrier edges follow from the
  resulting order."
- **Why it was made:** Milestone 4 review 1, finding 1 (read together, an unconstrained `@Flush` system would be
  released first and flush almost nothing). Commit `eb9153b`.
- **Milestones relying on it:** 4 (l.25, l.28, l.196, l.315).
- **If rejected:** Milestone 4 must resolve the ambiguity another way (the approved text treats `@Flush` as a keyless
  barrier).

## 18. `world.relationStore(C.class)`

- **Vision section:** §7.10 Entity relationships, line 914.
- **Approved text:** "The store of a relationship component is a `RelationStore<C>`, which walks the index …"
- **Phase 2 text:** "… is a `RelationStore<C>` (a system parameter, or `world.relationStore(C.class)` between
  ticks), which walks the index …"
- **Why it was made:** Milestone 9 review 1, findings 7 (justify `relationStore`: a typed walk between ticks without a
  cast) and 11. Commit `93a1bf1`.
- **Milestones relying on it:** 9 (l.72–73).
- **If rejected:** Milestone 9 drops `world.relationStore`; loop code casts `world.store(ChildOf.class)` or walks only
  inside systems.

## 19. Template example without a constructor argument

- **Vision section:** §7.12 Entity templates, line 1008.
- **Approved text:** `.with(new Health())             // points = 100, the class's default` (since `62dd7a7`;
  `03ada01` had `.with(new Health(30))`)
- **Phase 2 text:** `.with(health)                   // a Health whose points were set to 30`
- **Why it was made:** Milestones audit 1, finding 18 (Milestone 2's `Health` has no such constructor; resolution:
  "vision's `new Health(30)` needs a vision edit"). Commit `2eb9cfb`.
- **Milestones relying on it:** 10 (l.138–143, follows the same pattern; `Health` declared in Milestone 2 l.203).
- **If rejected:** nothing in the milestones changes; `62dd7a7` already removed the constructor argument the audit
  objected to.

## 20. Vectorizing hardware defined as x86-64 AVX2

- **Vision section:** §8 Performance principles, point 5, line 1198.
- **Approved text:** "separately for vectorizing and non-vectorizing hardware when they differ."
- **Phase 2 text:** "separately for vectorizing hardware (x86-64 with AVX2 or wider) whenever such a machine is
  measured."
- **Why it was made:** Milestones audit 1, finding 10 (the §8.5 reporting rule landed in no milestone). Commit
  `2eb9cfb`.
- **Milestones relying on it:** 1 (l.414, l.450–452).
- **If rejected:** Milestone 1's harness rule reverts to "when they differ", without naming the hardware.

## 21. Prerequisites: "none blocking", inject condition properties

- **Vision section:** §9 What ecs needs from gaia and inject, "Prerequisites", line 1219.
- **Approved text:** "None known. Milestone documents record any they discover, …"
- **Phase 2 text:** "None blocking. Milestone documents record what they discover (Milestone 13: inject has no
  per-injector condition properties, worked around with `EngineConfig` filters), …"
- **Why it was made:** Milestones audit 1, finding 20 (vision §9 still read "None known"); its resolution says "vision
  §9 left as is", yet commit `2eb9cfb` edited it. The missing feature is confirmed in Milestone 13 review 1.
- **Milestones relying on it:** 13 (l.35, l.340–346); index (l.39–40).
- **If rejected:** nothing in the milestones changes; §9 stays out of step with Milestone 13 and the index.

## 22. Checkstyle visibility suppression widened to main sources

- **Vision section:** §10 Points for the vision gate, point 5 "Build settings", *Visibility*, lines 1272–1275.
- **Approved text:** "For component classes with public fields in the test sources of `ecs`, `ecs-tests` and
  `ecs-benchmarks`, which test the field shape, a module-level suppressions file …"
- **Phase 2 text:** "For component classes in the test sources of `ecs` and in the main and test sources of
  `ecs-tests` and `ecs-benchmarks` (two unpublished modules), …"
- **Why it was made:** recorded as an owner answer at the milestones gate: "the Checkstyle `VisibilityModifier`
  suppression widened to the main sources of `ecs-tests` and `ecs-benchmarks`" (`docs/PROGRESS.md` in `95927e5`);
  those modules keep components in `src/main/java` (Milestone 1 l.84–86).
- **Milestones relying on it:** 1 (l.13, l.81–86).
- **If rejected:** Milestone 1 must move those components to test sources or annotate their fields; the suppression
  pattern covers test sources only.

## 23. One suppressed unchecked cast in generated code

- **Vision section:** §10 Points for the vision gate, point 5 "Build settings", *Generated code*, lines 1276–1277.
- **Approved text:** "Everything ecs-processor generates compiles without warnings under the parent's `-Xlint:all
  -Werror` (no raw or unchecked casts); …"
- **Phase 2 text:** "… with no raw casts and one kind of unchecked cast: the typed view of a reference column whose
  field type is parameterized (`(List<Item>[]) column`, …), confined to a private one-line helper annotated
  `@SuppressWarnings("unchecked")` …"
- **Why it was made:** consequence of item 1 (Java has no generic array creation); Milestone 1 review 1, finding 6;
  recorded as an owner answer, "each column's typed view through one suppressed helper in generated code"
  (`docs/PROGRESS.md` in `95927e5`).
- **Milestones relying on it:** 1 (l.17–18, l.176–181, l.341–342).
- **If rejected:** Milestone 1 must reject parameterized field types (item 1) or find a cast-free typed view.

---

## Summary

| # | Title | Section | Milestones |
|---|---|---|---|
| 1 | Parameterized component fields | §3.2 | 1 |
| 2 | Component superclass must be `Object` | §3.2 | 1 |
| 3 | Value slots held by value descriptors | §3.2, §4.2, §7.19 | 6, 8, 11 |
| 4 | Contributions take a `Provider` of the host | §4.1 | 1, 13 |
| 5 | `@Aspect` renamed `@AspectAnnotation` | §4.1, §7.4, §9 | 3, 4, 6, 8 |
| 6 | Engine depends on phase and value descriptor sets | §4.2 | 4, 6, 13 |
| 7 | One command buffer per chunk for `@Parallel` | §4.1, §7.3, §7.11 | 2, 11 |
| 8 | Worker tick protocol (join and leave) | §4.3, §7.11 | 11 |
| 9 | Where a provisional handle may be used | §7.3 | 2, 8, 9, 10, 11 |
| 10 | Store-and-parameter diagnostic is a note | §7.3 | 2, 11 |
| 11 | Counter advances after failed ticks and observer batches | §7.7 | 7, 8, 11 |
| 12 | Change window `since < stamp < start` | §7.7 | 7, 8 |
| 13 | `world.query` change-detection passes | §7.7 | 7 |
| 14 | Several components in one `@Changed`/`@Added` mean any | §7.7 | 7 |
| 15 | System stores write only during their run | §7.7 | 2, 7, 8 |
| 16 | Clamp at every single-threaded check point | §7.7 | 7, 8, 11 |
| 17 | `@Flush` systems sorted by their own key | §7.9 | 4 |
| 18 | `world.relationStore(C.class)` | §7.10 | 9 |
| 19 | Template example without a constructor argument | §7.12 | 10 |
| 20 | Vectorizing hardware defined as x86-64 AVX2 | §8 | 1 |
| 21 | Prerequisites: "none blocking", inject condition properties | §9 | 13 |
| 22 | Checkstyle visibility suppression widened to main sources | §10 | 1 |
| 23 | One suppressed unchecked cast in generated code | §10 | 1 |
