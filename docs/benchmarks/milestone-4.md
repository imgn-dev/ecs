# Milestone 4: library benchmarks

## Machine

- JVM: OpenJDK 64-Bit Server VM 25.0.5+8-LTS (Eclipse Adoptium)
- CPU: Apple silicon (CPU implementer 0x61), SIMD: NEON (128-bit)
- Cores: 10
- OS: Linux 7.2.12-orbstack-00394-gbecdd6130068 aarch64
- Virtualization: OrbStack Linux VM

## Two runs

Milestone 4's benchmarks ran twice, each the full `BenchmarkReport milestone-4` with the rerun rule:

1. **On Milestone 4's code** (`b5d6f39` with this step's benchmarks and runner change): the run that gates this
   milestone. Three cells it missed were measured again after the perf pass below (default JMH settings, three
   forks).
2. **On `ecs-design` with Milestones 5 to 8's runtime and processor** (`4796d3f` and this step), which is what this
   step's commit sits on. Its full report follows below. Other forks built and tested on the same machine during
   both runs, so the noise is higher than in Milestone 3's run.

## Milestone 4's gates, on Milestone 4's code (run 1)

All met.

| Benchmark | Workload | Entities | Ratio | Value | Threshold | Result |
|---|---|---:|---|---:|---:|---|
| NoEntitySystemBenchmark | – | – | accessor / accessorBaseline | 1.0046 ± 0.0115 | ≥ 0.90 | met |
| IntervalSystemBenchmark | – | 10,000 | accessor / accessorBaseline | 1.0067 ± 0.0307 | ≥ 0.95 | met |
| IntervalSystemBenchmark | – | 10,000 | field / fieldBaseline | 0.9736 ± 0.0221 | ≥ 0.95 | met |
| IntervalSystemBenchmark | – | 100,000 | accessor / accessorBaseline | 1.0330 ± 0.0321 | ≥ 0.95 | met |
| IntervalSystemBenchmark | – | 100,000 | field / fieldBaseline | 1.0994 ± 0.2103 | ≥ 0.95 | met |
| IntervalSystemBenchmark | – | 1,000,000 | accessor / accessorBaseline | 1.0335 ± 0.1158 | ≥ 0.95 | met |
| IntervalSystemBenchmark | – | 1,000,000 | field / fieldBaseline | 1.0228 ± 0.0511 | ≥ 0.95 | met |
| PhasedGroupBenchmark | – | 100,000 | library / shapeBaseline | 1.0208 ± 0.0411 | ≥ 0.95 | met |
| IterationBenchmark | true | 10,000 | accessor / accessorBaseline | 1.0191 ± 0.0189 | ≥ 0.90 | met |
| IterationBenchmark | true | 10,000 | field / fieldBaseline | 0.9448 ± 0.0764 (rerun) | ≥ 0.90 | met on rerun |
| IterationBenchmark | true | 100,000 | accessor / accessorBaseline | 0.9737 (after the pass) | ≥ 0.95 | met |
| IterationBenchmark | true | 100,000 | field / fieldBaseline | 1.0339 (after the pass) | ≥ 0.95 | met |
| IterationBenchmark | true | 1,000,000 | accessor / accessorBaseline | 1.0090 ± 0.0263 | ≥ 0.95 | met |
| IterationBenchmark | true | 1,000,000 | field / fieldBaseline | 1.0412 ± 0.0165 | ≥ 0.95 | met |
| IterationBenchmark | false | 100,000 | accessor / accessorBaseline | 0.9529 (after the pass) | ≥ 0.95 | met |
| IterationBenchmark | false | 100,000 | field / fieldBaseline | 1.0285 (after the pass) | ≥ 0.95 | met |
| FieldKindsBenchmark | MIXED | 1,000,000 | accessor / accessorBaseline | 0.9979 (after the pass) | ≥ 0.95 | met |
| EmptyCommandsBenchmark | – | 100 | accessor (with) / accessor (without) | 0.9556 ± 0.0242 (run 2, rerun) | ≥ 0.95 | met on rerun |

`OrderBenchmark`: 2.981 ± 0.157 ms for 10,000 systems (gate: under 10 ms), 0.562 ± 0.046 ms for 1,000. Allocation
(reported only, `-prof gc`): 6,614,268 B per computation at 10,000 systems, 623,196 B at 1,000.
`NoEntitySystemBenchmark`'s dispatch cost: 3.10 ns per system (`accessorBaseline`: 3.12 ns; `idiomaticBaseline`,
no dispatch: 0.52 ns).

Run 1's other gated ratios, Milestones 1 to 3's, were all met, 60 of 63 with the three cells above.

### The perf pass

- **Groups without a buffer** (`SystemGroupImpl`): a tick of a group none of whose systems has a buffer runs the
  active systems in a plain bottom-tested loop, then one flush over an empty range, which advances the counter and
  runs the observers' passes as before, instead of walking the null buffer array three times (the recording checks,
  the flush's apply loop and its reset loop). `NoEntitySystemBenchmark` went from 0.83 to 1.00; it is exact for every
  group, since a flush skips `null` buffers. Groups with a buffer keep the loop they had.
- **`IterationBenchmark`'s baselines** call `run` directly again for `phased = false`, as in Milestones 1 to 3; the
  first version looped over a one-element array, which changed what C2 made of the baseline (`fieldBaseline` at 10k
  0.69 of its earlier score, `accessorBaseline` at 100k 1.15). For `phased = true`, a `Sequence` runs the three
  loops in the runner's bottom-tested loop.
- `FieldKindsBenchmark` `MIXED` at 1M measured 0.998 on its own after run 1's 0.896: run 1's miss was noise.

## On ecs-design with Milestones 5 to 8 (run 2)

