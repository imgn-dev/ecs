# Milestone 8: Observers

## Scope

- **Observer annotations** (vision §7.8): `@OnAdd`, `@OnRemove`, `@OnCreate`, `@OnDestroy` on methods of host classes.
  `@OnAdd` and `@OnRemove` observe their first component parameter, or the component named by their `value` element
  (required when the observed component is a tag or not a parameter). The other component parameters and the aspect
  annotations (`@With`, `@Without`, `@WithAny`, `@AspectAnnotation` annotations, `@Changed`, `@Added`) filter the
  entities (§7.4). `@OnCreate` and `@OnDestroy` accept component parameters and aspect annotations as filters too.
  An `@OnCreate` observer is dispatched after its round against the current state, so its component filters match
  only components added in the same round: those a `Commands` buffer adds after `create` (and a spawn's, Milestone
  10). A `world.create()` between ticks is a round of its own, so the entity has no component when such an observer
  sees it: an `@OnCreate` observer with a component parameter or `@With` never fires for it (documented).
- **Parameters** (§7.8 *Scope*, §3.2): those of systems except `@Delta`: components (`@Read`, `@Nullable`),
  `@EntityId long`, `Commands`, `Store<C>`, `Query`, `World`, and value parameters `@V T` (§7.19: the slot is read
  once per batch; a non-`@Nullable` reference consumer reading an unprovided slot throws `IllegalStateException`,
  once per batch; engine build fails for a consumed value without a provider). This is the observer part of
  Milestone 6: observers' value uses join the contribution's `values()` list, so engine build checks the value types
  they were compiled against before calling any factory. Component parameters of `@OnRemove` and `@OnDestroy`
  observers must be `@Read`. A `Query` parameter is begun once per batch, its cursor pool reset after every call of the
  user method and the query ended once in a `finally`, as Milestone 3's systems do; its cursors are pooled cursors
  like a system's, between ticks too: they freeze nothing and never count toward Milestone 3's between-ticks
  open-cursor count, so closing one never applies a pending `world.commands()` buffer mid-dispatch.
  In a removal observer (`@OnRemove`, `@OnDestroy`), `@EntityId` may name an entity destroyed in that round, since
  removal batches are dispatched after the round: a destroy's `@OnRemove` and `@OnDestroy` observers always see a dead
  handle. `Commands` and `Store` calls on it throw `IllegalArgumentException` as in Milestone 2 (real handle not
  alive); `world.isAlive(entity)` through a `World` parameter tells the cases apart.
- **Generated observer classes and contributions** (§4.1): one final `$Host$$method$$Observer extends
  GeneratedObserver` per observer method, with its reusable `$C$$Impl` instances, stores, command buffer and query
  pools as fields, and one batch entry point; the host's `$Host$$Systems` contribution creates them next to its
  systems, sharing their host instance, so a host may define only observers. Each observer is described by an
  `ObserverInfo`, the second subclass of Milestone 1's
  `MemberInfo`, and its generated class obtains its state through the calls systems use: its command buffer from
  `context.commands(info)`, its `Query` parameters from `context.query(info, ...)` (Milestone 7's form when filtered
  by change), its stores from `context.stores()`, its value slots from `context.value(...)`. From Milestone 13, the
  factory creates each observer only when `context.builds(info)` holds, and the contribution's `members()` lists
  its `ObserverInfo`.
- **Unique member names** (§3.2 "a class and a method name identify one system"): method names are unique across all
  members of a class, systems and observers alike, extending Milestone 4's check (and Milestone 5's for standalone
  systems); a system and an observer, or two observers, sharing a name are a compile error. A method name therefore
  identifies one member of its host wherever the SPI names members by method: `LayoutUse.method` (Milestone 13) and
  `ValueUse.method` (Milestone 6).
