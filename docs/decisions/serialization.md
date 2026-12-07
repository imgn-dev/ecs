# Binary snapshots with generated codecs and a member catalogue

**Status:** accepted (Phase 1, vision); format and load details added in Phase 2 (Milestone 12). Amended by
[component-shapes](component-shapes.md).

## Context

Worlds and templates must be saved and loaded, survive component evolution, and remap entity references.

## Alternatives considered

1. Java serialization: reflection, slow, insecure.
2. A text format (JSON): needs a library and is slow for large worlds; can be built on top later.
3. **A binary format with a catalogue and generated per-component codecs** (chosen).

## Decision

- The processor generates a codec per component, column by column (one per stored field and per accessor pair, in
  layout order); codecs read and write columns, so private fields need nothing more. Serialized members are
  primitives, `String`, enums (by name) and `@EntityRef long` (on a field or an accessor pair's getter); other
  reference members must be `transient` fields or the component `@Component(serialized = false)`, else compile
  error. Accessor columns are always serialized; a value to leave out is declared as a `transient` field.
- Snapshots hold the catalogue (component names, member names and types; an accessor column is named after its
  accessor), entities with generations, and tables column by column.
- On load, members match by name: missing → default, extra → skipped, changed type → error unless widening
  primitive.
- `@EntityRef` members are remapped when loading into a non-empty world.
- I/O through `java.io.DataOutput`/`DataInput`.
- Format details (Milestone 12): enum values are written as an index into the constant names stored in the catalogue
  (still matched by name on load); strings are written as UTF-16 code units with an `int` count, so every string
  round-trips and writing allocates nothing.
- Loading fires `@OnCreate`/`@OnAdd` observers as one round, so an observer may overwrite loaded values; a failed load
  leaves no trace, but an observer that fails after the load has been applied leaves the load applied.

## Reasons

Fast, reflection-free, tolerant of added and removed members.

## Consequences

No custom codecs for arbitrary reference types; users keep such data outside components or in `transient` fields.

## Implementation (Milestone 12)

- **SPI:** `FieldKind`, `SerializedField`, `SnapshotInput` (the stream, a string scratch and the enum remap of the
  component being read; `readEnum` takes the descriptor's column index, `transient` columns counted) and `Snapshots`
  (the writing helpers). `ComponentDescriptor`'s five snapshot methods have defaults (not serialized, no column).
- **Defaults** come from the world's default instance, one `copyIn` then a per-column spread; no generated
  `fillDefaults`.
- **Format** (version 2): header, catalogue, entity records, the non-empty tables column by column, then a link order:
  every linked source of each serialized relationship, each target's list from tail to head, so a load keeps every
  `firstSource`/`nextSource` walk. A column's kind byte is its position in a fixed list (`BOOLEAN` 0 to `ENTITY_REF`
  10); an enum is written as its constant's position in declaration order, looked up once per class rather than
  through `ordinal()`. A template is the header, its catalogue and one table without row count or handles.
- **Catalogue check:** each serialized descriptor is checked when the world is built: columns ascending and in range,
  kinds matching, `ENTITY_REF` exactly where `entityRef` is set, `STRING` and `ENUM` told apart by the column's element
  type, enum types by binary name, column names unique.
- **Reading:** the whole catalogue is matched before any change; every count and index is bounds-checked
  (`SnapshotFormatException`); spare records are reserved up to 2^20 indices at once and doubled past that; any
  throwable before the commit rolls back (tables truncated, records and `alive` restored, remap cleared). Only
  serialized `ENTITY_REF` columns are remapped. After the commit: stamps, creation and add events (creations recorded
  only for tables a creation observer matches), links, then dead-target policies; a relationship its `REMOVE` policy
  drops leaves without events, as a spawn with a dead target does.
- **Writing** allocates nothing once the world wrote its first snapshot (the catalogue is cached per world).
- **Generated code:** each serialized component's descriptor gets `serialized()`, `serializedFields()` and, when it has
  serialized columns, `writeColumns`/`readColumns` (and `enumConstants` for enum columns). An accessor component's
  saved reference values in `$C$$Impl` are `@Nullable`, so user code running NullAway compiles. Processor messages
  name member types by their qualified names.