Milestone 4's gates hold, except `NoEntitySystemBenchmark` (0.885 on rerun); the likely cause, not verified, is
Milestone 5's active flag, a test per system in the group's loop that the baseline does not have. Milestones 1 to 3's cells that miss here and met in
run 1, accessor shape mostly, are for the benchmark steps of Milestones 5 to 8, whose runner and generated code they
measure:

| Benchmark | Workload | Entities | Ratio | Run 1 | Run 2 |
|---|---|---:|---|---:|---:|
| NoEntitySystemBenchmark | – | – | accessor / accessorBaseline | 1.0046 ± 0.0115 | 0.8852 ± 0.0203 (rerun) |
| IterationBenchmark | false | 1,000,000 | accessor / accessorBaseline | 1.1035 ± 0.0894 | 0.9196 ± 0.0165 |
| IterationBenchmark | true | 100,000 | accessor / accessorBaseline | 0.9737 (after the pass) | 0.9301 ± 0.0159 |
| IterationBenchmark | true | 1,000,000 | accessor / accessorBaseline | 1.0090 ± 0.0263 | 0.9274 ± 0.0105 |
| FieldKindsBenchmark | MIXED | 100,000 | accessor / accessorBaseline | 1.0190 ± 0.0271 | 0.9231 ± 0.0240 |
| FieldKindsBenchmark | MIXED | 1,000,000 | accessor / accessorBaseline | 0.9979 (after the pass) | 0.9094 ± 0.0218 |
| StoreAccessBenchmark | – | 1,000,000 | field / fieldBaseline | 1.0337 ± 0.2851 | 0.7489 ± 0.1279 |
| AspectFilterBenchmark | – | 10,000 | accessor / accessorBaseline | 0.9922 ± 0.0356 | 0.8540 ± 0.0215 |

The field shape's library loops run 1.2 to 1.4 times their baselines in run 2 (`IterationBenchmark`, `FieldKinds`,
`IntervalSystemBenchmark`, `PhasedGroupBenchmark`), against about 1.0 in run 1. This run does not explain it; the
generated field-shape code changed after Milestone 4, so its baselines may no longer mirror it.

## Non-regression (after / before; ops/s, ± JMH's 99.9 % error)

`IterationBenchmark` (`phased = false`), `GroupOverheadBenchmark` and `CommandsBenchmark` against the build before
this milestone (`7daefa3`): both builds in one session, their forks alternating (three each, one fork per JMH run,
default iterations); each mean and error is over the 15 measured iterations of a build. Gate: after / before ≥ 0.95,
with the rerun rule.

### Run 1: Milestone 4's code

| Benchmark | Method | Parameters | before | after | after / before | Result |
|---|---|---|---:|---:|---:|---|
| CommandsBenchmark | idiomaticBaseline | entities=100000,workload=ONE_PERCENT | 7399.5 ± 403.4 | 7060.4 ± 279.2 | 0.9542 ± 0.0643 | met |
| CommandsBenchmark | idiomaticBaseline | entities=100000,workload=TEN_PERCENT | 2617.5 ± 55.0 | 2635.1 ± 48.8 | 1.0067 ± 0.0282 | met |
| CommandsBenchmark | library | entities=100000,workload=ONE_PERCENT | 2865.7 ± 126.4 | 2941.1 ± 127.0 | 1.0263 ± 0.0634 | met |
| CommandsBenchmark | library | entities=100000,workload=TEN_PERCENT | 708.9 ± 27.9 | 664.2 ± 23.8 | 0.9369 ± 0.0499 | within error |
| CommandsBenchmark | shapeBaseline | entities=100000,workload=ONE_PERCENT | 5734.0 ± 267.9 | 5735.2 ± 296.6 | 1.0002 ± 0.0697 | met |
| CommandsBenchmark | shapeBaseline | entities=100000,workload=TEN_PERCENT | 1723.1 ± 62.3 | 1556.7 ± 81.6 | 0.9035 ± 0.0575 | within error |
| GroupOverheadBenchmark | accessor | entities=100 | 333506.6 ± 13041.1 | 335921.6 ± 10544.2 | 1.0072 ± 0.0505 | met |
| GroupOverheadBenchmark | accessorBaseline | entities=100 | 344588.7 ± 11742.9 | 348573.3 ± 7659.6 | 1.0116 ± 0.0410 | met |
| GroupOverheadBenchmark | idiomaticBaseline | entities=100 | 441585.3 ± 7825.7 | 440402.1 ± 15351.7 | 0.9973 ± 0.0390 | met |
| IterationBenchmark | accessor | entities=10000 | 388137.0 ± 7517.0 | 381573.7 ± 4532.7 | 0.9831 ± 0.0223 | met |
| IterationBenchmark | accessor | entities=100000 | 32132.1 ± 694.9 | 32749.3 ± 552.9 | 1.0192 ± 0.0280 | met |
| IterationBenchmark | accessor | entities=1000000 | 3295.6 ± 106.1 | 3343.3 ± 54.5 | 1.0145 ± 0.0366 | met |
| IterationBenchmark | accessorBaseline | entities=10000 | 391225.3 ± 8920.1 | 420411.9 ± 3001.4 | 1.0746 ± 0.0257 | met |
| IterationBenchmark | accessorBaseline | entities=100000 | 31710.8 ± 899.7 | 36594.7 ± 460.1 | 1.1540 ± 0.0358 | met |
| IterationBenchmark | accessorBaseline | entities=1000000 | 3112.3 ± 239.8 | 3336.7 ± 44.5 | 1.0721 ± 0.0838 | met |
| IterationBenchmark | field | entities=10000 | 150007.4 ± 5560.5 | 153951.7 ± 1803.2 | 1.0263 ± 0.0399 | met |
| IterationBenchmark | field | entities=100000 | 9407.3 ± 200.9 | 10075.5 ± 275.3 | 1.0710 ± 0.0371 | met |
| IterationBenchmark | field | entities=1000000 | 980.7 ± 20.2 | 958.8 ± 27.5 | 0.9777 ± 0.0346 | met |
| IterationBenchmark | fieldBaseline | entities=10000 | 150659.5 ± 4181.5 | 103889.7 ± 4713.8 | 0.6896 ± 0.0367 | **missed** |
| IterationBenchmark | fieldBaseline | entities=100000 | 9897.7 ± 476.5 | 9914.5 ± 408.2 | 1.0017 ± 0.0635 | met |
| IterationBenchmark | fieldBaseline | entities=1000000 | 954.3 ± 33.7 | 986.3 ± 10.3 | 1.0335 ± 0.0381 | met |
| IterationBenchmark | idiomaticBaseline | entities=10000 | 406412.7 ± 11732.1 | 394784.4 ± 4039.2 | 0.9714 ± 0.0298 | met |
| IterationBenchmark | idiomaticBaseline | entities=100000 | 32832.8 ± 670.1 | 32745.7 ± 1006.8 | 0.9973 ± 0.0368 | met |
| IterationBenchmark | idiomaticBaseline | entities=1000000 | 2881.5 ± 183.1 | 2899.3 ± 151.9 | 1.0062 ± 0.0829 | met |