- **Rounds** (§7.8 *Semantics*): a round applies one buffer, one `World` structural call between ticks, or one
  immediate structural `Store` call between ticks (`add(entity, value)`, `add(entity)`, `remove(entity)`, on any
  store instance), in record order, then dispatches that round's events.
  - Removal events (`@OnRemove`, `@OnDestroy`) capture, before the row moves, the entity, its table and the values
    of the components their observers read (plus the stamps of components they filter with `@Changed`/`@Added`), into
    preallocated columnar side buffers laid out like tables (a `Table` of the captured components, never registered
    with the world), one cell copied per captured column with Milestone 2's per-cell copies (`Table.copyComponent`),
    stamp cells with them. Filters test the captured table.
  - Milestone 2's coalesced runs (a run of adds and removes on one entity applied as one move) keep their single move
    when no removal in the run is observed. Add events use the per-operation presence Milestone 7's stamping already
    computes (whether the entity held the component just before that add). A run holding an observed removal is
    applied one operation at a time, as Milestone 7's `addFrom` path does, so each removal captures the values as
    they are at that operation.
  - Add and create events record entity handles: an add event at most once per entity, component and round, a create
    event at most once per entity and round. They are dispatched against the current state: rows resolved through
    the entity records, entities that no longer match skipped. Add then removal of a component in one round fires
    only `@OnRemove`; removal then add fires both, removal first. Destroying an entity fires the `@OnRemove`
    observers of each of its components, then `@OnDestroy`.
  - Adding a component the entity already has (the overwrite of Milestone 2) is not an add event. Value writes and
    provided values (§7.19) raise no event.
- **Dispatch** (§7.8, §8.3, §8.4): one call to an observer's batch method per round and event, never per entity;
  within a round, events go in the order `@OnRemove`, `@OnDestroy`, `@OnCreate`, `@OnAdd`, and the observers of one
  event in host binary name, then declaration order. The engine resolves each add and create batch once per round and
  event, shared by its observers. Engine build precomputes, per component, which events are observed and which columns
  to capture, so an unobserved operation costs one array read and branch. Batch loops attach their `$C$$Impl`
  instances and fetch presence and tracking locals only when the entity's table differs from the previous entity's,
  and raise latest stamps once per table run, never per entity (the last run's in the `finally`, so a batch that throws
  still covers the rows it wrote). Write-backs stamp as Milestone 7's systems do: field members compared at the
  write-back, tracked accessor members compared with the values saved before the call, and a `catch` that stamps the
  current row through its accessor members before rethrowing.
  A removal batch's rows all live in one table, its side buffer, so its column arrays are fetched once per batch; but
  one batch mixes entities captured from different tables, so the presence locals of `@Nullable` components are
  refreshed from the captured `tableId(i)` whenever it differs from the previous entity's (a row whose captured table
  lacks the component gets `null`, whatever the side buffer holds).
- **Timing and cascades** (§7.8 *Timing*): between ticks, observers run before the triggering call returns; during a
  tick, at the flush. Observers record structural changes into their own `Commands`: the engine sets an observer's
  buffer's `recording` flag (Milestone 2) right before its `dispatch` and clears it right after, also when it throws,
  so recording into any other buffer (a system's kept in a host field, another observer's) throws
  `IllegalStateException`. An observer's `Store` parameters have that buffer as their owner (Milestone 2, scope item
  6), so they write only during its `dispatch`: a store kept by its host and written after the batch (between ticks,
  by a system, by another observer) throws `IllegalStateException`, and a write through a system's kept store from an
  observer throws likewise, so no store stamps a start other than its owner's current one (Milestone 7); `read` and
  `has` stay allowed. The `world.commands()` buffer's flag is cleared before its flush at the last cursor close
  (Milestone 3), so observers of that flush record only into their own buffers. After the rounds of the buffers
  being flushed (or of the call), passes apply every observer buffer holding records, in observer order, each as a
  further round, until a pass finds none. The vision bounds the number of rounds; each pass holds at least one round
  and at most one per observer, so a fixed bound of 1,000 passes per flush (a constant, not an `EngineConfig` option)
  implements it: exceeding it throws `IllegalStateException` naming the observers of the last pass.
  `world.commands()` buffers applied at the last cursor close and a system's own tick flush dispatch observers the
  same way.
- **Provisional handles across observers** (§7.3): Milestone 2's resolution rule applies to observer buffers. The
  sequence range, resolution array and apply position of every buffer of a flush (systems', `world.commands()`,
  observers'; between ticks, those of the call) last until the flush's last pass ends, and are reset then or when the
  flush fails (Milestone 2, scope item 3); applying a buffer in a pass closes none of them. Observers run in event
  order but their buffers apply in observer order, so a handle one observer creates and hands to another through
  shared state (a common host, an injected service) resolves only if its create has already been applied: by the
  creating buffer's application in an earlier pass, or earlier in the same pass after the handle was recorded (a
  create recorded by an observer dispatched again after its buffer was applied in this pass waits for the next pass).
  Otherwise the pass throws `IllegalStateException`, a failure of the flush (below). A handle created by a buffer of
  the flush's own rounds (a system's, `world.commands()`) resolves in every pass.
