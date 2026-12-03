# Milestone 12: Serialization

## Affected by component-shapes

[component-shapes](../decisions/component-shapes.md) changes the passages below; this milestone is
revised before its own plan. Line numbers refer to this file.

- Lines 26–29: the codec "per serialized field, in declaration order" → per serialized column (field or accessor
  pair) in layout order.
- Lines 30–32, 56–58: serialized-type checks apply to accessor types too; `transient` exists only for fields:
  accessor columns are always serialized, so a value to leave out is a `transient` field.
- Lines 100–114, 131–133: `SerializedField`/catalogue entries per field → per column, an accessor column named
  after its accessor, in layout order; `fillDefaults` "from one new C()" → from a detached `$C$$Impl`.
- Lines 155–159, 306: defaults from `new C()`/"the no-argument constructor's values" → those of a new detached
  `$C$$Impl` (what the chosen constructor produces, zeros for an interface).
- Lines 160–163, 186–187: type rules and `@EntityRef long` cover accessor columns (`@EntityRef` on the getter);
  a relation target is always a field.
- Lines 217–242, 311: `public final class` components → non-final.
- Lines 363–372, 397–400: processor and round-trip tests need accessor and mixed components (naming, order,
  always serialized).
- Lines 442–443, 462: `-prof gc` and `gc.alloc.rate.norm` → exact per-thread allocation counts; "no flyweight
  loop" wording.

## Scope

- **Generated binary codec per component**: one read or write per serialized field, in declaration order, column by
  column, as instance methods of the component descriptor that fetch the table's columns once and loop over the rows:
  one virtual call per component per table, none per row (vision §7.14, §4.1 "Component descriptor";
  [serialization](../decisions/serialization.md)).
- **Serialized-field checks**: a serialized component's fields are primitives, `String`, enums or `@EntityRef long`;
  any other reference field must be `transient`, or the component `@Component(serialized = false)`, else a compile
  error (vision §7.14 "Field types", §3.2).
- **World snapshots**: written and read between ticks through `java.io.DataOutput`/`DataInput`: the component
  catalogue (stable names, field names and types), the entities with their generations, and the tables column by
  column (vision §7.14, "I/O").
- **Evolution on load**: fields matched by name; a field missing from the snapshot gets the component's default, a
  field missing from the class is skipped, a changed type is an error unless it is a widening primitive conversion
  (vision §7.14 "Evolution").
- **Entity references**: restored as written into an empty world; remapped through the loaded entities into a
  non-empty world (vision §7.14 "Entities", §6 "Entity records").
- **Template serialization**: a `Template` written and read like a one-table snapshot (vision §7.12, §7.14).

## Non-goals

- Text formats (JSON and others): can be built on the catalogue later ([serialization](../decisions/serialization.md)).
- User codecs for other reference types (vision §7.14).
- Engine state: provided values (vision §7.19 "Scope"), activation flags, interval accumulators and change stamps are
  not part of snapshots.
- Remapping entity handles held outside components (in services): such handles belong in `@EntityRef` fields.
- gaia's byte readers and writers (released in gaia 0.2.0; an optional later switch, vision §9).
- Several engines verified and documented, `EngineConfig` filters, `ecs-testing`: Milestone 13. Tests here that need a
  second world create a second injector (one engine each), which needs nothing from Milestone 13.

## Modules

- **`ecs-processor`**: the `serialized` element of `@Component`; the field checks; per descriptor, the catalogue
  (serialized field names, field kinds, enum binary names), the codec methods and `fillDefaults`; a `transient` field
  stays a column but is left out of the catalogue and the codec.
- **`ecs`**: `@Component.serialized`; `World.writeSnapshot`, `readSnapshot`, `writeTemplate`, `readTemplate`;
  `SnapshotFormatException`; the SPI additions below; internal snapshot writer and reader, catalogue matching, per-kind
  column readers for evolved layouts, the world-owned spare entity records and remap array, handle remapping, rollback
  of a failed load; `World.trim()` also releases the spare records, the remap array and the string scratch buffer.