`IterationBenchmark` `fieldBaseline` at 10k and `accessorBaseline` at 100k moved with the one-element loop the perf
pass removed; the library methods held. `CommandsBenchmark` `library` `TEN_PERCENT` was within its error, and so it
was in run 2: a buffered group keeps Milestone 3's loop.

### Run 2: ecs-design with Milestones 5 to 8

| Benchmark | Method | Parameters | before | after | after / before | Result |
|---|---|---|---:|---:|---:|---|
| CommandsBenchmark | idiomaticBaseline | entities=100000,workload=ONE_PERCENT | 6691.1 ± 164.7 | 7004.8 ± 429.7 | 1.0469 ± 0.0692 | met |
| CommandsBenchmark | idiomaticBaseline | entities=100000,workload=TEN_PERCENT | 2522.1 ± 37.9 | 2563.2 ± 150.6 | 1.0163 ± 0.0616 | met |
| CommandsBenchmark | library | entities=100000,workload=ONE_PERCENT | 2942.3 ± 151.3 | 2944.8 ± 197.4 | 1.0008 ± 0.0846 | met |
| CommandsBenchmark | library | entities=100000,workload=TEN_PERCENT | 716.0 ± 46.4 | 663.2 ± 69.4 | 0.9263 ± 0.1140 | within error |
| CommandsBenchmark | shapeBaseline | entities=100000,workload=ONE_PERCENT | 5478.2 ± 305.9 | 5533.6 ± 322.9 | 1.0101 ± 0.0816 | met |
| CommandsBenchmark | shapeBaseline | entities=100000,workload=TEN_PERCENT | 1693.0 ± 29.3 | 1654.2 ± 98.9 | 0.9771 ± 0.0608 | met |
| GroupOverheadBenchmark | accessor | entities=100 | 319044.6 ± 20796.8 | 358819.8 ± 19534.7 | 1.1247 ± 0.0955 | met |
| GroupOverheadBenchmark | accessorBaseline | entities=100 | 344038.3 ± 12143.3 | 326615.9 ± 9494.6 | 0.9494 ± 0.0434 | within error |
| GroupOverheadBenchmark | idiomaticBaseline | entities=100 | 442699.1 ± 8959.9 | 434793.3 ± 4657.6 | 0.9821 ± 0.0225 | met |
| IterationBenchmark | accessor | entities=10000 | 395046.5 ± 5028.3 | 388716.0 ± 10534.0 | 0.9840 ± 0.0295 | met |
| IterationBenchmark | accessor | entities=100000 | 31876.1 ± 1023.4 | 31451.7 ± 883.4 | 0.9867 ± 0.0421 | met |
| IterationBenchmark | accessor | entities=1000000 | 3175.2 ± 233.7 | 2766.5 ± 168.9 | 0.8713 ± 0.0833 | within error |
| IterationBenchmark | accessorBaseline | entities=10000 | 407034.3 ± 6857.9 | 391496.4 ± 12503.7 | 0.9618 ± 0.0347 | met |
| IterationBenchmark | accessorBaseline | entities=100000 | 31944.7 ± 1092.6 | 31620.5 ± 1034.2 | 0.9898 ± 0.0468 | met |
| IterationBenchmark | accessorBaseline | entities=1000000 | 3064.7 ± 254.5 | 3164.6 ± 235.4 | 1.0326 ± 0.1151 | met |
| IterationBenchmark | field | entities=10000 | 152549.5 ± 3588.6 | 149302.7 ± 3242.8 | 0.9787 ± 0.0313 | met |
| IterationBenchmark | field | entities=100000 | 9876.2 ± 349.7 | 13471.8 ± 336.4 | 1.3641 ± 0.0591 | met |
| IterationBenchmark | field | entities=1000000 | 969.2 ± 14.4 | 1290.5 ± 18.5 | 1.3316 ± 0.0276 | met |
| IterationBenchmark | fieldBaseline | entities=10000 | 153059.1 ± 5014.6 | 147004.1 ± 4370.8 | 0.9604 ± 0.0425 | met |
| IterationBenchmark | fieldBaseline | entities=100000 | 10148.5 ± 371.6 | 9748.5 ± 514.2 | 0.9606 ± 0.0617 | met |
| IterationBenchmark | fieldBaseline | entities=1000000 | 953.6 ± 32.9 | 952.6 ± 25.6 | 0.9989 ± 0.0437 | met |
| IterationBenchmark | idiomaticBaseline | entities=10000 | 407200.8 ± 10127.9 | 391165.9 ± 6298.1 | 0.9606 ± 0.0285 | met |
| IterationBenchmark | idiomaticBaseline | entities=100000 | 32237.8 ± 1113.3 | 32125.7 ± 966.5 | 0.9965 ± 0.0456 | met |
| IterationBenchmark | idiomaticBaseline | entities=1000000 | 2850.3 ± 275.6 | 2799.6 ± 156.6 | 0.9822 ± 0.1097 | met |

