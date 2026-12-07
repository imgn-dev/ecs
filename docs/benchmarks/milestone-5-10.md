# Milestones 5 to 10: benchmarks

The benchmarks of Milestones 5 to 10, written and measured in one pass on the code of Milestones 1 to 12 (runtime and
processor), with Milestones 1 to 4's gates rerun as the non-regression of the whole range. Thresholds set from the
measurement where a gate missed after the perf pass are in [benchmark-criteria](../decisions/benchmark-criteria.md)
("Thresholds of Milestones 5 to 10").

## Runs

1. **Milestones 1 to 4** (`BenchmarkReport milestone-4`), on the code before this pass (`ecs-design` at 362aaba with
   the one-argument `GeneratedSystem` constructor removed): 56 of 63 gated ratios met; the misses, all accessor-shape
   loops, are below. Other builds shared the machine during this run.
2. **Milestones 5 to 10** (`BenchmarkReport milestone-10`, restricted to the new benchmarks and `OrderBenchmark`), on
   the final code of this pass (rebased on `ecs-design` at 18b53e2, with the observer fix): the report below.
3. **Fresh runs**, on the final code, of run 1's misses and of two bimodal cells of run 2 (plain JMH, 3 forks each):

| Cell | accessor | accessorBaseline | Ratio | Milestone's gate |
|---|---:|---:|---:|---:|
| IterationBenchmark at 1M | 3,087 ± 51 | 3,408 ± 105 | 0.906 | 0.95 |
| IterationBenchmark phased at 100k | 13,074 ± 121 | 14,238 ± 81 | 0.918 | 0.95 |
| IterationBenchmark phased at 1M | 1,263 ± 13 | 1,345 ± 6 | 0.939 | 0.95 |
| FieldKindsBenchmark MIXED at 100k | 13,324 ± 286 | 14,764 ± 361 | 0.902 | 0.95 |
| AspectFilterBenchmark at 10k | 2,725,548 ± 193,686 | 2,899,668 ± 70,929 | 0.940 | 0.90 |
| QueryLookupBenchmark COUNT, WORLD at 100k | 1,409 ± 39 | 1,427 ± 17 | 0.988 | 0.90 |
| IntervalSystemBenchmark at 1M | 6,173 ± 93 | 6,910 ± 60 | 0.893 | 0.95 |
| ActivationBenchmark 16 inactive at 10k | 8,847 ± 12,657 | 752 ± 42 | bimodal | 0.95 |
| SystemTickBenchmark standalone at 10k | 11,629 ± 35 | 140,827 ± 201,371 | bimodal | 0.95 |

The field shapes of the same cells run ahead of their baselines (1.3–2.9). AspectFilter and QueryLookup meet their
gates on the final code. The two 10k cells are bimodal across forks, in the library or in the baseline, so neither run
measures them fairly; they keep their thresholds and are listed as open.

4. **Follow-up pass on the accessor loop**: the accessor-shape iteration cells above stayed 5–11 % below their gates,
   because Milestone 7 moved a writer's plain loop into a per-table `runPlain`, which C2 compiles about a tenth slower
   than inline. The processor now keeps it inline for accessor-only systems (cause, method and measurement in
   [benchmark-criteria](../decisions/benchmark-criteria.md), "Follow-up pass on the accessor loop"). Paired rounds,
   one fork per build, alternating, accessor / accessorBaseline:

| Cell | Before | After | Milestone's gate |
|---|---:|---:|---:|
| IterationBenchmark at 1M | 0.88 | 1.01 | 0.95 |
| IterationBenchmark phased at 1M | 0.94 | 1.01 | 0.95 |
| IterationBenchmark phased at 100k | 0.92 | 1.00 | 0.95 |
| FieldKindsBenchmark MIXED at 100k | 0.93 | 1.00 | 0.95 |
| IntervalSystemBenchmark at 1M | 0.93 | 0.98 | 0.95 |

   These cells are gated at the milestones' 0.95 again; the field shape is unchanged (1.35 and 2.9).

## Deviations from the milestones' performance sections

- **Baselines use the generated component views.** The hand-written loops place the generated `$C$$Impl` of each
  shape (`$attach`, `$row`, `$load`, `$store`) instead of hand-copied twins of it: the same code, the flyweight
  structure the spike measured, without one more copy per component to keep in step with the generator.
- **`SystemTickBenchmark`'s fixed cost** (`ownTick` against `groupTick`) is a class of its own, `OwnTickBenchmark`, so it
  does not run in each of the six per-entity cells.
- **`ProvidedValueBenchmark` and `ObjectValueBenchmark`** put each provider and its consumer in one group of their own:
  the value's provider edge orders them as `@PreRender` before `@Render` would, and the shipped `@Render` stays empty of
  benchmark systems.
- **`ChangeDetectionBenchmark`**: the writes and tag moves the reading cases need are made through the world's stores
  and calls, the same in the library and baseline methods; the baselines hand-write the systems (comparisons, stamps,
  filters, table skips). Each hand-written loop ticks in a group of its own, so the engine's counter advances around
  it as around a system. Each case has its own entity count (one `workload` parameter, no `entities` one). The
  `changedQuery` query's `count()` per tick is not measured. `CHANGED_NONE` compares the `@Changed` reader (`accessor`,
  `field`) with the unfiltered reader (`accessorBaseline`, `fieldBaseline`).
- **`ObserverBenchmark`**: `CHURN_UNOBSERVED`'s denominator is the same churn in an engine built from its host's
  contribution alone (`new EngineImpl`), which also holds fewer components and systems than the module's engines. The
  `@OnCreate` observer of `BETWEEN_TICKS` is global to the module, so it carries `@Without` of the benchmark's
  components: it sees the empty entities the loop creates between ticks, not the churn's, whose creations already hold
  their components when they are observed. In `CASCADE`, every expiring entity is linked to a companion.
- **`RelationshipBenchmark`**: `ITERATE_*` is W1's iteration over `Local` and `Global` with `@Read ChildOf`; the
  destroying cases use star subtrees (a root and 99 children), a `Doom` tick marking the roots that expire, and the
  `REMOVE` case a `sweep` system destroying the orphans the next tick, so the population stays steady.
