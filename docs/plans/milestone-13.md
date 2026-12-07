# Plan: Milestone 13

Implements [Milestone 13](../milestones/milestone-13.md) (modularity and testing support) on the Milestone 12 code.
The milestone document is the specification; this plan settles how, and the details the milestone leaves open. It was
written while Milestone 4's benchmarks and Milestone 5's review fixes were being finished, against the plans of
Milestones [6](milestone-6.md) to [12](milestone-12.md). Where their code ends up different, the owning step adapts
this plan to it and records the difference. The parts this plan leans on are:

- Milestone 6's `values()` and value checks;
- Milestone 8's `ObserverInfo`, `observers(context)` and cached host;
- Milestone 9's descriptor constructor and `ChildOf`;
- Milestone 11's `EngineConfig` read through `ApiAccess`, workers, `Engine.close()` and `newWorkerInstance`;
- Milestone 12's `IsolatedFixture` isolated mode and its `List<SerializedField>` constant.

## Order of work

Milestone 13's branches start once Milestone 12 is complete on `ecs-design`, its review fixes included. Four branches
off `ecs-design`, each a worktree under `.claude/worktrees/`, squashed and merged back in this order:

1. `m13-runtime` (step 1) and `m13-processor` (step 2), started in parallel; the runtime merges first.
   - `m13-runtime` passes `./mvnw clean verify` alone. The four new SPI methods (`ComponentDescriptor.layoutHash()`,
     `SystemContribution.hostType()`, `members()`, `layouts()`) get interim defaults on this branch:
     - `layoutHash()` throws `UnsupportedOperationException`;
     - `hostType()` returns `null`;
     - `members()` and `layouts()` return `List.of()`.

     The engine treats a contribution whose `hostType()` is `null` as a legacy one: its members are seen only after
     `create`, no filter applies to it, and no layout is checked. So the code the current processor generates, and
     every hand-written contribution and descriptor, keep working.
   - The runtime's unit tests use hand-written contributions that implement the new methods and call
     `context.builds`.
   - `m13-processor` builds its generation against stubs (`src/test/resources/stubs`) of the contract's types. Before
     its final verify it merges `ecs-design` into itself, as Milestone 5's processor did. It then:
     - makes the four methods abstract, removing the interim defaults and the engine's legacy path;
     - migrates every hand-written `SystemContribution` (the `ecs` test `Contribution`, `TableProbe` and the
       `*Baselines` contributions of `ecs-benchmarks`, plus any Milestones 6–12 add) and every hand-written
       `ComponentDescriptor` (the `ecs` test descriptors, `TableTest`, `WorldImplTest`) to implement them;
     - makes the reactor build pass.
2. `m13-e2e` (step 3), after both: the `ecs-testing` module (main code), its tests, and every end-to-end test.
3. `m13-bench` (step 4), after both, in parallel with step 3: `SeveralEnginesBenchmark`, the engine-build report, and
   the non-regression runs.
4. Step 5 (records) on `ecs-design`.

`./mvnw clean verify` passes on each branch before it merges, and on `ecs-design` after each merge.

### Plan check amendments

The [plan check](../reviews/milestone-13-plan-check.md) found one blocker, fixed in both documents; these points
override the steps below:

- **Excluded hosts:** a host excluded by `hosts` is never constructed (its constructor counter stays 0), and its
  dependencies are still bound. This follows vision §4.1 and the `Provider<Host>` contributions.
- **POMs:** the parent runs `dependency:analyze-only` with `failOnWarning`, so every used artifact is declared.
  - `ecs-testing` declares `be.imgn.inject:inject`, and `be.imgn.gaia:gaia-core` if it uses `checkArgument`.
  - The ArchUnit test declares `com.tngtech.archunit:archunit` at the parent's `${archunit.version}`, beside
    `archunit-junit6`.
  - Declaring a dependency overrides no parent setting, and no analyzer ignore is added.
- **Value slots under the builds guard:** each contribution resolves a value's slot lazily, once, by the first built
  member that uses it. `context.value` stays legal for a value whose provider was filtered out (the descriptor is
  still bound); the value checks then report the missing provider for built consumers only.
