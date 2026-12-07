# Plan: Milestone 10

Implements [Milestone 10](../milestones/milestone-10.md) (templates) on the Milestone 9 code. The milestone document is
the specification; this plan settles how, and the details the milestone leaves open. It was written while Milestone 4
was being finished, against the plans of Milestones [5](milestone-5.md) to [9](milestone-9.md); where their code ends
up different (Milestone 5's operation codes and side arrays, Milestone 7's stamping of adds and per-table latest
stamps, Milestone 8's hooks, rounds and one-at-a-time runs, Milestone 9's relationship metadata, links, remapping and
dead-target paths), the owning step adapts this plan to it and records the difference.

## Order of work

Milestone 10's branches start once Milestone 9 is complete on `ecs-design`, its review fixes included. The milestone
needs nothing from `ecs-processor` (templates copy values through the descriptors' `copyIn` and the tables' cells), so
there is no processor branch. Three branches off `ecs-design`, each a worktree under `.claude/worktrees/`, squashed and
merged back:

1. `m10-runtime` (step 1): the whole runtime with its unit tests. Nothing generated changes, so it passes
   `./mvnw clean verify` alone.
2. `m10-e2e` (step 3), after it: end-to-end tests and `ZeroAllocationTest`.
3. `m10-bench` (step 4), after it, in parallel with step 3: `TemplateBenchmark`, its allocation and equivalence tests,
   and the non-regression runs.
4. Step 5 (records) on `ecs-design`.

`./mvnw clean verify` passes on each branch before it merges, and on `ecs-design` after each merge.

### Plan check amendments

The [plan check](../reviews/milestone-10-plan-check.md) found no blocker; these points override the steps below:

- No relationship with a dead target is ever linked, whatever its policy; the destroy path skips it as it skips one
  stored unlinked under `NONE`.
- A spawn with no run (`from == to`) skips remapping and `copyAdded`; a unit test interleaves recipe spawns, bare
  spawns and `create()` runs in one buffer.
- Unit tests check coalesced spawn runs against one-at-a-time application (values, stamps, events, links) for a
  per-spawn relationship add, a run removing a template component, and a run overwriting the template's relationship;
  step 5 adds that requirement to the milestone.
- `close()` and Milestone 8's `drain()` both reset `spawnCount` and clear `spawns`.
- `Commands.spawn` runs the recording check before unwrapping the template, so a null template while not recording
  throws `IllegalStateException`, as the milestone's check order says.
- `Table.copyRow` is unchecked on the hot path; `build()` checks once that the row table and the target match.
- No public `Table.transitionCount()`: tests sum `addTarget`/`removeTarget` over the component ids.
- `m10-bench` starts after `m10-runtime` merges, in parallel with step 3. It has `accessor`/`accessorBaseline`,
  `field`/`fieldBaseline` and the `idiomaticBaseline` ratios. The extended `ZeroAllocationTest` covers
  `commands.spawn` and `world.spawn`, per-spawn values, tracked components, observers and a relationship component.

## Contract between the runtime and its users

No generated code is involved; steps 3 and 4 build against this public API and these engine-internal names, which
step 1 provides exactly.

```java
// be.imgn.ecs
public final class Template {                      // no public constructor; immutable
    public Builder derive();                       // ISE: during a tick, from an observer

    public interface Builder {                     // implemented by the engine only
        Builder with(Object component);            // NPE; IAE: not a component, several components, provisional
                                                   // handle in an @EntityRef member, relationship target not alive
        Builder tag(Class<?> tag);                 // NPE; IAE: not a component, not the component type itself,
                                                   // a data component (message points to with(world.newValue(...)))
        Template build();                          // ISE: during a tick, from an observer, while a cursor is open
    }
}

public interface World {                           // Milestones 1 to 9, plus:
    Template.Builder template();                   // ISE: during a tick, from an observer
    long spawn(Template template);                 // world.create()'s state checks in its order, then NPE, then
                                                   // IAE: another world's template, a relationship target dead
}

public final class Commands {                      // Milestones 2 and 5, plus:
    public long spawn(Template template);          // ISE: the buffer does not record (first), create()'s range and
                                                   // id limits; NPE; IAE: another world's template
}

// be.imgn.ecs.spi
public final class Table {                         // Milestones 1 to 9, plus, engine-only:
    public void copyRow(int row, Table from, int fromRow);
        // copies every column's cell from a row of a table of the same components (the same layout); IAE when the
        // components differ; IOOBE outside the rows; the entity cell and stamp cells are the caller's
    public int transitionCount();                  // cached add and remove targets, for the "no lookup" test
}
```

