# Milestone 5: Handles, activation and standalone systems

## Scope

- **`SystemHandle<H>`** from `engine.system(host, method)`, with `activate()`, `deactivate()`, `isActive()`,
  `H bean()`, `Optional<SystemGroup> group()` and `tick(float delta)`; a sealed interface with one final
  implementation in an internal package, typed by `host.cast(entry.bean())` at lookup (vision §7.1,
  [unified-system-handles](../decisions/unified-system-handles.md)). The bean comes from the generated system, which
  now receives and exposes its host, so the engine never uses reflection.
- **`engine.hasSystem(host, method)`**; lookups of an unknown system throw (vision §7.1, §7.18). Lookups are setup
  operations that allocate a view; they are legal during a tick too, for a host that looks a handle up on first use.
- **`SystemGroup.host(Class<H>)`** returning a **`HostHandle<H>`** that toggles all of the host's systems in that group,
  with `bean()`; `SystemHandle` and `HostHandle` share the sealed supertype **`Activatable`** (vision §7.1).
- **Toggling**: immediate between ticks, also while a query cursor opened between ticks is open (activation is not
  structural); during any tick of the engine, `activate()`/`deactivate()` throw and systems toggle through
  **`commands.activate(Activatable)`/`commands.deactivate(Activatable)`**, applied when the recording buffer is
  applied: at the flush of the recording tick (its end or an earlier `@Flush`), whatever the target's group, or, for
  `world.commands()`, when the last open cursor closes (vision §7.1, §7.3 "Recording"). A handle of another engine is
  rejected at record time with `IllegalArgumentException`.
- **Skipping**: a deactivated system is skipped by one boolean read per system per tick; the schedule is not rebuilt;
  an interval system's accumulator does not grow while it is inactive (vision §7.1,
  [system-kinds](../decisions/system-kinds.md)). A flush point belongs to the schedule, not to the system (Milestone 4):
  buffers recorded before an inactive `@Flush` system are applied there all the same.
- **`@Standalone`** systems: outside any group, same generated system class, same parameters and kinds; processor
  checks (vision §3.2, §7.1, [standalone-systems](../decisions/standalone-systems.md)). Standalone systems are indexed
  for handles but belong to no group's order or graph; they are never ordering targets.
- **Engine-build check** (vision §7.9 "Engine build checks again"): a constraint whose precise target is present but
  standalone (recompiled with `@Standalone` in another module) fails engine build naming both systems, like
  Milestone 4's "target in another group".
- **A system's own tick**, `handle.tick(delta)`: a tick with a group of one system, for standalone and grouped systems,
  applying its commands at its end, its buffer's recording flag set around the system's run as in a group tick, with the
  group tick's failure semantics, frozen structure (structural `World` calls and the immediate structural store
  operations throw), delta, re-entrancy and open-cursor checks (vision §4.3, §7.1). This milestone fixes the order of
  the checks, the same for `SystemGroup.tick` and `handle.tick`: delta (`IllegalArgumentException`), then tick running,
  then open cursor (`IllegalStateException`); after them, an inactive system makes `handle.tick` return without effect.
  Milestone 8 adds the observer check after tick running, Milestone 11 a closed-engine check between delta and tick
  running; each extends this milestone's check-order test.
- **`engine.systems(Standalone.class)`** throws `IllegalArgumentException` (vision §7.1).

## Non-goals

- Observers dispatched at the end of a system's own tick, `commands.activate`/`deactivate` recorded by observers, and
  `handle.tick`, `activate()` and `deactivate()` throwing `IllegalStateException` when called from an observer
  (between ticks as well as during a tick; observers toggle through `commands.activate`/`deactivate`): Milestone 8
  (the flush path this milestone uses is the one Milestone 8 extends).
