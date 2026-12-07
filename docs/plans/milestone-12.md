# Plan: Milestone 12

Implements [Milestone 12](../milestones/milestone-12.md) (serialization) on the Milestone 11 code. The milestone
document is the specification; this plan settles how, and the details the milestone leaves open. It was written while
Milestone 4's benchmarks were being finished, against the plans of Milestones [5](milestone-5.md) to
[11](milestone-11.md); where their code ends up different (Milestone 7's stamping of `World` calls and latest stamps,
Milestone 8's hooks, rounds, guard and between-ticks failure path, Milestone 9's `referenceColumns`, `Relations` and
dead-target paths, Milestone 10's `TemplateState`, `TemplateBuilder` and `Tables.forComponents`, Milestone 11's
capacity limits on `Table`), the owning step adapts this plan to it and records the difference.

## Order of work

Milestone 12's branches start once Milestone 11 is complete on `ecs-design`, its review fixes included. Four branches
off `ecs-design`, each a worktree under `.claude/worktrees/`, squashed and merged back in this order:

1. `m12-runtime` (step 1) and `m12-processor` (step 2), started in parallel; the runtime merges first.
   - `m12-runtime` passes `./mvnw clean verify` alone: the new `ComponentDescriptor` methods have defaults (not
     serialized, no column), so the descriptors the current processor generates compile unchanged and are simply not
     written; its unit tests use hand-written serialized descriptors in both shapes.
   - `m12-processor` builds its generation and checks against stubs (`src/test/resources/stubs`) of the contract's
     types. The overrides it generates name `SerializedField`, `FieldKind`, `SnapshotInput`, `Snapshots` and
     `Component.serialized`, which exist only once the runtime lands, so before its final verify it merges
     `ecs-design` into itself (as Milestone 7's processor did) and makes the reactor build pass.
2. `m12-e2e` (step 3), after both: the harness extension, end-to-end tests, and the unchanged `ZeroAllocationTest`.
3. `m12-bench` (step 4), after both, in parallel with step 3: `SnapshotBenchmark`, its allocation and equivalence
   tests, and the non-regression runs.
4. Step 5 (records) on `ecs-design`.

`./mvnw clean verify` passes on each branch before it merges, and on `ecs-design` after each merge.

### Plan check amendments

The [plan check](../reviews/milestone-12-plan-check.md) found no blocker; these points override the steps below:

- **Existing components that stop compiling:** step 2's reactor-passing merge sweeps every reactor component and
  processor fixture that the new serialization checks reject: `Inventory` in `ecs-tests` and `ecs-benchmarks`,
  `public Object thing` and generic `T value` fixtures, and any reference-member component Milestones 6–11 add. Each is
  marked `serialized = false` or `transient` as its intent dictates; this follows the new rule and weakens no test.
- **Load events:** create and add events (the set of loaded entities) are captured before the dead-target policies
  run, as Milestone 10's flush does, so a `REMOVE` source keeps its events and a `DESTROY_SOURCE` destroy follows them.
- **Rollback:**
  - The mark also restores `EntityRecords.alive`.
  - Every count and index read from the stream is bounds-checked, throwing `SnapshotFormatException`.
  - Any `Throwable` before the commit rolls back, then is rethrown.
- **Empty-world records:** after reading, every index below the high-water mark is placed, free or retired, and every
  handle in a table section matches its record's generation; otherwise `SnapshotFormatException`.
- **`SnapshotInput.readEnum(int column)`** takes the descriptor's column index (`SerializedField.column`, transient
  columns counted), and `component(...)`'s arrays are indexed the same way.
- **Remapping** covers only serialized `ENTITY_REF` columns.
- **Descriptor check:** at registration, the catalogue checks each descriptor's `serializedFields()` against its
  columns: index in range, ascending, kind matching `kind(column)`, and `ENTITY_REF` exactly where `entityRef(column)`
  is set.
- **End-to-end hosts:** those in `be.imgn.ecs.tests.snapshots` use only components of their own, and the throwing
  `@OnAdd` sits behind a switch. Moving `Textures` off `@Update` is recorded as a deviation.
- **Generated systems unchanged:** a generated-source test checks that a fixture's system sources are the same as
  before the milestone.
- **Step 5:** `serialization.md`'s "declaration order" becomes "layout order".

## Contract between generated code and the runtime

