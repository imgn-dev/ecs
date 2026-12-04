# Milestone 2: library benchmarks

## Machine

- JVM: OpenJDK 64-Bit Server VM 25.0.5+8-LTS (Eclipse Adoptium)
- CPU: Apple silicon (CPU implementer 0x61), SIMD: NEON (128-bit)
- Cores: 10
- OS: Linux 7.2.12-orbstack-00394-gbecdd6130068 aarch64
- Virtualization: OrbStack Linux VM

## Verdict on this machine

- Gated ratios met: 31 of 31.
- Milestone 1's gates, re-run on this build: 24 of 24 (below).
- An aarch64 machine: the thresholds gate on the aarch64 development machine.
- The x86-64 case (AVX2 or wider) is unmeasured by this report.
- Allocation: the benchmark allocation tests (`*AllocationTest`, part of `./mvnw verify`) count the benchmark thread's bytes exactly; this report does not run them.

## Gated ratios

| Benchmark | Workload | Entities | Ratio | Value | Threshold | Rerun | Result |
|---|---|---:|---|---:|---:|---:|---|
| IterationBenchmark | – | 10,000 | accessor / accessorBaseline | 1.0019 ± 0.0213 | ≥ 0.90 | – | met |
| IterationBenchmark | – | 10,000 | field / fieldBaseline | 0.9812 ± 0.0229 | ≥ 0.90 | – | met |
| IterationBenchmark | – | 100,000 | accessor / accessorBaseline | 1.0079 ± 0.0146 | ≥ 0.95 | – | met |
| IterationBenchmark | – | 100,000 | field / fieldBaseline | 0.9790 ± 0.0377 | ≥ 0.95 | – | met |
| IterationBenchmark | – | 1,000,000 | accessor / accessorBaseline | 1.0592 ± 0.0342 | ≥ 0.95 | – | met |
| IterationBenchmark | – | 1,000,000 | field / fieldBaseline | 1.0359 ± 0.0254 | ≥ 0.95 | – | met |
| FragmentationBenchmark | – | 100,000 | accessor / accessorBaseline | 0.9493 ± 0.1452 | ≥ 0.90 | – | met |
| FragmentationBenchmark | – | 100,000 | field / fieldBaseline | 1.0252 ± 0.0252 | ≥ 0.90 | – | met |
| FragmentationBenchmark | – | 1,000,000 | accessor / accessorBaseline | 1.0324 ± 0.0681 | ≥ 0.90 | – | met |
| FragmentationBenchmark | – | 1,000,000 | field / fieldBaseline | 0.9088 ± 0.1894 | ≥ 0.90 | – | met |
| FieldKindsBenchmark | MIXED | 100,000 | accessor / accessorBaseline | 0.9737 ± 0.0572 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | MIXED | 100,000 | field / fieldBaseline | 1.0096 ± 0.0349 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | MIXED | 1,000,000 | accessor / accessorBaseline | 1.1150 ± 0.1790 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | MIXED | 1,000,000 | field / fieldBaseline | 1.0032 ± 0.0517 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 100,000 | accessor / accessorBaseline | 0.9870 ± 0.0761 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 100,000 | field / fieldBaseline | 0.9848 ± 0.0472 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 1,000,000 | accessor / accessorBaseline | 0.9865 ± 0.0578 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 1,000,000 | field / fieldBaseline | 0.9589 ± 0.0902 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 100,000 | accessor / accessorBaseline | 1.0007 ± 0.0269 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 100,000 | field / fieldBaseline | 1.0220 ± 0.0657 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 1,000,000 | accessor / accessorBaseline | 1.0056 ± 0.0429 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 1,000,000 | field / fieldBaseline | 0.9547 ± 0.0946 | ≥ 0.95 | – | met |
| StoreAccessBenchmark | – | 100,000 | accessor / accessorBaseline | 0.9694 ± 0.0265 | ≥ 0.90 | – | met |
| StoreAccessBenchmark | – | 100,000 | field / fieldBaseline | 0.9990 ± 0.0165 | ≥ 0.90 | – | met |
| StoreAccessBenchmark | – | 1,000,000 | accessor / accessorBaseline | 0.9922 ± 0.0509 | ≥ 0.90 | – | met |
| StoreAccessBenchmark | – | 1,000,000 | field / fieldBaseline | 0.9821 ± 0.0345 | ≥ 0.90 | – | met |
| GroupOverheadBenchmark | – | 100 | accessor / accessorBaseline | 0.9771 ± 0.0254 | ≥ 0.90 | – | met |
| EmptyCommandsBenchmark | – | 100 | accessor (with) / accessor (without) | 0.9722 ± 0.0297 | ≥ 0.95 | – | met |
| CommandsBenchmark | ONE_PERCENT | 100,000 | library / shapeBaseline | 0.5114 ± 0.0221 | ≥ 0.45 | – | met |
| CommandsBenchmark | TEN_PERCENT | 100,000 | library / shapeBaseline | 0.4324 ± 0.0189 | ≥ 0.35 | – | met |
| WorldChurnBenchmark | – | 100,000 | typed / generic | 1.0566 ± 0.0476 | ≥ 0.95 | – | met |