Engine-internal names the unit tests and benchmarks' equivalence tests reach (`be.imgn.ecs.internal`):
`TemplateState` (the template's world, row table, target table and relationship columns), `TemplateBuilder`
(implements `Template.Builder`), `Tables.forComponents(BitSet)` (the table of a component set, created and matched if
missing), and `ApiAccess.templates()` (the bridge, as for `Commands`, `Query` and `Cursor`).

## Step 1: runtime (`ecs`)

### Public API (`be.imgn.ecs`)

- `Template` and `Template.Builder` as in the contract. `Template` holds one `TemplateState`; its static initializer
  installs `ApiAccess.TemplateAccess` (`newTemplate(TemplateState)`, `state(Template)`), as `Commands` does.
  Documented: immutable, values shared shallowly, built between ticks (a host's `@Inject` constructor included),
  `derive()` independent of its base, no removal in a derived template, per-spawn values through the recipe pattern,
  a relationship's target fixed at build and checked per spawn.
- `World.template()` and `World.spawn(Template)`; `Commands.spawn(Template)`, documented with the rules of the
  milestone's scope: one row insertion, provisional handle resolved in buffer order, the run a spawn forms with the
  adds and removes that follow it, events and stamps, the relationship policies.

### Internal (`be.imgn.ecs.internal`)

- **`TemplateBuilder`** (one per `world.template()` or `derive()`): the world, a `boolean[] present` indexed by
  component id, and `@Nullable Table[] values`, one private table per data component (id 0, capacity 2, never
  registered, created on the component's first `with`).
  - `with(value)`: `requireNonNull`; the component resolved from the value's class as `world.add` resolves it
    (`NotAComponent`, `AmbiguousComponent`: `IllegalArgumentException` with `world.add`'s messages). A tag sets its
    bit. A data component's value is copied by its descriptor's `copyIn` into a new row of its table, after any
    previous one; the copied row's reference columns (Milestone 9's `ComponentType.referenceColumns`) are checked
    (bit 63 set: `IllegalArgumentException`), then, for a relationship, its target cell (provisional, `0L` or not
    alive: `IllegalArgumentException`). On failure the new row is removed (`swapRemove`), so the builder is
    unchanged; on success the previous row, if any, is replaced (`swapRemove(0)` moves the new row into row 0).
  - `tag(type)`: `requireNonNull`; `world.add(entity, Class)`'s resolution (exact component type); a component with
    columns throws `IllegalArgumentException("<C> is a data component: add it with with(value), for example
    with(world.newValue(<C>.class))")`.
  - `build()`: the checks (below); the ids of the present components in ascending order; the target table through
    `Tables.forComponents` (the private `find`, made package-private: created, registered and matched if missing; no
    transition cache is read or filled); a row table (id 0, capacity 1, never registered) of the same components,
    one row appended with entity `0L`, each data component's cells copied from the builder's table
    (`copyComponent`); the relationship components of the set and the target column of each in the row table. Returns
    a new `Template`; the builder stays usable, and each `build()` makes an independent template.
- **`TemplateState`**: the world, the row table, the cached target table, the relationship component ids, their target
  columns and policies (empty arrays when none). `derive()` makes a `TemplateBuilder` whose present flags and value
  tables are copied from the row table.
- **Template tables are never registered**: they are created with `new Table(...)`, not through `Tables`, so no
  listener (systems, queries, observers), Milestone 7's `track()`, `World.trim()`, Milestone 12's snapshots or
  Milestone 13's assertions ever see them. The target table is a registered table; `trim()` shrinks its arrays but
  never drops it, so the cached reference stays valid.
- **`Table.copyRow`**: compares the two tables' component masks (`IllegalArgumentException` when they differ), then
  copies each column's cell with Milestone 1's per-kind copy; `transitionCount()` sums the two transition maps' sizes.
- **Spawning one row** (`WorldImpl.spawnEntity(TemplateState state)`, shared by both paths): allocate the entity,
  append a row to the target table, `copyRow(row, state.row, 0)`, place the record; then Milestone 7's add stamping
  for every tracked component of the table (`added` and `changed`, a tag `added` only; latest stamps raised),
  Milestone 9's link for each relationship component, and Milestone 8's create hook followed by its add hook for each
  component of the table, each behind its one-branch observed test.
- **`world.spawn`**: `world.create()`'s state checks in its order (tick, observer guard, open cursor), then
  `requireNonNull(template)`, then `IllegalArgumentException` when the template's world is not this one, then each
  relationship target's generation compare (`IllegalArgumentException` naming the relationship and the target, before
  any change), then `spawnEntity` and the between-ticks round and passes (Milestone 8), as `world.create()` runs them.
- **`world.template()` and `derive()`**: `IllegalStateException` during a tick, then from an observer (Milestone 8's
  guard), each one read; `build()` adds the open-cursor check after them.
- **Recording a spawn** (`CommandBuffer.spawn(TemplateState)`, behind `Commands.spawn`): `checkRecording()` first,
  `requireNonNull`, `IllegalArgumentException` for another world's template, then `create()`'s sequence path (range
  and id limits, the `resolved` array grown), and `append(SPAWN, handle, spawnCount)` with the state stored in
  `spawns[spawnCount++]`, a side array grown by doubling and kept, its entries cleared in `close()` (as Milestone 5's
  `switches`).
- **Operation codes**: `SPAWN` takes a code below `ADD`, so Milestone 5's `>= ADD` run-member test excludes it:
  `CREATE 0, SPAWN 1, DESTROY 2, ACTIVATE 3, DEACTIVATE 4, ADD 5, REMOVE 6` in its 3 bits. `CREATE` and `SPAWN` start
  a creation run; the other non-run codes start none (Milestone 5's fix).
- **Applying a spawn run** (`spawnInto(i, from, to)`, beside `createInto`): the state is `spawns[slots[i]]`.
  - When every relationship target of the template is alive and the run holds neither an observed removal
    (Milestone 8's rule) nor a relationship add whose resolved target is dead (Milestone 9's): the table is the
    template's target when the run is empty, else `target(state.target, from, to)` (the memo
    keys on that source, so a recipe's repeated run skips its lookups after the first). The entity is created in it
    and resolved (`resolved[applied++]`); the row gets `copyRow` from the template when the table is the target, else
    `state.row.moveRow(0, table, row)` (the components both hold); Milestone 9's remapping of the run's reference
    cells, then `copyAdded`; then the stamping, links and create and add hooks of `spawnEntity` for the components of
    the final table. Overwrites of template components are not add events and stamp the same counter, so the result
    is that of applying the operations one by one.
  - Otherwise, one operation at a time: the spawn alone, by the dead-target policies below, then each operation of
    the run through Milestone 8's one-at-a-time path, skipped once the entity is dead.
- **Dead targets at a flush**, per relationship component of the template whose target's generation compare fails:
  `REMOVE` relationships are left out: the row goes straight into the table reached from the target table through
  `tables.withoutComponent` for each (cached in the target table the first time), with `moveRow` from the row table,
  and get neither stamp, link nor event; `NONE` relationships are stored unlinked; then the row is stamped, linked and
  hooked as above; if a `DESTROY_SOURCE` relationship's target is dead, the entity is then destroyed through the
  hooked destroy path (Milestone 9's worklist, Milestone 8's capture: `@OnRemove` per component, then `@OnDestroy`,
  with the template's values; the round drops the create and add events of a dead entity), and its resolved handle is
  the now dead one.

### Unit tests

The milestone's runtime unit tests in `ecs/src/test`, with hand-written descriptors (accessor and field shapes,
Milestone 9's hand-written relationship descriptors): the row table's contents (shared references, `0L` entity cell);
the target created at `build()`, cached, surviving `trim()`; template tables absent from matching for systems and
queries built before and after, and from a later query's tracking (stamp columns in the target, not the row table,
spawns stamped right); `transitionCount()` and the table count unchanged by spawns with live targets, and changed
once by the first `REMOVE` spawn with a dead target; `derive()`; last value wins; the empty template; every argument
check and state check of the milestone, a failed `with` leaving the builder unchanged; `copyRow`'s checks; the spawn
code's run boundaries (a spawn followed by adds and removes on its handle, by another spawn, by an activation); spawn
runs with and without a run, coalesced and one at a time; `spawns` cleared at close.

## Step 2: processor (`ecs-processor`)

Nothing: no annotation, check or generated shape changes.

## Step 3: end to end (`ecs-tests`)

Every end-to-end test of the milestone, in `be.imgn.ecs.tests.templates`, with the milestone's `Bow`, `Turret`,
`Hull`, `Enemies`, `Waves` and `Armory`, the tests' existing `Position`, `Velocity`, `Health`, `Enemy` and `Sprite`,
and `ChildOf` from the `ecs` jar. The hosts' systems use a group annotation of their own (`@Templating`) instead of
the examples' `@Update`, so the other end-to-end tests that tick `@Update` see no spawned entities. The relationship
cases cover each policy for both spawning paths; the observer cases use recording observers of this package. A test
builds templates in a host's `@Inject` constructor before engine build, with a `@Changed` system tracking one of their
components. `ZeroAllocationTest` extended with the milestone's workload, exactly 0 bytes.

## Step 4: benchmarks (`ecs-benchmarks`)

- **`TemplateBenchmark`** in `be.imgn.ecs.benchmarks.template`, single-shape in both shapes with a `@Param case`
  (`spawnCommands`, `spawnWorld`, `spawnVersusAdds`, `spawnObservedTracked`), with the milestone's workload,
  baselines and thresholds; `Sprite` in both shapes (a reference member) joins the benchmark components. Its
  allocation test in `src/test` (exactly 0 bytes per thread, every case) and an equivalence test against the
  baselines (the same entities and values after N ticks). The report tool learns the cases and the
  `spawnCommands` / `spawnVersusAdds` ratio (≥ 2 in each shape).
- **Non-regression** on the build before this milestone and after, same machine and settings: `IterationBenchmark`
  (Milestone 1's rule, after/before ≥ 0.95), and the gates of every benchmark on the paths this milestone touches
  (the command buffer's apply and `WorldImpl`'s structural calls) rerun against their baselines: `CommandsBenchmark`,
  `EmptyCommandsBenchmark`, `WorldChurnBenchmark`, `ObserverBenchmark`, `RelationshipBenchmark`'s
  `destroyAndRespawn` and `destroyWithRemove`, and `ChangeDetectionBenchmark`'s structural cases; their after/before
  ratios are reported.
- Results go to `docs/benchmarks/milestone-10.md`. A gate missed after one honest perf pass is set from the fair
  measurement and recorded in [benchmark-criteria](../decisions/benchmark-criteria.md).

## Step 5: records

- `docs/benchmarks/milestone-10.md`, `docs/PROGRESS.md`.
- [DECISIONS.md](../DECISIONS.md) lines and an amendment to [templates](../decisions/templates.md) for the decisions
  below it does not cover.
- The milestone's API sketch amended where the code differs (the contract's `Table` methods).

## Decisions taken by this plan

1. **No processor branch**: templates need nothing generated beyond Milestone 1's descriptors.
2. **A spawn and the run on its handle are applied together**, as a create and its run are: the per-spawn overwrite
   and a per-spawn relationship cost no row move, and the memo keyed on the target table skips a recipe's lookups.
3. **`SPAWN` is code 1, below `ADD`**, so Milestone 5's run-member test is unchanged; the codes after it shift by one
   within the 3 bits.
4. **The template rides in a side array indexed by the operation's slot**, cleared at close, as Milestone 5 stores
   activation targets.
5. **Template tables and builder tables are plain unregistered `Table`s** (id 0, as the buffers' and the overwrite
   scratch tables are), so every enumeration of the world skips them without a flag.
6. **The target is resolved through the component-set map**, never a transition: building reads and fills no
   transition cache, and a spawn with live targets reads none.
7. **A `REMOVE` spawn with a dead target is inserted straight into the table without the relationship**, reached
   through the cached transition from the target table: the outcome the milestone states without its row move (the
   milestone text is amended accordingly).
8. **`Table.copyRow`** copies a row between tables of the same components, the spawn's only per-column work.
9. **`with` checks the copied row**, not the user's value: a getter is read once, and a failure is undone by removing
   the row.
10. **End-to-end hosts live in `be.imgn.ecs.tests.templates`**, in a group of their own.

## Exit

- `./mvnw clean verify` passes from a local repository holding no `be.imgn.ecs` artifact.
- Every test the milestone lists passes.
- Every allocation test reads exactly 0 bytes.
- Every benchmark meets its threshold, and the non-regression ratios hold.
- An implementation review by a separate agent, its blockers and majors fixed.

## Runtime notes

Decisions taken while implementing step 1, beyond the plan:

- **State checks:** `world.template()`, `derive()` and `build()` check the observer guard first, then the tick, as
  `world.store` does; `build()` then checks the open cursors. `world.spawn` uses `world.create()`'s checks in their
  order (observer, tick, cursor), then `null`, another world's template, and each relationship target. `with` and
  `tag` check no state: they touch only the builder's private tables.
- **`Commands.spawn`:** the recording check, then `null`, then another world's template, then `create()`'s range and
  id limits, so a refused spawn records nothing.
- **Stamps of a spawn run:** every component the entity ends with is stamped as a fresh add (`added` and `changed` at
  the counter). Applied one by one, an overwrite of a template component would stamp `changed` again with the same
  counter, since a flush advances it once, so the result is the same.
- **One by one:** a spawn whose template has a dead relationship target, or whose run holds an observed removal or a
  relationship add with a dead target, is spawned alone by the policies (`WorldImpl.spawnAt`), then its run applies
  one operation at a time, skipped once the entity is dead.
- **`build()`** checks once that the row table and the target hold the same components, so `Table.copyRow` compares
  no layouts. There is no `Table.transitionCount()`; tests count the cached transitions through `addTarget` and
  `removeTarget`.
- **Test hooks:** `CommandBuffer.spawnState(int)` reads the side array; `WorldImpl.valueType`, `exactType` and
  `checkReferences` are package-private for the builder.