- **The observer guard** (§7.8 *Timing*, §4.3): while an observer runs, between ticks as well as during a tick, these
  throw `IllegalStateException`: structural `World` calls; the immediate structural `Store` calls, on parameter stores
  and `world.store` stores alike (Milestone 2's `checkStructural`); `SystemGroup.tick` and `SystemHandle.tick`;
  `world.commands()`; and a handle's `activate()`/`deactivate()` (observers toggle systems through
  `commands.activate`/`deactivate`, applied as a further round); and the setup calls `world.query`, `world.store` and
  `World.trim()`, so no observer builds a query (which may allocate stamp columns, Milestone 7) or reshapes tables while
  rounds are being applied: an observer takes `Query` and `Store` parameters instead. It is one observer-depth counter
  of the world, checked off the hot path. In `SystemGroup.tick` and `SystemHandle.tick`, the observer check comes right
  after Milestone 5's "tick running" check (itself after the delta check, so a bad delta throws
  `IllegalArgumentException` even from an observer) and before the open-cursor check. Milestone 9 adds
  `world.relationStore` to these calls, Milestone 10 `world.template()`, `Template.derive()`, `Template.Builder.build()`
  and `world.spawn`, Milestone 11 `Engine.close()`, and Milestone 12 `writeSnapshot`, `readSnapshot` and `readTemplate`
  (`writeTemplate` stays allowed).
- **Failures** (§4.3): an observer that throws, or a pass that throws under Milestone 2's resolution rule, stops the
  flush; rounds already applied stay applied, and so do the operations of the throwing round applied before the failing
  one (Milestone 2); that round's events (its side buffers and recorded adds and creates) are discarded with the rest of
  the flush (pending events, remaining buffers, observer buffers), the ranges and apply positions of the flush's buffers
  are reset (Milestone 2), the in-tick state and the observer guard are reset, and the first throwable is rethrown to
  the caller (from `tick`, or from the `World` or `Store` call between ticks); the world stays usable.
- **Change detection with observers** (§7.7, completing Milestone 7): an observer batch is a start, like a system's,
  under Milestone 7's rule: an observer that writes components (parameters or writable stores) or filters by change
  calls `begin()` at the top of its generated `dispatch`, its write-backs and stores stamp that start (each writable
  `Store` parameter's `stamp(start)` right after `begin()`), its change
  filters use the window of Milestone 7 (`since < stamp < start`, everything on its first batch), and the same generated
  `dispatch` calls `end()` after the batch, which advances the counter once more, so later rounds of the same flush
  stamp newer values than its start. `end()` sits in the `finally` that ends the batch's `Query` parameters (one is
  generated for every observer that calls `begin()`), so the counter advances whether the batch completes or throws: a
  change made after a failed batch, between ticks too, never carries its start and is seen by its next batch. Other
  observers call neither. Components named by observers' `@Changed`/`@Added` are tracked from engine build. Observers
  reach the counter as systems do: Milestone 7's engine-only hooks `attach(StoreSupport)` (at engine build) and
  `clampStart(int)` exist on `GeneratedObserver` too, and Milestone 7's clamp covers observers' last starts (older ones
  set to F - 1, never-run observers left alone). Observers advance the counter between ticks with no tick and no pass,
  so the clamp check (one compare, at a single-threaded point) also runs at the start of each between-ticks round: a
  world driven only by `World` and `Store` calls between ticks is clamped too. During a tick, the check at the tick's
  start bounds observer advances.
- **Registration** (§7.8 *Scope*): observers are registered at engine build; `World` changes before it fire nothing.
  Observers are always active: no handle, no `@Interval`, no group.
- Processor checks (see *Test requirements*), including inject interception (§4.1) extended to observers;
  `ObserverBenchmark`; the exact zero-allocation test extended.

## Non-goals

- Events from relationship policies (removals and destructions caused by a destroyed target): Milestone 9 raises
  them through this mechanism.
- Events of spawned entities (`@OnCreate` and one `@OnAdd` per component): Milestone 10.
- Commands recorded by `@Parallel` workers, and flushes in parallel groups: Milestone 11. In this milestone flushes,
  and therefore observers, run on the loop thread; Milestone 11 may run a `@Flush` barrier's flush, observers
  included, on a worker. Observers never run concurrently with systems or with each other.