## Scores (ticks/s, ± JMH's 99.9 % error; first run)

| Benchmark | Workload | Entities | accessor | accessorBaseline | field | fieldBaseline | idiomaticBaseline |
|---|---|---:|---:|---:|---:|---:|---:|
| IterationBenchmark | – | 10,000 | 377,887.1 ± 6,115.1 | 377,157.1 ± 5,188.2 | 152,875.9 ± 1,952.5 | 155,807.0 ± 3,034.7 | 390,691.8 ± 1,963.3 |
| IterationBenchmark | – | 100,000 | 32,545.1 ± 291.8 | 32,291.3 ± 368.7 | 9,720.7 ± 259.2 | 9,929.4 ± 275.5 | 33,443.8 ± 222.2 |
| IterationBenchmark | – | 1,000,000 | 3,224.0 ± 65.2 | 3,043.8 ± 76.7 | 974.6 ± 19.4 | 940.8 ± 13.5 | 3,029.2 ± 30.2 |
| FragmentationBenchmark | – | 100,000 | 32,115.0 ± 4,870.1 | 33,830.7 ± 664.5 | 15,232.1 ± 214.4 | 14,858.1 ± 298.9 | 32,309.9 ± 1,699.9 |
| FragmentationBenchmark | – | 1,000,000 | 2,647.7 ± 79.8 | 2,564.5 ± 150.5 | 1,256.9 ± 256.2 | 1,383.1 ± 60.1 | 2,590.2 ± 87.5 |
| FieldKindsBenchmark | MIXED | 100,000 | 14,532.7 ± 843.7 | 14,924.6 ± 137.1 | 2,585.7 ± 83.0 | 2,561.0 ± 32.6 | 11,390.4 ± 74.6 |
| FieldKindsBenchmark | MIXED | 1,000,000 | 1,390.8 ± 62.3 | 1,247.3 ± 192.2 | 246.3 ± 12.3 | 245.5 ± 2.9 | 1,061.8 ± 68.0 |
| FieldKindsBenchmark | WIDE | 100,000 | 77,080.1 ± 4,967.3 | 78,092.2 ± 3,308.1 | 646.3 ± 30.4 | 656.3 ± 5.8 | 81,374.1 ± 722.8 |
| FieldKindsBenchmark | WIDE | 1,000,000 | 7,443.6 ± 398.3 | 7,545.2 ± 180.7 | 57.0 ± 5.3 | 59.4 ± 1.1 | 7,902.7 ± 247.5 |
| EntityIdBenchmark | – | 100,000 | 6,600.5 ± 111.9 | 6,595.7 ± 137.6 | 6,439.2 ± 118.3 | 6,300.7 ± 388.4 | 6,598.9 ± 62.6 |
| EntityIdBenchmark | – | 1,000,000 | 647.9 ± 16.0 | 644.3 ± 22.4 | 615.1 ± 60.7 | 644.3 ± 6.1 | 654.1 ± 3.2 |
| StoreAccessBenchmark | – | 100,000 | 1,010.5 ± 12.3 | 1,042.5 ± 25.5 | 1,033.6 ± 12.1 | 1,034.7 ± 12.1 | 6,842.3 ± 114.8 |
| StoreAccessBenchmark | – | 1,000,000 | 23.9 ± 1.0 | 24.1 ± 0.7 | 26.5 ± 0.7 | 26.9 ± 0.6 | 505.3 ± 8.8 |
| GroupOverheadBenchmark | – | 100 | 339,950.9 ± 3,407.3 | 347,927.7 ± 8,348.1 | – | – | 445,775.0 ± 9,751.7 |

