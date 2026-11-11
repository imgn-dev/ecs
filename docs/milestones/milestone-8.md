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
  observers must be `@Read`. A `Query` parameter's cursor pool is reset after every call of the user method.
- **Generated observer classes and contributions** (§4.1): one final `$Host$$method$$Observer extends
  GeneratedObserver` per observer method, with its flyweights, stores, command buffer and query pools as fields,
  and one batch entry point; the host's `$Host$$Systems` contribution creates them next to its systems, so a host may
  define only observers. Each observer is described by an `ObserverInfo`, the second subclass of Milestone 1's
  `MemberInfo`, and its generated class obtains its state through the calls systems use: its command buffer from
  `context.commands(info)`, its `Query` parameters from `context.query(info, ...)` (Milestone 7's form when filtered
  by change), its stores from `context.stores()`, its value slots from `context.value(...)`. From Milestone 13, the
  factory creates each observer only when `context.builds(method)` holds, and the contribution's `members()` lists
  its `ObserverInfo`.
- **Unique member names** (§3.2 "a class and a method name identify one system"): method names are unique across all
  members of a class, systems and observers alike, extending Milestone 4's check (and Milestone 5's for standalone
  systems); a system and an observer, or two observers, sharing a name are a compile error. A method name therefore
  identifies one member of its host wherever the SPI names members by method: `builds(method)` and `LayoutUse.method`
  (Milestone 13), `ValueUse.method` (Milestone 6).
- **Rounds** (§7.8 *Semantics*): a round applies one buffer, one `World` structural call between ticks, or one
  immediate structural `Store` call between ticks (`add(entity, value)`, `add(entity)`, `remove(entity)`, on any
  store instance), in record order, then dispatches that round's events.
  - Removal events (`@OnRemove`, `@OnDestroy`) capture, before the row moves, the entity, its table and the values
    of the components their observers read (plus the stamps of components they filter with `@Changed`/`@Added`), into
    preallocated columnar side buffers laid out like tables, one element copied per column with
    `System.arraycopy`. Filters test the captured table.
  - Add and create events record entity handles: an add event at most once per entity, component and round, a create
    event at most once per entity and round. They are dispatched against the current state: rows resolved through
    the entity records, entities that no longer match skipped. Add then removal of a component in one round fires
    only `@OnRemove`; removal then add fires both, removal first. Destroying an entity fires the `@OnRemove`
    observers of each of its components, then `@OnDestroy`.
  - Adding a component the entity already has (the overwrite of Milestone 2) is not an add event. Value writes and
    provided values (§7.19) raise no event.
- **Dispatch** (§7.8, §8.3, §8.4): one call to an observer's batch method per round and event, never per entity;
  within a round, events go in the order `@OnRemove`, `@OnDestroy`, `@OnCreate`, `@OnAdd`, and the observers of one
  event in host binary name, then declaration order. The engine resolves each add and create batch once per round
  and event, shared by its observers. Engine build precomputes, per component, which events are observed and which
  columns to capture, so an unobserved operation costs one array read and branch. Batch loops fetch column arrays,
  presence and tracking locals only when the entity's table differs from the previous entity's (a removal batch has
  a single table, its side buffer, so once per batch), and raise latest stamps once per table run, never per entity.
- **Timing and cascades** (§7.8 *Timing*): between ticks, observers run before the triggering call returns; during a
  tick, at the flush. Observers record structural changes into their own `Commands`. After the rounds of the buffers
  being flushed (or of the call), passes apply every observer buffer holding records, in observer order, each as a
  further round, until a pass finds none. The vision bounds the number of rounds; each pass holds at least one round
  and at most one per observer, so a fixed bound of 1,000 passes per flush (a constant, not an `EngineConfig` option)
  implements it: exceeding it throws `IllegalStateException` naming the observers of the last pass.
  `world.commands()` buffers applied at the last cursor close and a system's own tick flush dispatch observers the
  same way.
- **The observer guard** (§7.8 *Timing*, §4.3): while an observer runs, between ticks as well as during a tick, these
  throw `IllegalStateException`: structural `World` calls; the immediate structural `Store` calls, on parameter stores
  and `world.store` stores alike (Milestone 2's `checkStructural`); `SystemGroup.tick` and `SystemHandle.tick`;
  `world.commands()`; and a handle's `activate()`/`deactivate()` (observers toggle systems through
  `commands.activate`/`deactivate`, applied as a further round); and the setup calls `world.query`, `world.store`
  and `World.trim()`, so no observer builds a query (which may allocate stamp columns, Milestone 7) or reshapes
  tables while rounds are being applied: an observer takes `Query` and `Store` parameters instead. It is one
  observer-depth counter of the world, checked off the hot path; Milestone 10 adds `world.template()` and
  `world.spawn` to these calls, Milestone 11 `Engine.close()`, and Milestone 12 the snapshot calls.