- **`ecs-tests`**: round-trip, evolution, remapping, relationship, observer, change-detection and failure tests; the
  isolated-compilation harness (below), which Milestone 13 reuses.
- **`ecs-benchmarks`**: `SnapshotBenchmark` with hand-written baselines.
- POMs: no new dependency.

## API sketch

```java
package be.imgn.ecs;

public @interface Component {
    boolean serialized() default true;        // false: never written; entities lose it on load
}

public interface World {
    // Between ticks only: IllegalStateException during a tick, while a cursor is open, or from an observer.
    void writeSnapshot(DataOutput out) throws IOException;
    void readSnapshot(DataInput in) throws IOException;     // adds the snapshot's entities to this world
    Template readTemplate(DataInput in) throws IOException; // the rules of world.template() plus build()
    // A pure read of an immutable template: allowed at any time, during a tick, under a cursor, from an observer.
    void writeTemplate(Template template, DataOutput out) throws IOException;   // IAE: another world's template
}

public final class SnapshotFormatException extends IOException { ... }  // bad header, type change, unknown constant
```

`writeSnapshot` only reads the world, which Milestone 3 allows under an open cursor, yet it throws there too: the
records of a pending `world.commands()` are applied when the last cursor closes, so a snapshot taken under a cursor
would capture a state the loop code is in the middle of changing. Writing after the cursors close keeps every
snapshot a state between two complete sets of changes. `readTemplate` builds a template, which may create and match a
table, so it follows Milestone 10's rules for `world.template()` and `build()`: it throws during a tick, from an
observer and while a cursor opened between ticks is open. `writeTemplate` reads only the immutable template and the
descriptors, so none of these states affects it.

SPI additions (`be.imgn.ecs.spi`), implemented by the generated `$Position$$Component`:

```java
public enum FieldKind { BOOLEAN, BYTE, SHORT, CHAR, INT, LONG, FLOAT, DOUBLE, STRING, ENUM, ENTITY_REF }

public record SerializedField(String name, FieldKind kind, int column, @Nullable String enumType) {}
                                              // column: index among the component's columns (transient ones count)

public abstract class ComponentDescriptor {  // Milestone 1's abstract class, plus:
    public abstract boolean serialized();
    public abstract List<SerializedField> serializedFields();   // declaration order; built once, at construction
    public abstract Enum<?>[] enumConstants(int column);        // E.values() of an enum column; setup only
    // first: the component's first column in the table; rows [from, to)
    public abstract void writeColumns(DataOutput out, Table table, int first, int from, int to) throws IOException;
    public abstract void readColumns(DataInput in, Table table, int first, int from, int to, EnumRemap enums)
            throws IOException;                                 // same layout only; also fills transient columns
    // every column of rows [from, to), transient ones included, from one new C() per call (evolved layouts)
    public abstract void fillDefaults(Table table, int first, int from, int to);
}

public final class EnumRemap {               // per load and component, from enumConstants and the catalogue
    public @Nullable Enum<?> constant(int column, int index) throws SnapshotFormatException;   // -1: null
}
```

Generated code casts `constant`'s result to the field's enum type, which it always has. Evolved layouts are read by
the runtime's per-kind column readers into `table.floats(column)` and the other typed columns; an enum column is
filled from `enumConstants`, so no reflection is needed.

### Format

Big-endian, as `DataOutput` writes it:

1. Header: the `int` magic `0x45435357` (`ECSW`, `ECST` for a template) and an `int` format number, 1.
2. Catalogue: component count; per component its binary name and field count; per field its name and kind
   (`boolean` … `double`, `String`, enum, entity reference) and, for an enum, its binary name and constant names in
   ordinal order. A tag is a component with no field. `serialized = false` components are absent.
3. Entity records (snapshots only): the index high-water mark, the generation of every index, the free-index stack in
   order, and the retired indices, so that loading into an empty world reproduces later handles too.
