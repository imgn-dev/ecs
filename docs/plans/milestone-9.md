# Plan: Milestone 9

Implements [Milestone 9](../milestones/milestone-9.md) (relationships) on the Milestone 8 code. The milestone document
is the specification; this plan settles how, and the details the milestone leaves open. It was written while
Milestone 4 was being finished, against the plans of Milestones [5](milestone-5.md) to [8](milestone-8.md); where
their code ends up different (the command buffer's operation codes and runs after Milestone 5, Milestone 7's
per-operation presence, stamping of adds and `$copyInChanged`, Milestone 8's capture hooks, rounds and one-at-a-time
runs), the owning step adapts this plan to it and records the difference.

## Order of work

Milestone 9's branches start once Milestone 8 is complete on `ecs-design`, its review fixes included. Four branches
off `ecs-design`, each a worktree under `.claude/worktrees/`, squashed and merged back:

1. `m9-processor` (step 2) and `m9-runtime` (step 1), started in parallel; `m9-processor` merges first. The processor
   builds against the contract below with the runtime types declared in its test stubs; on its branch the real `ecs`
   has no `@EntityRef` or `@Relation`, so nothing in `ecs`, `ecs-tests` or `ecs-benchmarks` changes what it
   generates, and it passes `./mvnw clean verify` alone. `ChildOf` lives in `ecs`'s main sources and is compiled by
   the reactor's `ecs-processor` (Milestone 4): only a processor that knows `@Relation` generates its
   `RelationStore` and its descriptor's relationship metadata, so `m9-runtime` adds `ChildOf` and its factory in
   `module-info` only after merging `ecs-design` (with `m9-processor`) into itself, before its final verify. Until
   then its unit tests use hand-written relationship descriptors and stores in `ecs`'s test sources.
2. `m9-e2e` (step 3), after both: end-to-end tests and `ZeroAllocationTest`.
3. `m9-bench` (step 4), after both, in parallel with step 3: `RelationshipBenchmark`, its allocation tests and the
   non-regression runs.
4. Step 5 (records) on `ecs-design`.

`./mvnw clean verify` passes on each branch before it merges, and on `ecs-design` after each merge.

### Plan check amendments

The [plan check](../reviews/milestone-9-plan-check.md) found no blocker; these points override the steps below:

- Flush remapping happens inside the run, after its operand resolves and is alive: in `createInto`, after
  `createEntity` and `resolved[applied++]`, before `copyAdded`; so a value naming the run's own new entity (a child
  of itself, an `Owner` owning itself) resolves, and a run Milestone 2 skips never resolves its value cells.
- Non-regression reruns every Milestone 1 and Milestone 2 gate with `ChildOf` registered and unused: `Iteration`,
  `Fragmentation`, `FieldKinds`, `EntityId`, `GroupOverhead`, `StoreAccess`, `EmptyCommands`, `Commands` and
  `WorldChurn`.
- Step 3 tests `ChildOf` from user code on the module path: an `ecs-tests` test compiles a small user module (with
  ecs-processor) against `ecs` on the module path and runs it in a `ModuleLayer`, using `Store<ChildOf>` and
  `RelationStore<ChildOf>`.
- The destruction worklist deduplicates at push (a per-index mark), so its size is bounded by the entity records'
  capacity and it never grows in steady state.
- `Relations` uses `0` as the unlinked value of `next` (zero-filled arrays read as unlinked) and a distinct end-of-list
  value.
- A destroy with no relationship ever linked skips the worklist entirely: one null check.
- Decision 2's sentence about dropping `StoreSupport.addRelation` and `checkReference(long)` is void; the milestone has
  neither.

## Contract between generated code and the runtime

Steps 1 and 2 run in parallel, so they share these signatures exactly. Everything else is the owning step's choice.

