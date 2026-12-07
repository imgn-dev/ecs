# Milestone 12: implementation review

A separate agent reviewed the runtime (d73daf4), processor (18b53e2) and end-to-end tests (a707533) against
[the plan](../plans/milestone-12.md) and [the milestone](../milestones/milestone-12.md). No blocker.

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | major | Relationship walk order is not kept on load: sources are linked in table-then-row order (`SnapshotReader:519`); the e2e test asserts in any order. | Pending: keep the order. |
| 2 | minor | The rollback test compares neither relation lists nor latest stamps, and its fixture has neither. | Pending. |
| 3 | minor | Most corrupt-input checks are untested. | Pending. |
| 4 | minor | 7 of the 22 narrowing pairs are tested. | Pending. |
| 5 | minor | No unit test of field and accessor descriptors writing the same bytes; `SnapshotColumns.spread` untested. | Pending. |
| 6 | minor | A 20-byte corrupt stream reserves 256 MiB of spare records. | Pending: smaller initial reserve. |
| 7 | minor | The descriptor check confuses `STRING` and `ENUM` and accepts duplicate column names (`Catalogue:89`). | Pending. |
| 8 | note | Unrecorded: the `@Nullable` saved-value change to `$C$$Impl` (a707533), `jol-core` in `ecs-tests`, qualified type names in processor messages, `Textures` off `@Update`. | Pending: recorded with the records. |