4. Tables: table count; per non-empty table its catalogue component indices, row count, the `long` handle column, then
   each data component's serialized columns in catalogue order, each column contiguous. The root table (entities with
   no component) is written; template tables are not, being outside the world's table list (Milestone 10): snapshots
   enumerate templates separately (`writeTemplate`). A table's components are its serialized ones, so two world
   tables differing only by `serialized = false` components are written as two tables with the same component list.

Strings, including names, are written as an `int` UTF-16 code-unit count (`-1` for `null`) followed by the code units
(`writeChars`): every Java string round-trips, unpaired surrogates included, writing allocates nothing, and no 64 KiB
limit applies; ASCII text takes twice the bytes of UTF-8, the accepted price. An enum value is written as an `int`
index into its field's catalogue constant names (`-1` for `null`), so it is still matched by name, and rows decode no
string. Entity references are `long`s.

### Load semantics

- **Matching**: catalogue components are matched by binary name. A component unknown to this world, or now
  `serialized = false`, is skipped with its columns. When a component's snapshot fields equal its descriptor's
  serialized fields (names, kinds, enum types, order), `readColumns` reads it; otherwise per-field column readers (one
  switch per column, never per row) read, widen, skip or fill defaults. Every type error is found from the catalogue,
  before any change.
- **Defaults**: appended rows reuse cells that destroyed rows left behind, so every column of a loaded row is
  written. On the same layout, `readColumns` writes the serialized columns and, for a component with `transient`
  fields, fills those columns from one `new C()` per call. On an evolved layout, the runtime calls `fillDefaults` for
  the rows first, then the per-kind readers overwrite the columns the snapshot holds; fields missing from the snapshot
  and `transient` fields thus hold the no-argument constructor's values (§3.2).
- **Type rules**: a field loads when its kind is unchanged or the change is a widening primitive conversion of JLS
  §5.1.2. Everything else is a `SnapshotFormatException` naming the component, field and both kinds: narrowing,
  `byte` → `char` (JLS §5.1.4), `boolean` ↔ any numeric kind, `String` ↔ enum, plain `long` ↔ `@EntityRef long`, and
  an enum field whose enum binary name changed. A constant name the enum no longer has fails only when a row uses it,
  at that row.
- **Empty world** (no live entity): the record section is read into world-owned spare record arrays (capacity kept),
  rows are inserted against them, and the spare and live records are swapped only once every table has been read; so
  every saved handle is valid again, and references are kept as written. Handles obtained from this world before the
  load must not be used after it, nor templates built before it that hold entity references (relationship targets,
  `@EntityRef` values): restored generations can make such a handle name a loaded entity, so they are rebuilt.