- Hooks around ticks: not provided (§7.8). Events for value writes (`Store.write`, write-backs, accessor setter
  writes): not provided; `@Changed` covers them.

## Modules

- `ecs-processor`: recognizes the four annotations; validates observer signatures; generates observer classes and
  their batch loops; overrides the contribution's `observers` factory and lists observers' value uses; extends the
  interception check and the unique-name check; adds the checks below.
- `ecs`: the annotations; rounds, event recording, side buffers, batch resolution, dispatch and passes in the flush
  and in `World` and `Store` calls; the observer guard; failure handling; `GeneratedObserver`, `ObserverInfo`,
  `ObserverEvent`, `EventBatch`, the `SystemContribution` addition and `MemberInfo`'s second permit in the SPI.
- `ecs-tests`: end-to-end observer tests; the exact zero-allocation test extended.
- `ecs-benchmarks`: `ObserverBenchmark`.
- `ecs-testing`: unchanged. No POM changes.

## API sketch

```java
package be.imgn.ecs;

@Target(ElementType.METHOD)
public @interface OnAdd {
    Class<?> value() default void.class;     // void: the first component parameter
}

@Target(ElementType.METHOD)
public @interface OnRemove {
    Class<?> value() default void.class;
}

@Target(ElementType.METHOD)
public @interface OnCreate {}

@Target(ElementType.METHOD)
public @interface OnDestroy {}
```

SPI (`be.imgn.ecs.spi`, for generated code only):

```java
public abstract class SystemContribution {
    // Milestones 1 and 6 methods, plus:
    public GeneratedObserver[] observers(EngineContext context) {   // overridden when any; called at engine build
        return new GeneratedObserver[0];                              // only, so no shared constant (Milestone 13's
    }                                                                 // static-field rule)
}

public enum ObserverEvent { ADD, REMOVE, CREATE, DESTROY }

public abstract sealed class MemberInfo permits SystemInfo, ObserverInfo { ... }   // Milestone 1's, one more permit

public final class ObserverInfo extends MemberInfo {    // immutable; binary names throughout
    // observed: the observed component of ADD and REMOVE, null for CREATE and DESTROY; components: the component
    // parameters, in order (the aspect's default, as for SystemInfo)
    public ObserverInfo(String host, String method, int declarationIndex, ObserverEvent event,
                        @Nullable String observed, String... components);
    public ObserverInfo withAspect(String[] all, String[] none, String[] any);   // copies, as SystemInfo's
    public ObserverInfo withChanges(String[] changed, String[] added);          // (Milestones 3 and 7), keeping
    public ObserverInfo withCaptured(String[] captured);  // components a removal observer reads; Checkstyle's
                                                          // parameter limit rules out one long constructor
    public ObserverEvent event(); public @Nullable String observed(); public List<String> components();
    public List<String> all(); public List<String> none(); public List<String> any();
    public List<String> changed(); public List<String> added(); public List<String> captured();
}
// EngineContext is unchanged: commands(MemberInfo) and query(MemberInfo, ...) (Milestones 2, 3 and 7) take an
// ObserverInfo as they take a SystemInfo; the engine applies observer buffers in observer order, keyed by it.

public abstract class GeneratedObserver {
    protected GeneratedObserver(ObserverInfo info, Object host);   // as GeneratedSystem's (Milestone 5)
    public final ObserverInfo info();
    public final Object host();
    protected boolean[] matches;                        // per table id; read by the generated loop
    public final void match(int tableId);               // engine only (as addTable): marks a matched table on its
                                                        // creation, growing the array
    protected final int begin();                        // as GeneratedSystem.begin() (Milestone 7)
    protected final int since();
    protected final void end();                         // after a begun batch, in a finally: advances the counter once
    public final void attach(StoreSupport stores);      // engine only, as GeneratedSystem's (Milestone 7)
    public final void clampStart(int floor);            // engine only, by the clamp; a never-run observer left alone
    public abstract void dispatch(EventBatch batch);    // one call per round and event
}

public final class EventBatch {                         // preallocated and reused; built by the engine only
    public int size();
    public long entity(int i);
    public int tableId(int i);                          // captured table (removals) or current table (adds); filters
                                                        // are resolved from it
    public Table source(int i);                         // the table of tableId(i): @Nullable presence is read from it
    public Table table(int i);                          // where the values are: removals, the side buffer, a private
                                                        // Table never matched; adds and creates, source(i)
    public int row(int i);
}
```

