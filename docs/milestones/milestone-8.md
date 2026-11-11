# Milestone 8: Observers

## Scope

- **Observer annotations** (vision §7.8): `@OnAdd`, `@OnRemove`, `@OnCreate`, `@OnDestroy` on methods of host classes.
  `@OnAdd` and `@OnRemove` observe their first component parameter, or the component named by their `value` element
  (required when the observed component is a tag or not a parameter). The other component parameters and the aspect
  annotations (`@With`, `@Without`, `@WithAny`, `@AspectAnnotation` annotations, `@Changed`, `@Added`) filter the
  entities (§7.4).
- **Parameters** (§7.8 *Scope*, §3.2): those of systems except `@Delta`: components (`@Read`, `@Nullable`),
  `@EntityId long`, `Commands`, `Store<C>`, `Query`, `World`, and value parameters `@V T` (§7.19: the slot is read
  once per batch; a non-`@Nullable` reference consumer reading an unprovided slot throws `IllegalStateException`,
  once per batch; engine build fails for a consumed value without a provider). This is the observer part of
  Milestone 6. Component parameters of `@OnRemove` and `@OnDestroy` observers must be `@Read`.
- **Generated observer classes and contributions** (§4.1): one final `$Host$$method$$Observer extends
  GeneratedObserver` per observer method, with its flyweights, stores, command buffer and query pools as fields,
  and one batch entry point; the host's `$Host$$Systems` contribution creates them next to its systems, so a host may
  define only observers. Observer method names are unique within a class among its systems and observers.
- **Rounds** (§7.8 *Semantics*): a round applies one buffer, or one `World` call between ticks, in record order, then
  dispatches that round's events.
  - Removal events (`@OnRemove`, `@OnDestroy`) capture, before the row moves, the entity, its table and the values
    of the components their observers read (plus the stamps of components they filter with `@Changed`/`@Added`), into
    preallocated columnar side buffers laid out like tables, one element copied per column with
    `System.arraycopy`. Filters test the captured table.
  - Add and create events record entity handles, at most once per entity per round and event. They are dispatched
    against the current state: rows resolved through the entity records, entities that no longer match skipped. Add
    then removal of a component in one round fires only `@OnRemove`; removal then add fires both, removal first.
    Destroying an entity fires the `@OnRemove` observers of each of its components, then `@OnDestroy`.
  - Adding a component the entity already has (the overwrite of Milestone 2) is not an add event.
- **Dispatch** (§7.8, §8.3): one call to an observer's batch method per round and event, never per entity; within a
  round, events go in the order `@OnRemove`, `@OnDestroy`, `@OnCreate`, `@OnAdd`, and the observers of one event in
  host binary name, then declaration order. Engine build precomputes, per component, which events are observed and
  which columns to capture, so an unobserved operation costs one array read and branch.
- **Timing and cascades** (§7.8 *Timing*): between ticks, observers run before the triggering `World` call returns;
  during a tick, at the flush. Observers record structural changes into their own `Commands`. After the rounds of the
  buffers being flushed (or of the `World` call), passes apply every observer buffer holding records, in observer
  order, each as a further round, until a pass finds none; more than 1,000 passes in one flush throws
  `IllegalStateException` naming the observers of the last pass. A structural `World` call from an observer throws
  `IllegalStateException`, between ticks too. `world.commands()` buffers applied at the last cursor close and a
  system's own tick flush dispatch observers the same way.
- **Failures** (§4.3): an observer that throws stops the flush; rounds already applied stay applied, the rest of the
  flush (pending events, remaining buffers, observer buffers) is discarded, the in-tick state is reset, and the first
  throwable is rethrown on the loop thread (from `tick`, or from the `World` call between ticks).
- **Change detection with observers** (§7.7, completing Milestone 7): an observer batch is a start, like a system's:
  it takes a fresh counter value, its write-backs and stores stamp it, its change filters see rows stamped after its
  previous batch's start (everything on its first batch), and the counter advances once more after the batch, so
  later rounds of the same flush stamp newer values. Components named by observers' `@Changed`/`@Added` are tracked.
- **Registration** (§7.8 *Scope*): observers are registered at engine build; `World` changes before it fire nothing.
  Observers are always active: no handle, no `@Interval`, no group.
- Processor checks (see *Test requirements*); `ObserverBenchmark`; the exact zero-allocation test extended.

## Non-goals

- Events from relationship policies (removals and destructions caused by a destroyed target): Milestone 9 raises
  them through this mechanism.
- Events of spawned entities (`@OnCreate` and one `@OnAdd` per component): Milestone 10.
- Commands recorded by `@Parallel` workers, and flushes after parallel groups: Milestone 11 (observers always run on
  the loop thread).
- Hooks around ticks: not provided (§7.8). Events for value writes (`Store.write`, write-backs): not provided;
  `@Changed` covers them.

## Modules

- `ecs-processor`: recognizes the four annotations; validates observer signatures; generates observer classes and
  their batch loops; extends the contribution's factory method and the uniqueness check; adds the checks below.
- `ecs`: the annotations; rounds, event recording, side buffers, dispatch and passes in the flush and in `World`
  calls; the observer-depth guard on `World`; failure handling; `GeneratedObserver` and `EventBatch` in the SPI.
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

SPI (`be.imgn.ecs.spi`):

```java
public abstract class GeneratedObserver {
    // Constants reported to the engine: event, observed component, aspect, captured and filtered components,
    // host binary name, declaration index.
    public abstract void dispatch(EventBatch batch);    // one call per round and event
}

public final class EventBatch {                         // preallocated and reused
    public int size();
    public long entity(int i);
    public int tableId(int i);                          // captured table (removals) or current table (adds)
    public Table table(int i);                          // removals: the side buffer, a private Table never matched;
                                                        // adds: the entity's current table
    public int row(int i);
}
```