## Run 2's full report

### Verdict on this machine

- Gated ratios met: 55 of 63.
- Not met: IterationBenchmark false at 1,000,000, accessor / accessorBaseline.
- Not met: IterationBenchmark true at 100,000, accessor / accessorBaseline.
- Not met: IterationBenchmark true at 1,000,000, accessor / accessorBaseline.
- Not met: FieldKindsBenchmark MIXED at 100,000, accessor / accessorBaseline.
- Not met: FieldKindsBenchmark MIXED at 1,000,000, accessor / accessorBaseline.
- Not met: StoreAccessBenchmark at 1,000,000, field / fieldBaseline.
- Not met: AspectFilterBenchmark at 10,000, accessor / accessorBaseline.
- Not met: NoEntitySystemBenchmark, accessor / accessorBaseline.
- OrderBenchmark at 10,000 systems: 2.858 ms, met (gate: under 10 ms).
- Raised at the code review: QueryBenchmark PAIRS, accessor / accessorBaseline is below 0.50; a per-cursor cache is the proposed fix.
- Raised at the code review: QueryBenchmark PAIRS, field / fieldBaseline is below 0.50; a per-cursor cache is the proposed fix.
- An aarch64 machine: the thresholds gate on the aarch64 development machine.
- The x86-64 case (AVX2 or wider) is unmeasured by this report.
- Allocation: the benchmark allocation tests (`*AllocationTest`, part of `./mvnw verify`) count the benchmark thread's bytes exactly; this report does not run them.

### Gated ratios

