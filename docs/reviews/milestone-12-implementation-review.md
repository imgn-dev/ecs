# Milestone 12: implementation review

A separate agent reviewed the runtime (d73daf4), processor (18b53e2) and end-to-end tests (a707533) against
[the plan](../plans/milestone-12.md) and [the milestone](../milestones/milestone-12.md). No blocker.

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | major | Relationship walk order is not kept on load: sources are linked in table-then-row order (`SnapshotReader:519`); the e2e test asserts in any order. | Fixed: snapshots end with a link order (format 2) that the reader links first, so every walk keeps its order; tests with churn and sources in two tables, unit and end to end. |
| 2 | minor | The rollback test compares neither relation lists nor latest stamps, and its fixture has neither. | Fixed: the fixture has relationship sources in two tables and a tracked component; walks and latest stamps compared. |
| 3 | minor | Most corrupt-input checks are untested. | Fixed: one crafted-bytes case per check, the link order's included. |
| 4 | minor | 7 of the 22 narrowing pairs are tested. | Fixed: all 22 generated. |
| 5 | minor | No unit test of field and accessor descriptors writing the same bytes; `SnapshotColumns.spread` untested. | Fixed: an accessor-shaped codec writes and reads the same bytes; the transient-default test loads three rows. |
| 6 | minor | A 20-byte corrupt stream reserves 256 MiB of spare records. | Fixed: at most 2^20 indices reserved at once (16 MiB), doubling past it; tested under 32 MiB. |
| 7 | minor | The descriptor check confuses `STRING` and `ENUM` and accepts duplicate column names (`Catalogue:89`). | Fixed: the column's element type is checked against `STRING`/`ENUM`, and names must be unique. |
| 8 | note | Unrecorded: the `@Nullable` saved-value change to `$C$$Impl` (a707533), `jol-core` in `ecs-tests`, qualified type names in processor messages, `Textures` off `@Update`. | Recorded in [serialization](../decisions/serialization.md) and the milestone's "As built". |