- The change counter (a system's start, the flush at the end of an own tick) and the clamp at its start: Milestone 7.
- A provider ticked on its own updating its value: Milestone 6.
- `@Parallel` systems ticked on their own on the workers, and inactive systems completing at once in the parallel
  scheduler: Milestone 11.
- `EngineConfig` filters by host class for standalone systems, and `hasSystem` for optional features across modules:
  Milestone 13.

## Modules

- `ecs-processor`: recognizes `@Standalone` (also on hosts with no grouped system); rejects it with a group or phase
  annotation and with `@Before`, `@After` or `@Flush`; rejects ordering constraints naming a standalone system (source
  and class files); extends the unique name check of Milestone 4 to standalone methods; records "no group" in the
  system's metadata; generated system classes pass their host to `GeneratedSystem`'s constructor.
- `ecs`: `@Standalone`, `Activatable`, `SystemHandle`, `HostHandle`, `Engine.system`, `Engine.hasSystem`,
  `SystemGroup.host`, `Commands.activate`/`deactivate`; spi: `GeneratedSystem` gains its host; internal: the (host,
  method) index of entries, the per-system `active` flags read by the sequential runner, the single-system tick, the
  activation operations of command buffers, the standalone-target engine-build check.
- `ecs-tests`: end-to-end tests below; `ecs-benchmarks`: the benchmarks below. `ecs-testing`: unchanged.

## API sketch

```java
// be.imgn.ecs
@Retention(CLASS) @Target(METHOD)
public @interface Standalone {}

public sealed interface Activatable permits SystemHandle, HostHandle {
    void activate();          // ISE during any tick of the engine, from an observer (Milestone 8), or after the
    void deactivate();        // engine's close() (Milestone 11); likewise
    boolean isActive();       // HostHandle: true when every system of the host in the group is active
}

public sealed interface SystemHandle<H> extends Activatable permits be.imgn.ecs.internal.SystemView {
    H bean();
    Optional<SystemGroup> group();       // empty for a standalone system; preallocated, no allocation per call
    void tick(float delta);              // IAE: delta negative, NaN or infinite; ISE: closed engine (Milestone 11),
}                                        // in a tick, from an observer (Milestone 8), a cursor open, in that order
                                         // (scope); then nothing while inactive

public sealed interface HostHandle<H> extends Activatable permits be.imgn.ecs.internal.HostView {
    H bean();
}

public interface Engine {
    <H> SystemHandle<H> system(Class<H> host, String method);   // IllegalArgumentException if no such system
    boolean hasSystem(Class<?> host, String method);
    SystemGroup systems(Class<? extends Annotation> group);     // also throws for Standalone.class
}

public interface SystemGroup {
    <H> HostHandle<H> host(Class<H> host);   // IllegalArgumentException if the host has no system in this group
}

public final class Commands {                // Milestone 2's class, plus:
    public void activate(Activatable target);    // applied with the buffer, in record order;
    public void deactivate(Activatable target);  // IAE: a handle of another engine; ISE: buffer not recording
                                                 // (Milestone 2's recording flag, checked like every recording call)
}

// be.imgn.ecs.spi (for generated code only)
public abstract class GeneratedSystem {
    protected GeneratedSystem(SystemInfo info, Object host);   // replaces Milestone 1's constructor
    public final Object host();                                // read once, at engine build
    // Milestone 7 adds begin() and since(), plus attach(StoreSupport) and clampStart(int) (engine only)
}
public final class SystemInfo {   // Milestones 1, 3 and 4; its constructors take a @Nullable group, null for a
                                  // standalone system, which then has no phase either (withPhase throws ISE):
    public @Nullable String group();
    public @Nullable String phase();
}
```

`SystemView` and `HostView` are final classes of `be.imgn.ecs.internal`. A lookup returns a new view holding
`host.cast(entry.bean())`, where the entry's bean is the generated system's `host()` (a setup operation that allocates
the view; handles are looked up once and kept); the handle's methods allocate nothing. Two views of one system, or of
one host in one group, are `equals` with equal `hashCode`. The requested class must be the host class the system was
generated for; with a host bound to a subclass through an `Injector.builder()` override, the cast still succeeds and
`bean()` is that subclass instance.

Generated artifacts: no new class. Every generated system class (grouped or standalone) passes its host to
`super(info, host)`. A standalone system's class is the one grouped systems use; its metadata reports no group and no
phase, and its contribution creates it like any other.

### As built

Where the code differs from the sketch above ([plan](../plans/milestone-5.md)):

- `SystemInfo`'s constructors take a `null` group for a standalone system; `flush = true` with a `null` group is
  `IllegalArgumentException`, and `withPhase` or a non-empty `withConstraints` on it is `IllegalStateException`.
- `GeneratedSystem(SystemInfo, Object host)` is the constructor of every generated system; the one-argument form goes
  once the hand-written benchmark baselines move to the new one
  ([review](../reviews/milestone-5-implementation-review.md) finding 1).
- `SystemGroup.host(Class)` makes `SystemGroup` no longer a functional interface (benchmarks wrap loops in
  `Harness.group(Tick)`).
- `Engine.system` documents both `IllegalArgumentException` cases: no system of that name, and a bean that is not an
  instance of the host (another class loader).
- Recorded activation uses operation codes below `ADD` on 3 bits (`ACTIVATE`, `DEACTIVATE`; since Milestone 10 the
  codes are `CREATE 0, SPAWN 1, DESTROY 2, ACTIVATE 3, DEACTIVATE 4, ADD 5, REMOVE 6`), targets in a side array.
- Messages for an annotation that needs a system: "has no group, phase or @Standalone annotation".
- The end-to-end hosts live in `be.imgn.ecs.tests.activation`, in groups of their own.

## Usage examples

Handles in the loop, as in the vision (§3.2 "Engine setup and the loop"):

```java
var update = engine.systems(Update.class);
var move = engine.system(Movement.class, "move");             // SystemHandle<Movement>
var paths = engine.system(Navigation.class, "rebuildPaths");  // standalone
Movement movement = move.bean();
var effects = update.host(Effects.class);                      // HostHandle<Effects>

while (running) {
    update.tick(updateDelta);
    if (level.changed()) {
        paths.tick(updateDelta);                                // runs once, then applies its commands
    }
    if (input.pausedChanged()) {
        if (input.paused()) { move.deactivate(); } else { move.activate(); }
    }
    if (settings.effectsChanged()) {
        if (settings.effects()) { effects.activate(); } else { effects.deactivate(); }
    }
}
```

A standalone system, ticked when the user decides:

```java
@Component public class Obstacle { public float radius; }   // read as a parameter: a data component

public final class Navigation {
    @Standalone
    void rebuildPaths(@Read Position position, @Read Obstacle obstacle) { ... }
}
```

Toggling from a system during a tick. Hosts reach the engine through `Provider<Engine>`, since the engine depends on
them; the handle is looked up on first use and kept:

```java
public final class Pause {
    private final Provider<Engine> engine;
    private final PauseInput input;
    private @Nullable SystemHandle<Movement> move;

    @Inject
    public Pause(Provider<Engine> engine, PauseInput input) {
        this.engine = engine;
        this.input = input;
    }

    @PreUpdate
    void toggle(Commands commands) {
        if (move == null) {
            move = engine.get().system(Movement.class, "move");    // first tick only
        }
        if (input.pressed()) {
            if (move.isActive()) { commands.deactivate(move); } else { commands.activate(move); }
        }
    }
}
```

A grouped system ticked on its own (a debug step), looked up once: its phase and ordering constraints have nothing to
order there. An optional feature is tested before its lookup:

```java
var collide = engine.system(Combat.class, "collide");
collide.group();                                    // Optional[the Update group]
collide.tick(0f);                                   // each time the debugger steps

@Nullable SystemHandle<DebugOverlay> overlay = null;  // standalone, in an optional module
if (engine.hasSystem(DebugOverlay.class, "draw")) {
    overlay = engine.system(DebugOverlay.class, "draw");
}
engine.systems(Standalone.class);                   // IllegalArgumentException: standalone systems form no group
```

## Dependencies

- Milestone 1: generated system classes and the `GeneratedSystem` shape this milestone extends, contributions, engine
  build, `SystemGroup.tick` and its delta check, re-entrant tick check, failure rethrow, the harness and the exact
  zero-allocation test.
- Milestone 2: the `Commands` class and its buffers and flush (activation operations are recorded and applied there),
  `@Flush`, frozen structure, the discard-on-failure semantics a system's own tick reuses.
- Milestone 3: query cursors, whose open state between ticks makes `tick` throw (vision §4.3), and `world.commands()`,
  applied at the last cursor close.
- Milestone 4: no-entity and interval systems (a standalone system can be either; the accumulator is shared by both
  kinds of tick), the unique name check this milestone extends, ordering targets this milestone restricts, the
  engine-build checks this one joins, the sequential runner that gains the `active` check, and `engine.systems`
  rejecting phases.

## Prerequisites from gaia and inject

Used from the published gaia 0.2.0 and inject 0.2.0: gaia-processing `Step.annotations()` listing
`be.imgn.ecs.Standalone` with `AnnotatedElements.annotatedWith`, which finds standalone methods in hosts with no
grouped system (the group and phase meta-annotations of Milestone 4 do not reach them); `ProcessingContext.annotation`
and `MoreElements.isAnnotatedWith` for `@Standalone` on class files of ordering targets (`CLASS` retention); inject
`Provider<T>` for hosts that look up handles, `Injector.builder()` overrides for the subclass test.

Missing: none.

## Test requirements

Processor tests (gaia-processing-testing), one compile-error test per check:

- `@Standalone` with a group annotation; with a phase annotation.
- `@Standalone` with `@Before`, with `@After`, with `@Flush`.
- An ordering constraint whose `method` names a standalone system, in the same class and in another class, read from
  sources and from class files.
- A standalone method and a grouped method with the same name in one class; two `@Standalone` overloads.
- A host-level `@Before`/`@After` naming a class whose systems in the constraining system's group and phase are all
  standalone (Milestone 4's "no system in the same group and phase" error), from sources and class files; one naming a
  class with both grouped and standalone systems compiles and orders only the grouped ones.
- A host whose only systems are `@Standalone` is discovered and gets a contribution.
- Standalone per-entity, no-entity and interval systems generate warning-free classes identical in shape to grouped
  ones; every generated system class passes its host to `super(info, host)`.

Runtime unit tests (`ecs`): handle views (cast check against the entry, `equals` and `hashCode` for both view classes,
preallocated `Optional`); host handle state over its systems; the in-tick flag guarding `activate`/`deactivate`;
activation operations in a command buffer applied in record order, including activate then deactivate of the same
target in one buffer, and `commands.activate`/`deactivate` of a `HostHandle`; a handle of another engine rejected at
record time; the order of the checks of `handle.tick` and of `SystemGroup.tick` (a bad delta inside a tick throws
`IllegalArgumentException`, a bad delta with a cursor open likewise; `handle.tick` with a bad delta throws it even
while inactive).

End-to-end tests (`ecs-tests`):

- `engine.system` returns the handle of grouped and standalone systems; `bean()` is the instance inject created, the
  application-wide one for a `@Singleton` host and the instance injected elsewhere, and the subclass instance when an
  `Injector.builder()` override binds one; `group()` is the group or empty; unknown host or method throws
  `IllegalArgumentException`; `hasSystem` answers without throwing; a lookup with a class that is not the system's host
  throws `IllegalArgumentException`; `SystemGroup.host` with a class that has no system in that group throws; lookups
  from a system during a tick succeed.
- Between ticks, `deactivate` takes effect on the next tick; `activate` likewise, also while a cursor opened between
  ticks is open; `HostHandle` toggles every system of the host in its group, in every phase, and none in other groups.
- During a tick, a handle's `activate`/`deactivate` throws `IllegalStateException`, from a system and from a system's
  own tick; `commands.deactivate` of a later system of the same tick lets it run (applied at the end), and a `@Flush`
  between them stops it; a deactivated `@Flush` system still applies the commands recorded before it, so later systems
  of the tick see them; `commands.activate` of a system of another group and of a standalone system applies at the
  flush; a system that throws after recording activation operations: they are discarded with its buffer;
  `world.commands().deactivate(handle)` with a cursor open applies at the last close.
- An interval system deactivated for several ticks resumes with the accumulator it had; its own tick and its group's
  tick feed one accumulator.
- `handle.tick(delta)`: runs once (an interval system zero times or once), applies its commands at its end, does
  nothing while inactive, throws `IllegalArgumentException` for a negative, NaN or infinite delta, throws
  `IllegalStateException` inside another tick (a system ticking a handle) and while a query cursor opened between
  ticks is open; structural `World` calls and immediate structural store operations from the ticked system throw; a
  throwing system discards its buffer, resets the in-tick state and rethrows, and the next tick runs normally.
- Separate compilation: a constraint whose target was recompiled as `@Standalone` fails engine build naming both; a
  host-level constraint whose target host was recompiled with only standalone systems fails engine build with
  Milestone 4's "no system in the group and phase" message.
- Activation never changes the defined order: a group of interleaved hosts (constraints and tie-break mixed) ticked
  many times with a random subset of systems inactive on each tick (fixed seed) records the remaining systems in the
  defined order.
- `engine.systems(Standalone.class)` throws `IllegalArgumentException`.

## Acceptance criteria

### Functional

- Every test above passes in `./mvnw verify`; generated code compiles warning-free under the parent's flags.
- Activation never changes the defined order, as tested: a group ticked with any subset of systems inactive runs the
  remaining systems in the defined order.
- The documentation of system declaration (Milestone 4) adds `@Standalone` as the third way: the package
  documentation gets an example. The docs of `@Standalone`, `@GroupingAnnotation` and `@PhaseAnnotation` each list
  all three ways, say there is no `@System` annotation, and link to the package documentation. The guide does too
  (Milestone 14).

### Performance

Harness rules and method names of Milestone 1 (vision §8.5): a single-shape benchmark has `accessor` /
`accessorBaseline` and `field` / `fieldBaseline`, its threshold applies to each shape, and `accessor` / `field` is
reported; a mixed-shape one has `library` / `shapeBaseline`; both report the ratios to `idiomaticBaseline`. A
benchmark whose systems touch no component has no shape: it uses the accessor names alone.

- **`ActivationBenchmark`** (single-shape, both shapes): a group of 32 per-entity systems over 10k and 100k entities,
  with 0, 16 and 32 systems inactive (`@Param inactive`). `accessorBaseline` and `fieldBaseline`: the hand-written
  loops of that shape behind one `boolean` check per system; `idiomaticBaseline`: the direct-index loops behind the
  same check. Threshold ≥ 0.95 at each size with 0 and 16 inactive. With all 32 inactive, the marginal cost is gated
  instead: (`accessor` with 32 inactive − `emptyGroup`, the tick of an empty group, a method of the same class) / 32
  ≤ 2 ns per inactive system on the gating machine, reported in ns. Each tick time is t = 1/s from a score s with
  error e/s²; the difference has the error √(e₁²/s₁⁴ + e₂²/s₂⁴) / 32, and Milestone 1's rerun rule applies to it:
  missing 2 ns by less than that error reruns once, the rerun decides.
- **`SystemTickBenchmark`** (single-shape, both shapes): `handle.tick(delta)` of one per-entity system (`Position`,
  `@Read Velocity`) over 10k, 100k and 1M entities, standalone and grouped (`@Param standalone`). `accessorBaseline`
  and `fieldBaseline`: the hand-written loop of that shape; `idiomaticBaseline`: the direct-index loop. Threshold ≥
  0.95 at each size. The fixed cost of an own tick of an empty no-entity system (`ownTick`, no shape) is gated against
  the tick of a group holding only that system (`groupTick`, a method of the same class): ≥ 0.95 of its throughput,
  both reported in ns.
- **`ToggleBenchmark`** (no shape): `activate`/`deactivate` between ticks, and a system recording one
  `commands.deactivate` and one `commands.activate` per tick, applied at the flush. Throughput reported, no ratio: a
  toggle between ticks is a flag store behind the in-tick check, and the recorded form is gated by the tick
  benchmarks it runs in.
- The runner's `active` read: Milestone 1's `GroupOverheadBenchmark` (≥ 0.90), Milestone 4's `NoEntitySystemBenchmark`
  (64 no-entity systems, the most sensitive to one more load and branch per system, ≥ 0.90) and Milestone 4's
  `PhasedGroupBenchmark` (≥ 0.95) are rerun in this milestone and keep their gates.

Every tick benchmark's workload, `ToggleBenchmark`'s included, allocates exactly 0 bytes over N ticks after warm-up,
counted per thread as Milestone 1's harness does ([benchmark-criteria](../decisions/benchmark-criteria.md)); JMH's
`-prof gc` is not a criterion. The exact zero-allocation test in `ecs-tests` is extended: over N iterations of a loop
that toggles handles and host handles between ticks, ticks groups whose systems toggle handles and host handles
through `Commands`, and ticks a standalone and a grouped system on their own (interval systems included), the loop
thread allocates exactly 0 bytes. Handle lookups happen before the measured window.