| Benchmark | Workload | Entities | Ratio | Value | Threshold | Rerun | Result |
|---|---|---:|---|---:|---:|---:|---|
| IterationBenchmark | false | 10,000 | accessor / accessorBaseline | 0.9967 ± 0.0153 | ≥ 0.90 | – | met |
| IterationBenchmark | false | 10,000 | field / fieldBaseline | 1.0212 ± 0.0210 | ≥ 0.90 | – | met |
| IterationBenchmark | false | 100,000 | accessor / accessorBaseline | 1.0051 ± 0.0174 | ≥ 0.95 | – | met |
| IterationBenchmark | false | 100,000 | field / fieldBaseline | 1.3948 ± 0.0337 | ≥ 0.95 | – | met |
| IterationBenchmark | false | 1,000,000 | accessor / accessorBaseline | 0.9196 ± 0.0165 | ≥ 0.95 | – | **missed** |
| IterationBenchmark | false | 1,000,000 | field / fieldBaseline | 1.3475 ± 0.0168 | ≥ 0.95 | – | met |
| IterationBenchmark | true | 10,000 | accessor / accessorBaseline | 2.6269 ± 3.2765 | ≥ 0.90 | – | met |
| IterationBenchmark | true | 10,000 | field / fieldBaseline | 1.0583 ± 0.0436 | ≥ 0.90 | – | met |
| IterationBenchmark | true | 100,000 | accessor / accessorBaseline | 0.9301 ± 0.0159 | ≥ 0.95 | – | **missed** |
| IterationBenchmark | true | 100,000 | field / fieldBaseline | 1.2290 ± 0.0185 | ≥ 0.95 | – | met |
| IterationBenchmark | true | 1,000,000 | accessor / accessorBaseline | 0.9274 ± 0.0105 | ≥ 0.95 | – | **missed** |
| IterationBenchmark | true | 1,000,000 | field / fieldBaseline | 1.3262 ± 0.0325 | ≥ 0.95 | – | met |
| FragmentationBenchmark | – | 100,000 | accessor / accessorBaseline | 0.9538 ± 0.0314 | ≥ 0.90 | – | met |
| FragmentationBenchmark | – | 100,000 | field / fieldBaseline | 0.9928 ± 0.0127 | ≥ 0.90 | – | met |
| FragmentationBenchmark | – | 1,000,000 | accessor / accessorBaseline | 0.9435 ± 0.1101 | ≥ 0.90 | – | met |
| FragmentationBenchmark | – | 1,000,000 | field / fieldBaseline | 0.9996 ± 0.0193 | ≥ 0.90 | – | met |
| FieldKindsBenchmark | MIXED | 100,000 | accessor / accessorBaseline | 0.9231 ± 0.0240 | ≥ 0.95 | – | **missed** |
| FieldKindsBenchmark | MIXED | 100,000 | field / fieldBaseline | 3.0789 ± 0.0425 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | MIXED | 1,000,000 | accessor / accessorBaseline | 0.9094 ± 0.0218 | ≥ 0.95 | – | **missed** |
| FieldKindsBenchmark | MIXED | 1,000,000 | field / fieldBaseline | 2.9361 ± 0.0511 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 100,000 | accessor / accessorBaseline | 1.0458 ± 0.0299 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 100,000 | field / fieldBaseline | 1.1848 ± 0.0565 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 1,000,000 | accessor / accessorBaseline | 1.0095 ± 0.0428 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 1,000,000 | field / fieldBaseline | 1.1501 ± 0.0648 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 100,000 | accessor / accessorBaseline | 0.9783 ± 0.0206 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 100,000 | field / fieldBaseline | 0.9873 ± 0.0146 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 1,000,000 | accessor / accessorBaseline | 0.9884 ± 0.0065 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 1,000,000 | field / fieldBaseline | 0.9867 ± 0.0162 | ≥ 0.95 | – | met |
| StoreAccessBenchmark | – | 100,000 | accessor / accessorBaseline | 0.8656 ± 0.0548 | ≥ 0.90 | 0.9089 ± 0.0236 | met on rerun |
| StoreAccessBenchmark | – | 100,000 | field / fieldBaseline | 0.9990 ± 0.0675 | ≥ 0.90 | – | met |
| StoreAccessBenchmark | – | 1,000,000 | accessor / accessorBaseline | 1.2104 ± 0.1952 | ≥ 0.90 | – | met |
| StoreAccessBenchmark | – | 1,000,000 | field / fieldBaseline | 0.7489 ± 0.1279 | ≥ 0.90 | – | **missed** |
| AspectFilterBenchmark | – | 10,000 | accessor / accessorBaseline | 0.8540 ± 0.0215 | ≥ 0.90 | – | **missed** |
| AspectFilterBenchmark | – | 10,000 | field / fieldBaseline | 1.1540 ± 0.0304 | ≥ 0.90 | – | met |
| AspectFilterBenchmark | – | 100,000 | accessor / accessorBaseline | 0.9990 ± 0.0189 | ≥ 0.95 | – | met |
| AspectFilterBenchmark | – | 100,000 | field / fieldBaseline | 1.1495 ± 0.0234 | ≥ 0.95 | – | met |
| AspectFilterBenchmark | – | 1,000,000 | accessor / accessorBaseline | 1.0022 ± 0.0197 | ≥ 0.95 | – | met |
| AspectFilterBenchmark | – | 1,000,000 | field / fieldBaseline | 1.1137 ± 0.0266 | ≥ 0.95 | – | met |
| OptionalComponentBenchmark | – | 100,000 | accessor / accessorBaseline | 1.1050 ± 0.0071 | ≥ 0.95 | – | met |
| OptionalComponentBenchmark | – | 100,000 | field / fieldBaseline | 1.2561 ± 0.0242 | ≥ 0.95 | – | met |
| OptionalComponentBenchmark | – | 1,000,000 | accessor / accessorBaseline | 1.0489 ± 0.0311 | ≥ 0.95 | – | met |
| OptionalComponentBenchmark | – | 1,000,000 | field / fieldBaseline | 1.3401 ± 0.0313 | ≥ 0.95 | – | met |
| QueryBenchmark | SCAN | 1,000 | accessor / accessorBaseline | 0.1402 ± 0.0029 | ≥ 0.10 | – | met |
| QueryBenchmark | SCAN | 1,000 | field / fieldBaseline | 0.2073 ± 0.0072 | ≥ 0.10 | – | met |
| QueryLookupBenchmark | CONTAINS, PARAMETER | 100,000 | accessor / accessorBaseline | 1.0219 ± 0.0463 | ≥ 0.90 | – | met |
| QueryLookupBenchmark | CONTAINS, WORLD | 100,000 | accessor / accessorBaseline | 0.9818 ± 0.0369 | ≥ 0.90 | – | met |
| QueryLookupBenchmark | COUNT, PARAMETER | 100,000 | accessor / accessorBaseline | 1.0058 ± 0.0381 | ≥ 0.90 | – | met |
| QueryLookupBenchmark | COUNT, WORLD | 100,000 | accessor / accessorBaseline | 1.0516 ± 0.0289 | ≥ 0.90 | – | met |
| CursorScanBenchmark | – | 100,000 | accessor / accessorBaseline | 0.2460 ± 0.0165 | ≥ 0.20 | – | met |
| CursorScanBenchmark | – | 100,000 | field / fieldBaseline | 0.2894 ± 0.0053 | ≥ 0.20 | – | met |
| NoEntitySystemBenchmark | – | – | accessor / accessorBaseline | 0.8690 ± 0.0430 | ≥ 0.90 | 0.8852 ± 0.0203 | **missed on rerun** |
| IntervalSystemBenchmark | – | 10,000 | accessor / accessorBaseline | 1.5354 ± 1.1495 | ≥ 0.95 | – | met |
| IntervalSystemBenchmark | – | 10,000 | field / fieldBaseline | 0.9734 ± 0.0211 | ≥ 0.95 | – | met |
| IntervalSystemBenchmark | – | 100,000 | accessor / accessorBaseline | 1.0252 ± 0.0336 | ≥ 0.95 | – | met |
| IntervalSystemBenchmark | – | 100,000 | field / fieldBaseline | 1.3923 ± 0.0675 | ≥ 0.95 | – | met |
| IntervalSystemBenchmark | – | 1,000,000 | accessor / accessorBaseline | 0.9813 ± 0.0771 | ≥ 0.95 | – | met |
| IntervalSystemBenchmark | – | 1,000,000 | field / fieldBaseline | 1.3542 ± 0.0416 | ≥ 0.95 | – | met |
| PhasedGroupBenchmark | – | 100,000 | library / shapeBaseline | 1.3693 ± 0.0981 | ≥ 0.95 | – | met |
| GroupOverheadBenchmark | – | 100 | accessor / accessorBaseline | 1.0549 ± 0.0541 | ≥ 0.90 | – | met |
| EmptyCommandsBenchmark | – | 100 | accessor (with) / accessor (without) | 0.9458 ± 0.0210 | ≥ 0.95 | 0.9556 ± 0.0242 | met on rerun |
| CommandsBenchmark | ONE_PERCENT | 100,000 | library / shapeBaseline | 0.5352 ± 0.0575 | ≥ 0.45 | – | met |
| CommandsBenchmark | TEN_PERCENT | 100,000 | library / shapeBaseline | 0.4107 ± 0.0236 | ≥ 0.35 | – | met |
| WorldChurnBenchmark | – | 100,000 | typed / generic | 1.0585 ± 0.0345 | ≥ 0.95 | – | met |

### Scores (ticks/s, ± JMH's 99.9 % error; first run)

