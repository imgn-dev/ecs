# Binary snapshots with generated codecs and a field catalogue

**Status:** accepted (Phase 1, vision); format and load details added in Phase 2 (Milestone 12); property wording and
 `@NotSerialized` per [accessor-components](accessor-components.md)

## Context

Worlds and templates must be saved and loaded, survive component evolution, and remap entity references.

## Alternatives considered

1. Java serialization: reflection, slow, insecure.
2. A text format (JSON): needs a library and is slow for large worlds; can be built on top later.
3. **A binary format with a catalogue and generated per-component codecs** (chosen).

## Decision

- The processor generates a codec per component, property by property. Serialized properties are primitives, `String`,
  enums (by name) and `@EntityRef long`; other reference properties must be `@NotSerialized` (on the getter) or the
  component `@Component(serialized = false)`, else compile error.
- Snapshots hold the catalogue (component names, property names and types), entities with generations, and tables column
  by column.
- On load, properties match by name: missing → default, extra → skipped, changed type → error unless widening
  primitive.
- `@EntityRef` properties are remapped when loading into a non-empty world.
- I/O through `java.io.DataOutput`/`DataInput`.
- Format details (Milestone 12): enum values are written as an index into the constant names stored in the catalogue
  (still matched by name on load); strings are written as UTF-16 code units with an `int` count, so every string
  round-trips and writing allocates nothing.
- Loading fires `@OnCreate`/`@OnAdd` observers as one round, so an observer may overwrite loaded values; a failed load
  leaves no trace, but an observer that fails after the load has been applied leaves the load applied.

## Reasons

Fast, reflection-free, tolerant of added and removed properties.

## Consequences

No custom codecs for arbitrary reference types; users keep such data outside components or mark it transient.