- **Non-empty world**: the record section is skipped. Each loaded entity gets a new handle in table and row order; a
  world-owned remap array indexed by snapshot index (capacity kept) holds, per entry, the entity's snapshot handle
  (from the table's handle column, so with its generation) and its new handle, filled as rows are read. After the
  last table, one pass over the loaded rows maps each reference in the columns the descriptor's `entityRef(column)`
  flags (Milestone 9): to the new handle when the entry at its index holds exactly that snapshot handle, otherwise to
  `0L` (stale when written, or absent). The entries a load fills are cleared when it ends (commit or rollback), up to
  the highest index it filled, so an index loaded only by an earlier load reads as absent.
- **Rows**: each snapshot table goes to the world table of its remaining components, capacity ensured once per table
  from the row count, rows appended in snapshot order.
- **Relationships**: after remapping, each loaded source of a relationship component is linked into its target's
  list from the descriptor's `relationTarget()` column (Milestone 9) when that target is alive. A source whose target
  is not alive (stale when written, `0L` after remapping, or a component that was a plain `@EntityRef` holder or had
  another policy when saved: the catalogue records neither the relation flag nor the policy) follows Milestone 9's
  rule for an add with a dead target, by its `onTargetDestroyed()`, in the load's round after the commit, with the
  events of a spawn with a dead target at a flush (Milestone 10): `NONE` stores it unlinked, as in the saved world;
  `REMOVE` drops the relationship; `DESTROY_SOURCE` destroys the source. A `@Relation` component with
  `serialized = false` is dropped like any such component; no policy runs. A `transient @EntityRef` field of a
  non-relationship component takes its default; a `transient` relationship target is a compile error.
- **Change detection**: loaded rows of tracked components are stamped added and changed with the current counter; the
  table latest stamps are raised when the load commits (vision §4.3).
- **Commit and failure**: a format error or an `IOException` before the commit truncates every touched table back to
  its size before the call (rows are only appended, so earlier rows never moved; truncated reference cells are
  cleared), pushes the popped free indices back in order and restores the high-water mark without any generation
  change, and keeps the spare records unswapped; no stamp is raised and no observer runs, and the exception
  propagates. The world is then equal to its state before the call: live handles, component values, table membership
  and row order, entity records (generations, free stack, retired indices, high-water mark, so later `create` calls
  return the same handles), relation lists, change counter and latest stamps. Tables created by the load (never
  dropped, vision §6) and grown capacities remain.
- **Observers**: the load is one `World` call between ticks, hence one round: after the commit, `@OnCreate` and
  `@OnAdd` observers run for the loaded entities before `readSnapshot` returns, with their commands applied as further
  rounds (vision §7.8). An observer that initializes a component (`health.points = max` in `@OnAdd`) thus overwrites
  loaded values; observers that must not do so on load test their own state. If an observer throws, the load and the
  rounds already applied stay applied, the rest is discarded, and the throwable propagates (vision §4.3). A load
  before engine build (a `World` injected without the engine built yet) fires no observer, like any `World` change
  before it (Milestone 8 registers observers at engine build).
- **Templates**: a template is written flattened (a derived template carries all its values) with its tags; reading
  one builds a new immutable template through the same matching and type rules. Entity references in templates are
  written and read as is, and reading applies `with`'s rule (Milestone 10): a relationship target that is not alive
  in this world (`0L` included) throws `IllegalArgumentException` before any template is built; a plain `@EntityRef`
  value may be dead. A live target may still name another entity than when written (another world, or after a load):
  templates holding entity references are read back only in the world that wrote them, with no empty-world load in
  between. Writing another world's template throws `IllegalArgumentException`, as spawning it does (Milestone 10).

## Usage examples

Components, one excluded from snapshots and one with a transient field:

```java
@Component
public final class Health {
    public int points;
}

@Component
public final class SpriteTexture {
    public String atlasKey;           // serialized
    public transient Texture texture; // not serialized: default (null) after a load, resolved again by a system
}

@Component(serialized = false)
public final class PhysicsHandle {
    public RigidBody body;            // physics-engine object, rebuilt after loading
}
```

A rejected component:

```java
@Component
public final class Weapon {
    public Texture icon;
}
// error: Weapon.icon: field of type Texture cannot be serialized; mark it transient or the component
//        @Component(serialized = false)
```

A save service, called from the loop between ticks:

```java
public final class SaveGame {
    private final World world;

    @Inject
    public SaveGame(World world) {
        this.world = world;
    }

    public void save(Path path) throws IOException {
        try (var out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(path)))) {
            world.writeSnapshot(out);
        }
    }

    public void load(Path path) throws IOException {
        try (var in = new DataInputStream(new BufferedInputStream(Files.newInputStream(path)))) {
            world.readSnapshot(in);   // adds the saved entities beside this world's own, with new handles
        }
    }
}

// restoring a save exactly (same handles): a new engine, loaded before its first tick, while its world is empty
try (var injector = Injector.builder().build()) {
    var engine = injector.getInstance(Engine.class);    // first: observers are registered at engine build
    injector.getInstance(SaveGame.class).load(savePath);
    // ... run this engine's loop
}

// loop
while (running) {
    update.tick(updateDelta);
    render.tick(renderDelta);
    if (saveRequested) {
        saveGame.save(savePath);      // between ticks
    }
}
```

Restoring transient state: loaded rows are stamped added, so an `@Added` system sees every one on its next run:

```java
public final class Textures {
    private final TextureCache cache;

    @Inject
    public Textures(TextureCache cache) {
        this.cache = cache;
    }

    @Update
    @Added(SpriteTexture.class)
    void resolve(SpriteTexture sprite) {
        sprite.texture = cache.get(sprite.atlasKey);
    }
}
```

Evolution: a field added since the save takes the default of `new Health()`, a removed one is skipped, and `int`
widened to `long` loads:

```java
@Component
public final class Health {
    public long points;               // was int: widened on load
    public int shield = 10;           // new: 10 for every loaded entity
}
```

References and relationships survive a load into a non-empty world:

```java
long parent = world.create();
long child = world.create();
var childOf = new ChildOf();
childOf.parent = parent;
world.add(child, childOf);
world.writeSnapshot(out);
otherWorld.readSnapshot(in);          // the loaded child's ChildOf.parent is the loaded parent's new handle
```

Templates:

```java
world.writeTemplate(archer, out);
Template loaded = world.readTemplate(in);
long entity = world.spawn(loaded);
```

## Dependencies

- **Milestone 1**: component descriptors, archetype tables, entity records, `World` between ticks.
- **Milestone 2**: tags, structural `World` calls rejected during a tick, the add-overwrite rule, `World.trim()`.
- **Milestone 3**: open cursors freezing the structure (loads throw while one is open).
- **Milestone 4**: the shipped `@Update`/`@Render` groups of the examples and end-to-end tests (`Textures.resolve`).
- **Milestone 6**: provided values, for the test that they are absent from snapshots.
- **Milestone 7**: stamps for loaded rows, table latest stamps.
- **Milestone 8**: rounds and observer dispatch between ticks; observers' commands as further rounds; observer
  failure semantics.
- **Milestone 9**: `@EntityRef`, `@Relation`, policies, reverse indexes, `ChildOf`; the descriptor's
  `entityRef(column)`, `relationTarget()` and `onTargetDestroyed()`, the only sources remapping and linking use; the
  add-with-dead-target rule.
- **Milestone 10**: templates and their one-row tables.

Milestone 11 is not required: loads and saves happen between ticks, on the loop thread.

## Prerequisites from gaia and inject

Relies only on the JDK (`DataOutput`, `DataInput`), on gaia-processing 0.2.0 for the codec generation and the checks
(`AnnotationReader.value` reads `serialized`), and on gaia-processing-testing 0.2.0 (`TestCompiler`,
`Compilation.generatedFiles()` with class output) for the harness. Missing: none. gaia's byte readers and writers (0.2.0) are
an optional replacement (vision §9).

## Test requirements

**Processor tests** (gaia-processing-testing), compile errors on the field or the class:

- A reference field of another type than `String` or an enum (a `Texture`, an `int[]`, an `Integer`, a `List<?>`) in
  a serialized component, not `transient`; the message names the field and both remedies. (`List<String>` stays a
  Milestone 1 error, whatever the modifiers.)
- A `transient` target field of a `@Relation` component (the target must be serialized).
- No error for the same fields when `transient` or under `@Component(serialized = false)`, for a `transient
  @EntityRef` field, for a `@Relation` with `serialized = false`, nor for tags with `serialized = false`.
- Generated-source tests: `serializedFields()` in declaration order without transient fields, with the right columns;
  codec methods per field kind (every primitive, `String`, enum, entity reference).

**Runtime unit tests** (`ecs`): header and format checks; catalogue matching (same layout, added, removed, widened,
narrowed, enum type renamed, enum constant removed and used or unused, enum constants reordered and inserted loading
by name, a component now `serialized = false` skipped with its columns); every widening pair of JLS §5.1.2 and a
rejection for each narrowing pair, `byte` → `char`, `boolean` ↔ `int`, `String` ↔ enum, `long` ↔ `@EntityRef long`;
string encoding (`null`, empty, non-BMP characters, an unpaired surrogate, more than 65 535 code units); remap array
(same and other generation, absent index, a reference to an index loaded only by a previous load mapping to `0L`);
rollback after a truncated stream at every section boundary and inside a table, into an empty and a non-empty world;
`World.trim()` releasing the spare records, the remap array and the string scratch buffer (capacities back to zero).

**Isolated-compilation harness** (`ecs-tests`, test code): compiles a fixture's sources with `TestCompiler` and both
processors, the class path given through `withOptions("--class-path", …)`, in steps (each step's class output written
to a directory on the next step's class path); loads a step's output in a child `URLClassLoader` whose parent is the
test class loader, which loads the classes of the fixture's own packages child-first (so a fixture class sharing a
binary name with a compiled `ecs-tests` class, such as the shared `Health`, is still the fixture's version), and whose
`getResources` for `META-INF/services/be.imgn.inject.context.Factory` returns its own entries plus those of the `ecs`
runtime only, so the injector sees the fixture and not the other fixtures of `ecs-tests`; creates one injector per
loader with that loader as the thread context class loader (inject 0.2.0's `DefaultContext` finds factories with
`ServiceLoader.load(Factory.class)`, which reads it), restored afterwards. The test drives the fixture through `ecs`'s
interfaces, shared through the parent loader, and a fixture scenario class implementing a JDK functional interface,
instantiated by name.

**End-to-end tests** (`ecs-tests`); second worlds come from a second injector:

- Round trip into an empty world of a world with every field kind, tags, several tables, an entity with no component,
  churned entities (recycled and retired indices): same handles, values, table membership, and the same handles from
  later `create` calls. Also into a world emptied by destroying its entities, whose rows held non-default values in
  `transient` primitive fields: the loaded rows reuse those cells and read the defaults.
- Round trip into a non-empty world: new handles, `@EntityRef` fields remapped, stale references `0L`, existing
  entities untouched.
- Evolution with separately compiled versions of `Health` through the harness: v1 writes a snapshot in its loader, v2
  (added, removed and widened fields) reads it in its own; an incompatible v3 (narrowed) fails with
  `SnapshotFormatException` and leaves the world unchanged.
- `serialized = false` components dropped and transient fields at defaults after a load; an unknown component skipped;
  a provided value (Milestone 6) is absent from the snapshot bytes and keeps its slot value across a load.
- Relationships: `ChildOf` hierarchies reloaded, `firstSource`/`nextSource` walks equal, policies applied after load;
  a `NONE` source with a stale target loaded into a non-empty world has target `0L` and is unlinked; a
  `serialized = false` relationship dropped. Through the harness, a component saved as a plain `@EntityRef` holder
  with a dead reference and loaded as a `@Relation` with `REMOVE` (relationship dropped, entity kept) and with
  `DESTROY_SOURCE` (source destroyed, observers seeing the events of a spawn with a dead target).
- `@Changed`/`@Added` systems see every loaded row on their next run (the `Textures` example restores `texture`);
  `@OnCreate`/`@OnAdd` observers fire once per loaded entity, and their commands apply before `readSnapshot` returns;
  a load through a `World` obtained before the engine is built fires none.
- An `@OnAdd` observer throwing during the load's dispatch: the loaded entities stay, the throwable propagates, and the
  next load works.
- `readSnapshot`, `writeSnapshot` and `readTemplate` throw `IllegalStateException` during a tick, with an open
  cursor, and from an observer; `writeTemplate` works in all three states.
- A failed load (truncated stream, unknown enum constant in a row) leaves the world equal to its state before the call
  as defined above (later `create` calls return the same handles as without the load), and no observer ran.
- Templates: round trip of a derived template with tags; spawning from the loaded template equals spawning from the
  original; `writeTemplate` with another world's template throws `IllegalArgumentException`; reading a template
  whose relationship target is not alive in the reading world throws `IllegalArgumentException` and builds nothing,
  while a dead plain `@EntityRef` value loads.
- Allocation into a trimmed world: one load of a snapshot of 1M entities (`SnapshotBenchmark`'s two tables, built in the
  test) into a world after `World.trim()`, measured with `com.sun.management.ThreadMXBean.getThreadAllocatedBytes`,
  meets the bound under *Allocation*, the capacity created being computed from the lengths of the arrays the load
  allocated.

## Acceptance criteria

### Functional

- Every test above passes under `./mvnw verify` with the parent's checks.
- Generated systems are unchanged: serialization adds code to descriptors only.

### Performance

Serialization is not on the hot path; its criteria are throughput against hand-written baselines and allocation per
operation. `SnapshotBenchmark` follows Milestone 1's harness rules (`@Fork(3)` with `-Xms2g -Xmx2g
-XX:+AlwaysPreTouch`, 5 × 1 s warm-up, 5 × 1 s measurement, `-prof gc`) except for its methods: serialization has no
flyweight loop, so the methods are `write`, `writeBaseline`, `readEmpty`, `readBaseline`, `readNonEmpty`,
`readEvolved`, `writeStrings` and `readStrings`; one operation is one whole snapshot. Workload: entities in two
tables, `Position` + `Velocity` and `Position` + `Velocity` + `Health` + `Enemy` (tag), half each, at 10k, 100k and 1M
entities. Per-invocation setup allocates nothing (vision §8.1): the input is a `ByteArrayInputStream` rewound with
`reset()`, and worlds are emptied by destroying the loaded entities, collected through a query built at trial setup
into a preallocated `long[]`.

- `write` to a `DataOutputStream` over a 64 KiB `BufferedOutputStream` over `OutputStream.nullOutputStream()`: score
  ≥ 0.90 × `writeBaseline`, which writes the same bytes (header, catalogue, entity records, handle columns, data
  columns) with the same `DataOutput` calls. MB/s reported.
- `readEmpty` into a world emptied in `@Setup(Level.Invocation)`: score ≥ 0.75 × `readBaseline`, which reads the same
  bytes into preallocated arrays (the load also inserts rows and writes entity records). MB/s and entities/s reported.
- `readNonEmpty`: the same into a world holding 10k resident entities (tagged `Resident`), reset to them per
  invocation: ≥ 0.85 × `readEmpty`.
- `readEvolved`: a snapshot whose `Health` has one field removed and one added: ≥ 0.70 × `readEmpty`. Its bytes come
  from `writeBaseline`'s hand-written writer at trial setup, given a `Health` catalogue entry and columns of the
  earlier layout (one field the class no longer has, one of its fields missing), so no second `Health` class is
  compiled.
- `writeStrings` / `readStrings`: a `Sprite`-like component with a 16-character `String`: reported only.
- **Allocation**, measured as `gc.alloc.rate.norm` at 1M minus that at 10k entities: `write` < 1 KiB per operation
  (strings and enums are written without allocating). `readEmpty` and `readNonEmpty` into worlds that already have the
  capacity (emptied, not trimmed) < 1 KiB per operation: spare records, remap array and string scratch keep their
  capacity. Into a trimmed world, the bytes allocated are at most 1.05 × the capacity created plus 64 KiB, where the
  capacity created is the total size of the arrays the load allocates: table columns (handles, data, stamps), entity
  record arrays (the spare set), relation index arrays and the remap array; this bound is checked by the
  "Allocation into a trimmed world" end-to-end test, not by JMH. `readStrings` allocates only the strings
  (at most 1.05 × their size, with their internal arrays).
- **Hot path**: Milestone 1's per-entity iteration benchmark and the exact zero-allocation test are unchanged and
  still pass; no tick criterion changes, since generated systems do not change.