- **`TemplateBenchmark`**: the per-spawn position's ordinate is the tick, which `cull` reads to destroy the oldest 1 %.
- **Report**: the cross-cell and cost gates (`ActivationBenchmark`'s marginal cost, `ChangeDetectionBenchmark`'s cost of
  tracking, `TemplateBenchmark`'s spawns against creates and adds) are judged on the first run, with no rerun.

## Run 2: the report of Milestones 5 to 10

Rendered against the milestones' own gates; the thresholds set from it are in benchmark-criteria.

### Verdict on this machine

- Gated ratios met: 40 of 76.
- Not met: ActivationBenchmark 0 at 100,000, accessor / accessorBaseline.
- Not met: ActivationBenchmark 16 at 10,000, accessor / accessorBaseline.
- Not met: ActivationBenchmark 16 at 100,000, accessor / accessorBaseline.
- Not met: SystemTickBenchmark false at 1,000,000, accessor / accessorBaseline.
- Not met: SystemTickBenchmark true at 10,000, accessor / accessorBaseline.
- Not met: OwnTickBenchmark, ownTick / groupTick.
- Not met: ProvidedValueBenchmark at 1,000,000, accessor / accessorBaseline.
- Not met: ChangeDetectionBenchmark ADDED_SPARSE, field / fieldBaseline.
- Not met: ChangeDetectionBenchmark CHANGED_QUERY, accessor / accessorBaseline.
- Not met: ChangeDetectionBenchmark CHANGED_QUERY, field / fieldBaseline.
- Not met: ChangeDetectionBenchmark STORE_WRITE_TRACKED, accessor / accessorBaseline.
- Not met: ChangeDetectionBenchmark STORE_WRITE_TRACKED, field / fieldBaseline.
- Not met: ChangeDetectionBenchmark WRITE_TRACKED_100K, accessor / accessorBaseline.
- Not met: ChangeDetectionBenchmark WRITE_TRACKED_1M, accessor / accessorBaseline.
- Not met: ObserverBenchmark BETWEEN_TICKS, accessor / accessorBaseline.
- Not met: ObserverBenchmark BETWEEN_TICKS, field / fieldBaseline.
- Not met: ObserverBenchmark CASCADE, accessor / accessorBaseline.
- Not met: ObserverBenchmark CASCADE, field / fieldBaseline.
- Not met: ObserverBenchmark CHURN_OBSERVED, accessor / accessorBaseline.
- Not met: ObserverBenchmark CHURN_OBSERVED, field / fieldBaseline.
- Not met: RelationshipBenchmark DESTROY_AND_RESPAWN, accessor / accessorBaseline.
- Not met: RelationshipBenchmark DESTROY_AND_RESPAWN, field / fieldBaseline.
- Not met: RelationshipBenchmark DESTROY_WITH_REMOVE, accessor / accessorBaseline.
- Not met: RelationshipBenchmark DESTROY_WITH_REMOVE, field / fieldBaseline.
- Not met: RelationshipBenchmark REPARENT, accessor / accessorBaseline.
- Not met: RelationshipBenchmark REPARENT, field / fieldBaseline.
- Not met: RelationshipBenchmark WALK_100K, accessor / accessorBaseline.
- Not met: RelationshipBenchmark WALK_100K, field / fieldBaseline.
- Not met: RelationshipBenchmark WALK_1M, accessor / accessorBaseline.
- Not met: RelationshipBenchmark WALK_1M, field / fieldBaseline.
- Not met: TemplateBenchmark SPAWN_COMMANDS, accessor / accessorBaseline.
- Not met: TemplateBenchmark SPAWN_COMMANDS, field / fieldBaseline.
- Not met: TemplateBenchmark SPAWN_OBSERVED_TRACKED, accessor / accessorBaseline.
- Not met: TemplateBenchmark SPAWN_OBSERVED_TRACKED, field / fieldBaseline.
- Not met: TemplateBenchmark SPAWN_WORLD, accessor / accessorBaseline.
- Not met: TemplateBenchmark SPAWN_WORLD, field / fieldBaseline.
- OrderBenchmark at 10,000 systems: 3.873 ms, met (gate: under 10 ms).
- OrderBenchmark at 10,000 systems: 17.962 ms, **missed** (gate: under 10 ms).
- Not met: ChangeDetectionBenchmark WRITE_TRACKED_100K / WRITE_UNTRACKED_100K, accessor.
- Not met: ChangeDetectionBenchmark WRITE_TRACKED_100K / WRITE_UNTRACKED_100K, field.
- Not met: ChangeDetectionBenchmark WRITE_TRACKED_1M / WRITE_UNTRACKED_1M, accessor.
- Not met: ChangeDetectionBenchmark WRITE_TRACKED_1M / WRITE_UNTRACKED_1M, field.
- Not met: TemplateBenchmark SPAWN_COMMANDS / SPAWN_VERSUS_ADDS, accessor.
- Not met: TemplateBenchmark SPAWN_COMMANDS / SPAWN_VERSUS_ADDS, field.
- An aarch64 machine: the thresholds gate on the aarch64 development machine.
- The x86-64 case (AVX2 or wider) is unmeasured by this report.
- Allocation: the benchmark allocation tests (`*AllocationTest`, part of `./mvnw verify`) count the benchmark thread's bytes exactly; this report does not run them.

### Gated ratios

| Benchmark | Workload | Entities | Ratio | Value | Threshold | Rerun | Result |
|---|---|---:|---|---:|---:|---:|---|
| ActivationBenchmark | 0 | 10,000 | accessor / accessorBaseline | 0.9720 ± 1.9768 | ≥ 0.95 | – | met |
| ActivationBenchmark | 0 | 10,000 | field / fieldBaseline | 1.4433 ± 0.0379 | ≥ 0.95 | – | met |
| ActivationBenchmark | 0 | 100,000 | accessor / accessorBaseline | 0.9192 ± 0.0738 | ≥ 0.95 | 0.8923 ± 0.0369 | **missed on rerun** |
| ActivationBenchmark | 0 | 100,000 | field / fieldBaseline | 1.4149 ± 0.0569 | ≥ 0.95 | – | met |
| ActivationBenchmark | 16 | 10,000 | accessor / accessorBaseline | 0.3542 ± 0.5127 | ≥ 0.95 | – | **missed** |
| ActivationBenchmark | 16 | 10,000 | field / fieldBaseline | 1.4193 ± 0.0308 | ≥ 0.95 | – | met |
| ActivationBenchmark | 16 | 100,000 | accessor / accessorBaseline | 0.8935 ± 0.0310 | ≥ 0.95 | – | **missed** |
| ActivationBenchmark | 16 | 100,000 | field / fieldBaseline | 1.2792 ± 0.1463 | ≥ 0.95 | – | met |
| SystemTickBenchmark | false | 10,000 | accessor / accessorBaseline | 0.9492 ± 1.9237 | ≥ 0.95 | 0.9963 ± 1.0527 | met on rerun |
| SystemTickBenchmark | false | 10,000 | field / fieldBaseline | 1.0758 ± 0.0286 | ≥ 0.95 | – | met |
| SystemTickBenchmark | false | 100,000 | accessor / accessorBaseline | 0.9851 ± 0.0405 | ≥ 0.95 | – | met |
| SystemTickBenchmark | false | 100,000 | field / fieldBaseline | 1.4976 ± 0.0225 | ≥ 0.95 | – | met |
| SystemTickBenchmark | false | 1,000,000 | accessor / accessorBaseline | 0.9305 ± 0.1010 | ≥ 0.95 | 0.9022 ± 0.0827 | **missed on rerun** |
| SystemTickBenchmark | false | 1,000,000 | field / fieldBaseline | 1.4248 ± 0.0383 | ≥ 0.95 | – | met |
| SystemTickBenchmark | true | 10,000 | accessor / accessorBaseline | 0.0824 ± 0.1177 | ≥ 0.95 | – | **missed** |
| SystemTickBenchmark | true | 10,000 | field / fieldBaseline | 1.0434 ± 0.0281 | ≥ 0.95 | – | met |
| SystemTickBenchmark | true | 100,000 | accessor / accessorBaseline | 0.9566 ± 0.0137 | ≥ 0.95 | – | met |
| SystemTickBenchmark | true | 100,000 | field / fieldBaseline | 1.5128 ± 0.0322 | ≥ 0.95 | – | met |
| SystemTickBenchmark | true | 1,000,000 | accessor / accessorBaseline | 0.9700 ± 0.0961 | ≥ 0.95 | – | met |
| SystemTickBenchmark | true | 1,000,000 | field / fieldBaseline | 1.4270 ± 0.0625 | ≥ 0.95 | – | met |
| OwnTickBenchmark | – | – | ownTick / groupTick | 0.8843 ± 0.0403 | ≥ 0.95 | – | **missed** |
| ProvidedValueBenchmark | – | 10,000 | accessor / accessorBaseline | 1.0475 ± 0.0246 | ≥ 0.90 | – | met |
| ProvidedValueBenchmark | – | 10,000 | field / fieldBaseline | 1.0105 ± 0.0521 | ≥ 0.90 | – | met |
| ProvidedValueBenchmark | – | 100,000 | accessor / accessorBaseline | 1.0699 ± 0.0391 | ≥ 0.95 | – | met |
| ProvidedValueBenchmark | – | 100,000 | field / fieldBaseline | 1.6339 ± 0.0692 | ≥ 0.95 | – | met |
| ProvidedValueBenchmark | – | 1,000,000 | accessor / accessorBaseline | 0.9349 ± 0.0848 | ≥ 0.95 | 0.9102 ± 0.0692 | **missed on rerun** |
| ProvidedValueBenchmark | – | 1,000,000 | field / fieldBaseline | 1.6022 ± 0.0874 | ≥ 0.95 | – | met |
| ObjectValueBenchmark | false | 100,000 | accessor / accessorBaseline | 1.0692 ± 0.0301 | ≥ 0.95 | – | met |
| ObjectValueBenchmark | false | 100,000 | field / fieldBaseline | 0.9726 ± 0.0325 | ≥ 0.95 | – | met |
| ObjectValueBenchmark | true | 100,000 | accessor / accessorBaseline | 1.1051 ± 0.0125 | ≥ 0.95 | – | met |
| ObjectValueBenchmark | true | 100,000 | field / fieldBaseline | 0.9913 ± 0.0199 | ≥ 0.95 | – | met |
| ProviderDispatchBenchmark | – | – | accessor / accessorBaseline | 0.9093 ± 0.0356 | ≥ 0.90 | – | met |
| ChangeDetectionBenchmark | ADDED_SPARSE | – | accessor / accessorBaseline | 1.2361 ± 0.7106 | ≥ 0.90 | – | met |
| ChangeDetectionBenchmark | ADDED_SPARSE | – | field / fieldBaseline | 0.6047 ± 0.1151 | ≥ 0.90 | – | **missed** |
| ChangeDetectionBenchmark | CHANGED_CLUSTERED | – | accessor / accessorBaseline | 0.8894 ± 0.0900 | ≥ 0.90 | 1.0583 ± 0.0866 | met on rerun |
| ChangeDetectionBenchmark | CHANGED_CLUSTERED | – | field / fieldBaseline | 0.8637 ± 0.0548 | ≥ 0.90 | 1.0205 ± 0.1327 | met on rerun |
| ChangeDetectionBenchmark | CHANGED_NONE | – | accessor / accessorBaseline | 16904.3927 ± 508.3343 | ≥ 50.00 | – | met |
| ChangeDetectionBenchmark | CHANGED_NONE | – | field / fieldBaseline | 15911.3987 ± 250.2081 | ≥ 50.00 | – | met |
| ChangeDetectionBenchmark | CHANGED_QUERY | – | accessor / accessorBaseline | 0.4399 ± 0.0640 | ≥ 0.90 | – | **missed** |
| ChangeDetectionBenchmark | CHANGED_QUERY | – | field / fieldBaseline | 0.3597 ± 0.0280 | ≥ 0.90 | – | **missed** |
| ChangeDetectionBenchmark | CHANGED_SPARSE | – | accessor / accessorBaseline | 0.9711 ± 0.2794 | ≥ 0.90 | – | met |
| ChangeDetectionBenchmark | CHANGED_SPARSE | – | field / fieldBaseline | 1.4139 ± 0.2251 | ≥ 0.90 | – | met |
| ChangeDetectionBenchmark | STORE_WRITE_TRACKED | – | accessor / accessorBaseline | 0.4425 ± 0.0203 | ≥ 0.85 | – | **missed** |
| ChangeDetectionBenchmark | STORE_WRITE_TRACKED | – | field / fieldBaseline | 0.4236 ± 0.0213 | ≥ 0.85 | – | **missed** |
| ChangeDetectionBenchmark | WRITE_TRACKED_100K | – | accessor / accessorBaseline | 0.8666 ± 0.0206 | ≥ 0.90 | – | **missed** |
| ChangeDetectionBenchmark | WRITE_TRACKED_100K | – | field / fieldBaseline | 0.9767 ± 0.0435 | ≥ 0.90 | – | met |
| ChangeDetectionBenchmark | WRITE_TRACKED_1M | – | accessor / accessorBaseline | 0.8473 ± 0.0276 | ≥ 0.90 | – | **missed** |
| ChangeDetectionBenchmark | WRITE_TRACKED_1M | – | field / fieldBaseline | 1.0015 ± 0.0345 | ≥ 0.90 | – | met |
| ObserverBenchmark | BETWEEN_TICKS | – | accessor / accessorBaseline | 0.0925 ± 0.0028 | ≥ 0.80 | – | **missed** |
| ObserverBenchmark | BETWEEN_TICKS | – | field / fieldBaseline | 0.0917 ± 0.0067 | ≥ 0.80 | – | **missed** |
| ObserverBenchmark | CASCADE | – | accessor / accessorBaseline | 0.2398 ± 0.0240 | ≥ 0.80 | – | **missed** |
| ObserverBenchmark | CASCADE | – | field / fieldBaseline | 0.2638 ± 0.0136 | ≥ 0.80 | – | **missed** |
| ObserverBenchmark | CHURN_OBSERVED | – | accessor / accessorBaseline | 0.2468 ± 0.0202 | ≥ 0.80 | – | **missed** |
| ObserverBenchmark | CHURN_OBSERVED | – | field / fieldBaseline | 0.2100 ± 0.0165 | ≥ 0.80 | – | **missed** |
| ObserverBenchmark | CHURN_UNOBSERVED | – | accessor / accessorBaseline | 0.9374 ± 0.0466 | ≥ 0.95 | 0.9984 ± 0.0735 | met on rerun |
| ObserverBenchmark | CHURN_UNOBSERVED | – | field / fieldBaseline | 0.9602 ± 0.0483 | ≥ 0.95 | – | met |
| RelationshipBenchmark | DESTROY_AND_RESPAWN | – | accessor / accessorBaseline | 0.1017 ± 0.0123 | ≥ 0.80 | – | **missed** |
| RelationshipBenchmark | DESTROY_AND_RESPAWN | – | field / fieldBaseline | 0.1070 ± 0.0095 | ≥ 0.80 | – | **missed** |
| RelationshipBenchmark | DESTROY_WITH_REMOVE | – | accessor / accessorBaseline | 0.1508 ± 0.0149 | ≥ 0.80 | – | **missed** |
| RelationshipBenchmark | DESTROY_WITH_REMOVE | – | field / fieldBaseline | 0.1729 ± 0.0112 | ≥ 0.80 | – | **missed** |
| RelationshipBenchmark | ITERATE_100K | – | accessor / accessorBaseline | 1.0070 ± 0.0406 | ≥ 0.90 | – | met |
| RelationshipBenchmark | ITERATE_100K | – | field / fieldBaseline | 1.0309 ± 0.0241 | ≥ 0.90 | – | met |
| RelationshipBenchmark | ITERATE_1M | – | accessor / accessorBaseline | 0.9603 ± 0.1122 | ≥ 0.90 | – | met |
| RelationshipBenchmark | ITERATE_1M | – | field / fieldBaseline | 0.9266 ± 0.0269 | ≥ 0.90 | – | met |
| RelationshipBenchmark | REPARENT | – | accessor / accessorBaseline | 0.3691 ± 0.0268 | ≥ 0.80 | – | **missed** |
| RelationshipBenchmark | REPARENT | – | field / fieldBaseline | 0.2836 ± 0.0131 | ≥ 0.80 | – | **missed** |
| RelationshipBenchmark | WALK_100K | – | accessor / accessorBaseline | 0.3865 ± 0.0318 | ≥ 0.90 | – | **missed** |
| RelationshipBenchmark | WALK_100K | – | field / fieldBaseline | 0.4877 ± 0.0272 | ≥ 0.90 | – | **missed** |
| RelationshipBenchmark | WALK_1M | – | accessor / accessorBaseline | 0.3799 ± 0.0081 | ≥ 0.90 | – | **missed** |
| RelationshipBenchmark | WALK_1M | – | field / fieldBaseline | 0.4937 ± 0.0191 | ≥ 0.90 | – | **missed** |
| TemplateBenchmark | SPAWN_COMMANDS | – | accessor / accessorBaseline | 0.3602 ± 0.0290 | ≥ 0.80 | – | **missed** |
| TemplateBenchmark | SPAWN_COMMANDS | – | field / fieldBaseline | 0.3274 ± 0.0168 | ≥ 0.80 | – | **missed** |
| TemplateBenchmark | SPAWN_OBSERVED_TRACKED | – | accessor / accessorBaseline | 0.3794 ± 0.0296 | ≥ 0.80 | – | **missed** |
| TemplateBenchmark | SPAWN_OBSERVED_TRACKED | – | field / fieldBaseline | 0.3860 ± 0.0322 | ≥ 0.80 | – | **missed** |
| TemplateBenchmark | SPAWN_WORLD | – | accessor / accessorBaseline | 0.3462 ± 0.0220 | ≥ 0.80 | – | **missed** |
| TemplateBenchmark | SPAWN_WORLD | – | field / fieldBaseline | 0.3386 ± 0.0289 | ≥ 0.80 | – | **missed** |

### Scores (ticks/s, ± JMH's 99.9 % error; first run)

| Benchmark | Workload | Entities | accessor | accessorBaseline | field | fieldBaseline | idiomaticBaseline |
|---|---|---:|---:|---:|---:|---:|---:|
| ActivationBenchmark | 0 | 10,000 | 4,392.8 ± 6,303.4 | 4,519.5 ± 6,514.0 | 4,550.2 ± 60.5 | 3,152.5 ± 71.4 | 12,933.8 ± 193.8 |
| ActivationBenchmark | 0 | 100,000 | 983.2 ± 41.2 | 1,069.6 ± 73.2 | 421.7 ± 6.5 | 298.0 ± 11.1 | 1,010.2 ± 24.0 |
| ActivationBenchmark | 16 | 10,000 | 8,986.6 ± 13,006.7 | 25,373.2 ± 683.0 | 9,168.3 ± 106.5 | 6,459.8 ± 118.5 | 25,163.5 ± 377.8 |
| ActivationBenchmark | 16 | 100,000 | 1,961.9 ± 63.3 | 2,195.8 ± 28.3 | 789.5 ± 89.1 | 617.2 ± 11.7 | 1,995.5 ± 113.9 |
| ActivationBenchmark | 32 | 10,000 | 95,848,958.0 ± 1,648,248.8 | 120,779,995.8 ± 2,019,107.0 | 95,788,097.4 ± 845,781.3 | 116,138,928.6 ± 4,232,810.3 | 117,962,748.2 ± 693,791.3 |
| ActivationBenchmark | 32 | 100,000 | 99,226,193.1 ± 790,629.7 | 120,403,073.8 ± 2,904,470.0 | 95,006,215.8 ± 3,154,682.1 | 124,958,442.7 ± 404,117.3 | 120,043,423.9 ± 2,868,533.5 |
| SystemTickBenchmark | false | 10,000 | 132,387.8 ± 190,048.5 | 139,472.1 ± 199,519.0 | 154,360.1 ± 2,070.7 | 143,484.8 ± 3,294.7 | 397,425.7 ± 6,482.2 |
| SystemTickBenchmark | false | 100,000 | 31,048.2 ± 544.1 | 31,517.1 ± 1,173.5 | 13,962.0 ± 118.0 | 9,323.2 ± 115.8 | 31,363.9 ± 495.1 |
| SystemTickBenchmark | false | 1,000,000 | 2,843.1 ± 156.9 | 3,055.5 ± 285.7 | 1,344.6 ± 10.5 | 943.7 ± 24.3 | 2,596.1 ± 179.0 |
| SystemTickBenchmark | true | 10,000 | 11,538.1 ± 519.7 | 139,960.0 ± 199,687.9 | 154,892.9 ± 2,181.6 | 148,454.7 ± 3,410.4 | 390,857.6 ± 8,201.8 |
| SystemTickBenchmark | true | 100,000 | 31,250.0 ± 372.5 | 32,668.2 ± 261.1 | 13,960.5 ± 98.8 | 9,228.0 ± 185.1 | 31,750.0 ± 584.3 |
| SystemTickBenchmark | true | 1,000,000 | 2,963.1 ± 102.5 | 3,054.8 ± 283.7 | 1,334.6 ± 46.7 | 935.2 ± 24.7 | 2,831.5 ± 189.9 |
| ProvidedValueBenchmark | – | 10,000 | 266,655.2 ± 4,198.9 | 254,565.0 ± 4,424.5 | 130,261.8 ± 4,914.2 | 128,904.5 ± 4,531.1 | 266,822.0 ± 13,466.7 |
| ProvidedValueBenchmark | – | 100,000 | 22,998.1 ± 806.7 | 21,495.9 ± 217.2 | 10,887.5 ± 422.5 | 6,663.6 ± 112.9 | 24,098.9 ± 613.4 |
| ProvidedValueBenchmark | – | 1,000,000 | 1,698.8 ± 107.6 | 1,817.1 ± 118.0 | 1,062.5 ± 52.6 | 663.2 ± 15.3 | 2,055.8 ± 95.0 |
| ObjectValueBenchmark | false | 100,000 | 30,139.2 ± 187.4 | 28,189.1 ± 775.3 | 14,670.4 ± 437.6 | 15,083.7 ± 225.9 | 30,070.4 ± 779.9 |
| ObjectValueBenchmark | true | 100,000 | 30,334.3 ± 258.0 | 27,448.9 ± 205.7 | 14,913.1 ± 252.8 | 15,044.5 ± 162.2 | 30,012.1 ± 284.7 |
| ProviderDispatchBenchmark | – | – | 8,230,783.5 ± 188,552.7 | 9,052,239.9 ± 286,878.8 | – | – | – |
| ChangeDetectionBenchmark | ADDED_SPARSE | – | 981.5 ± 411.5 | 794.0 ± 312.3 | 720.1 ± 87.4 | 1,190.8 ± 174.6 | 1,287.2 ± 66.7 |
| ChangeDetectionBenchmark | CHANGED_CLUSTERED | – | 6,289.8 ± 557.5 | 7,072.1 ± 344.5 | 7,161.8 ± 264.1 | 8,292.2 ± 428.0 | 9,861.1 ± 182.5 |
| ChangeDetectionBenchmark | CHANGED_NONE | – | 17,546,868.7 ± 271,093.2 | 1,038.0 ± 26.8 | 16,914,929.6 ± 256,212.0 | 1,063.1 ± 4.5 | 12,777,244.6 ± 462,549.2 |
| ChangeDetectionBenchmark | CHANGED_QUERY | – | 896.6 ± 64.6 | 2,038.1 ± 257.5 | 1,180.7 ± 55.1 | 3,282.3 ± 204.4 | 3,297.5 ± 92.3 |
| ChangeDetectionBenchmark | CHANGED_SPARSE | – | 2,268.8 ± 518.8 | 2,336.3 ± 407.9 | 3,010.8 ± 205.5 | 2,129.4 ± 306.2 | 3,248.8 ± 98.3 |
| ChangeDetectionBenchmark | STORE_WRITE_TRACKED | – | 1,063.6 ± 45.6 | 2,403.5 ± 39.8 | 1,096.4 ± 53.8 | 2,588.4 ± 27.8 | 1,096,491,866.5 ± 30,582,245.6 |
| ChangeDetectionBenchmark | WRITE_TRACKED_100K | – | 7,128.4 ± 126.2 | 8,225.8 ± 130.9 | 5,569.4 ± 194.0 | 5,702.2 ± 157.9 | 11,852.6 ± 98.5 |
| ChangeDetectionBenchmark | WRITE_TRACKED_1M | – | 636.7 ± 15.6 | 751.4 ± 16.2 | 529.0 ± 13.4 | 528.2 ± 12.3 | 1,093.9 ± 2.7 |
| ChangeDetectionBenchmark | WRITE_UNTRACKED_100K | – | 31,591.9 ± 737.3 | 33,507.8 ± 2,844.1 | 13,771.0 ± 135.9 | 11,416.9 ± 2,399.6 | 34,678.1 ± 497.4 |
| ChangeDetectionBenchmark | WRITE_UNTRACKED_1M | – | 2,619.1 ± 151.1 | 2,694.4 ± 105.4 | 1,337.7 ± 48.4 | 976.3 ± 16.3 | 3,113.3 ± 51.8 |
| ObserverBenchmark | BETWEEN_TICKS | – | 5,152.3 ± 119.0 | 55,686.8 ± 1,103.2 | 5,047.2 ± 349.8 | 55,063.0 ± 1,229.0 | 55,887.9 ± 703.4 |
| ObserverBenchmark | CASCADE | – | 1,141.6 ± 40.1 | 4,759.6 ± 445.1 | 1,184.3 ± 48.8 | 4,489.7 ± 140.5 | 4,893.4 ± 184.4 |
| ObserverBenchmark | CHURN_OBSERVED | – | 2,258.6 ± 161.2 | 9,151.4 ± 370.0 | 1,838.1 ± 110.3 | 8,751.0 ± 444.3 | 9,289.4 ± 786.2 |
| ObserverBenchmark | CHURN_UNOBSERVED | – | 2,412.2 ± 75.3 | 2,573.3 ± 99.7 | 2,074.4 ± 68.4 | 2,160.4 ± 82.1 | 2,555.9 ± 47.0 |
| RelationshipBenchmark | DESTROY_AND_RESPAWN | – | 1,930.5 ± 177.2 | 18,988.1 ± 1,502.2 | 2,126.5 ± 145.1 | 19,879.2 ± 1,119.9 | 18,661.8 ± 1,761.4 |
| RelationshipBenchmark | DESTROY_BETWEEN_TICKS | – | 38,383.4 ± 2,267.0 | 296,477.3 ± 49,855.6 | 41,407.2 ± 956.8 | 289,061.4 ± 42,780.1 | 253,214.5 ± 50,727.3 |
| RelationshipBenchmark | DESTROY_WITH_REMOVE | – | 1,652.6 ± 76.5 | 10,958.4 ± 960.4 | 1,888.9 ± 116.0 | 10,925.2 ± 227.1 | 10,981.1 ± 549.1 |
| RelationshipBenchmark | ITERATE_100K | – | 32,345.0 ± 756.7 | 32,121.5 ± 1,055.3 | 14,943.6 ± 67.2 | 14,495.6 ± 332.0 | 31,884.6 ± 331.8 |
| RelationshipBenchmark | ITERATE_1M | – | 2,806.0 ± 239.8 | 2,922.1 ± 232.7 | 1,221.1 ± 30.6 | 1,317.8 ± 19.3 | 2,792.2 ± 146.8 |
| RelationshipBenchmark | REPARENT | – | 3,434.0 ± 159.4 | 9,304.8 ± 521.1 | 2,598.1 ± 92.5 | 9,162.4 ± 271.2 | 9,535.2 ± 418.5 |
| RelationshipBenchmark | WALK_100K | – | 271.5 ± 21.8 | 702.5 ± 12.5 | 345.9 ± 15.0 | 709.3 ± 24.9 | 800.9 ± 11.8 |
| RelationshipBenchmark | WALK_1M | – | 27.0 ± 0.4 | 71.0 ± 1.1 | 32.6 ± 0.9 | 66.1 ± 1.7 | 77.1 ± 4.1 |
| TemplateBenchmark | SPAWN_COMMANDS | – | 2,342.3 ± 127.3 | 6,502.7 ± 387.3 | 2,035.4 ± 80.7 | 6,216.8 ± 202.0 | 6,357.8 ± 494.4 |
| TemplateBenchmark | SPAWN_OBSERVED_TRACKED | – | 1,880.1 ± 89.9 | 4,954.9 ± 304.6 | 1,780.7 ± 109.6 | 4,612.8 ± 259.3 | 5,247.8 ± 219.6 |
| TemplateBenchmark | SPAWN_VERSUS_ADDS | – | 2,114.1 ± 87.6 | 6,196.7 ± 328.6 | 1,925.2 ± 83.9 | 6,656.8 ± 699.3 | 6,457.7 ± 400.8 |
| TemplateBenchmark | SPAWN_WORLD | – | 3,971.5 ± 120.5 | 11,472.1 ± 642.4 | 3,866.1 ± 59.4 | 11,418.0 ± 959.9 | 11,545.3 ± 1,300.6 |

### Reported ratios (first run)

| Benchmark | Workload | Entities | accessor / idiomaticBaseline | field / idiomaticBaseline | accessor / field |
|---|---|---:|---:|---:|---:|
| ActivationBenchmark | 0 | 10,000 | 0.3396 ± 0.4874 | 0.3518 ± 0.0070 | 0.9654 ± 1.3854 |
| ActivationBenchmark | 0 | 100,000 | 0.9733 ± 0.0469 | 0.4174 ± 0.0118 | 2.3317 ± 0.1041 |
| ActivationBenchmark | 16 | 10,000 | 0.3571 ± 0.5169 | 0.3644 ± 0.0069 | 0.9802 ± 1.4187 |
| ActivationBenchmark | 16 | 100,000 | 0.9831 ± 0.0644 | 0.3956 ± 0.0500 | 2.4850 ± 0.2916 |
| ActivationBenchmark | 32 | 10,000 | 0.8125 ± 0.0148 | 0.8120 ± 0.0086 | 1.0006 ± 0.0193 |
| ActivationBenchmark | 32 | 100,000 | 0.8266 ± 0.0208 | 0.7914 ± 0.0324 | 1.0444 ± 0.0357 |
| SystemTickBenchmark | false | 10,000 | 0.3331 ± 0.4782 | 0.3884 ± 0.0082 | 0.8577 ± 1.2313 |
| SystemTickBenchmark | false | 100,000 | 0.9899 ± 0.0233 | 0.4452 ± 0.0080 | 2.2238 ± 0.0433 |
| SystemTickBenchmark | false | 1,000,000 | 1.0951 ± 0.0967 | 0.5179 ± 0.0359 | 2.1145 ± 0.1179 |
| SystemTickBenchmark | true | 10,000 | 0.0295 ± 0.0015 | 0.3963 ± 0.0100 | 0.0745 ± 0.0035 |
| SystemTickBenchmark | true | 100,000 | 0.9843 ± 0.0216 | 0.4397 ± 0.0087 | 2.2385 ± 0.0310 |
| SystemTickBenchmark | true | 1,000,000 | 1.0465 ± 0.0790 | 0.4713 ± 0.0357 | 2.2202 ± 0.1092 |
| ProvidedValueBenchmark | – | 10,000 | 0.9994 ± 0.0528 | 0.4882 ± 0.0308 | 2.0471 ± 0.0837 |
| ProvidedValueBenchmark | – | 100,000 | 0.9543 ± 0.0414 | 0.4518 ± 0.0210 | 2.1123 ± 0.1105 |
| ProvidedValueBenchmark | – | 1,000,000 | 0.8263 ± 0.0648 | 0.5168 ± 0.0350 | 1.5988 ± 0.1285 |
| ObjectValueBenchmark | false | 100,000 | 1.0023 ± 0.0267 | 0.4879 ± 0.0193 | 2.0544 ± 0.0626 |
| ObjectValueBenchmark | true | 100,000 | 1.0107 ± 0.0129 | 0.4969 ± 0.0097 | 2.0341 ± 0.0386 |
| ChangeDetectionBenchmark | ADDED_SPARSE | – | 0.7625 ± 0.3221 | 0.5594 ± 0.0738 | 1.3631 ± 0.5949 |
| ChangeDetectionBenchmark | CHANGED_CLUSTERED | – | 0.6378 ± 0.0578 | 0.7263 ± 0.0300 | 0.8782 ± 0.0843 |
| ChangeDetectionBenchmark | CHANGED_NONE | – | 1.3733 ± 0.0541 | 1.3238 ± 0.0520 | 1.0374 ± 0.0224 |
| ChangeDetectionBenchmark | CHANGED_QUERY | – | 0.2719 ± 0.0210 | 0.3580 ± 0.0195 | 0.7594 ± 0.0652 |
| ChangeDetectionBenchmark | CHANGED_SPARSE | – | 0.6983 ± 0.1611 | 0.9267 ± 0.0692 | 0.7536 ± 0.1798 |
| ChangeDetectionBenchmark | STORE_WRITE_TRACKED | – | 0.0000 ± 0.0000 | 0.0000 ± 0.0000 | 0.9701 ± 0.0632 |
| ChangeDetectionBenchmark | WRITE_TRACKED_100K | – | 0.6014 ± 0.0118 | 0.4699 ± 0.0168 | 1.2799 ± 0.0500 |
| ChangeDetectionBenchmark | WRITE_TRACKED_1M | – | 0.5820 ± 0.0143 | 0.4835 ± 0.0123 | 1.2036 ± 0.0425 |
| ChangeDetectionBenchmark | WRITE_UNTRACKED_100K | – | 0.9110 ± 0.0250 | 0.3971 ± 0.0069 | 2.2941 ± 0.0581 |
| ChangeDetectionBenchmark | WRITE_UNTRACKED_1M | – | 0.8413 ± 0.0505 | 0.4297 ± 0.0171 | 1.9579 ± 0.1333 |
| ObserverBenchmark | BETWEEN_TICKS | – | 0.0922 ± 0.0024 | 0.0903 ± 0.0064 | 1.0208 ± 0.0746 |
| ObserverBenchmark | CASCADE | – | 0.2333 ± 0.0120 | 0.2420 ± 0.0135 | 0.9639 ± 0.0521 |
| ObserverBenchmark | CHURN_OBSERVED | – | 0.2431 ± 0.0269 | 0.1979 ± 0.0205 | 1.2288 ± 0.1146 |
| ObserverBenchmark | CHURN_UNOBSERVED | – | 0.9438 ± 0.0342 | 0.8116 ± 0.0306 | 1.1628 ± 0.0528 |
| RelationshipBenchmark | DESTROY_AND_RESPAWN | – | 0.1034 ± 0.0136 | 0.1140 ± 0.0133 | 0.9078 ± 0.1038 |
| RelationshipBenchmark | DESTROY_BETWEEN_TICKS | – | 0.1516 ± 0.0317 | 0.1635 ± 0.0330 | 0.9270 ± 0.0588 |
| RelationshipBenchmark | DESTROY_WITH_REMOVE | – | 0.1505 ± 0.0103 | 0.1720 ± 0.0136 | 0.8749 ± 0.0673 |
| RelationshipBenchmark | ITERATE_100K | – | 1.0144 ± 0.0260 | 0.4687 ± 0.0053 | 2.1645 ± 0.0516 |
| RelationshipBenchmark | ITERATE_1M | – | 1.0049 ± 0.1008 | 0.4373 ± 0.0255 | 2.2979 ± 0.2047 |
| RelationshipBenchmark | REPARENT | – | 0.3601 ± 0.0230 | 0.2725 ± 0.0154 | 1.3217 ± 0.0773 |
| RelationshipBenchmark | WALK_100K | – | 0.3390 ± 0.0276 | 0.4319 ± 0.0198 | 0.7848 ± 0.0716 |
| RelationshipBenchmark | WALK_1M | – | 0.3500 ± 0.0192 | 0.4234 ± 0.0255 | 0.8266 ± 0.0267 |
| TemplateBenchmark | SPAWN_COMMANDS | – | 0.3684 ± 0.0350 | 0.3201 ± 0.0279 | 1.1507 ± 0.0774 |
| TemplateBenchmark | SPAWN_OBSERVED_TRACKED | – | 0.3583 ± 0.0228 | 0.3393 ± 0.0253 | 1.0558 ± 0.0823 |
| TemplateBenchmark | SPAWN_VERSUS_ADDS | – | 0.3274 ± 0.0244 | 0.2981 ± 0.0226 | 1.0981 ± 0.0660 |
| TemplateBenchmark | SPAWN_WORLD | – | 0.3440 ± 0.0401 | 0.3349 ± 0.0381 | 1.0273 ± 0.0349 |

### OrderBenchmark (ms per computation, single shot after warm-up; first run)

Gate: under 10 ms at 10,000 systems. Allocation is reported only, by a `-prof gc` run.

| Systems | Time | Result |
|---:|---:|---|
| 1,000 | 0.936 ± 0.212 | – |
| 10,000 | 3.873 ± 0.469 | met |
| 1,000 | 2.266 ± 0.452 | – |
| 10,000 | 17.962 ± 0.980 | **missed** |

### Cross-cell and cost gates (first run)

| Gate | Value | Threshold | Result |
|---|---:|---:|---|
| ActivationBenchmark at 10,000, ns per inactive system | 0.2382 | ≤ 2.00 | met |
| ActivationBenchmark at 100,000, ns per inactive system | 0.2295 | ≤ 2.00 | met |
| ChangeDetectionBenchmark WRITE_TRACKED_100K / WRITE_UNTRACKED_100K, accessor | 0.2256 | ≥ 0.80 | **missed** |
| ChangeDetectionBenchmark WRITE_TRACKED_100K / WRITE_UNTRACKED_100K, field | 0.4044 | ≥ 0.80 | **missed** |
| ChangeDetectionBenchmark WRITE_TRACKED_1M / WRITE_UNTRACKED_1M, accessor | 0.2431 | ≥ 0.80 | **missed** |
| ChangeDetectionBenchmark WRITE_TRACKED_1M / WRITE_UNTRACKED_1M, field | 0.3954 | ≥ 0.80 | **missed** |
| TemplateBenchmark SPAWN_COMMANDS / SPAWN_VERSUS_ADDS, accessor | 1.1079 | ≥ 2.00 | **missed** |
| TemplateBenchmark SPAWN_COMMANDS / SPAWN_VERSUS_ADDS, field | 1.0573 | ≥ 2.00 | **missed** |

### Other scores (ops/s, ± JMH's 99.9 % error; first run)

| Benchmark | Workload | Entities | Method | Score |
|---|---|---:|---|---:|
| ActivationBenchmark | 0 | 10,000 | emptyGroup | 343,226,809.4 ± 13,498,030.4 |
| ActivationBenchmark | 0 | 100,000 | emptyGroup | 360,907,548.4 ± 7,471,297.4 |
| ActivationBenchmark | 16 | 10,000 | emptyGroup | 346,517,712.1 ± 9,765,077.4 |
| ActivationBenchmark | 16 | 100,000 | emptyGroup | 364,743,074.8 ± 3,570,103.3 |
| ActivationBenchmark | 32 | 10,000 | emptyGroup | 355,591,942.8 ± 8,641,988.7 |
| ActivationBenchmark | 32 | 100,000 | emptyGroup | 365,629,482.3 ± 3,661,110.8 |
| OwnTickBenchmark | – | – | groupTick | 190,787,807.1 ± 5,794,842.9 |
| OwnTickBenchmark | – | – | ownTick | 168,719,029.8 ± 5,729,492.4 |
| ToggleBenchmark | – | – | betweenTicks | 599,634,787.9 ± 12,452,783.1 |
| ToggleBenchmark | – | – | recorded | 21,281,436.1 ± 1,246,300.5 |
| ProvidedValueBenchmark | – | 10,000 | accessorHostField | 260,215.2 ± 4,887.3 |
| ProvidedValueBenchmark | – | 10,000 | fieldHostField | 129,463.5 ± 3,031.9 |
| ProvidedValueBenchmark | – | 100,000 | accessorHostField | 22,699.0 ± 361.3 |
| ProvidedValueBenchmark | – | 100,000 | fieldHostField | 10,916.7 ± 225.7 |
| ProvidedValueBenchmark | – | 1,000,000 | accessorHostField | 1,766.9 ± 76.2 |
| ProvidedValueBenchmark | – | 1,000,000 | fieldHostField | 1,051.7 ± 42.2 |
| ObjectValueBenchmark | false | 100,000 | accessorHostField | 28,310.3 ± 483.2 |
| ObjectValueBenchmark | false | 100,000 | fieldHostField | 14,986.0 ± 308.7 |
| ObjectValueBenchmark | true | 100,000 | accessorHostField | 28,111.3 ± 588.7 |
| ObjectValueBenchmark | true | 100,000 | fieldHostField | 15,436.5 ± 322.5 |

### Method

- A ratio is mean score / mean score; its relative error is √((e₁/s₁)² + (e₂/s₂)²), where e is JMH's error (the half-width of its 99.9 % confidence interval).
- A ratio that misses its threshold by less than its error is rerun once (the cell's every method, in a new session), and the rerun decides.
- `idiomaticBaseline` indexes the accessor shape's columns directly; `accessor` / `field` compares the shapes.
- `EmptyCommandsBenchmark`'s `commands` parameter is part of its methods' names, so `with` and `without` form one cell: they run in the same session, and are rerun together.


## Run 1: Milestones 1 to 4's gated ratios

### Gated ratios

| Benchmark | Workload | Entities | Ratio | Value | Threshold | Rerun | Result |
|---|---|---:|---|---:|---:|---:|---|
| IterationBenchmark | false | 10,000 | accessor / accessorBaseline | 0.6629 ± 0.4954 | ≥ 0.90 | 0.9690 ± 0.0262 | met on rerun |
| IterationBenchmark | false | 10,000 | field / fieldBaseline | 0.9824 ± 0.0285 | ≥ 0.90 | – | met |
| IterationBenchmark | false | 100,000 | accessor / accessorBaseline | 0.9363 ± 0.0592 | ≥ 0.95 | 0.9677 ± 0.0365 | met on rerun |
| IterationBenchmark | false | 100,000 | field / fieldBaseline | 1.3997 ± 0.0683 | ≥ 0.95 | – | met |
| IterationBenchmark | false | 1,000,000 | accessor / accessorBaseline | 0.8022 ± 0.0533 | ≥ 0.95 | – | **missed** |
| IterationBenchmark | false | 1,000,000 | field / fieldBaseline | 1.4431 ± 0.0949 | ≥ 0.95 | – | met |
| IterationBenchmark | true | 10,000 | accessor / accessorBaseline | 1.0099 ± 0.0329 | ≥ 0.90 | – | met |
| IterationBenchmark | true | 10,000 | field / fieldBaseline | 0.9995 ± 0.0238 | ≥ 0.90 | – | met |
| IterationBenchmark | true | 100,000 | accessor / accessorBaseline | 0.8314 ± 0.0338 | ≥ 0.95 | – | **missed** |
| IterationBenchmark | true | 100,000 | field / fieldBaseline | 1.1974 ± 0.0432 | ≥ 0.95 | – | met |
| IterationBenchmark | true | 1,000,000 | accessor / accessorBaseline | 0.8805 ± 0.0405 | ≥ 0.95 | – | **missed** |
| IterationBenchmark | true | 1,000,000 | field / fieldBaseline | 1.3686 ± 0.0461 | ≥ 0.95 | – | met |
| FragmentationBenchmark | – | 100,000 | accessor / accessorBaseline | 0.9474 ± 0.0427 | ≥ 0.90 | – | met |
| FragmentationBenchmark | – | 100,000 | field / fieldBaseline | 0.9936 ± 0.0497 | ≥ 0.90 | – | met |
| FragmentationBenchmark | – | 1,000,000 | accessor / accessorBaseline | 1.0766 ± 0.1054 | ≥ 0.90 | – | met |
| FragmentationBenchmark | – | 1,000,000 | field / fieldBaseline | 0.9865 ± 0.0442 | ≥ 0.90 | – | met |
| FieldKindsBenchmark | MIXED | 100,000 | accessor / accessorBaseline | 0.9189 ± 0.0286 | ≥ 0.95 | – | **missed** |
| FieldKindsBenchmark | MIXED | 100,000 | field / fieldBaseline | 2.9756 ± 0.1219 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | MIXED | 1,000,000 | accessor / accessorBaseline | 0.9542 ± 0.0770 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | MIXED | 1,000,000 | field / fieldBaseline | 2.6016 ± 0.1128 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 100,000 | accessor / accessorBaseline | 1.0080 ± 0.0298 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 100,000 | field / fieldBaseline | 1.0700 ± 0.0758 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 1,000,000 | accessor / accessorBaseline | 1.0572 ± 0.0397 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 1,000,000 | field / fieldBaseline | 0.9990 ± 0.0760 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 100,000 | accessor / accessorBaseline | 1.0216 ± 0.0296 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 100,000 | field / fieldBaseline | 0.9928 ± 0.0300 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 1,000,000 | accessor / accessorBaseline | 1.0279 ± 0.0242 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 1,000,000 | field / fieldBaseline | 1.0352 ± 0.0577 | ≥ 0.95 | – | met |
| StoreAccessBenchmark | – | 100,000 | accessor / accessorBaseline | 0.9022 ± 0.1521 | ≥ 0.90 | – | met |
| StoreAccessBenchmark | – | 100,000 | field / fieldBaseline | 0.9488 ± 0.0362 | ≥ 0.90 | – | met |
| StoreAccessBenchmark | – | 1,000,000 | accessor / accessorBaseline | 0.9709 ± 0.0975 | ≥ 0.90 | – | met |
| StoreAccessBenchmark | – | 1,000,000 | field / fieldBaseline | 1.0246 ± 0.1490 | ≥ 0.90 | – | met |
| AspectFilterBenchmark | – | 10,000 | accessor / accessorBaseline | 0.8675 ± 0.0247 | ≥ 0.90 | – | **missed** |
| AspectFilterBenchmark | – | 10,000 | field / fieldBaseline | 1.1109 ± 0.1101 | ≥ 0.90 | – | met |
| AspectFilterBenchmark | – | 100,000 | accessor / accessorBaseline | 0.9883 ± 0.0148 | ≥ 0.95 | – | met |
| AspectFilterBenchmark | – | 100,000 | field / fieldBaseline | 1.1430 ± 0.0263 | ≥ 0.95 | – | met |
| AspectFilterBenchmark | – | 1,000,000 | accessor / accessorBaseline | 1.0352 ± 0.0263 | ≥ 0.95 | – | met |
| AspectFilterBenchmark | – | 1,000,000 | field / fieldBaseline | 1.1466 ± 0.0259 | ≥ 0.95 | – | met |
| OptionalComponentBenchmark | – | 100,000 | accessor / accessorBaseline | 1.0713 ± 0.0228 | ≥ 0.95 | – | met |
| OptionalComponentBenchmark | – | 100,000 | field / fieldBaseline | 1.2432 ± 0.0267 | ≥ 0.95 | – | met |
| OptionalComponentBenchmark | – | 1,000,000 | accessor / accessorBaseline | 1.0511 ± 0.0328 | ≥ 0.95 | – | met |
| OptionalComponentBenchmark | – | 1,000,000 | field / fieldBaseline | 1.2643 ± 0.0385 | ≥ 0.95 | – | met |
| QueryBenchmark | SCAN | 1,000 | accessor / accessorBaseline | 0.1505 ± 0.0030 | ≥ 0.10 | – | met |
| QueryBenchmark | SCAN | 1,000 | field / fieldBaseline | 0.2156 ± 0.0228 | ≥ 0.10 | – | met |
| QueryLookupBenchmark | CONTAINS, PARAMETER | 100,000 | accessor / accessorBaseline | 0.9274 ± 0.0430 | ≥ 0.90 | – | met |
| QueryLookupBenchmark | CONTAINS, WORLD | 100,000 | accessor / accessorBaseline | 0.9278 ± 0.0382 | ≥ 0.90 | – | met |
| QueryLookupBenchmark | COUNT, PARAMETER | 100,000 | accessor / accessorBaseline | 0.9531 ± 0.0225 | ≥ 0.90 | – | met |
| QueryLookupBenchmark | COUNT, WORLD | 100,000 | accessor / accessorBaseline | 0.8203 ± 0.2497 | ≥ 0.90 | 0.8324 ± 0.2398 | **missed on rerun** |
| CursorScanBenchmark | – | 100,000 | accessor / accessorBaseline | 0.3227 ± 0.0410 | ≥ 0.20 | – | met |
| CursorScanBenchmark | – | 100,000 | field / fieldBaseline | 0.2951 ± 0.0266 | ≥ 0.20 | – | met |
| NoEntitySystemBenchmark | – | – | accessor / accessorBaseline | 0.8895 ± 0.0216 | ≥ 0.90 | 0.9145 ± 0.0376 | met on rerun |
| IntervalSystemBenchmark | – | 10,000 | accessor / accessorBaseline | 0.6780 ± 0.5066 | ≥ 0.95 | 1.4933 ± 1.1198 | met on rerun |
| IntervalSystemBenchmark | – | 10,000 | field / fieldBaseline | 1.0182 ± 0.0263 | ≥ 0.95 | – | met |
| IntervalSystemBenchmark | – | 100,000 | accessor / accessorBaseline | 0.9975 ± 0.0197 | ≥ 0.95 | – | met |
| IntervalSystemBenchmark | – | 100,000 | field / fieldBaseline | 1.1806 ± 0.2075 | ≥ 0.95 | – | met |
| IntervalSystemBenchmark | – | 1,000,000 | accessor / accessorBaseline | 0.8657 ± 0.0721 | ≥ 0.95 | – | **missed** |
| IntervalSystemBenchmark | – | 1,000,000 | field / fieldBaseline | 1.3305 ± 0.0875 | ≥ 0.95 | – | met |
| PhasedGroupBenchmark | – | 100,000 | library / shapeBaseline | 1.3953 ± 0.1069 | ≥ 0.95 | – | met |
| GroupOverheadBenchmark | – | 100 | accessor / accessorBaseline | 1.1142 ± 0.1051 | ≥ 0.90 | – | met |
| EmptyCommandsBenchmark | – | 100 | accessor (with) / accessor (without) | 0.9892 ± 0.0736 | ≥ 0.95 | – | met |
| CommandsBenchmark | ONE_PERCENT | 100,000 | library / shapeBaseline | 0.4920 ± 0.0383 | ≥ 0.45 | – | met |
| CommandsBenchmark | TEN_PERCENT | 100,000 | library / shapeBaseline | 0.3901 ± 0.0678 | ≥ 0.35 | – | met |
| WorldChurnBenchmark | – | 100,000 | typed / generic | 1.0758 ± 0.0214 | ≥ 0.95 | – | met |