```java
// be.imgn.ecs
@Retention(CLASS) @Target({FIELD, METHOD}) public @interface EntityRef {}
@Retention(CLASS) @Target(TYPE) public @interface Relation {
    OnTargetDestroyed onTargetDestroyed() default OnTargetDestroyed.REMOVE;
}
public enum OnTargetDestroyed { REMOVE, DESTROY_SOURCE, NONE }

public abstract class RelationStore<C> extends Store<C> {
    protected RelationStore(StoreSupport support, int componentId, boolean readOnly, @Nullable Commands owner);
    public final long firstSource(long target);    // checkAccess(); support().firstSource(componentId(), target)
    public final long nextSource(long source);     // checkAccess(); support().nextSource(componentId(), source)
}

public interface World {                           // Milestones 1 to 8, plus:
    <C> RelationStore<C> relationStore(Class<C> relationship);
}

// be.imgn.ecs.spi
public abstract class ComponentDescriptor {        // Milestone 1, plus:
    protected ComponentDescriptor(Class<?> type, ColumnKind[] columns, boolean[] entityRefs, int relationTarget,
            @Nullable OnTargetDestroyed onTargetDestroyed);
        // NPE on null type, columns or entityRefs; IAE when entityRefs.length != columns.length, when relationTarget
        // is neither -1 nor a LONG column flagged in entityRefs, or when onTargetDestroyed is null exactly when
        // relationTarget is not -1 (or set when it is -1)
    public final boolean entityRef(int column);    // IOOBE outside the columns; false for the first constructor
    public final int relationTarget();             // -1 when not a relationship
    public final @Nullable OnTargetDestroyed onTargetDestroyed();
}

public abstract class StoreSupport {               // Milestones 2, 7 and 8, plus:
    public abstract void checkReference(Commands commands, long handle);   // IAE: provisional, outside the range
    public abstract long firstSource(int componentId, long target);
    public abstract long nextSource(int componentId, long source);
}
```

**Descriptor.** A component with at least one `@EntityRef` member uses the second constructor:
`super(Targets.class, new ColumnKind[] {ColumnKind.LONG, ColumnKind.FLOAT}, new boolean[] {true, false}, 0,
OnTargetDestroyed.REMOVE)`; others keep the first. The `LAYOUT` constant's line of an `@EntityRef` member ends with
` ref` (`F target LONG long ref`).

**`$C$$Impl` of a relationship** (target field `target`): `$store()` and Milestone 7's `$storeChanged()` write and
compare every member but the target field; `$copyIn` stays complete; a new `static void $copyInBack(Targets value,
Table table, int first, int row)` copies every member but the target; `$copyInChanged` compares and copies every
member but the target. Components that are not relationships get no `$copyInBack`.

**`$C$$Store`** of a relationship extends `RelationStore<C>`, constructor unchanged. For every component with
`@EntityRef` members, `add(Commands, long, C)` checks inside the copy's `try`, after `$copyIn(value, buffer, 0, row)`
and before `copied = true`, each reference cell of the buffer's row (`row = buffer.size() - 1`, column `k` the member's
column in layout order):

```java
long rK = buffer.longs(K)[row];
if (rK < 0L) {
    support().checkReference(commands, rK);
}
```

so a failing value is dropped by the existing `unrecord`. For a relationship, `add(Commands, long)` and `add(long)`
throw `IllegalArgumentException("A relationship is added with a value: " + C.class.getName())` after their null and
access checks, and `write` copies through `$copyInBack` (untracked) or `$copyInChanged` (tracked). Every other store
method is unchanged: `add(long, C)` keeps calling `support().addValue`, whose runtime path checks references and the
target.

**Parameters.** `RelationStore<C>` and `@Read RelationStore<C>` parameters of systems and observers are created like
`Store<C>` ones (`new $C$$Store(context.stores(), context.storeComponentId(info, "C"), readOnly, commandsN)`), and
count as stores for the buffer rule.

## Step 1: runtime (`ecs`)

### Public API (`be.imgn.ecs`)

- `EntityRef`, `Relation`, `OnTargetDestroyed`, `RelationStore` as in the contract, documented (the policies, the
  rules of adds, re-targeting, the target never written back, walks, the frozen index, the module path).
- `ChildOf` (added after the processor merges, see Order of work): `@Component @Relation(onTargetDestroyed =
  DESTROY_SOURCE) public class ChildOf { @EntityRef public long parent; }`, documented.
- `World.relationStore`: the checks of `world.store` (tick, observer guard, not a component) in the same order, then
  `IllegalArgumentException` for a component that is not a relationship, then `world.store`'s private helper and a
  checked downcast to `RelationStore<C>`.

### SPI (`be.imgn.ecs.spi`)

- `ComponentDescriptor`'s second constructor and accessors, `StoreSupport`'s three methods, as in the contract.

### Internal (`be.imgn.ecs.internal`)

- **Component metadata**: `ComponentType` gains `int[] referenceColumns` (relative columns flagged `entityRef`, `null`
  when none), `int relationTarget` and the policy; the registry gives a `boolean[] relation` indexed by component id,
  so a hook costs one array read.
- **`Relations`** (one per world): per relationship component id, `int[] heads` (first source's index + 1, 0 when
  empty), `int[] headGenerations`, `int[] next` and `int[] previous` per source index (index + 1; 0 at the ends; a
  sentinel `-1` in `next` when unlinked), allocated on the first link sized to the entity records' capacity and grown
  with them (`EntityRecords` notifies on growth); the worklist, a `long[]` FIFO of handles grown the same way. `link`,
  `unlink` and the walks are O(1). `unlink` reads the target from the source's row, and never edits a head whose
  stored generation differs from the target's.
