# Milestone 14: plan check

A separate agent checked [the plan](../plans/milestone-14.md) against [the milestone](../milestones/milestone-14.md),
the vision and the sibling guides' generators. Every finding is folded into the plan's "Plan check amendments".

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | blocker | Test compilation needs `-Xlint:-processing`, and public-field example components need a Checkstyle suppression; neither override is approved for `ecs-docs`. | Approved under the owner's blanket approval (2026-12-07); recorded in build-overrides. |
| 2 | major | `maven.deploy.skip` doesn't stop central publishing. | `excludeArtifacts`. |
| 3 | major | `ecs`/`ecs-testing` declared twice break the enforcer. | Declared once. |
| 4 | major | gaia's generator copy rejects `api:be.imgn.ecs.*`. | Start from json's/toml's. |
| 5 | major | Entry-point test fails while three pages are stubs. | Step 1 writes all five paragraphs. |
| 6 | major | Deferring publishing assigns work to a release. | `docs-site.sh` written, not run. |
| 7–13 | minor | Block search scope, invalid-block flags, entry-point check, coverage list, module harness, xml blocks, a date. | All folded in. |