Steps 1 and 2 run in parallel, so they share these signatures exactly. Everything else is the owning step's choice.

```java
// be.imgn.ecs
public @interface Component {                       // Milestone 1, plus:
    boolean serialized() default true;
}

public interface World {                            // Milestones 1 to 11, plus:
    void writeSnapshot(DataOutput out) throws IOException;
    void readSnapshot(DataInput in) throws IOException;
    void writeTemplate(Template template, DataOutput out) throws IOException;
    Template readTemplate(DataInput in) throws IOException;
}

public final class SnapshotFormatException extends IOException {
    public SnapshotFormatException(String message);
}

// be.imgn.ecs.spi
public enum FieldKind { BOOLEAN, BYTE, SHORT, CHAR, INT, LONG, FLOAT, DOUBLE, STRING, ENUM, ENTITY_REF }

public record SerializedField(String name, FieldKind kind, int column, @Nullable String enumType) {
    // NPE on null name or kind; IAE when column < 0, or when enumType is null exactly when kind is ENUM
}

public abstract class ComponentDescriptor {         // Milestones 1 and 9, plus (overridden by generated code):
    public boolean serialized();                    // default false
    public List<SerializedField> serializedFields(); // default List.of(); layout order, built once
    public Enum<?>[] enumConstants(int column);     // default IAE "Not an enum column: " + column
    public void writeColumns(DataOutput out, Table table, int first, int from, int to) throws IOException;
    public void readColumns(SnapshotInput in, Table table, int first, int from, int to) throws IOException;
                                                    // both: default UnsupportedOperationException naming the type
}

public final class SnapshotInput {                  // created by the engine, one per world, reused by every load
    public SnapshotInput();                         // engine-only
    public DataInput data();                        // the stream of the load in progress
    public @Nullable String readString() throws IOException;
        // int count (-1: null), then the UTF-16 code units, read into a scratch char[] grown by doubling and kept;
        // SnapshotFormatException for a count below -1
    public @Nullable Enum<?> readEnum(int column) throws IOException;
        // int index (-1: null) into the catalogue's constant names of that column (layout order) of the component
        // being read; SnapshotFormatException naming the component, the column and the constant when the index is
        // outside the catalogue's names or the constant no longer exists
    // engine-only: begin(DataInput), component(String name, Enum<?> @Nullable [] @Nullable [] constants,
    //              String @Nullable [] @Nullable [] names), end(), trim()
}

public final class Snapshots {
    public static void writeString(DataOutput out, @Nullable String value) throws IOException;
        // writeInt(-1), or writeInt(length) then writeChars(value)
    public static void writeEnum(DataOutput out, @Nullable Enum<?> value) throws IOException;
        // writeInt(-1), or writeInt(ordinal())
}

public final class Table {                          // Milestones 1 to 11, plus, engine-only:
    public void ensureCapacity(int capacity);       // grows every column (stamps included) to at least capacity
    public void truncate(int size);                 // drops the rows from size on, clearing their entity and
                                                    // reference cells; IAE when size is outside [0, size()]
}
```

**Generated descriptor overrides**, only for a component that is serialized (`serialized()` and the catalogue for
every serialized component, tags included; the codec methods only when it has a serialized column; nothing for a
`serialized = false` component, which keeps the defaults). For

```java
@Component
public class Sprite {
    public String atlas;
    public Facing facing;             // an enum
    public float scale;
    public transient Texture texture; // column 3, not serialized
    @EntityRef public long owner;
}
```

the processor generates, in `$Sprite$$Component`:

```java
private static final List<SerializedField> SERIALIZED = List.of(
        new SerializedField("atlas", FieldKind.STRING, 0, null),
        new SerializedField("facing", FieldKind.ENUM, 1, "example.Facing"),
        new SerializedField("scale", FieldKind.FLOAT, 2, null),
        new SerializedField("owner", FieldKind.ENTITY_REF, 4, null));

@Override public boolean serialized() { return true; }
@Override public List<SerializedField> serializedFields() { return SERIALIZED; }

@Override
public Enum<?>[] enumConstants(int column) {
    return switch (column) {
        case 1 -> Facing.values();
        default -> throw new IllegalArgumentException("Not an enum column: " + column);
    };
}

@Override
public void writeColumns(DataOutput out, Table table, int first, int from, int to) throws IOException {
    String[] c0 = (String[]) table.references(first);
    for (int row = from; row < to; row++) { Snapshots.writeString(out, c0[row]); }
    Facing[] c1 = (Facing[]) table.references(first + 1);
    for (int row = from; row < to; row++) { Snapshots.writeEnum(out, c1[row]); }
    float[] c2 = table.floats(first + 2);
    for (int row = from; row < to; row++) { out.writeFloat(c2[row]); }
    long[] c4 = table.longs(first + 4);
    for (int row = from; row < to; row++) { out.writeLong(c4[row]); }
}

@Override
public void readColumns(SnapshotInput in, Table table, int first, int from, int to) throws IOException {
    DataInput data = in.data();
    String[] c0 = (String[]) table.references(first);
    for (int row = from; row < to; row++) { c0[row] = in.readString(); }
    Facing[] c1 = (Facing[]) table.references(first + 1);
    for (int row = from; row < to; row++) { c1[row] = (Facing) in.readEnum(1); }
    float[] c2 = table.floats(first + 2);
    for (int row = from; row < to; row++) { c2[row] = data.readFloat(); }
    long[] c4 = table.longs(first + 4);
    for (int row = from; row < to; row++) { c4[row] = data.readLong(); }
}
```

A column's typed array is the one Milestone 1's `newReferenceColumn` created (`String[]`, `Facing[]`), so the casts
are checked casts without warnings. An accessor pair is a column like a field, named after its accessors; an
`@EntityRef` getter gives `ENTITY_REF`. The `LAYOUT` constant, `$C$$Impl`, `$C$$Store` and every generated system are
unchanged.

## Step 1: runtime (`ecs`)

### Public API (`be.imgn.ecs`)

- `Component.serialized()`, documented with the member rules (primitives, `String`, enums, `@EntityRef long`;
  `transient` fields left out; accessor pairs always serialized).
- `World.writeSnapshot`, `readSnapshot`, `writeTemplate`, `readTemplate` and `SnapshotFormatException`, documented
  with the milestone's format, load semantics, state rules and the empty-world caveat (handles and templates from
  before the load). The package documentation gains a "Snapshots" section.

### Internal (`be.imgn.ecs.internal`)

- **State checks** of `writeSnapshot`, `readSnapshot` and `readTemplate`: `world.create()`'s order (tick, Milestone
  8's observer guard, open cursor), each `IllegalStateException`; then `requireNonNull` of the stream. `writeTemplate`:
  `requireNonNull`s, then `IllegalArgumentException` for another world's template; no state check.
- **`Catalogue`** (one per world, built on the first write, cached): the serialized components in component id order
  (`serialized()` true), each with its `serializedFields()` and, per enum column, its `enumConstants(column)` array
  (held, so later writes call no `values()`); a component id → catalogue index `int[]`.
