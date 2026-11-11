# Progress

**Phase 1 – Vision: approved by the owner. Project skeleton added (POMs, Maven wrapper, license); `./mvnw verify`
passes. Next: fold the history into the root commit (owner's git plan), then Phase 2.**

- Vision: [vision.md](vision.md); points for the owner: [§10](vision.md#10-points-for-the-vision-gate)
- Decisions: [DECISIONS.md](DECISIONS.md)
- Reviews: [round 1](reviews/vision-review-1.md), [round 2](reviews/vision-review-2.md), [round
  3](reviews/vision-review-3.md), [round 4](reviews/vision-review-4.md), [round 5](reviews/vision-review-5.md), [round
  6](reviews/vision-review-6.md), [round 7](reviews/vision-review-7.md). Rounds 4 to 7 followed the owner's changes; all
  findings fixed.

**Owner feedback applied:**

- The delta and the entity handle are annotated ([parameter-annotations](decisions/parameter-annotations.md)).
- `@Standalone` systems outside any group, ticked through their handle
  ([standalone-systems](decisions/standalone-systems.md)).
- `@Before`/`@After` name a host or one precise system, including within the declaring class; no numeric priorities
  ([system-ordering](decisions/system-ordering.md)).
- Every group is a graph of its systems, from which parallelism follows ([scheduling](decisions/scheduling.md)).
- The delta stays a `tick` argument; one `SystemHandle<H>` type with its own `tick`
  ([unified-system-handles](decisions/unified-system-handles.md)); `@Update` and `@Render` with pre and post phases
  ([group-phases](decisions/group-phases.md)); provided values without boxing
  ([provided-values](decisions/provided-values.md)); `Engine` and `World` stay separate, names kept
  ([engine-world-split](decisions/engine-world-split.md)).

**Owner answers at the gate:** component model = the more performant one, chosen by a benchmark spike at the start of
Milestone 1 (§10.1); structural changes apply at tick end or user-placed `@Flush` (§10.3); both build overrides
approved (§10.5); parallelism switched on by a user-provided `ThreadFactory` (§10.4); templates take per-spawn values
by overwriting adds.

**Git plan (owner):** when the vision is approved, replace the empty root commit on `main` with one commit holding
the project skeleton (POMs, Maven wrapper) and the docs, instead of the per-step history of `ecs-design`; this
touches `main`, so confirm the exact commands with the owner first. `INITIAL_PROMPT.md` stays untracked unless the
owner says otherwise.

**Next after approval:** Phase 2 – milestone documents in `docs/milestones/`.

**Git:** repository `ecs/`, work on worktree branch `ecs-design` in `ecs/.claude/worktrees/ecs-design/`; `main` holds
only an empty root commit.