- **Failures** (§4.3): an observer that throws stops the flush; rounds already applied stay applied, the rest of the
  flush (pending events, remaining buffers, observer buffers) is discarded, the in-tick state and the observer guard
  are reset, and the first throwable is rethrown to the caller (from `tick`, or from the `World` or `Store` call
  between ticks); the world stays usable.
- **Change detection with observers** (§7.7, completing Milestone 7): an observer batch is a start, like a system's:
  its generated `dispatch` calls `begin()`, its write-backs and stores stamp that start, its change filters use the
  window of Milestone 7 (`since < stamp < start`, everything on its first batch), and the counter advances once more
  after the batch, so later rounds of the same flush stamp newer values. Components named by observers'
  `@Changed`/`@Added` are tracked from engine build.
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
- Hooks around ticks: not provided (§7.8). Events for value writes (`Store.write`, write-backs): not provided;
  `@Changed` covers them.

## Modules

- `ecs-processor`: recognizes the four annotations; validates observer signatures; generates observer classes and
  their batch loops; overrides the contribution's `observers` factory and lists observers' value uses; extends the
  interception check; adds the checks below.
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
    public GeneratedObserver[] observers(EngineContext context) { return NO_OBSERVERS; }   // overridden when any
}

public enum ObserverEvent { ADD, REMOVE, CREATE, DESTROY }

public abstract sealed class MemberInfo permits SystemInfo, ObserverInfo { ... }   // Milestone 1's, one more permit

public final class ObserverInfo extends MemberInfo {    // immutable; binary names throughout
    public ObserverInfo(String host, String method, int declarationIndex, ObserverEvent event,
                        @Nullable String observed, String[] all, String[] none, String[] any,
                        String[] changed, String[] added, String[] captured);
}
// EngineContext is unchanged: commands(MemberInfo) and query(MemberInfo, ...) (Milestones 2, 3 and 7) take an
// ObserverInfo as they take a SystemInfo; the engine applies observer buffers in observer order, keyed by it.

public abstract class GeneratedObserver {
    protected GeneratedObserver(ObserverInfo info, Object host);
    protected boolean[] matches;                        // per table id; updated by the engine on table creation
    protected final int begin();                        // as GeneratedSystem.begin() (Milestone 7)
    protected final int since();
    public abstract void dispatch(EventBatch batch);    // one call per round and event
}