- **`SnapshotWriter`**: header; catalogue (`Snapshots.writeString` for names); the record section from
  `EntityRecords` (high-water mark, the generation of every index below it, the free stack in order, the retired
  indices); the table count (a first pass over the world's registered tables counting the non-empty ones, template
  and side tables never being registered); per non-empty table its serialized components' catalogue indices in
  ascending order, its row count, its handle column and, per serialized data component, `writeColumns(out, table,
  table.column(id), 0, size)`; then the link order (the milestone's format item 5), each list walked from its head
  through `next`, then written back through `previous`. Nothing is allocated per call once the catalogue exists.
- **`SnapshotReader`** (one per world; its arrays grown by doubling and kept):
  - Header (magic, format number) and catalogue, then **matching**, all before any change: each catalogue component
    by binary name (`ComponentRegistry`'s name map) to skip (unknown, or now `serialized = false`), same layout, or an
    evolved plan (per snapshot column: target column and conversion, or skip; per target column absent from the
    snapshot: default). Type errors and an enum type renamed are `SnapshotFormatException`s here. Enum remaps: per
    enum column, the world's constant for each snapshot name (`null` where gone), installed into `SnapshotInput`
    per component.
  - **Records**: into the spare `EntityRecords` arrays when the world has no live entity, otherwise read and
    discarded.
  - **Tables**: per snapshot table, the world table of its remaining components (`Tables.forComponents`, Milestone
    10), its size before the call recorded once (touched list), `ensureCapacity` once, the handle column read row by
    row (empty world: append the saved handle and place it in the spare records; non-empty: issue a new handle, append
    it, fill the remap entry), then per catalogue component: skipped components' columns read and discarded (a string
    by its count); `transient` and absent columns filled with defaults; `readColumns` on the same layout, the per-kind
    readers (one switch per column) on an evolved one. Tracked components' stamp cells of the rows get the stamp
    Milestone 7 gives a `world.add` between ticks.
  - **Defaults**: the world's default instance of the component (`ComponentType.defaultInstance`, a detached
    `$C$$Impl`) is copied into the first loaded row with `descriptor.copyIn`, then each column to fill is spread over
    the other rows from that cell (`Arrays.fill` per kind); no per-row call.
  - **Remapping** (non-empty world), after the last table: one pass over the touched tables' loaded rows, per
    component with Milestone 9's `referenceColumns`: a reference whose index has a remap entry holding exactly that
    snapshot handle becomes the new handle, any other becomes `0L`. Then the remap entries are cleared up to the
    highest index filled. An empty world keeps references as written.
  - **Commit**: the spare and live records swapped (empty world); the latest stamps raised; each loaded source of a
    relationship component linked when its target is alive (Milestone 9's `Relations`), otherwise its policy applied
    in the load's round, with the events of a spawn with a dead target (Milestone 10). Then, behind Milestone 8's
    one-branch observed tests, a create event per loaded entity and an add event per component, recorded by walking
    the loaded rows, and the round and passes of a between-ticks `World` call. Before engine build there is no
    `Observers`, so nothing fires.
  - **Failure** before the commit: every touched table truncated to its recorded size; `EntityRecords` restores its
    free count and high-water mark from a mark taken at the start (the popped free-stack entries are still in place,
    and the records of the issued indices are set back to free); spare records left unswapped; remap entries cleared;
    no stamp raised, no event recorded; the exception propagates.
- **Templates**: `writeTemplate` writes the `ECST` header, the catalogue of the template's serialized components and
  one table section with no handle column (`writeColumns` on the template's row table, row 0). `readTemplate` reads
  and matches the same way into an unregistered one-row table of the remaining components (defaults filled as
  above), checks each relationship target column (`0L` or not alive: `IllegalArgumentException`, before any template
  exists) and any reference with bit 63 set (`SnapshotFormatException`), then builds the template through Milestone
  10's `build()` path from that row (the target through `Tables.forComponents`).
- **`EntityRecords`** gains the spare array set (`swapWithSpare`, `trimSpare`), `place` into the spare set, and
  `mark()`/`rollback(mark)`. **`Table.ensureCapacity`/`truncate`** respect Milestone 11's capacity limits (a grown
  array keeps its reserve).
- **`World.trim()`** also releases the spare records, the remap arrays and `SnapshotInput`'s scratch (capacities back
  to zero).

### Unit tests

The milestone's runtime unit tests in `ecs/src/test`, with hand-written serialized descriptors in both shapes (field
members and accessor members over the same columns write the same bytes): header and format checks; catalogue
matching (every case listed); every widening pair of JLS §5.1.2 and each rejection; string encoding; the remap array;
rollback after a truncated stream at every section boundary and inside a table, into an empty and a non-empty world,
with the world compared field by field to a copy (records, free stack, retired indices, tables, relation lists,
counter, latest stamps); defaults spread from the default instance; `Table.ensureCapacity`/`truncate`;
`SnapshotInput`'s errors; `World.trim()` releasing everything; a write allocating nothing once the catalogue exists.

## Step 2: processor (`ecs-processor`)

- **Model**: `ComponentModeler` reads `serialized` (`AnnotationReader.value`, default `true`); `FieldMember` gains
  `transientField`; each member gets a serialization kind: the primitive's, `STRING` for `java.lang.String`, `ENUM`
  with the binary name for an enum type, `ENTITY_REF` for an `@EntityRef long` (field or getter), none otherwise.
- **Checks**, only for a serialized component, each on the member: a non-`transient` field of no kind (`"<C>.<f>:
  field of type <T> cannot be serialized; mark it transient or the component @Component(serialized = false)"`); an
  accessor pair of no kind (`"<C>.<p>: accessor pair of type <T> cannot be serialized; make the component
  @Component(serialized = false), or keep the value in a transient field of a class component"`); a `transient`
  relationship target (`"<C>.<f>: the target of a relationship is serialized: remove transient"`). Parameterized
  types (`List<String>`) are reference types of no kind like any other.