Generated batch loop for `@OnAdd void scale(Health health)` with `Health` tracked in some tables and `Health` a
field-shaped component (simplified; an accessor-shaped one adds `$snapshot()` before the call and the `catch` of
Milestone 7):

```java
public void dispatch(EventBatch batch) {
    int start = begin();                                  // the observer writes a component
    Table current = null;
    int[] changed = null;
    boolean touched = false;
    try {
        for (int i = 0, n = batch.size(); i < n; i++) {
            if (!matches[batch.tableId(i)]) { continue; }
            var table = batch.table(i);
            if (table != current) {                       // refreshed per table run, never per entity
                if (touched) { current.raiseLatestStamp(id0, start); touched = false; }
                current = table;
                c0.$attach(table, table.column(id0));
                changed = table.changedStamps(id0);       // null when untracked: a per-table local
            }
            c0.$row(batch.row(i));
            c0.$load();
            host.scale(c0);                               // monomorphic, inlinable
            if (changed == null) {
                c0.$store();
            } else if (c0.$storeChanged()) {
                changed[batch.row(i)] = start;
                touched = true;
            }
        }
    } finally {                                           // also when host.scale throws; Query parameters too
        if (touched) { current.raiseLatestStamp(id0, start); }   // rows already stamped stay visible
        end();                                            // later rounds and calls stamp newer values than start
    }
}
```

### As built

Where the code differs from the sketch above ([plan](../plans/milestone-8.md), its runtime notes):

- `ObserverInfo(host, method, declarationIndex, event, observed, components...)` with `withAspect`, `withChanges` and
  `withCaptured` copies, chained in that order; the default `all()` is the observed component plus every component
  parameter.
- `GeneratedObserver` exposes its match flags through `protected final boolean[] matches()`, read once per batch;
  `EventBatch` gains engine-only `add`, `clear` and `capacity`; `begin`/`since` are shared with `GeneratedSystem`
  through a package-private `StartClock`.
- Generated observer classes are package-private final, like system classes; an observer reads and checks its values
  before `begin()`.
- `CommandBuffer.drain()` empties a buffer between passes; add events are deduplicated on the full entity handle.
- Duplicate member names involving an observer read "A class has one system or observer per name"; observers are
  exempt from the system-only processor checks, each with its own error where an annotation is misplaced on one.
- The end-to-end types live in `be.imgn.ecs.tests.observers`, with components and groups of their own.

## Usage examples

Types used below, beyond the earlier milestones' (`Difficulty`, `Stats` and `Mixer` are plain injected services):

```java
@Component public interface Corpse {}                // tags: an empty interface, or a field-less class
@Component public class Exploding {}

public final class Vec2 { public float x, y; }        // a provided value's type, not a component

@ValueAnnotation(Vec2.class)
@Target({ElementType.METHOD, ElementType.PARAMETER})
public @interface ListenerPosition {}
```

Reacting to components gained and lost, with a filter and a value written back:

```java
public final class HealthRules {
    private final Difficulty difficulty;

    @Inject
    public HealthRules(Difficulty difficulty) {
        this.difficulty = difficulty;
    }

    @OnAdd
    @With(Enemy.class)
    void scale(Health health) {                          // enemies gaining Health; the value is written back
        health.points = (int) (health.points * difficulty.factor());
    }

    @OnRemove
    void lost(@Read Health health, @EntityId long entity, World world, Commands commands, Store<Corpse> corpses) {
        if (world.isAlive(entity)) {                     // a destroy fires this too, with a dead handle
            corpses.add(commands, entity);               // a further round of the same flush
        }
    }
}
```

Destruction and creation, a tag observed by name:

```java
public final class Bookkeeping {
    private final Stats stats;

    @Inject
    public Bookkeeping(Stats stats) {
        this.stats = stats;
    }

    @OnDestroy
    void died(@Read Position position, @EntityId long entity) {   // entities with a Position being destroyed
        stats.recordDeath(position.x(), position.y());
    }

    @OnCreate
    void created(@EntityId long entity) {
        stats.created++;
    }

    @OnAdd(Enemy.class)
    void enlisted(@EntityId long entity) {
        stats.enemies++;
    }
}
```