- **Links on adds and removes.** A structural change that touches a relationship component (one `relation[id]` read
  per add or remove operation) reads, before it is applied, the entity's current target for each such relationship it
  holds, and after it is applied relinks from the entity's final state: unlinked if the relationship is gone; in place
  if the target is unchanged; otherwise unlinked from the old list and linked at the head of the new one. This covers
  Milestone 2's coalesced runs (`change`, `createInto`), the one-at-a-time path (`addFrom`, `removeComponent`), the
  overwrite in place, and the immediate `addValue`/`addDefault`/`remove`.
- **References between ticks.** `addValue` (immediate `Store.add`, `world.add`) checks the copied row's
  `referenceColumns` (bit 63 set: `IllegalArgumentException`) and, for a relationship, the target (provisional, `0L` or
  not alive: `IllegalArgumentException`) on the row the value was copied into (the target row before the move, or
  the one-row scratch table of an overwrite), inside the existing `copied` rollback, so the world is unchanged when it
  throws. `addDefault` and `world.add(entity, Class)` throw `IllegalArgumentException` for a relationship.
- **Remapping at the flush.** `CommandBuffer.apply`, before applying a run, rewrites in the buffer's value tables the
  reference cells of the run's adds whose bit 63 is set, through the existing `resolve` (Milestone 2's rule and its
  `IllegalStateException`). A run holding a relationship add whose resolved target is dead (`0L` included) is applied
  one operation at a time, and that add applies its policy: `REMOVE` drops it (and removes an existing relationship,
  through the same path as any removal, so Milestone 8 captures it), `DESTROY_SOURCE` destroys the source (the run's
  remaining operations on a dead entity are skipped, as Milestone 2 skips them), `NONE` stores the value unlinked
  (unlinking an existing link first).
- **`StoreSupportImpl.checkReference`**: Milestone 2's `checkOperand` range test for a provisional handle, with the
  milestone's message; `firstSource`/`nextSource` delegate to `Relations` after the provisional and liveness checks.