- **Generation**: the overrides of the contract in `DescriptorGenerator`.
- **Tests**: every processor test of the milestone (errors on the member, no error for the `transient`,
  `serialized = false` and tag cases), generated-source tests for field, accessor and mixed components and for every
  kind, and the generated descriptors compiling without warnings under `-Xlint:all -Werror`. Stubs of the contract's
  types join `src/test/resources/stubs`.

## Step 3: end to end (`ecs-tests`)

- **Harness**: `IsolatedFixture` gains the milestone's isolated mode: a child `URLClassLoader` loading the fixture's
  own packages child-first and answering `getResources` for the inject factory service with its own entries plus the
  `ecs` runtime's only; one injector per loader with that loader as the context class loader, restored afterwards;
  a scenario class implementing a JDK functional interface instantiated by name. Milestone 13 reuses it.
- **Tests**, in `be.imgn.ecs.tests.snapshots` with components of their own (field, accessor and mixed, every kind),
  the milestone's `SpriteTexture`, `PhysicsHandle` and `Textures`, and `ChildOf` from the `ecs` jar; second worlds from
  a second injector; every end-to-end test of the milestone, the evolution tests through the harness (v1, v2 and an
  incompatible v3 of `Health`, compiled separately), the relationship cases through the harness, the observer and
  state cases, and "Allocation into a trimmed world" (1M entities, `ThreadMXBean`). The systems use a group of their
  own (`@Snapshotting`), so the other end-to-end tests that tick `@Update` see no loaded entities.
- `ZeroAllocationTest` unchanged, still exactly 0 bytes.

## Step 4: benchmarks (`ecs-benchmarks`)

- **`SnapshotBenchmark`** in `be.imgn.ecs.benchmarks.snapshot`: `@Param shape` (`accessor`, `field`, the
  benchmarks' existing `Position`, `Velocity`, `Health` and `Enemy` in each shape) and `@Param size` (10k, 100k,
  1M); the milestone's eight methods, workload, setup and thresholds; `readEvolved`'s bytes from the hand-written
  writer with an earlier `Health` layout. A `Sprite`-like component with a 16-character `String` joins the benchmark
  components for `writeStrings`/`readStrings`.