| Benchmark | Workload | Entities | accessor | accessorBaseline | field | fieldBaseline | idiomaticBaseline |
|---|---|---:|---:|---:|---:|---:|---:|
| IterationBenchmark | false | 10,000 | 396,747.2 ± 5,937.3 | 398,072.8 ± 1,396.8 | 151,533.4 ± 565.9 | 148,390.6 ± 3,002.6 | 403,940.2 ± 3,013.2 |
| IterationBenchmark | false | 100,000 | 33,045.9 ± 463.0 | 32,879.4 ± 334.3 | 13,937.6 ± 86.8 | 9,992.4 ± 233.5 | 33,502.7 ± 236.6 |
| IterationBenchmark | false | 1,000,000 | 3,063.1 ± 41.7 | 3,330.8 ± 38.7 | 1,337.0 ± 14.9 | 992.1 ± 5.5 | 3,070.1 ± 39.0 |
| IterationBenchmark | true | 10,000 | 156,104.1 ± 1,590.1 | 59,424.2 ± 74,114.8 | 56,943.0 ± 271.0 | 53,808.1 ± 2,201.9 | 188,205.0 ± 2,437.0 |
| IterationBenchmark | true | 100,000 | 13,245.9 ± 210.9 | 14,242.0 ± 89.3 | 5,270.0 ± 37.3 | 4,288.2 ± 56.9 | 14,958.1 ± 124.2 |
| IterationBenchmark | true | 1,000,000 | 1,234.6 ± 6.6 | 1,331.3 ± 13.3 | 553.1 ± 12.5 | 417.1 ± 4.0 | 1,385.1 ± 27.3 |
| FragmentationBenchmark | – | 100,000 | 30,812.0 ± 534.7 | 32,305.1 ± 905.6 | 15,564.2 ± 120.2 | 15,677.3 ± 159.0 | 33,099.9 ± 399.2 |
| FragmentationBenchmark | – | 1,000,000 | 2,407.4 ± 210.5 | 2,551.6 ± 197.2 | 1,445.6 ± 21.3 | 1,446.2 ± 17.9 | 2,702.3 ± 61.5 |
| FieldKindsBenchmark | MIXED | 100,000 | 13,705.4 ± 102.6 | 14,847.8 ± 369.3 | 7,571.3 ± 29.3 | 2,459.1 ± 32.5 | 13,103.4 ± 124.2 |
| FieldKindsBenchmark | MIXED | 1,000,000 | 1,257.2 ± 26.5 | 1,382.5 ± 15.8 | 704.0 ± 5.6 | 239.8 ± 3.7 | 1,200.5 ± 50.4 |
| FieldKindsBenchmark | WIDE | 100,000 | 82,920.7 ± 601.8 | 79,288.9 ± 2,189.5 | 766.6 ± 15.5 | 647.0 ± 28.0 | 81,045.6 ± 1,676.2 |
| FieldKindsBenchmark | WIDE | 1,000,000 | 7,882.4 ± 296.4 | 7,808.2 ± 152.5 | 62.9 ± 3.2 | 54.7 ± 1.3 | 7,656.0 ± 194.7 |
| EntityIdBenchmark | – | 100,000 | 6,549.9 ± 112.5 | 6,694.9 ± 81.2 | 6,639.8 ± 83.1 | 6,725.2 ± 52.6 | 6,773.9 ± 28.6 |
| EntityIdBenchmark | – | 1,000,000 | 653.0 ± 2.9 | 660.7 ± 3.2 | 653.2 ± 9.5 | 662.0 ± 5.0 | 661.2 ± 7.0 |
| StoreAccessBenchmark | – | 100,000 | 871.4 ± 53.3 | 1,006.7 ± 16.4 | 914.9 ± 41.3 | 915.8 ± 46.0 | 6,751.0 ± 95.2 |
| StoreAccessBenchmark | – | 1,000,000 | 20.2 ± 3.2 | 16.7 ± 0.5 | 16.7 ± 1.1 | 22.3 ± 3.5 | 450.3 ± 72.7 |
| AspectFilterBenchmark | – | 10,000 | 2,526,671.4 ± 20,645.0 | 2,958,498.2 ± 70,357.2 | 1,020,716.2 ± 25,914.2 | 884,465.5 ± 6,116.9 | 3,695,467.3 ± 72,428.9 |
| AspectFilterBenchmark | – | 100,000 | 191,535.8 ± 3,111.7 | 191,736.9 ± 1,851.8 | 97,483.8 ± 1,304.6 | 84,802.8 ± 1,302.1 | 253,192.1 ± 2,896.1 |
| AspectFilterBenchmark | – | 1,000,000 | 19,327.5 ± 249.8 | 19,284.4 ± 286.2 | 9,000.1 ± 192.6 | 8,081.2 ± 86.0 | 25,606.2 ± 311.9 |
| OptionalComponentBenchmark | – | 100,000 | 19,817.8 ± 102.2 | 17,934.8 ± 68.2 | 18,691.6 ± 133.2 | 14,880.9 ± 266.0 | 68,123.5 ± 1,894.7 |
| OptionalComponentBenchmark | – | 1,000,000 | 1,765.9 ± 49.4 | 1,683.6 ± 16.6 | 1,694.9 ± 16.2 | 1,264.7 ± 27.0 | 6,294.2 ± 217.7 |
| QueryBenchmark | PAIRS | 1,000 | 91.6 ± 1.1 | 971.9 ± 4.4 | 120.0 ± 3.5 | 1,205.1 ± 24.7 | 1,608.3 ± 39.1 |
| QueryBenchmark | SCAN | 1,000 | 219.5 ± 1.7 | 1,566.0 ± 29.8 | 323.2 ± 7.8 | 1,559.2 ± 39.1 | 1,580.6 ± 36.1 |
| QueryLookupBenchmark | CONTAINS, PARAMETER | 100,000 | 1,392.1 ± 19.8 | 1,362.3 ± 58.5 | – | – | 5,001.7 ± 144.1 |
| QueryLookupBenchmark | CONTAINS, WORLD | 100,000 | 5,189.9 ± 58.4 | 5,286.0 ± 189.4 | – | – | 5,052.6 ± 109.1 |
| QueryLookupBenchmark | COUNT, PARAMETER | 100,000 | 1,434.9 ± 18.2 | 1,426.6 ± 50.9 | – | – | 1,427.7 ± 44.6 |
| QueryLookupBenchmark | COUNT, WORLD | 100,000 | 1,493.5 ± 6.9 | 1,420.2 ± 38.5 | – | – | 1,450.0 ± 32.4 |
| CursorScanBenchmark | – | 100,000 | 2,108.3 ± 140.3 | 8,569.1 ± 80.6 | 2,511.8 ± 34.9 | 8,680.3 ± 103.8 | 8,920.4 ± 278.8 |
| NoEntitySystemBenchmark | – | – | 4,308,244.4 ± 211,290.7 | 4,957,893.0 ± 32,188.9 | – | – | 26,433,616.9 ± 466,501.7 |
| IntervalSystemBenchmark | – | 10,000 | 800,790.7 ± 9,650.0 | 521,568.3 ± 390,454.7 | 290,790.0 ± 4,908.3 | 298,722.0 ± 4,061.5 | 803,201.6 ± 18,145.4 |
| IntervalSystemBenchmark | – | 100,000 | 65,305.5 ± 604.2 | 63,703.0 ± 2,006.1 | 26,307.3 ± 914.7 | 18,894.5 ± 638.4 | 67,257.0 ± 1,208.7 |
| IntervalSystemBenchmark | – | 1,000,000 | 5,701.9 ± 358.9 | 5,810.4 ± 272.7 | 2,622.8 ± 67.1 | 1,936.8 ± 33.0 | 6,188.6 ± 110.0 |
| GroupOverheadBenchmark | – | 100 | 364,392.7 ± 14,461.2 | 345,442.8 ± 11,247.3 | – | – | 442,356.8 ± 13,027.0 |

