# Progress

**Phase 2 – Milestones, round 3:** round 1 (13 reviews, audit: 10 majors) and round 2 (13 reviews, audit: 2 majors)
are revised; round 3 re-reviews Milestones 2, 7, 8 and 11 (changed for the round-2 audit's majors), then a third
audit. Reviews: `docs/reviews/`. Phase 1
(vision) approved by the owner; the project skeleton (POMs, Maven wrapper, license) builds with `./mvnw verify`.

- Milestones: [index](milestones/index.md) (13 drafts)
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

**For the milestone gate (owner):** component restrictions in Milestone 1 (no non-reifiable field types, superclass
`Object` only); the approved Checkstyle `VisibilityModifier` suppression also covering component classes in the main
sources of `ecs-tests` and `ecs-benchmarks` (Milestone 1); one `@SuppressWarnings("unchecked")` in
`world.store(Class<C>)` (Milestone 2); `@Changed({A, B})` means any of them (Milestone 7); option for contributions to
take `Provider<H>` so filtered hosts are never created (Milestone 13). JOL (`org.openjdk.jol:jol-core`) as a test-scope
dependency in `ecs` and `ecs-benchmarks` to prove padding offsets (Milestone 11; `Unsafe.objectFieldOffset` is
deprecated for removal and fails `-Werror`).

**Git:** repository `ecs/`, work on worktree branch `ecs-design` in `ecs/.claude/worktrees/ecs-design/`; `main` holds
one root commit with the skeleton and the vision (the owner chose to fold Phase 1 into it); later steps commit on
`ecs-design`.