- **No new compile error:** a class-file descriptor without `LAYOUT_HASH` is hashed from its `LAYOUT` and relation
  flag.
- **Engine build order:** the ordering checks (`Schedule`'s engine-build checks) run before any `create`, from the
  `SystemInfo`s in `members()`; only node building runs after creation.
- **Decision 1:** `withGroupType` stays a copy, for consistency with the other `with...` copies. The 7-parameter
  reason is wrong: the constructor has 6.
- **`groupType()`:** non-null for every grouped system once the processor branch makes the methods abstract; null only
  for standalone systems.
- **`StaticStateTest` allow-list** names its known entries, including `ChildOf`'s generated descriptor's
  `List<SerializedField>` constant; the milestone's "(today: …)" list is updated in step 5.
- **Decision 9:** the child JVM is what the milestone requires, not the only possible way. The exports and opens checks
  reuse Milestone 9's `ModuleDescriptorTest`.
- **`EngineBuildBenchmark`:** its 100 hand-written contributions each have a distinct `hostType()` and distinct method
  names.

## Contract between generated code and the runtime

Steps 1 and 2 run in parallel, so they share these signatures exactly. Everything else is the owning step's choice.

```java
// be.imgn.ecs
public final class EngineConfig {                  // Milestones 1 and 11, plus (each returns a changed copy; read
                                                   // by the engine through ApiAccess, no public getters):
    public EngineConfig hostFilter(Predicate<? super Class<?>> hosts);                       // NPE; ANDed
    public EngineConfig groupFilter(Predicate<? super Class<? extends Annotation>> groups);  // NPE; ANDed
    public EngineConfig requireGroups(Set<Class<? extends Annotation>> groups);
        // NPE on a null set or element; IAE for Standalone.class; adds to the groups already required
}

// be.imgn.ecs.spi
public abstract class ComponentDescriptor {        // Milestones 1, 9 and 12, plus:
    public abstract long layoutHash();
}

public final class SystemInfo {                    // Milestones 1 to 11, plus:
    public SystemInfo withGroupType(Class<? extends Annotation> groupType);
        // copy; NPE; IAE unless groupType.getName() equals group(); ISE for a standalone system
    public @Nullable Class<? extends Annotation> groupType();   // null until set, and for a standalone system
}

public record LayoutUse(String method, String component, long layoutHash) {}   // NPE on null method or component

public abstract class SystemContribution {         // Milestones 1, 6 and 8, plus (read before any create):
    public abstract Class<?> hostType();
    public abstract List<MemberInfo> members();     // every SystemInfo and ObserverInfo, declaration order
    public abstract List<LayoutUse> layouts();
}

public interface EngineContext {                   // Milestones 1 to 11, plus:
    boolean builds(MemberInfo member);
        // true when engine build decided to build this very instance; NPE; IAE for an instance no contribution
        // listed in members()
}
```

**Layout hash.** It is computed by the processor and never by the runtime, which only compares the two constants:
64-bit FNV-1a (offset basis `0xcbf29ce484222325`, prime `0x100000001b3`) over the UTF-8 bytes of `relation\n` or
`component\n` followed by Milestone 1's `LAYOUT` string. That string is the published layout: one line per column in
layout order, with its shape, member name, kind, Milestone 9's ` ref` flag, and type. A tag's `LAYOUT` is empty, so tag
to data changes the hash. Every single change the milestone lists changes the `LAYOUT` string or the first line.

**Generated descriptor**, besides what earlier milestones generate:

```java
public static final long LAYOUT_HASH = 0x3c1f6a2be8d0947fL;

@Override
public long layoutHash() {
    return LAYOUT_HASH;
}
```

**Generated contribution**, for the milestone's `DebugOverlay` (a `@Render` system, a standalone system, and Milestone
8's observers if any):

```java
@IntoSet(SystemContribution.class)
@ConditionalOnProperty(value = "game.debug", havingValue = "true")   // every conditioning annotation of the host
public final class $DebugOverlay$$Systems extends SystemContribution {
    private final Provider<DebugOverlay> provider;
    private final SystemInfo info0;
    private final SystemInfo info1;
    private final List<MemberInfo> members;
    private @Nullable DebugOverlay host;

    @Inject
    public $DebugOverlay$$Systems(Provider<DebugOverlay> provider) {
        this.provider = provider;
        info0 = new SystemInfo("game.DebugOverlay", "drawBounds", 0, "be.imgn.ecs.Render", false,
                "game.Position", "game.Hitbox").withGroupType(Render.class);
        info1 = new SystemInfo("game.DebugOverlay", "draw", 1, null);
        members = List.of(info0, info1);
    }

    @Override public Class<?> hostType() { return DebugOverlay.class; }
    @Override public List<MemberInfo> members() { return members; }

    @Override
    public List<LayoutUse> layouts() {
        return List.of(
                new LayoutUse("drawBounds", "game.Position", 0x3c1f6a2be8d0947fL),
                new LayoutUse("drawBounds", "game.Hitbox", 0x77a0c1d2e3f40516L));
    }

    @Override
    public GeneratedSystem[] create(EngineContext context) {
        var systems = new ArrayList<GeneratedSystem>(2);
        if (context.builds(info0)) {
            int id0 = context.componentId("game.Position");
            int id1 = context.componentId("game.Hitbox");
            systems.add(new $DebugOverlay$$drawBounds$$System(info0, host(), id0, id1));
        }
        if (context.builds(info1)) {
            systems.add(new $DebugOverlay$$draw$$System(info1, host()));
        }
        return systems.toArray(new GeneratedSystem[0]);
    }

    private DebugOverlay host() {
        var created = host;
        if (created == null) {
            created = provider.get();
            host = created;
        }
        return created;
    }
}
```

- **Info fields.** Every member's info is a field built in the constructor, with the same `with...` chain Milestones 3
  to 11 generate. `withGroupType` comes right after the constructor call, on every grouped system (for a phase system,
  the class literal of the group its `@PhaseAnnotation` names). Observers' `ObserverInfo` fields follow the systems'.
  `members` lists systems then observers, each in declaration order.
- **Builds guard.** Each member's component ids, buffer, stores, queries, value slots and instance are created inside
  its `if (context.builds(...))`. A filtered member therefore looks up nothing, and a component it alone uses may be
  absent from the path. `observers(context)` is guarded the same way and shares `host()`. `values()` (Milestone 6) is
  unchanged: the engine drops the uses of members it does not build.
- **Layouts.** `layouts()` holds one `LayoutUse` per (member, component), in member then first-use order, without
  duplicates. A member uses a component through:
  - component parameters, `@Nullable` ones included;
  - aspect `all`, `none` and `any`;
  - `Store` and `RelationStore` parameters;
  - each `Query` parameter's aspect;
  - `@Changed`/`@Added`;
  - an observer's observed component.

  The hash comes from the descriptor's `LAYOUT_HASH` constant (`getConstantValue()`) for a component of an earlier
  compilation, and is computed from the model for one of this compilation.
- **Static fields.** Generated classes declare `static final` fields of immutable values only: primitives, `String`,
  `$C$$Impl`'s `VarHandle`s and Milestone 12's `List<SerializedField>`.

## Step 1: runtime (`ecs`)

### Public API (`be.imgn.ecs`)

- `EngineConfig.hostFilter`, `groupFilter` and `requireGroups`, as in the contract. Filters are stored composed
  (`existing.and(added)`) and the required groups as a `Set.copyOf` union. `ApiAccess` gains `hostFilter`,
  `groupFilter` and `requiredGroups` readers. The defaults are an accept-all predicate constant, held only in the
  default instance, and an empty set.
- Docs: the package documentation gains a "Composing an engine" section covering conditions on hosts, filters,
  required groups, several engines, and the layout check with its message.

### SPI (`be.imgn.ecs.spi`)

- `ComponentDescriptor.layoutHash()`, `SystemInfo.withGroupType`/`groupType()`, `LayoutUse`,
  `SystemContribution.hostType()`/`members()`/`layouts()` and `EngineContext.builds`, with the interim defaults of the
  order of work.

### Internal (`be.imgn.ecs.internal`)

**`EngineImpl` build**, in this order:

1. **Order and host filter.** Contributions are sorted by `hostType().getName()`, so every message is stable, with
   legacy ones (null `hostType`) last, in set order. The host filter runs on `hostType()`. An excluded contribution is
   never asked for anything else, so its host is never created and its value uses are ignored.
2. **Phase checks.** Milestone 4's checks (a phase with no descriptor, a recorded group that differs from its phase
   descriptor's, a group recompiled into a phase) run over every `SystemInfo` of every included contribution, before
   the group filter. They move out of the `Schedule` constructor into a static `Schedule.checkPhases(infos, phases)`.
3. **Built set.** An identity set of the members that are built:
   - a grouped system when its `groupType()` passes the group filter. A grouped system with a null `groupType()`
     under a non-default group filter fails, naming the system and saying to recompile its host with ecs-processor;
   - a standalone system and an observer when their host passed.
4. **Layout check**, for each built member and each `LayoutUse` of its contribution whose `method` is the member's.
   The world's descriptor is looked up by binary name.
   - Missing: an ISE "`<host>.<method>` (`<origin>`) uses component `<binary name>`, which has no descriptor on the
     path: add its module or recompile `<origin>`".
   - Different hash: the milestone's message, with the host and method as `<host binary name>.<method>`, hashes as
     `0x%016x`, and `<origin>`.

   `<origin>` is `module <name>` when `hostType().getModule()` is named. Otherwise it is the code source location of
   `hostType()`'s protection domain, or `an unknown location`. The recompile hint names the module, or the location.
5. **Value checks.** Milestone 6's checks run over the `ValueUse`s of built members only, so a consumer left without
   its provider fails, naming the value.
6. **Creation.** `create(context)` and `observers(context)` run on every included contribution. `builds` answers from
   the built set. Every returned system or observer must be built: an instance whose info is not in the built set, or
   that its contribution never listed, fails with ISE naming the contribution. This catches hand-written SPI code
   that ignores `builds`; generated code never trips it.
7. **Order.** `Schedule` takes two lists:
   - every `SystemInfo` of the included contributions, for host presence and the constraint checks (as Milestone 5's
     amendment already has standalone systems seen);
   - the built systems, as graph nodes.

   A target on an excluded host is absent, so it has no effect.
8. **Required groups.** A required group that is a phase (a descriptor names it as its phase) fails: "`<phase>` is a
   phase of group `<group>`: require `<group>`". Every other required group with no built system in it or its phases
   (active or not) fails. The groups are listed in name order in one message, which says the cause can be a filter, a
   condition, a missing module, or an annotation that is no group.

`hasSystem` is false and `system` throws IAE for a filtered member, since it gets no entry. `systems(G)` of a group
filtered empty returns an empty group, as for a group with no system.

### POM and module

- `archunit-junit6`, test scope, version from the parent.
- The module descriptor is unchanged: it exports `be.imgn.ecs` and `be.imgn.ecs.spi`, opens nothing, and lists every
  generated factory in `provides`, `ChildOf`'s from Milestone 9 included.

### Unit tests

- Every runtime unit test the milestone lists, with hand-written contributions whose provider counts its `get()`
  calls and whose `create` records each `builds` answer:
  - filters on grouped, phase and standalone systems and on observers;
  - a phase system excluded by its group;
  - filtered members never instantiated or hash-checked, and their component never looked up;
  - a host never created when all its members are filtered, and created once when one passes;
  - an observer and a system sharing their host;
  - filters ANDed across calls;
  - two hosts each with a `move`, in different groups;
  - phase checks under both group-filter outcomes;
  - an empty filtered group, constraints naming filtered systems, `hasSystem`/`system` on a filtered system, and a
    consumer losing its provider;
  - every `requireGroups` case;
  - the layout check: missing descriptor, different hash, the origin for an unnamed module, and no check for a
    filtered member;
  - the creation checks of build step 6;
  - `withGroupType`'s checks;
  - `EngineConfig`'s new checks.
- **`StaticStateTest`**, the milestone's ArchUnit rule. It imports `target/classes` with `ClassFileImporter.importPath`
  (independent of the module path the tests run on) and checks every static field of `be.imgn.ecs..`. The allow-list
  holds only:
  - `ApiAccess`'s bridges (set once by their API class's static initializer, holding no engine state) and the
    `static final` caches of them;
  - `EngineConfig.DEFAULTS` and its accept-all filter (immutable);
  - empty arrays (`Cursor.NO_ENTITIES`);
  - stateless comparators (`Schedule.KEY`);
  - whatever Milestones 6–12 add.

  Each entry carries its reason.