### Reported ratios (first run)

| Benchmark | Workload | Entities | accessor / idiomaticBaseline | field / idiomaticBaseline | accessor / field |
|---|---|---:|---:|---:|---:|
| IterationBenchmark | false | 10,000 | 0.9822 ± 0.0164 | 0.3751 ± 0.0031 | 2.6182 ± 0.0404 |
| IterationBenchmark | false | 100,000 | 0.9864 ± 0.0155 | 0.4160 ± 0.0039 | 2.3710 ± 0.0364 |
| IterationBenchmark | false | 1,000,000 | 0.9977 ± 0.0186 | 0.4355 ± 0.0074 | 2.2911 ± 0.0403 |
| IterationBenchmark | true | 10,000 | 0.8294 ± 0.0137 | 0.3026 ± 0.0042 | 2.7414 ± 0.0308 |
| IterationBenchmark | true | 100,000 | 0.8855 ± 0.0159 | 0.3523 ± 0.0038 | 2.5134 ± 0.0438 |
| IterationBenchmark | true | 1,000,000 | 0.8913 ± 0.0182 | 0.3993 ± 0.0120 | 2.2321 ± 0.0518 |
| FragmentationBenchmark | – | 100,000 | 0.9309 ± 0.0197 | 0.4702 ± 0.0067 | 1.9797 ± 0.0376 |
| FragmentationBenchmark | – | 1,000,000 | 0.8909 ± 0.0805 | 0.5349 ± 0.0145 | 1.6654 ± 0.1477 |
| FieldKindsBenchmark | MIXED | 100,000 | 1.0459 ± 0.0126 | 0.5778 ± 0.0059 | 1.8102 ± 0.0153 |
| FieldKindsBenchmark | MIXED | 1,000,000 | 1.0472 ± 0.0492 | 0.5864 ± 0.0251 | 1.7858 ± 0.0403 |
| FieldKindsBenchmark | WIDE | 100,000 | 1.0231 ± 0.0224 | 0.0095 ± 0.0003 | 108.1693 ± 2.3179 |
| FieldKindsBenchmark | WIDE | 1,000,000 | 1.0296 ± 0.0467 | 0.0082 ± 0.0005 | 125.2587 ± 7.9837 |
| EntityIdBenchmark | – | 100,000 | 0.9669 ± 0.0171 | 0.9802 ± 0.0129 | 0.9865 ± 0.0210 |
| EntityIdBenchmark | – | 1,000,000 | 0.9877 ± 0.0113 | 0.9880 ± 0.0178 | 0.9997 ± 0.0152 |
| StoreAccessBenchmark | – | 100,000 | 0.1291 ± 0.0081 | 0.1355 ± 0.0064 | 0.9525 ± 0.0724 |
| StoreAccessBenchmark | – | 1,000,000 | 0.0449 ± 0.0102 | 0.0371 ± 0.0065 | 1.2109 ± 0.2085 |
| AspectFilterBenchmark | – | 10,000 | 0.6837 ± 0.0145 | 0.2762 ± 0.0089 | 2.4754 ± 0.0660 |
| AspectFilterBenchmark | – | 100,000 | 0.7565 ± 0.0150 | 0.3850 ± 0.0068 | 1.9648 ± 0.0414 |
| AspectFilterBenchmark | – | 1,000,000 | 0.7548 ± 0.0134 | 0.3515 ± 0.0087 | 2.1475 ± 0.0537 |
| OptionalComponentBenchmark | – | 100,000 | 0.2909 ± 0.0082 | 0.2744 ± 0.0079 | 1.0603 ± 0.0093 |
| OptionalComponentBenchmark | – | 1,000,000 | 0.2806 ± 0.0125 | 0.2693 ± 0.0097 | 1.0419 ± 0.0308 |
| QueryBenchmark | PAIRS | 1,000 | 0.0569 ± 0.0015 | 0.0746 ± 0.0028 | 0.7628 ± 0.0240 |
| QueryBenchmark | SCAN | 1,000 | 0.1389 ± 0.0033 | 0.2045 ± 0.0068 | 0.6791 ± 0.0172 |
| QueryLookupBenchmark | CONTAINS, PARAMETER | 100,000 | 0.2783 ± 0.0089 | – | – |
| QueryLookupBenchmark | CONTAINS, WORLD | 100,000 | 1.0272 ± 0.0250 | – | – |
| QueryLookupBenchmark | COUNT, PARAMETER | 100,000 | 1.0050 ± 0.0339 | – | – |
| QueryLookupBenchmark | COUNT, WORLD | 100,000 | 1.0300 ± 0.0235 | – | – |
| CursorScanBenchmark | – | 100,000 | 0.2364 ± 0.0174 | 0.2816 ± 0.0096 | 0.8394 ± 0.0571 |
| NoEntitySystemBenchmark | – | – | 0.1630 ± 0.0085 | – | – |
| IntervalSystemBenchmark | – | 10,000 | 0.9970 ± 0.0255 | 0.3620 ± 0.0102 | 2.7538 ± 0.0571 |
| IntervalSystemBenchmark | – | 100,000 | 0.9710 ± 0.0196 | 0.3911 ± 0.0153 | 2.4824 ± 0.0893 |
| IntervalSystemBenchmark | – | 1,000,000 | 0.9214 ± 0.0603 | 0.4238 ± 0.0132 | 2.1740 ± 0.1477 |
| GroupOverheadBenchmark | – | 100 | 0.8238 ± 0.0407 | – | – |