## Reported ratios (first run)

| Benchmark | Workload | Entities | accessor / idiomaticBaseline | field / idiomaticBaseline | accessor / field |
|---|---|---:|---:|---:|---:|
| IterationBenchmark | – | 10,000 | 0.9672 ± 0.0164 | 0.3913 ± 0.0054 | 2.4719 ± 0.0510 |
| IterationBenchmark | – | 100,000 | 0.9731 ± 0.0109 | 0.2907 ± 0.0080 | 3.3480 ± 0.0942 |
| IterationBenchmark | – | 1,000,000 | 1.0643 ± 0.0240 | 0.3217 ± 0.0072 | 3.3081 ± 0.0939 |
| FragmentationBenchmark | – | 100,000 | 0.9940 ± 0.1595 | 0.4714 ± 0.0257 | 2.1084 ± 0.3211 |
| FragmentationBenchmark | – | 1,000,000 | 1.0222 ± 0.0463 | 0.4853 ± 0.1003 | 2.1064 ± 0.4341 |
| FieldKindsBenchmark | MIXED | 100,000 | 1.2759 ± 0.0745 | 0.2270 ± 0.0074 | 5.6205 ± 0.3728 |
| FieldKindsBenchmark | MIXED | 1,000,000 | 1.3098 ± 0.1023 | 0.2319 ± 0.0189 | 5.6477 ± 0.3798 |
| FieldKindsBenchmark | WIDE | 100,000 | 0.9472 ± 0.0616 | 0.0079 ± 0.0004 | 119.2653 ± 9.5174 |
| FieldKindsBenchmark | WIDE | 1,000,000 | 0.9419 ± 0.0584 | 0.0072 ± 0.0007 | 130.6029 ± 13.9161 |
| EntityIdBenchmark | – | 100,000 | 1.0002 ± 0.0194 | 0.9758 ± 0.0202 | 1.0250 ± 0.0256 |
| EntityIdBenchmark | – | 1,000,000 | 0.9905 ± 0.0249 | 0.9405 ± 0.0929 | 1.0533 ± 0.1071 |
| StoreAccessBenchmark | – | 100,000 | 0.1477 ± 0.0031 | 0.1511 ± 0.0031 | 0.9776 ± 0.0165 |
| StoreAccessBenchmark | – | 1,000,000 | 0.0473 ± 0.0021 | 0.0524 ± 0.0017 | 0.9035 ± 0.0452 |
| GroupOverheadBenchmark | – | 100 | 0.7626 ± 0.0184 | – | – |

## CommandsBenchmark (ticks/s, ± JMH's 99.9 % error; first run)

| Workload | Entities | library | shapeBaseline | idiomaticBaseline | library / idiomaticBaseline |
|---|---:|---:|---:|---:|---:|
| ONE_PERCENT | 100,000 | 3,026.9 ± 88.6 | 5,918.7 ± 188.6 | 7,558.4 ± 179.5 | 0.4005 ± 0.0151 |
| TEN_PERCENT | 100,000 | 708.2 ± 30.6 | 1,637.8 ± 11.3 | 2,675.5 ± 109.3 | 0.2647 ± 0.0157 |

## EmptyCommandsBenchmark (ticks/s, ± JMH's 99.9 % error; first run)

| Commands | Entities | accessor | accessorBaseline | idiomaticBaseline | accessor / accessorBaseline | accessor / idiomaticBaseline |
|---|---:|---:|---:|---:|---:|---:|
| with | 100 | 323,826.7 ± 6,686.6 | 346,192.4 ± 3,344.0 | 451,051.3 ± 4,119.8 | 0.9354 ± 0.0213 | 0.7179 ± 0.0162 |
| without | 100 | 333,078.4 ± 7,519.9 | 349,122.0 ± 4,413.7 | 449,219.3 ± 6,343.3 | 0.9540 ± 0.0247 | 0.7415 ± 0.0197 |

## WorldChurnBenchmark (operations/s, ± JMH's 99.9 % error; first run)

One operation destroys an entity, creates one and adds two components and a tag: `generic` through `world.add`, `typed` through the world's stores.

| Entities | generic | typed | typed / generic |
|---:|---:|---:|---:|
| 100,000 | 9,291,130.0 ± 339,211.5 | 9,816,772.8 ± 259,508.0 | 1.0566 ± 0.0476 |