public final class EventBatch {                         // preallocated and reused
    public int size();
    public long entity(int i);
    public int tableId(int i);                          // captured table (removals) or current table (adds)
    public Table table(int i);                          // removals: the side buffer, a private Table never matched;
                                                        // adds and creates: the entity's current table
    public int row(int i);
}
```

Generated batch loop for `@OnAdd void scale(Health health)` with `Health` tracked (simplified):

```java
public void dispatch(EventBatch batch) {
    int start = begin();                                  // the observer writes a component
    Table current = null;
    int[] points = null;
    int[] changed = null;
    boolean touched = false;
    for (int i = 0, n = batch.size(); i < n; i++) {
        if (!matches[batch.tableId(i)]) { continue; }
        var table = batch.table(i);
        if (table != current) {                           // refreshed per table run, never per entity
            if (touched) { current.raiseLatestStamp(healthId, start); touched = false; }
            current = table;
            points = table.ints(table.column(healthId));
            changed = table.changedStamps(healthId);      // null when untracked: a per-table local
        }
        int row = batch.row(i);
        $Health$$Component.load(health, points, row);
        host.scale(health);                               // monomorphic, inlinable
        if (changed == null) {
            $Health$$Component.store(health, points, row);
        } else if ($Health$$Component.storeChanged(health, points, row)) {
            changed[row] = start;
            touched = true;
        }
    }
    if (touched) { current.raiseLatestStamp(healthId, start); }
}
```

## Usage examples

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
    void lost(@Read Health health, @EntityId long entity, Commands commands, Store<Corpse> corpses) {
        corpses.add(commands, entity);                   // a further round of the same flush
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
        stats.recordDeath(position.x, position.y);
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
    @OnAdd(Exploding.class)
    void boom(@Read Position position, @ListenerPosition Vec2 listener) { ... }   // value read once per batch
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

- Milestone 1: hosts, contributions and their factory, generated classes, flyweights and descriptors, the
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
  `query` and the windowed `Queries.begin`.

## Prerequisites from gaia and inject

Relies on published gaia-processing 0.1.2 (`AnnotationReader.type(String)` for `value`, `Diagnostics`, the `source`
model) and on inject 0.1.1 as in Milestone 1 (`@IntoSet` contributions, `@InterceptingAnnotation` for the
interception check). Missing: none.

## Test requirements

Processor tests (gaia-processing-testing):

- observer classes generated for each event kind and for every parameter kind; a host with only observers gets a
  contribution overriding `observers`; observers' value uses listed in `values()`; output compiles without warnings;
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
observers read; per-round deduplication of add events by entity and component (two components added to one entity
give two events) and of create events by entity; dispatch order across events and observers; the pass bound; the
batch loop fetching columns once per table run.

End-to-end tests (`ecs-tests`):

- each event between ticks (observers done when the `World` call returns, and when an immediate `Store.add`/`remove`
  returns, each one round) and during a tick (at `@Flush` and at the end), including a system's own tick and
  `world.commands()` at the last cursor close;
- removal observers see the values as they were and filters as at the change; add observers see current values;
  add-then-remove fires only the removal; remove-then-add fires both, removal first; destroy fires each `@OnRemove`,
  then `@OnDestroy`; an overwriting add fires nothing; observers registered at engine build only;
- `@OnCreate` with a component parameter: fires for a `Commands` create followed by the add in the same buffer,
  never for `world.create()` between ticks;
- `@Nullable` parameters in add and removal observers; `Query` parameters in observers, the pool reset after each
  call;
- observers' `Commands` applied as further passes before the call returns or within the flush; the pass bound
  throws; `commands.activate`/`deactivate` from an observer applied as a further round;
- the observer guard, each case between ticks and during a tick: structural `World` calls, immediate structural
  calls on a parameter `Store` and on a `world.store` store, `SystemGroup.tick`, `SystemHandle.tick`,
  `world.commands()`, a handle's `activate()`/`deactivate()`, `world.query`, `world.store` and `World.trim()` all
  throw `IllegalStateException`;
- observers obtain buffers and queries through `MemberInfo`: an observer's `Commands`, `Query` (change-filtered
  included, with the batch's window) and `Store` parameters work as a system's, and observer buffers flush in
  observer order;
- an observer throwing mid-flush, during a cascade pass, and between ticks: earlier rounds applied, the rest
  discarded, the call rethrows, the world and engine work normally afterwards;
- one `dispatch` call per observer per round and event, whatever the entity count;
- value consumers (once per batch, unprovided reference slot throws); a value type recompiled separately fails
  engine build for an observer consumer; a provider changing its value every tick raises no observer event;
- `@Changed`/`@Added` filters on observers, and stamps written by observer write-backs and stores, seen by systems
  and by the next batch.

## Acceptance criteria

### Functional

- `./mvnw verify` passes with all the tests above; the Milestone 7 change-detection tests still pass.

### Performance

Milestone 1's harness rules apply. `ObserverBenchmark` in `ecs-benchmarks`. Workload: 100k entities with `Position`
and `Health`; each tick, a system destroys 1 % of them and creates 1 % (create, add `Position` and `Health`) through
`Commands`; observers `@OnAdd void scale(Health)` (writes back) and `@OnDestroy void died(@Read Position, @EntityId
long)`. The flyweight-structured baseline applies the same operations to the same arrays by hand, captures `Position`
into a side array, and calls the same user methods with flyweights in loops; the idiomatic baseline does the same
without flyweights.

- `churnObserved`: ≥ 0.80 of the flyweight baseline.
- `churnUnobserved`: the same churn with observers present only for components it never touches reaches ≥ 0.97 of
  the same churn with no observers at all (the cost of an unobserved operation).
- `betweenTicks`: loop code creating, filling and destroying 1k entities per iteration through `World` and
  `world.store`, with an `@OnCreate` observer: ≥ 0.80 of a baseline doing the same row inserts and removals into
  hand-written arrays of the same layout and calling the observer method directly after each create.
- `cascade`: 1 % of the entities linked to a second entity; an `@OnDestroy` observer destroys the linked entity
  through `Commands`, two passes per flush: ≥ 0.80 of a hand-written two-pass baseline (apply, capture and call,
  then apply the recorded destroys and call again).

The ratio to the idiomatic baseline is reported for each case. `gc.alloc.rate.norm` < 0.01 B/op per tick in steady
state for every case. The exact zero-allocation test in `ecs-tests` is extended with all four events firing every
tick, removal capture, observer cascades over two passes, value consumers, and observed `World` and `Store` calls
between ticks, and still measures zero bytes over N ticks.