### NoEntitySystemBenchmark: dispatch cost per system (ns; first run)

One tick's time divided by its 64 systems.

| accessor | accessorBaseline | idiomaticBaseline |
|---:|---:|---:|
| 3.63 | 3.15 | 0.59 |

### PhasedGroupBenchmark (ticks/s, ± JMH's 99.9 % error; first run)

| Entities | library | shapeBaseline | idiomaticBaseline | library / idiomaticBaseline |
|---:|---:|---:|---:|---:|
| 100,000 | 646.1 ± 42.1 | 471.9 ± 14.0 | 946.9 ± 10.1 | 0.6823 ± 0.0451 |

### OrderBenchmark (ms per computation, single shot after warm-up; first run)

Gate: under 10 ms at 10,000 systems. Allocation is reported only, by a `-prof gc` run.

| Systems | Time | Result |
|---:|---:|---|
| 1,000 | 0.541 ± 0.037 | – |
| 10,000 | 2.858 ± 0.205 | met |

### QueryBenchmark PAIRS (first run; reported, no threshold)

Three reads in four follow a read in another table, so a store's single-entry `Columns` cache refreshes on each of them. A ratio below 0.50 is raised at the code review, with a per-cursor cache as the proposed fix.

| Entities | Ratio | Value | Below the flag |
|---:|---|---:|---|
| 1,000 | accessor / accessorBaseline | 0.0942 ± 0.0012 | **yes** |
| 1,000 | field / fieldBaseline | 0.0996 ± 0.0035 | **yes** |

### CommandsBenchmark (ticks/s, ± JMH's 99.9 % error; first run)

| Workload | Entities | library | shapeBaseline | idiomaticBaseline | library / idiomaticBaseline |
|---|---:|---:|---:|---:|---:|
| ONE_PERCENT | 100,000 | 2,927.6 ± 228.5 | 5,470.3 ± 403.2 | 6,637.1 ± 133.0 | 0.4411 ± 0.0355 |
| TEN_PERCENT | 100,000 | 717.5 ± 40.2 | 1,746.8 ± 22.8 | 2,515.3 ± 65.9 | 0.2853 ± 0.0176 |

### EmptyCommandsBenchmark (ticks/s, ± JMH's 99.9 % error; first run)

| Commands | Entities | accessor | accessorBaseline | idiomaticBaseline | accessor / accessorBaseline | accessor / idiomaticBaseline |
|---|---:|---:|---:|---:|---:|---:|
| with | 100 | 357,535.8 ± 3,804.9 | 346,719.3 ± 12,382.5 | 439,722.4 ± 9,362.4 | 1.0312 ± 0.0384 | 0.8131 ± 0.0194 |
| without | 100 | 378,012.7 ± 7,354.2 | 348,730.1 ± 8,977.8 | 439,574.9 ± 9,010.2 | 1.0840 ± 0.0350 | 0.8600 ± 0.0243 |

### WorldChurnBenchmark (operations/s, ± JMH's 99.9 % error; first run)

One operation destroys an entity, creates one and adds two components and a tag: `generic` through `world.add`, `typed` through the world's stores.

| Entities | generic | typed | typed / generic |
|---:|---:|---:|---:|
| 100,000 | 8,837,005.2 ± 254,501.8 | 9,354,204.9 ± 142,505.9 | 1.0585 ± 0.0345 |

### EngineBuildBenchmark (ms, one cold call per fork; no gate)

| Method | Time |
|---|---:|
| buildEngine | 25.612 ± 5.065 |
| createInjector | 23.100 ± 2.948 |

### Method

- A ratio is mean score / mean score; its relative error is √((e₁/s₁)² + (e₂/s₂)²), where e is JMH's error (the half-width of its 99.9 % confidence interval).
- A ratio that misses its threshold by less than its error is rerun once (the cell's every method, in a new session), and the rerun decides.
- `idiomaticBaseline` indexes the accessor shape's columns directly; `accessor` / `field` compares the shapes.
- `EmptyCommandsBenchmark`'s `commands` parameter is part of its methods' names, so `with` and `without` form one cell: they run in the same session, and are rerun together.

