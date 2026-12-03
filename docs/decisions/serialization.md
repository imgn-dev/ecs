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
  declaration order); codecs read and write columns, so private fields need nothing more. Serialized members are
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