An observer taking a provided value, one toggling a system, and timing seen from the loop:

```java
public final class Audio {
    private final Vec2 ears = new Vec2();
    private final Mixer mixer;

    @Inject
    public Audio(Mixer mixer) {
        this.mixer = mixer;
    }

    @PreUpdate
    @ListenerPosition
    Vec2 listener() {                                    // the provider (Milestone 6), once per update tick
        ears.x = mixer.listenerX();
        ears.y = mixer.listenerY();
        return ears;
    }

    @OnAdd(Exploding.class)                              // value read once per batch; null before the first tick
    void boom(@Read Position position, @ListenerPosition @Nullable Vec2 listener) { ... }
}

public final class Freeze {
    private final Provider<Engine> engine;               // the engine depends on hosts (Milestone 5)
    private @Nullable SystemHandle<Movement> move;

    @Inject
    public Freeze(Provider<Engine> engine) {
        this.engine = engine;
    }

    @OnAdd(Frozen.class)
    void freeze(Commands commands) {
        if (move == null) {
            move = engine.get().system(Movement.class, "move");   // first batch only: a lookup allocates a view
        }
        commands.deactivate(move);                       // move.deactivate() here would throw
    }
}

long entity = world.create();          // between ticks: @OnCreate observers have run when create returns
world.add(entity, health);             // @OnAdd observers have run, and their Commands applied, on return
update.tick(updateDelta);              // during the tick: observers run at each @Flush and at the end
```

## Dependencies

- Milestone 1: hosts, contributions and their factory, generated classes, `$C$$Impl` classes and descriptors, the
  interception check, `MemberInfo`.
- Milestone 2: `Commands`, flushes, the overwrite rule, tags, typed stores and their immediate structural calls with
  `checkStructural`, provisional handles, failure semantics, `World` calls between ticks, `commands(MemberInfo)`.
- Milestone 3: aspect annotations and bit-set matching (reused for observer filters), `@Nullable` components,
  `Query` parameters, `query(MemberInfo, ...)` and the per-call pool reset, `world.commands()` applied at the last
  cursor close.
- Milestone 4: `@Flush` barriers (flush points), the binary-name and declaration-index order, the unique-name check
  extended here to observers.
- Milestone 5: a system's own tick and its flush; handles and `commands.activate`/`deactivate`, the latter usable
  from observers.
- Milestone 6: value slots, `ValueUse` and the consumer checks, extended to observers.
- Milestone 7: stamps, the counter, `begin()` and change windows, extended to observer batches; the change-filtered
  `query` and the windowed `Queries.begin`; the clamp with `attach` and `clampStart`, extended to observers.

## Prerequisites from gaia and inject

Relies on published gaia-processing 0.2.0 (`AnnotationReader.type(String)` for `value`, `Diagnostics`, the `source`
model) and on inject 0.2.0 as in Milestone 1 (`@IntoSet` contributions, `@InterceptingAnnotation` for the
interception check). Missing: none.

## Test requirements

Processor tests (gaia-processing-testing):

- observer classes generated for each event kind and for every parameter kind; a host with only observers gets a
  contribution overriding `observers`; observers' value uses listed in `values()`; output compiles without warnings;
  the `dispatch` of an observer calling `begin()` calls `end()` in the `finally` that ends its `Query` parameters;
- compile errors: two observer annotations on one method; an observer annotation with a group or phase annotation,
  `@Standalone`, `@Interval`, `@Flush`, `@Before`/`@After` or a value annotation (the Milestone 6 rule for
  observers); `@Delta`; a non-`void` observer; `@OnAdd`/`@OnRemove` with no component parameter and no `value`;
  `value` naming a non-component; the observed component as a `@Nullable` parameter; `value` naming a component that
  is also a `@Nullable` parameter; a component parameter without `@Read` in `@OnRemove`/`@OnDestroy`; an impossible
  filter (observed component also excluded); two observer methods of one class with the same name; an observer and a
  system of one class with the same name (in either declaration order, and with a standalone system); an intercepting
  annotation on an observer method, and on the class of a host with only observers, using the same real inject
  intercepting annotation as Milestone 1's test.

