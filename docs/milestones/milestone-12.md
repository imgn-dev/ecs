# Milestone 12: Serialization

## Scope

- **Generated binary codec per component**: one read or write per field, in declaration order, column by column,
  as static methods of the component descriptor (vision §7.14, §4.1 "Component descriptor";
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
- gaia's byte readers and writers (not in gaia 0.1.2; an optional later switch, vision §9).
- Several engines, `EngineConfig` filters, `ecs-testing` (Milestone 13).

## Modules

- **`ecs-processor`**: the `serialized` element of `@Component`; the field checks; per descriptor, the catalogue
  entries (field names, kinds, enum and reference type names) and the codec statics; a `transient` field stays a
  column but is left out of the catalogue and the codec.
- **`ecs`**: `@Component.serialized`; `World.writeSnapshot`, `readSnapshot`, `writeTemplate`, `readTemplate`;
  `SnapshotFormatException`; internal snapshot writer and reader, catalogue matching, per-kind column readers for
  evolved layouts, handle remapping, rollback of a failed load.
- **`ecs-tests`**: round-trip, evolution (separately compiled component versions), remapping, relationship, observer,
  change-detection and failure tests.
- **`ecs-benchmarks`**: `SnapshotBenchmark` with hand-written baselines.
- POMs: no new dependency.

## API sketch

```java
package be.imgn.ecs;

public @interface Component {
    boolean serialized() default true;        // false: never written; entities lose it on load
}

public interface World {
    // Between ticks only; throw IllegalStateException during a tick, while a cursor is open, or from an observer.
    void writeSnapshot(DataOutput out) throws IOException;
    void readSnapshot(DataInput in) throws IOException;     // adds the snapshot's entities to this world
    void writeTemplate(Template template, DataOutput out) throws IOException;
    Template readTemplate(DataInput in) throws IOException;
}

public final class SnapshotFormatException extends IOException { ... }  // bad header, type change, unknown constant
```

Generated, in `$Position$$Component` (called by the runtime through the descriptor interface of `be.imgn.ecs.spi`):

```java
public static void writeColumns(DataOutput out, float[] x, float[] y, int from, int to) throws IOException;
public static void readColumns(DataInput in, float[] x, float[] y, int from, int to) throws IOException;
// plus the catalogue: field names, kinds and type names of the serialized fields, in declaration order
```

### Format

Big-endian, as `DataOutput` writes it:

1. Header: the `int` magic `0x45435357` (`ECSW`, `ECST` for a template) and an `int` format number, 1.
2. Catalogue: component count; per component its binary name, flags (tag, relation) and fields; per field its name,
   kind (`boolean` … `double`, `String`, enum, entity reference) and, for an enum, its binary name.
3. Entity records (snapshots only): the index high-water mark, the generation of every index, the free-index stack in
   order, and the retired indices, so that loading into an empty world reproduces later handles too.
4. Tables: table count; per table its catalogue component indices, row count, the `long` handle column, then each
   serialized data component's columns in catalogue order, each column contiguous.

Strings are written as an `int` UTF-8 byte length (`-1` for `null`) and the bytes, so no 64 KiB limit applies; enums
as their name with the same encoding (`null` as `-1`); entity references as `long`.

### Load semantics

- **Matching**: catalogue components are matched by binary name. A component unknown to this world, or now
  `serialized = false`, is skipped with its columns. When a component's snapshot fields equal its descriptor's
  serialized fields (names, kinds, order), the generated `readColumns` reads it; otherwise per-field column readers
  (one switch per column, never per row) read, widen (JLS §5.1.2), skip or fill defaults. Every type error is found
  from the catalogue, before any change.
- **Empty world** (no live entity): the snapshot's entity records replace the world's, so every saved handle is valid
  again, and references are kept as written. Handles obtained from this world before the load must not be used after
  it.
- **Non-empty world**: each loaded entity gets a new handle in table and row order; `@EntityRef` fields pointing to a
  loaded entity are remapped, and references to entities absent from the snapshot (stale when it was written) become
  `0L`.
- **Rows**: each snapshot table goes to the world table of its remaining components, capacity ensured once per table
  from the row count, rows inserted in snapshot order.
- **Relationships**: reverse indexes are rebuilt for the loaded sources whose target is live; others stay unlinked, as
  in the saved world.
- **Change detection**: loaded rows of tracked components are stamped added and changed with the current counter,
  and table latest stamps raised (vision §4.3).
- **Observers**: the load is one `World` call between ticks, hence one round: `@OnCreate` and `@OnAdd` observers run
  for the loaded entities before `readSnapshot` returns, with their commands applied as further rounds (vision §7.8).
- **Failure**: a format error or an `IOException` while reading rows rolls back the entities created so far (and the
  replaced records) before any observer runs; the world is left as it was, and the exception propagates.
- **Templates**: a template is written flattened (a derived template carries all its values) with its tags; reading
  one builds a new immutable template through the same matching rules. Entity references in templates are written
  and read as is.

## Usage examples

Components, one excluded from snapshots and one with a transient field:

```java
@Component
public final class Health {
    public int points;
}

@Component
public final class Sprite {
    public String atlasKey;           // serialized
    public transient Texture texture; // not serialized: default (null) after a load, resolved again by a system
}

@Component(serialized = false)
public final class PhysicsBody {
    public Body body;                 // engine-side object, rebuilt after loading
}
```

Saving and loading between ticks:

```java
try (var out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(savePath)))) {
    world.writeSnapshot(out);
}

// later, in a fresh world (handles restored exactly) or an existing one (handles and references remapped)
try (var in = new DataInputStream(new BufferedInputStream(Files.newInputStream(savePath)))) {
    world.readSnapshot(in);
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
- **Milestone 2**: tags, structural `World` calls rejected during a tick, the add-overwrite rule.
- **Milestone 3**: open cursors freezing the structure (loads throw while one is open).
- **Milestone 7**: stamps for loaded rows, table latest stamps.
- **Milestone 8**: rounds and observer dispatch between ticks; observers' commands as further rounds.
- **Milestone 9**: `@EntityRef`, `@Relation`, reverse indexes, `ChildOf`.
- **Milestone 10**: templates and their one-row tables.

Milestone 11 is not required: loads and saves happen between ticks, on the loop thread.

## Prerequisites from gaia and inject

Relies only on the JDK (`DataOutput`, `DataInput`) and on gaia-processing 0.1.2 for the codec generation and the
checks. Missing: none. gaia's byte readers and writers would be an optional replacement once released (vision §9).

## Test requirements

**Processor tests** (gaia-processing-testing), compile errors on the field or the class:

- A reference field of another type than `String` or an enum (a `Texture`, an `int[]`, an `Integer`, a
  `List<String>`) in a serialized component, not `transient`; the message names the field and both remedies.
- A `transient` target field of a `@Relation` component (the target must be serialized).
- No error for the same fields when `transient` or under `@Component(serialized = false)`, nor for tags with
  `serialized = false`.
- Generated-source tests: the catalogue entries in declaration order without transient fields, codec statics per
  field kind (every primitive, `String`, enum, entity reference).

**Runtime unit tests** (`ecs`): header and format checks; catalogue matching (same layout, added, removed, widened,
narrowed, changed reference kind, enum renamed); every widening pair of JLS §5.1.2 and a rejection for each
narrowing pair; string encoding (`null`, empty, non-BMP characters, longer than 65 535 bytes); handle remapping
tables; rollback after a truncated stream at every section boundary.

**End-to-end tests** (`ecs-tests`):

- Round trip into an empty world of a world with every field kind, tags, several tables, churned entities (recycled
  and retired indices): same handles, values, table membership, and the same handles from later `create` calls.
- Round trip into a non-empty world: new handles, `@EntityRef` fields remapped, stale references `0L`, existing
  entities untouched.
- Evolution with separately compiled versions of a component (compiled in sequence with gaia-processing-testing).
- `serialized = false` components dropped and transient fields at defaults after a load; an unknown component skipped.
- Relationships: `ChildOf` hierarchies reloaded, `firstSource`/`nextSource` walks equal, policies applied after load.
- `@Changed`/`@Added` systems see every loaded row on their next run; `@OnCreate`/`@OnAdd` observers fire once per
  loaded entity, and their commands apply before `readSnapshot` returns.
- `readSnapshot` and `writeSnapshot` throw during a tick, with an open cursor, and from an observer.
- A failed load (truncated stream, unknown enum constant) leaves the world equal to its state before the call, and no
  observer ran.
- Templates: round trip of a derived template with tags; spawning from the loaded template equals spawning from the
  original.

## Acceptance criteria

### Functional

- Every test above passes under `./mvnw verify` with the parent's checks.
- Generated systems are unchanged: serialization adds code to descriptors only.

### Performance

Serialization is not on the hot path; its criteria are throughput against hand-written baselines and allocation per
operation. `SnapshotBenchmark` (`@Fork(3)`, 5 × 1 s warm-up, 10 × 1 s measurement, `-prof gc`), workload: entities in
two tables, `Position` + `Velocity` and `Position` + `Velocity` + `Health` + `Enemy` (tag), half each, at 10k, 100k
and 1M entities:

- `write` to a `DataOutputStream` over a 64 KiB `BufferedOutputStream` over `OutputStream.nullOutputStream()`: score
  ≥ 0.90 × a hand-written baseline writing the same columns with the same `DataOutput` calls. MB/s reported.
- `readEmpty` from a `DataInputStream` over a `ByteArrayInputStream` into a world emptied in
  `@Setup(Level.Invocation)`: score ≥ 0.75 × a hand-written baseline reading the same bytes into preallocated arrays
  (the load also inserts rows and writes entity records). MB/s and entities/s reported.
- `readNonEmpty`: the same into a world already holding 10k entities with remapping: ≥ 0.85 × `readEmpty`.
- `readEvolved`: a snapshot whose `Health` has one field removed and one added: ≥ 0.70 × `readEmpty`.
- `writeStrings` / `readStrings`: a `Sprite`-like component with a 16-character `String`: reported only.
- **Allocation**: `write` allocates nothing per entity: `gc.alloc.rate.norm` at 1M minus that at 10k entities
  < 1 KiB per operation. `readEmpty` into a world that already has the capacity (emptied, not trimmed) allocates
  nothing per entity by the same measure; into a trimmed world, the bytes allocated are at most 1.05 × the column
  capacity created plus 64 KiB. String reads allocate only the strings.
- **Hot path**: Milestone 1's per-entity iteration benchmark and the exact zero-allocation test are unchanged and
  still pass; no tick criterion changes, since generated systems do not change.