## EngineBuildBenchmark (ms, one cold call per fork; no gate)

| Method | Time |
|---|---:|
| buildEngine | 15.616 ± 3.925 |
| createInjector | 19.308 ± 2.606 |

## Milestone 1 gates, re-run

The Milestone 1 report, run on this build and machine (the tick loop changed): gated ratios met, 24 of 24, no regression.

| Benchmark | Workload | Entities | Ratio | Value | Threshold | Rerun | Result |
|---|---|---:|---|---:|---:|---:|---|
| IterationBenchmark | – | 10,000 | accessor / accessorBaseline | 1.0056 ± 0.0186 | ≥ 0.90 | – | met |
| IterationBenchmark | – | 10,000 | field / fieldBaseline | 0.9980 ± 0.0278 | ≥ 0.90 | – | met |
| IterationBenchmark | – | 100,000 | accessor / accessorBaseline | 0.9945 ± 0.0150 | ≥ 0.95 | – | met |
| IterationBenchmark | – | 100,000 | field / fieldBaseline | 0.9998 ± 0.0136 | ≥ 0.95 | – | met |
| IterationBenchmark | – | 1,000,000 | accessor / accessorBaseline | 0.9968 ± 0.0194 | ≥ 0.95 | – | met |
| IterationBenchmark | – | 1,000,000 | field / fieldBaseline | 0.9699 ± 0.0363 | ≥ 0.95 | – | met |
| FragmentationBenchmark | – | 100,000 | accessor / accessorBaseline | 1.0067 ± 0.0378 | ≥ 0.90 | – | met |
| FragmentationBenchmark | – | 100,000 | field / fieldBaseline | 0.9849 ± 0.0315 | ≥ 0.90 | – | met |
| FragmentationBenchmark | – | 1,000,000 | accessor / accessorBaseline | 1.0194 ± 0.0300 | ≥ 0.90 | – | met |
| FragmentationBenchmark | – | 1,000,000 | field / fieldBaseline | 0.9961 ± 0.0171 | ≥ 0.90 | – | met |
| FieldKindsBenchmark | MIXED | 100,000 | accessor / accessorBaseline | 1.0022 ± 0.0123 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | MIXED | 100,000 | field / fieldBaseline | 1.0046 ± 0.0174 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | MIXED | 1,000,000 | accessor / accessorBaseline | 0.9992 ± 0.0306 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | MIXED | 1,000,000 | field / fieldBaseline | 1.0156 ± 0.0373 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 100,000 | accessor / accessorBaseline | 1.0014 ± 0.0112 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 100,000 | field / fieldBaseline | 0.9975 ± 0.0145 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 1,000,000 | accessor / accessorBaseline | 0.9908 ± 0.0181 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 1,000,000 | field / fieldBaseline | 1.0034 ± 0.0240 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 100,000 | accessor / accessorBaseline | 0.9930 ± 0.0170 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 100,000 | field / fieldBaseline | 0.9883 ± 0.0145 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 1,000,000 | accessor / accessorBaseline | 1.0078 ± 0.0166 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 1,000,000 | field / fieldBaseline | 1.0019 ± 0.0151 | ≥ 0.95 | – | met |
| GroupOverheadBenchmark | – | 100 | accessor / accessorBaseline | 0.9592 ± 0.0413 | ≥ 0.90 | – | met |
| WorldChurnBenchmark | – | 100,000 | typed / generic | 1.0478 ± 0.0235 | ≥ 0.95 | – | met |

## Method

- A ratio is mean score / mean score; its relative error is √((e₁/s₁)² + (e₂/s₂)²), where e is JMH's error (the half-width of its 99.9 % confidence interval).
- A ratio that misses its threshold by less than its error is rerun once (the cell's every method, in a new session), and the rerun decides.
- `idiomaticBaseline` indexes the accessor shape's columns directly; `accessor` / `field` compares the shapes.
- `EmptyCommandsBenchmark`'s `commands` parameter is part of its methods' names, so `with` and `without` form one cell: they run in the same session, and are rerun together.
- The `CommandsBenchmark` thresholds are the owner's of 2026-12-04 ([benchmark-criteria](../decisions/benchmark-criteria.md)).
- The `CommandsBenchmark` gated rows and scores come from a later run of `CommandsBenchmark` alone (same machine, default settings), after `shapeBaseline` was made to reuse its lookups across identical runs as the flush does.