Runtime unit tests (`ecs`): side buffers grow by doubling and keep capacity; capture copies exactly the columns
observers read; per-round deduplication of add events by entity and component (two components added to one entity give
two events) and of create events by entity; dispatch order across events and observers; the pass bound; the batch loop
fetching columns once per table run; `GeneratedObserver.match` growing the array; an observer that neither writes nor
filters by change calls neither `begin()` nor `end()`, and one that does advances the counter after its batch, also when
the batch throws (a later round's add is seen by its next batch, never its own writes); Milestone 7's clamp test
extended with an idle observer with a `@Changed` filter (last start clamped to F - 1, a row changed after it seen on its
next batch, a never-run observer untouched), with a world driven only by `World` calls between ticks whose observer
writes components (clamped at a round start, no tick and no pass), and with a `tick` rejected from an observer, the
counter past the clamp threshold (stamps and last starts unchanged, the next accepted tick clamps); ranges, resolution
arrays and apply positions of observer buffers kept across passes (a handle an observer's buffer created, applied in one
pass, still resolves in a later pass after that buffer has recorded and applied more creates).

End-to-end tests (`ecs-tests`):

- each event between ticks (observers done when the `World` call returns, and when an immediate `Store.add`/`remove`
  returns, each one round) and during a tick (at `@Flush` and at the end), including a system's own tick and
  `world.commands()` at the last cursor close;
- removal observers see the values as they were and filters as at the change; add observers see current values;
  add-then-remove fires only the removal; remove-then-add fires both, removal first; destroy fires each `@OnRemove`,
  then `@OnDestroy`; an overwriting add fires nothing; observers registered at engine build only;
- `@OnCreate` with a component parameter: fires for a `Commands` create followed by the add in the same buffer,
  never for `world.create()` between ticks;
- `@Nullable` parameters in add and removal observers, one removal batch mixing entities captured from a table with
  the `@Nullable` component and from one without it (each row gets the value or `null` by its own captured table);
  `Query` parameters in observers, the pool reset after each call; an observer fired by the `world.commands()` flush
  at the last cursor close opens and closes a cursor of its `Query` parameter: the open-cursor count stays zero, the
  freeze does not start, and no second `world.commands()` application occurs;
- `@OnRemove` reached through a destroy: the observer sees a dead handle; `world.isAlive` is false; recording on the
  entity (`Store.add(commands, entity)`, `commands.destroy`) and `Store.read` of it throw `IllegalArgumentException`,
  stopping the flush as any observer failure does; `HealthRules.lost` adds `Corpse` on a plain removal and does
  nothing on a destroy;
- value writes fire nothing: `Store.write` through a `world.store` store between ticks and through a parameter store
  in its owner's run, and a system's write-back, raise no observer event;
- observers' `Commands` applied as further passes before the call returns or within the flush; the pass bound
  throws; `commands.activate`/`deactivate` from an observer applied as a further round;
- a provisional handle passed between two observers through a shared injected service, between ticks and during a
  tick: an `@OnRemove` observer of host `Z` creates it and an `@OnAdd` observer of host `A` destroys it or adds a
  component to it in the same round; `A`'s buffer applies first, so the pass throws `IllegalStateException` and the
  live entity whose real handle the stale slot of an earlier flush holds is untouched; with the roles swapped (`A`
  creates, `Z` uses) and with the use in a later pass, the operation reaches the created entity; a system creates a
  handle and keeps it in its host, and an observer of the same host, fired by a round of the first observer pass,
  uses it in its own buffer, applied in the second pass: the operation reaches the entity (the record-time range
  check and the resolution both pass, the system buffer's range still open);
- recording flags: an observer recording into a system's buffer kept in a host field, or into another observer's,
  throws `IllegalStateException`; its own buffer records normally on its next batch, also after a batch that threw;
  likewise `write` through an observer's `Store` parameter kept by its host, used between ticks, by a system and by
  another observer, and through a system's kept store from an observer, throws ISE and changes neither the row nor
  its stamp, while `read` and `has` work and the store writes normally in its own next batch;
  an observer fired by the `world.commands()` flush at the last cursor close cannot record into `world.commands()`;
- the observer guard, each case between ticks and during a tick: structural `World` calls, immediate structural
  calls on a parameter `Store` and on a `world.store` store, `SystemGroup.tick`, `SystemHandle.tick`,
  `world.commands()`, a handle's `activate()`/`deactivate()`, `world.query`, `world.store` and `World.trim()` all
  throw `IllegalStateException`; `SystemGroup.tick` and `SystemHandle.tick` from an observer with a bad delta throw
  `IllegalArgumentException` (delta checked first); Milestone 5's check-order unit test extended with the observer
  check, after tick running and before the open cursor: a `tick` from an observer during a tick reports tick running;
  the observer-before-cursor case, unreachable through the API (no observer runs between ticks while a counted
  cursor is open), is set through a package-private hook and reports the observer;
- observers have no handle: `engine.system(Host.class, "observerMethod")` throws `IllegalArgumentException` (no such
  system) and `engine.hasSystem(Host.class, "observerMethod")` is false, for a host with only observers and for one
  with systems too;
- observers obtain buffers and queries through `MemberInfo`: an observer's `Commands`, `Query` (change-filtered
  included, with the batch's window) and `Store` parameters work as a system's, and observer buffers flush in
  observer order;
- an observer throwing mid-flush, during a cascade pass, and between ticks: earlier rounds applied, the rest discarded,
  the call rethrows, the world and engine work normally afterwards; an `@Added(Health.class)` observer whose batch
  throws between ticks sees the next `world.add` of `Health` (to an entity it matches) in its next batch, its `end()`
  having advanced the counter on the failure path; an `@OnAdd` observer writing `Health` that throws partway through a
  batch of one table, after changing some rows: a `@Changed(Health.class)` system ticked afterwards does not skip the
  table and sees exactly the rows changed before the throw; a round failing in the middle of a buffer keeps the
  operations applied before the failing one, discards that round's captured removal events and recorded adds (their
  observers are not dispatched), and leaves no range or apply position open (handles of that flush are stale);
- one `dispatch` call per observer per round and event, whatever the entity count;
- value consumers (once per batch, unprovided reference slot throws); a value type recompiled separately fails
  engine build for an observer consumer; a provider changing its value every tick raises no observer event;
- `@Changed`/`@Added` filters on observers, and stamps written by observer write-backs and stores, seen by systems
  and by the next batch.

## Acceptance criteria

### Functional

- `./mvnw verify` passes with all the tests above; the Milestone 7 change-detection tests still pass.

### Performance

Harness rules and method names of Milestone 1 (vision §8.5): a single-shape benchmark has `accessor` /
`accessorBaseline` and `field` / `fieldBaseline`, its threshold applies to each shape, and `accessor` / `field` is
reported; both report the ratios to `idiomaticBaseline`. `ObserverBenchmark` in `ecs-benchmarks` is single-shape,
both shapes: `Position` and `Health` are declared in the benchmark's shape. Workload: 100k entities with `Position`
and `Health`; each tick, a system destroys 1 % of them and creates 1 % (create, add `Position` and `Health`) through
`Commands`; observers `@OnAdd void scale(Health)` (writes back) and `@OnDestroy void died(@Read Position, @EntityId
long)`. Each shape's baseline applies the same operations to the same arrays by hand, captures `Position` into a side
array, and calls the same user methods with reusable instances of that shape in loops; the idiomatic baseline does the
same with direct indexing.

- `churnObserved`: ≥ 0.80.
- `churnUnobserved`: the same churn with observers present only for components it never touches reaches ≥ 0.95 of
  the same churn with no observers at all (the cost of an unobserved operation, Milestone 1's tolerance between
  configurations), in each shape; the ratio is reported.
- `betweenTicks`: loop code creating, filling and destroying 1k entities per iteration through `World` and
  `world.store`, with an `@OnCreate` observer: ≥ 0.80 of a baseline doing the same row inserts and removals into
  hand-written arrays of the same layout and calling the observer method directly after each create.
- `cascade`: 1 % of the entities linked to a second entity; an `@OnDestroy` observer destroys the linked entity
  through `Commands`, two passes per flush: ≥ 0.80 of a hand-written two-pass baseline (apply, capture and call,
  then apply the recorded destroys and call again).

Every case's workload allocates exactly 0 bytes over N ticks after warm-up, counted per thread as Milestone 1's
harness does ([benchmark-criteria](../decisions/benchmark-criteria.md)); JMH's `-prof gc` is not a criterion. The
exact zero-allocation test in `ecs-tests` is extended with all four events firing every tick, removal capture,
observer cascades over two passes, value consumers, and observed `World` and `Store` calls between ticks, and still
measures exactly 0 bytes over N ticks.