Generated batch loop for `@OnDestroy void died(@Read Position position, @EntityId long entity)` (simplified):

```java
public void dispatch(EventBatch batch) {
    for (int i = 0, n = batch.size(); i < n; i++) {
        if (!matches[batch.tableId(i)]) { continue; }      // per-table match flags, updated on table creation
        var table = batch.table(i);                       // one final class: no dispatch
        $Position$$Component.load(position, table.floats(positionX), table.floats(positionY), batch.row(i));
        host.died(position, batch.entity(i));             // monomorphic, inlinable
    }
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

An observer taking a provided value, and timing seen from the loop:

```java
public final class Audio {
    @OnAdd(Exploding.class)
    void boom(@Read Position position, @ListenerPosition Vec2 listener) { ... }   // value read once per batch
}

long entity = world.create();          // between ticks: @OnCreate observers have run when create returns
world.add(entity, health);             // @OnAdd observers have run, and their Commands applied, on return
update.tick(updateDelta);              // during the tick: observers run at each @Flush and at the end
```

## Dependencies

- Milestone 1: hosts, contributions and their factory, generated classes, flyweights and descriptors.
- Milestone 2: `Commands`, flushes, the overwrite rule, tags, typed stores, provisional handles, failure semantics,
  `World` calls between ticks.
- Milestone 3: aspect annotations and bit-set matching (reused for observer filters), `@Nullable` components,
  `Query` parameters and their per-call pool reset, `world.commands()` applied at the last cursor close.
- Milestone 4: `@Flush` barriers (flush points), the binary-name and declaration-index order.
- Milestone 5: a system's own tick and its flush; `commands.activate`/`deactivate` usable from observers.
- Milestone 6: value slots and the consumer checks, extended to observers.
- Milestone 7: stamps, the counter and change filters, extended to observer batches.

## Prerequisites from gaia and inject

Relies on published gaia-processing 0.1.2 (`AnnotationReader.type(String)` for `value`, `Diagnostics`, the `source`
model) and on inject 0.1.1 as in Milestone 1 (`@IntoSet` contributions). Missing: none.

## Test requirements

Processor tests (gaia-processing-testing):

- observer classes generated for each event kind and for every parameter kind; a host with only observers gets a
  contribution; output compiles without warnings;
- compile errors: two observer annotations on one method; an observer annotation with a group or phase annotation,
  `@Standalone`, `@Interval`, `@Flush`, `@Before`/`@After` or a value annotation (the Milestone 6 rule for
  observers); `@Delta`; a non-`void` observer; `@OnAdd`/`@OnRemove` with no component parameter and no `value`;
  `value` naming a non-component; a component parameter without `@Read` in `@OnRemove`/`@OnDestroy`; an
  impossible filter (observed component also excluded); a duplicate method name among a class's systems and
  observers.

Runtime unit tests (`ecs`): side buffers grow by doubling and keep capacity; capture copies exactly the columns
observers read; per-round deduplication of add events; dispatch order across events and observers; the pass bound.

End-to-end tests (`ecs-tests`):

- each event between ticks (observers done when the `World` call returns) and during a tick (at `@Flush` and at the
  end), including a system's own tick and `world.commands()` at the last cursor close;
- removal observers see the values as they were and filters as at the change; add observers see current values;
  add-then-remove fires only the removal; remove-then-add fires both, removal first; destroy fires each `@OnRemove`,
  then `@OnDestroy`; an overwriting add fires nothing; observers registered at engine build only;
- observers' `Commands` applied as further passes before the `World` call returns or within the flush; the livelock
  bound throws; a structural `World` call from an observer throws, between ticks too;
- an observer throwing mid-flush: earlier rounds applied, the rest discarded, the engine ticks normally afterwards;
- one `dispatch` call per observer per round and event, whatever the entity count;
- value consumers (once per batch, unprovided reference slot throws); `@Changed`/`@Added` filters on observers and
  stamps written by observer write-backs and stores, seen by systems and by the next batch.

## Acceptance criteria

### Functional

- `./mvnw verify` passes with all the tests above; the Milestone 7 change-detection tests still pass.

### Performance

`ObserverBenchmark` in `ecs-benchmarks`. Workload: 100k entities with `Position` and `Health`; each tick, a system
destroys 1 % of them and creates 1 % (create, add `Position` and `Health`) through `Commands`; observers
`@OnAdd void scale(Health)` (writes back) and `@OnDestroy void died(@Read Position, @EntityId long)`. The
flyweight-structured baseline applies the same operations to the same arrays by hand, captures `Position` into a side
array, and calls the same user methods with flyweights in loops; the idiomatic baseline does the same without
flyweights.

- `churnObserved`: ≥ 0.80 of the flyweight baseline.
- `churnUnobserved`: the same churn with observers present only for components it never touches reaches ≥ 0.97 of
  the same churn with no observers at all (the cost of an unobserved operation).
- `betweenTicks`: loop code creating, filling and destroying 1k entities per iteration through `World` and
  `world.store`, with an `@OnCreate` observer: ≥ 0.80 of the flyweight baseline.
- `cascade`: an `@OnDestroy` observer destroying a linked entity through `Commands`, two passes per flush: reported.

The ratio to the idiomatic baseline is reported for each case. `gc.alloc.rate.norm` < 0.01 B/op per tick in steady
state for every case. The exact zero-allocation test in `ecs-tests` is extended with all four events firing every
tick, removal capture, observer cascades over two passes, value consumers, and observed `World` calls between ticks,
and still measures zero bytes over N ticks.
