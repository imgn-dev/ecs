# Binary snapshots with generated codecs and a field catalogue

**Status:** accepted (Phase 1, vision)

## Context

Worlds and templates must be saved and loaded, survive component evolution, and remap entity references.

## Alternatives considered

1. Java serialization: reflection, slow, insecure.
2. A text format (JSON): needs a library and is slow for large worlds; can be built on top later.
3. **A binary format with a catalogue and generated per-component codecs** (chosen).

## Decision

- The processor generates a codec per component, field by field. Serialized fields are primitives, `String`, enums
  (by name) and `@EntityRef long`; other reference fields must be `transient` or the component
  `@Component(serialized = false)`, else compile error.
- Snapshots hold the catalogue (component names, field names and types), entities with generations, and tables column
  by column.
- On load, fields match by name: missing → default, extra → skipped, changed type → error unless widening
  primitive.
- `@EntityRef` fields are remapped when loading into a non-empty world.
- I/O through `java.io.DataOutput`/`DataInput`.

## Reasons

Fast, reflection-free, tolerant of added and removed fields.

## Consequences

No custom codecs for arbitrary reference types; users keep such data outside components or mark it transient.