- **Target destruction.** `WorldImpl`'s destroy path (flush, `world.destroy`, `Store`-recorded destroys, policies)
  pushes the entity on the worklist and drains it FIFO: a popped entity that is no longer alive is skipped (destroyed
  once); otherwise, for each relationship component in id order whose arrays exist, its list under the entity is
  walked and each source unlinked and handled by the policy (`REMOVE` removes the component through the hooked removal
  path; `DESTROY_SOURCE` pushes the source; `NONE` only unlinks), then the entity's own row goes through the hooked
  destroy path (Milestone 8's capture, and its own links as a source are unlinked). One null check per relationship
  per destroy when no relationship was ever linked.
- **Observers.** Policy removals and destructions go through the internal paths that carry Milestone 8's capture
  hooks, so their events belong to the current round.
- **Registration.** After the processor merges: `ChildOf` in `ecs`'s main sources, its generated
  `$ChildOf$$Component` factory added to `module-info`'s `provides` list and to `ModuleDescriptorTest`; tests of `ecs`
  that count components or tables adjusted for the one extra registered component. POM: the Checkstyle property
  `checkstyle.visibility.ignoredAnnotations=be.imgn.ecs.EntityRef`. [processor-on-ecs](../decisions/processor-on-ecs.md)
  extended in step 5.

### Unit tests

The milestone's runtime unit tests in `ecs/src/test`, with hand-written descriptors and stores: link, unlink and
relink for heads, middles and tails; head generation checks after index recycling and with stale sources; arrays
allocated on first link and grown with the entity records; the worklist on a 100k-deep chain; the descriptor's second
constructor and its argument checks; the run hooks (coalesced, one at a time, overwrite in place); remapping and the
dead-target policies at a flush; `checkReference`'s range test; after the processor merges, an engine built on
the module path (`ecs`'s tests) registers `ChildOf` through its provided factory.

## Step 2: processor (`ecs-processor`)

- **Model.** `Member` gains `entityRef()`: `@EntityRef` on a field member, or on the getter of an accessor pair. The
  layout line gains ` ref`. `ComponentModel` gains the relationship metadata (`relationTarget`, the policy read
  through `AnnotationReader.enumConstant("onTargetDestroyed")`, the default when absent).
- **Checks**, each with its compile-error test, reported on the annotation or member: `@EntityRef` on a field that is
  not `long`, on a field or method that is not a component member, on a getter that is not `long`, on a setter;
  `@Relation` on a type that is not a `@Component` (a step over `@Relation`-annotated types), on an interface; a
  `@Relation` component with no `@EntityRef` member or with several; a `@Relation` whose `@EntityRef` member is an
  accessor; `RelationStore` raw, with a wildcard, or with a non-component argument; `RelationStore<C>` of a component
  that is not a relationship (read from source or from a class file); `Store<C>` and `RelationStore<C>` for one `C` in
  one system or observer.
- **Generation**: the descriptor's second constructor, the `$C$$Impl` additions, the stores and parameters as in the
  contract.
- **Tests**: the milestone's processor tests; generated sources for a field relationship, a relationship with an
  accessor data member, `Owner` (field reference) and `Holder` (accessor reference), each compiled under
  `-Xlint:all -Werror`; the stubs gain the contract's types.

## Step 3: end to end (`ecs-tests`)

Every end-to-end test of the milestone, in `be.imgn.ecs.tests.relations`, with the milestone's `Targets`, `Owner`,
`LastAttacker`, `Holder`, `Leader`, `Local`, `Global`, `Squads` and `Transforms`, and `ChildOf` from the `ecs` jar.
`ZeroAllocationTest` extended with the milestone's workload, exactly 0 bytes.

## Step 4: benchmarks (`ecs-benchmarks`)

- **`RelationshipBenchmark`**, single-shape in both shapes, with the milestone's six cases, sizes, baselines and
  thresholds, its allocation test in `src/test` (exactly 0 bytes per thread) and an equivalence test against the
  baselines. The report tool learns the cases.
- **Non-regression**: `IterationBenchmark` (Milestone 1's rule, after/before ≥ 0.95) and, reported,
  `CommandsBenchmark` and `WorldChurnBenchmark` (their own gates against their baselines still hold with `ChildOf`
  registered), on the build before this milestone and after, same machine and settings.
- Results go to `docs/benchmarks/milestone-9.md`.

## Step 5: records

- `docs/benchmarks/milestone-9.md`, `docs/PROGRESS.md`.
- [DECISIONS.md](../DECISIONS.md) lines and an amendment to [relationships](../decisions/relationships.md) for the
  decisions below it does not cover; [processor-on-ecs](../decisions/processor-on-ecs.md) extended with `ChildOf`.
- The milestone's API sketch amended where the code differs.

## Decisions taken by this plan

1. **References are checked on the buffer's row, after the copy**: one read and bit test per reference column, the
   same for field and accessor members, and a failing value is dropped by Milestone 2's `unrecord`; generated code
   never reads a user getter twice.
2. **Immediate adds check in the runtime**, from the descriptor's flags, inside the existing rollback: the milestone
   sketch's `StoreSupport.addRelation` and `checkReference(long)` are not needed, and generated `add(long, C)` stays
   as it is.
3. **Remapping rewrites the buffer's value cells before their run is applied**, so Milestone 2's coalesced copies stay
   as they are.
4. **Links follow the run's before and after state**, so one rule covers coalesced runs, one-at-a-time runs and
   overwrites.
5. **A run holding a relationship add with a dead target is applied one operation at a time**, so the policy acts at
   that add, as Milestone 8 does for observed removals.
6. **Destroying a target walks its lists first, then removes its row**; the worklist holds handles, and a popped
   entity no longer alive is skipped, which makes self-references and diamonds destroy each entity once.
7. **The `LAYOUT` flag is a trailing ` ref` token** on the member's line.
8. **`$copyInBack`** names the target-skipping copy of `Store.write`.
9. **`m9-processor` merges first**, and `m9-runtime` adds `ChildOf` once it has the processor.
10. **End-to-end types live in `be.imgn.ecs.tests.relations`.**

## Exit

- `./mvnw clean verify` passes from a local repository holding no `be.imgn.ecs` artifact.
- Every test the milestone lists passes; every processor check has its compile-error test.
- Every allocation test reads exactly 0 bytes.
- Every benchmark meets its threshold, and the non-regression ratios hold.
- An implementation review by a separate agent, its blockers and majors fixed.

## Processor notes for the runtime

What `m9-processor` generates; `m9-runtime` matches it exactly.

- **Types it names:** `be.imgn.ecs.EntityRef`, `Relation` (its `onTargetDestroyed()` read by constant name),
  `OnTargetDestroyed` (`REMOVE`, `DESTROY_SOURCE`, `NONE`), `RelationStore<C>` with the contract's protected
  four-argument constructor, `ComponentDescriptor`'s second constructor and `StoreSupport.checkReference(Commands,
  long)`. The stubs in `ecs-processor/src/test/resources/stubs` declare exactly these.
- **Layout:** members keep Milestone 1's layout order (per type, fields by name then accessor pairs by getter name). An
  `@EntityRef` member's line ends with ` ref`: `F target LONG long ref`, `A holder LONG long ref`.
- **Descriptor:** a component with an `@EntityRef` member calls
  `super(C.class, new ColumnKind[] {...}, new boolean[] {...}, target, OnTargetDestroyed.X)`, with `target` the
  target's layout index and `X` the policy for a relationship, and `-1, null` for a component that is not one
  (`Owner`, `Holder`). Every other component keeps `super(C.class, ColumnKind...)`. For `Targets`
  (`lockedFor`, then `target`): `new boolean[] {false, true}, 1, OnTargetDestroyed.REMOVE`.
- **`$C$$Impl` of a relationship:** `$store()`, `$storeChanged()` and `$copyInChanged` leave the target out; `$copyIn`,
  `$copyOut`, `$copyTo` and `$load()` keep it; `static void $copyInBack(C value, Table table, int first, int row)`
  copies every member but the target. Other components get no `$copyInBack`.
- **`$C$$Store`:** a relationship's extends `RelationStore<C>` (constructor unchanged), and every other component's
  extends `Store<C>`. `write` copies through `$copyInBack` on an untracked table and `$copyInChanged` on a tracked one.
  `add(Commands, long)` and `add(long)` of a relationship throw
  `IllegalArgumentException("A relationship is added with a value: " + C.class.getName())` after their null, writable,
  access and structural checks. `add(Commands, long, C)` of any component with `@EntityRef` members, inside the copy's
  `try`: `int row = buffer.size() - 1; $copyIn(value, buffer, 0, row);` then, per reference member `k` in layout order,
  `long rk = buffer.longs(k)[row]; if (rk < 0L) { support().checkReference(commands, rk); }`; a throw drops the value
  through `unrecord`. `add(long, C)` is unchanged and leaves the reference checks to `support().addValue`.
- **Parameters:** `RelationStore<C>` and `@Read RelationStore<C>` of systems and observers are created and held as
  `$C$$Store`, like `Store<C>`; `Store<C>` and `RelationStore<C>` for one `C` in one method are a compile error.
- **Not the processor's:** the Checkstyle hook property for `@EntityRef` fields in `ecs` (`ChildOf`), and `ChildOf`
  itself, which `m9-runtime` adds after merging this branch.

## Runtime notes

What `m9-runtime` built, where it settles or departs from the steps above.

- **Index.** `Relations` is created on the first link of any relationship (`WorldImpl.relations`, null until then, so a
  destroy in a world where none was linked costs one null check). A relationship's arrays are sized to
  `EntityRecords.capacity()` at its first link and regrown on a later link when the records grew, rather than through a
  growth notification. `next` holds `0` for unlinked, `Relations.END` (`-1`) for the last source, index + 1 otherwise.
- **Never linking a dead target** is one rule in `WorldImpl.relink`: an add whose target is dead stores the value
  unlinked, which is the `NONE` policy at a flush; `REMOVE` and `DESTROY_SOURCE` act in `CommandBuffer.oneByOne`
  before reaching the add.
- **Remapping** (`CommandBuffer.remap`) runs at the start of each run on a live operand; a creation run resolves every
  reference but those naming its own new entity before creating it, so an unresolvable handle throws before the run
  changes anything, then resolves those right after. It also reports whether the run touches a relationship and whether
  a relationship add's target is dead, which sends the run one operation at a time.
- **Coalesced runs** record each touched relationship's state before the move (held or not, target) and relink from
  the row after it (`collectRelations`, `relinkRun`); one-at-a-time and immediate paths relink inside `addValue`,
  `addFrom` and `removeComponent`.
- **Destruction** pushes the entity on the worklist and drains it: for each popped live entity, each relationship's
  list is taken whole and each source detached, then handled by the policy (`REMOVE` through `removeComponent`, so
  Milestone 8 captures it; `DESTROY_SOURCE` pushed); then the row is destroyed, unlinking it as a source. Indices are
  marked at push and unmarked when the drain ends, so the worklist is bounded by the records' capacity.
- **Value-less adds** of a relationship throw in `World.add(entity, Class)` and `StoreSupport.addDefault` too, besides
  the generated stores.
- **Tests** use hand-written relationships `Leash` (`REMOVE`), `Bond` (`DESTROY_SOURCE`), `Grudge` (`NONE`) over one
  `Link` shape, and `Ref`, a plain reference, in `ecs`'s test sources; `CommandBuffer.resolvedHandle(int)` exposes a
  flush's resolved handles to them.
