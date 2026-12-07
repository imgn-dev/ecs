# Milestone 12: plan check

A separate agent checked [the plan](../plans/milestone-12.md) and the revised milestone against
[the milestone](../milestones/milestone-12.md), the vision, serialization.md and Milestones 6–11's plans. The revision
contradicts nothing. No blocker; every finding is folded into the plan's "Plan check amendments".

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | major | New serialization checks break existing reactor components and fixtures. | Swept in step 2, marked per intent. |
| 2 | major | Events recorded after dead-target policies lose or misorder events. | Captured before the policies. |
| 3 | major | Rollback misses `alive`; corrupt counts escape as non-IO exceptions. | `alive` restored; bounds checks; roll back on any `Throwable`. |
| 4 | major | Reused spare records can produce phantom entities. | Every index accounted for; generations checked. |
| 5–9 | minor | Enum column indexing, transient reference remap, descriptor check, test hosts' observers, "systems unchanged" untested. | All folded in. |