- **Tests** in `src/test`: an equivalence test (the library's bytes equal `writeBaseline`'s, and a load equals
  `readBaseline`'s arrays); allocation tests, exact per thread, one operation at 1M minus one at 10k: `write`,
  `readEmpty` and `readNonEmpty` < 1 KiB in each shape, `readStrings` ≤ 1.05 × the strings' size.
- **Time**: gated cells with Milestone 1's forks and iterations; `writeStrings`, `readStrings` and the idiomatic
  ratios with one fork; no JMH allocation profiling. About 1.5 hours for the benchmark, about 1 hour for the
  non-regression runs.
- **Non-regression** on the build before this milestone and after, same machine and settings: `IterationBenchmark`
  (Milestone 1's rule, after/before ≥ 0.95); `WorldChurnBenchmark` and `CommandsBenchmark` (`EntityRecords` and
  `Table` change) rerun against their gates, after/before reported.
- Results go to `docs/benchmarks/milestone-12.md`. A gate missed after one honest perf pass is set from the fair
  measurement and recorded in [benchmark-criteria](../decisions/benchmark-criteria.md).

## Step 5: records

- `docs/benchmarks/milestone-12.md`, `docs/PROGRESS.md`.
- [DECISIONS.md](../DECISIONS.md) lines and an amendment to [serialization](../decisions/serialization.md) for the
  decisions below it does not cover.
- The milestone's API sketch amended where the code differs.

## Decisions taken by this plan

1. **The new descriptor methods have defaults** (not serialized, no column): each branch passes alone, and the
   hand-written descriptors of the tests stay as they are.
2. **No generated `fillDefaults`**: the runtime fills defaults from the world's default instance, one `copyIn` and a
   per-column spread, the same values the milestone states (a detached `$C$$Impl`).
3. **`SnapshotInput` replaces the sketch's `DataInput` and `EnumRemap` parameters**: it carries the stream, the
   string scratch and the enum remap of the component being read; `Snapshots` holds the two writing helpers, so
   generated code stays one line per column.
4. **`String` and enum columns are read and written through their typed arrays**, checked casts of the arrays
   Milestone 1 creates.
5. **The writer's catalogue is built once per world** with the enum constant arrays, so `write` allocates nothing
   per call.
6. **Events are recorded after the commit** by walking the loaded rows, so a failed load has no pending event to
   discard.
7. **A non-empty world's rollback restores two counters**: popped free-stack entries are still in place, and no
   generation changes.
8. **A `transient` relationship target is an error only in a serialized component**; under
   `serialized = false` the relationship is dropped on load anyway.
9. **Empty tables are not written**; the table count comes from a first pass over the registered tables.
10. **The benchmark runs in both shapes**: the codec reads columns, so both write the same bytes, and each gate holds
    in each.
11. **The JDK's `DataOutput`/`DataInput`**, the vision's API; gaia-core's `ByteReader`/`ByteWriter` remain the
    optional later switch the milestone lists as a non-goal.
12. **End-to-end hosts live in `be.imgn.ecs.tests.snapshots`**, in a group of their own.

## Exit

- `./mvnw clean verify` passes from a local repository holding no `be.imgn.ecs` artifact.
- Every test the milestone lists passes.
- Every allocation test meets its bound; `ZeroAllocationTest` reads exactly 0 bytes.
- Every benchmark meets its threshold, and the non-regression ratios hold.
- An implementation review by a separate agent, its blockers and majors fixed.

## Runtime notes for the processor

Written by step 1 (`m12-runtime`); the processor's generated descriptors follow them exactly.

- **Contract kept as planned**: `Component.serialized()`, `FieldKind`, `SerializedField`, `SnapshotInput` (`data()`,
  `readString()`, `readEnum(int column)` with the descriptor's column index, `transient` columns counted),
  `Snapshots.writeString`/`writeEnum`, and the five `ComponentDescriptor` methods with their defaults (not
  serialized, no column, `enumConstants` IAE, codecs `UnsupportedOperationException`). The overrides are generated
  exactly as the contract's `$Sprite$$Component` shows.
- **The world checks each serialized descriptor when it is built** (`Catalogue`): `serializedFields()` in strictly
  ascending column order, each column in range, `kind().columnKind()` equal to `kind(column)`, `ENTITY_REF` exactly
  on the columns `entityRef(column)` flags, and for an enum column `enumType()` equal to the binary name
  (`Class.getName()`, so `a.B$C` for a nested enum) of the component type of the array `enumConstants(column)`
  returns. A mismatch fails the world with `IllegalArgumentException` naming the component.
- **Codecs are called only with rows to read or write**, and never for a component whose `serializedFields()` is
  empty (a tag, or a component whose columns are all `transient`): such a component needs only `serialized()` and
  `serializedFields()`.
- **`readColumns` is called only on the same layout** (names, kinds and enum types equal, in order), after the
  runtime filled the `transient` columns with defaults; it writes every serialized column of the rows.
- **`Snapshots.writeEnum` writes the constant's position in declaration order** (looked up once per enum class,
  without `Enum.ordinal()`, which Error Prone flags); `readEnum` maps it back by name. Generated code calls both as the
  contract shows.
- **Format details** fixed by the runtime: the kind byte of a column is its position in `SnapshotWriter.CODES`
  (`BOOLEAN` 0 … `ENTITY_REF` 10); a template is the `ECST` header, its catalogue, a table count of 1, then its
  component positions and columns without row count or handles.

### Decisions taken by step 1

1. **Spare records are reserved at once** up to 2^24 indices from the snapshot's high-water mark (exact capacity, so
   a load into a trimmed world allocates its records once), and grow by doubling past that, so a corrupt high-water
   mark fails at the end of the stream rather than with a huge allocation.
2. **A relationship that its `REMOVE` policy drops after a load** moves its entity to the table without it through
   `WorldImpl.dropComponent`, with no removal event and no add event for it, as a spawn with a dead target leaves it
   out (Milestone 10).
3. **The snapshot state checks build their messages only when they throw**, so `writeSnapshot` allocates nothing.
4. **Per-kind readers for evolved layouts** live in `SnapshotColumns`, one switch per column; a widening conversion
   reads through a switch on the source kind per row.