## Step 2: processor (`ecs-processor`)

- **Layout hash**: computed in `ComponentModeler` from the model's `LAYOUT` string and the relation flag. FNV-1a is a
  small static helper (`LayoutHash.of(boolean relation, String layout)`). `LAYOUT_HASH` and `layoutHash()` go into
  `DescriptorGenerator`. The hash of a class-file component is read from its descriptor's `LAYOUT_HASH`, next to
  `HostStep.layout(...)`. A class-file descriptor without `LAYOUT_HASH` is reported like a missing descriptor:
  recompile the component's module.
- **Contribution generation** (`ContributionGenerator`):
  - info fields built in the constructor, and `withGroupType` (for a phase system, from the phase's group);
  - `hostType()`, `members()` and `layouts()`;
  - the builds guard around each member (ids looked up inside it);
  - the lazy `host()`, replacing Milestone 8's eager cache;
  - observers guarded likewise;
  - conditioning annotations copied with `Annotation.of(AnnotationMirror)`, for every annotation on the host whose
    type is meta-annotated `be.imgn.inject.ConditioningAnnotation` (read by name, as Milestone 6 does).
- **Tests**: every processor test the milestone lists. Among them:
  - the hash, against fixtures for each single change, in both shapes;
  - equality across two compilations, one reading the other's class files;
  - the `members()` and `layouts()` listings;
  - the guard;
  - `get()` at most once;
  - copied annotations with their values, others not copied;
  - a static-field scan over every source generated for a fixture that uses every feature.

  Expected generated sources in the existing generation tests move to the new contribution shape.
- **Order of work**: the stub types first; then, after the runtime merges, the merge of `ecs-design`, the abstract
  methods and the migration of hand-written subclasses (see Order of work).

## Step 3: end to end (`ecs-tests`) and `ecs-testing`

- **`ecs-testing` main code**: `TestEngine`, `TestEngine.Builder`, `EcsAssertions`, `WorldAssert` and `EntityAssert`,
  as the milestone sketches them, with `component(Class<C>)` reading into `world.newValue(type)`. Their behaviour:
  - `build()` binds `EngineConfig` once, from `config` with `hosts` and `groups` ANDed in, through
    `Injector.builder().bind(...)`. `bind(EngineConfig.class, ...)` throws IAE.
  - `close()` closes the engine (Milestone 11's `Engine.close()`, idempotent), then the injector.
  - `hasEntitiesMatching` reads from a `HashMap<Aspect, Query>` owned by the `TestEngine`, keyed by `Aspect` equality
    (which covers Milestone 7's change filters).
  - Failure messages name the entity handle, the component and the actual state.
  - POM: `ecs` and `assertj-core` at compile scope (version from the parent's AssertJ BOM). `module-info` as the
    milestone gives it.
- **POM**: `ecs-testing` at test scope in `ecs-tests`.
- **Tests**, in `be.imgn.ecs.tests.modules` (fixtures compiled and loaded through Milestone 12's `IsolatedFixture`
  isolated mode; hosts in their own groups, so other tests' `@Update` runs see none of them):
  - **Separate compilation**: the three-step compile (components; a user group and its phase; hosts of systems and
    observers, a phase system among them), the phase system's `groupType()` being the user group and a group filter
    excluding that group removing it, the stale system and stale observer messages, and a component removed from the
    path. A layout change in each shape is covered: field added, accessor renamed, field turned into
    an accessor pair.
  - **Module path**: two fixture modules (components; systems and observers) compiled with `javac --module-path` and
    both processors, in two passes. The first pass takes the factories from the generated service file. The second
    recompiles with a `module-info` that `provides` them.
    - A child JVM (the running JDK's `java`, from `ProcessHandle.current().info().command()`) runs a main class from
      the systems module. Its `--module-path` holds the fixtures and the dependency jars or class directories taken
      from the test's class path by artifact name: `ecs`, `ecs-testing`, `inject`, `gaia-core`, `jspecify`,
      `error_prone_annotations`, `assertj-core` and its runtime dependencies.
    - The main class builds an engine, ticks it, prints the world, then does the same through a `TestEngine` with an
      assertion. The test compares the output.
    - A second run, after the components module is recompiled to a changed layout, fails with the message naming the
      systems module.
    - The descriptors' exports and opens are checked through `ModuleDescriptor` on the `ecs` and `ecs-testing` class
      directories.
  - **Conditions**: `DebugOverlay` (systems, observers, handles and `hasSystem` with `game.debug` set and unset); two
    providers of one value on hosts with opposite conditions (exactly one built under each setting, consumers reading
    its value); a conditional beside an unconditional provider (both compile; engine build fails naming the value
    only while the condition holds). Each fixture is in its own loader, and
    `game.debug` is set on its injector (superseded: the first version used system properties under a resource lock,
    before inject had per-injector properties).
  - **Filters through an engine**: the milestone's server and client configurations, and `hasSystem` on a filtered
    host.
  - **Several engines**: two injectors, each binding `EngineConfig.defaults().workers(factory, 2)`, ticked
    concurrently from two loop threads for 10,000 ticks. Each world is compared with a single-engine run. Closing one
    engine leaves the other ticking.
  - **`ecs-testing`**: every builder option and assertion and each failure message, as the milestone lists. A host
    excluded by `hosts` is never constructed (its constructor counter stays 0), its dependencies still bound.
- **`ZeroAllocationTest`** extended: two engines from separately compiled modules, each on its own loop thread with
  two workers created by a recording `ThreadFactory` (Milestone 11). Each runs Milestone 1's warm-up and churn,
  20,000 iterations. The test then reads exactly 0 bytes over 2,000 more iterations, summed over both loop threads and
  every worker.

## Step 4: benchmarks (`ecs-benchmarks`)

- **`SeveralEnginesBenchmark`** in `be.imgn.ecs.benchmarks.engines`: the milestone's abstract class and its `OneThread`
  and `TwoThreads` subclasses, in both shapes.
  - Methods: `accessor`/`accessorBaseline`, `field`/`fieldBaseline`, `idiomaticBaseline`.
  - Each thread's state builds its own injector and engine of 100k entities in one table, running Milestone 1's
    `move`.
  - The report tool computes the per-thread scores and both gate expressions per shape.
  - Allocation is checked by an exact per-thread test in `src/test`: 0 bytes per tick on each of two concurrent loop
    threads.
- **`EngineBuildBenchmark`** (single shot, reported only): 100 hand-written contributions of 3 systems each, with
  `members()` and `layouts()` over the benchmark components, built with and without filters (time and allocation of
  engine build).
- **Time**, about 3 hours in total:
  - **About 45 minutes** for the gated cells, with Milestone 1's forks and iterations; the idiomatic cells and
    `EngineBuildBenchmark` run with one fork.
  - **About 2 hours** for the non-regression run:
    - `IterationBenchmark`, before and after this milestone, under Milestone 1's rule (after/before ≥ 0.95).
    - Every other earlier gated cell, once on the new build with one fork, against its threshold. No tick path
      changes, so this sweep confirms the gates hold. Any cell within 0.02 of its threshold is rerun with the full
      protocol.
- Results go to `docs/benchmarks/milestone-13.md`. A gate missed after one honest perf pass is set from the fair
  measurement and recorded in [benchmark-criteria](../decisions/benchmark-criteria.md).

## Step 5: records

- `docs/benchmarks/milestone-13.md`, `docs/PROGRESS.md`.
- A new decision record `engine-composition.md`, covering:
  - the order of the engine-build steps;
  - the identity built set and `builds`;
  - the layout hash definition;
  - the hand-written-SPI creation check;
  - the static-state rule and its allow-list;
  - how conditions read properties (per-injector, then system properties).
- [DECISIONS.md](../DECISIONS.md) lines, and the milestone's API sketch amended where the code differs.
- Per-injector condition properties: requested from inject, since added there and adopted (superseded the request).

## Decisions taken by this plan

1. **`withGroupType` is a copy, not a constructor parameter**: the `SystemInfo` constructor is at Checkstyle's
   7-parameter limit, as Milestones 3 to 11's copies already are.
2. **Interim defaults on the runtime branch, made abstract by the processor branch**: each branch passes alone, as
   Milestone 5 did with its constructor.
3. **The layout hash is over Milestone 1's `LAYOUT` string**, which already is the published layout in the format the
   milestone describes (shape, name, kind, ` ref` flag and type per column, in layout order), plus a relation line.
   Serialization flags (`transient`, `serialized = false`) are not in it: they do not change generated system or
   observer code.
4. **A grouped system's `groupType` is required only under a group filter**: hand-written contributions in tests and
   benchmarks need not set it unless they are filtered.
5. **The built set is an identity set**: `builds` answers for the very instances `members()` returned, as the
   milestone requires.
6. **The engine checks that every returned member was built**, catching hand-written SPI code that ignores `builds`.
7. **Contributions are processed in host-name order**, so every message and the creation order are stable.
8. **The ArchUnit rule imports `target/classes` by path**: it works whatever module mode the tests run in.
9. **The module-path test runs in a child JVM** built from the test's own class path entries. It is the only way to
   check the real module graph (and `ecs-testing` on it) without a second Maven build.
10. **Superseded: the inject property workaround.** Inject now has per-injector condition properties; engines in one
    JVM may differ by condition, and condition tests set properties on their own injector.
11. **FNV-1a lives in the processor** as a ten-line helper. It could move to gaia-core if another project needs one;
    that is noted, not done.
12. **The non-regression sweep runs earlier cells with one fork**, the full protocol only near a threshold: no tick
    path changes, and it keeps the benchmark step to about 3 hours.

## Exit

- `./mvnw clean verify` passes from a local repository holding no `be.imgn.ecs` artifact.
- Every test the milestone lists passes, the child-JVM module-path test included.
- `ZeroAllocationTest` reads exactly 0 bytes over two engines and their workers.
- Every benchmark meets its threshold, and the non-regression ratios hold.
- An implementation review by a separate agent, its blockers and majors fixed.

## Runtime notes for the processor

Written by step 1 (`m13-runtime`); binding for step 2.

- **SPI as built**, with the interim defaults of the order of work:
  - `ComponentDescriptor.layoutHash()` throws `UnsupportedOperationException` by default.
  - `SystemContribution.hostType()` is `@Nullable` and returns `null`; `members()` and `layouts()` return
    `List.of()`. Step 2 makes the three abstract, `hostType()` non-null, and deletes `Composition`'s legacy path
    (`hasLegacy`, the second `Schedule` in `EngineImpl`).
  - `EngineContext.builds(MemberInfo)` is abstract already: `IllegalStateException` once the engine is built,
    `IllegalArgumentException` for an instance no included contribution's `members()` returned.
  - `SystemInfo.withGroupType(Class)` keeps every other `with...` value, and every other copy keeps the group type, so
    the chain order is free; the contract's order (right after the constructor) is still the one to generate.
  - `LayoutUse(String method, String component, long layoutHash)`, NPE on a null name.
- **What the engine reads, and when**: `hostType()` of every contribution; for an included one, `members()`,
  `layouts()` and `values()` before any `create`; `create` and `observers` once each, in host-name order. Value uses
  and layout uses are matched to members by method name within their contribution.
- **Creation check**: every system and observer a contribution with a non-null `hostType()` returns must be a member
  `builds` answered `true` for, by identity, and every built system must be returned; the generated `info` fields must
  therefore be the instances `members()` lists, as the contract shows.
- **Group filter**: a grouped `SystemInfo` without `withGroupType` fails engine build only when a group filter is set
  ("System H#m has no group type, which the group filter is given: recompile H with ecs-processor").
- **Messages** the end-to-end tests can assert:
  - "`<host binary name>.<method>` (`<origin>`) was compiled against component `<C>` with layout 0x%016x, but `<C>`
    on the path has layout 0x%016x: recompile `<hint>`";
  - "`<host>.<method>` (`<origin>`) uses component `<C>`, which has no descriptor on the path: add its module or
    recompile `<hint>`";
  - `<origin>` is `module <name>`, the host class's code source location, or `an unknown location`; `<hint>` is the
    module name or the location.
  - "Required groups have no system built: `<names, sorted>`. A group filter or a host filter may exclude their
    systems, an inject condition may remove their hosts, their module may be absent, or the annotation may be no
    group of any system"; "`<phase>` is a phase of group `<group>`: require `<group>`".
- **Hand-written fixtures**: `ecs`'s `PositionDescriptor`, `VelocityDescriptor` and `HealthDescriptor` already
  override `layoutHash()` with a `LAYOUT_HASH` constant; the others, and every hand-written contribution in `ecs`
  and `ecs-benchmarks`, are step 2's migration.
- **Static state**: `StaticStateTest` (ArchUnit core, `com.tngtech.archunit:archunit` at the parent's
  `${archunit.version}`, test scope) checks `ecs/target/classes`, generated classes included. A generated class adding
  a static field of another type than the rule's must be added to its allow-list with a reason.

## Processor notes

Written by step 2 (`m13-processor`).

- **Generated as the contract shows**, with these choices:
  - `LAYOUT_HASH` is the 64-bit FNV-1a of `relation\n` or `component\n` then `LAYOUT`, written as a hex literal; a
    class-file descriptor without `LAYOUT_HASH` is hashed from its `LAYOUT` and the component's `@Relation`, with no
    new compile error. A component of another compilation without any descriptor gets no `LayoutUse`: a component
    parameter already reports it, and engine build reports any other use.
  - The contribution keeps every member's info in a field built in its constructor, `members` in declaration order
    (systems and observers numbered together), `hostType()`, `layouts()` in member then first-use order (component
    parameters, `@Nullable` ones included; the method's aspect and change filters; stores and relation stores;
    queries' aspects and filters; an observer's observed component), and the host's conditioning annotations copied
    with their values.
  - `create` and `observers` build each member inside `if (context.builds(infoN))`: its world, ids, buffer
    (`commands`), stores, queries and value slots are looked up there. The host comes from a lazy `host()`, so
    `provider.get()` runs at most once, for the first built member. A value's descriptor is resolved once per
    contribution by a `valueN(context)` method that keeps it in a field.
  - A host waits for every component of this compilation its members use, not only its component parameters, so
    that each has its hash.
- **Not done yet, by the order of work** (after `m5-10-bench` merges): the four SPI methods stay non-abstract, the
  engine's legacy path stays, and `ecs-benchmarks` is untouched. Hand-written descriptors in `ecs`'s tests now return
  a `layoutHash()`. The hand-written contributions in `ecs`'s tests (`systems.Contribution`, used 27 times, and
  `ObserversTest.Hosted`, `ValuesTest.Valued`, `SpiTest`'s anonymous one) still take the legacy path: many put
  several hosts' systems, named by fake binary names such as `a.Host`, into one contribution, so moving them to
  `hostType()` and `members()` means restructuring those tests one host per contribution. That belongs with making the
  methods abstract and deleting the legacy path.

## Cleanup

Done once `m5-10-bench` merged:

- `ComponentDescriptor.layoutHash()`, `SystemContribution.hostType()`, `members()` and `layouts()` are abstract;
  `hostType()` is non-null. `Composition` has no legacy path: every contribution is filtered, listed before
  creation and checked, and the order and the required groups are computed before any member is created. A
  descriptor compiled before layout hashes existed reaches the engine as an `AbstractMethodError`, which engine build
  turns into the usual `IllegalStateException` naming the component and where to recompile it.
- The hand-written contributions in `ecs`'s tests list their members up front: `systems.Contribution` takes the
  infos with the factory (or wraps systems created already, `Contribution.of`), and `ObserversTest.Hosted` and
  `ValuesTest.Valued` take their members too. They keep one contribution for several fake hosts, under one
  `hostType()`, since no test filters them by host.
- The `ecs-benchmarks` baselines extend `BaselineContribution` (host type the contribution itself, no layouts) and
  list their members; `Harness.baseline` interns each baseline's metadata by host and method (`Harness.intern`), so
  listing a baseline and creating it give the very same instance. No benchmark sets a group filter, so the baselines
  carry no group type.
- The processor's test stubs keep their non-abstract methods: they compile hand-written fixtures that stand for
  descriptors and contributions of older compilations.
