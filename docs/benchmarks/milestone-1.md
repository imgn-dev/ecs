# Milestone 1: library benchmarks

## Machine

- JVM: OpenJDK 64-Bit Server VM 25.0.5+8-LTS (Eclipse Adoptium)
- CPU: Apple silicon (CPU implementer 0x61), SIMD: NEON (128-bit)
- Cores: 10
- OS: Linux 7.2.12-orbstack-00394-gbecdd6130068 aarch64
- Virtualization: OrbStack Linux VM

## Verdict on this machine

- Gated ratios met: 20 of 23.
- Not met: IterationBenchmark at 10,000, field / fieldBaseline.
- Not met: FragmentationBenchmark at 100,000, field / fieldBaseline.
- Not met: FragmentationBenchmark at 1,000,000, field / fieldBaseline.
- An aarch64 machine: the thresholds gate on the aarch64 development machine.
- The x86-64 case (AVX2 or wider) is unmeasured by this report.
- Allocation: the benchmark allocation tests (`*AllocationTest`, part of `./mvnw verify`) count the benchmark thread's bytes exactly; this report does not run them.

## Gated ratios

| Benchmark | Workload | Entities | Ratio | Value | Threshold | Rerun | Result |
|---|---|---:|---|---:|---:|---:|---|
| IterationBenchmark | – | 10,000 | accessor / accessorBaseline | 1.0222 ± 0.0392 | ≥ 0.90 | – | met |
| IterationBenchmark | – | 10,000 | field / fieldBaseline | 0.6927 ± 0.0396 | ≥ 0.90 | – | **missed** |
| IterationBenchmark | – | 100,000 | accessor / accessorBaseline | 1.1109 ± 0.0216 | ≥ 0.95 | – | met |
| IterationBenchmark | – | 100,000 | field / fieldBaseline | 1.0067 ± 0.0394 | ≥ 0.95 | – | met |
| IterationBenchmark | – | 1,000,000 | accessor / accessorBaseline | 1.0127 ± 0.0239 | ≥ 0.95 | – | met |
| IterationBenchmark | – | 1,000,000 | field / fieldBaseline | 1.0038 ± 0.0415 | ≥ 0.95 | – | met |
| FragmentationBenchmark | – | 100,000 | accessor / accessorBaseline | 0.9880 ± 0.0370 | ≥ 0.90 | – | met |
| FragmentationBenchmark | – | 100,000 | field / fieldBaseline | 0.6674 ± 0.0415 | ≥ 0.90 | – | **missed** |
| FragmentationBenchmark | – | 1,000,000 | accessor / accessorBaseline | 1.0463 ± 0.0459 | ≥ 0.90 | – | met |
| FragmentationBenchmark | – | 1,000,000 | field / fieldBaseline | 0.7329 ± 0.0073 | ≥ 0.90 | – | **missed** |
| FieldKindsBenchmark | MIXED | 100,000 | accessor / accessorBaseline | 1.0174 ± 0.0393 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | MIXED | 100,000 | field / fieldBaseline | 0.9925 ± 0.0598 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | MIXED | 1,000,000 | accessor / accessorBaseline | 1.0649 ± 0.0596 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | MIXED | 1,000,000 | field / fieldBaseline | 1.0043 ± 0.0206 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 100,000 | accessor / accessorBaseline | 0.9807 ± 0.0262 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 100,000 | field / fieldBaseline | 0.9746 ± 0.0300 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 1,000,000 | accessor / accessorBaseline | 1.0157 ± 0.0388 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 1,000,000 | field / fieldBaseline | 0.9792 ± 0.0370 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 100,000 | accessor / accessorBaseline | 1.0025 ± 0.0205 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 100,000 | field / fieldBaseline | 0.9956 ± 0.0166 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 1,000,000 | accessor / accessorBaseline | 1.0051 ± 0.0126 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 1,000,000 | field / fieldBaseline | 1.0072 ± 0.0163 | ≥ 0.95 | – | met |
| GroupOverheadBenchmark | – | 100 | accessor / accessorBaseline | 1.0084 ± 0.0577 | ≥ 0.90 | – | met |

## Scores (ticks/s, ± JMH's 99.9 % error; first run)

| Benchmark | Workload | Entities | accessor | accessorBaseline | field | fieldBaseline | idiomaticBaseline |
|---|---|---:|---:|---:|---:|---:|---:|
| IterationBenchmark | – | 10,000 | 418,142.6 ± 12,608.4 | 409,052.3 ± 9,704.4 | 106,080.5 ± 5,367.2 | 153,137.9 ± 4,051.7 | 408,269.9 ± 14,104.6 |
| IterationBenchmark | – | 100,000 | 35,890.3 ± 527.4 | 32,307.2 ± 411.4 | 9,903.3 ± 295.2 | 9,837.0 ± 249.9 | 33,043.1 ± 202.5 |
| IterationBenchmark | – | 1,000,000 | 3,401.2 ± 59.8 | 3,358.7 ± 52.8 | 963.6 ± 21.1 | 959.9 ± 33.6 | 3,076.2 ± 36.1 |
| FragmentationBenchmark | – | 100,000 | 33,981.4 ± 688.4 | 34,395.2 ± 1,082.6 | 9,989.3 ± 566.9 | 14,968.2 ± 379.0 | 33,000.3 ± 913.2 |
| FragmentationBenchmark | – | 1,000,000 | 2,829.1 ± 105.5 | 2,703.9 ± 62.4 | 1,069.5 ± 6.3 | 1,459.2 ± 11.7 | 2,753.4 ± 67.4 |
| FieldKindsBenchmark | MIXED | 100,000 | 14,877.8 ± 348.2 | 14,623.9 ± 450.0 | 2,546.0 ± 63.2 | 2,565.3 ± 140.9 | 11,419.0 ± 426.5 |
| FieldKindsBenchmark | MIXED | 1,000,000 | 1,443.3 ± 27.6 | 1,355.3 ± 71.3 | 251.9 ± 4.6 | 250.8 ± 2.4 | 1,099.2 ± 53.4 |
| FieldKindsBenchmark | WIDE | 100,000 | 78,418.7 ± 1,871.9 | 79,965.7 ± 967.8 | 663.7 ± 15.0 | 681.0 ± 14.3 | 82,288.1 ± 986.7 |
| FieldKindsBenchmark | WIDE | 1,000,000 | 7,729.9 ± 175.1 | 7,610.4 ± 234.4 | 60.7 ± 1.9 | 62.0 ± 1.2 | 7,774.5 ± 401.9 |
| EntityIdBenchmark | – | 100,000 | 7,447.4 ± 74.6 | 7,428.6 ± 132.8 | 7,212.7 ± 72.0 | 7,244.9 ± 96.7 | 7,460.4 ± 58.3 |
| EntityIdBenchmark | – | 1,000,000 | 737.2 ± 4.1 | 733.5 ± 8.2 | 715.9 ± 10.5 | 710.8 ± 4.8 | 723.8 ± 18.9 |
| GroupOverheadBenchmark | – | 100 | 346,586.7 ± 9,738.2 | 343,705.1 ± 17,118.7 | – | – | 437,115.9 ± 12,932.1 |

## Reported ratios (first run)

| Benchmark | Workload | Entities | accessor / idiomaticBaseline | field / idiomaticBaseline | accessor / field |
|---|---|---:|---:|---:|---:|
| IterationBenchmark | – | 10,000 | 1.0242 ± 0.0470 | 0.2598 ± 0.0159 | 3.9417 ± 0.2322 |
| IterationBenchmark | – | 100,000 | 1.0862 ± 0.0173 | 0.2997 ± 0.0091 | 3.6241 ± 0.1204 |
| IterationBenchmark | – | 1,000,000 | 1.1057 ± 0.0234 | 0.3132 ± 0.0078 | 3.5298 ± 0.0992 |
| FragmentationBenchmark | – | 100,000 | 1.0297 ± 0.0353 | 0.3027 ± 0.0191 | 3.4018 ± 0.2050 |
| FragmentationBenchmark | – | 1,000,000 | 1.0275 ± 0.0458 | 0.3884 ± 0.0098 | 2.6453 ± 0.0999 |
| FieldKindsBenchmark | MIXED | 100,000 | 1.3029 ± 0.0574 | 0.2230 ± 0.0100 | 5.8436 ± 0.1994 |
| FieldKindsBenchmark | MIXED | 1,000,000 | 1.3131 ± 0.0685 | 0.2292 ± 0.0119 | 5.7293 ± 0.1508 |
| FieldKindsBenchmark | WIDE | 100,000 | 0.9530 ± 0.0255 | 0.0081 ± 0.0002 | 118.1536 ± 3.8830 |
| FieldKindsBenchmark | WIDE | 1,000,000 | 0.9943 ± 0.0561 | 0.0078 ± 0.0005 | 127.4141 ± 4.9956 |
| EntityIdBenchmark | – | 100,000 | 0.9983 ± 0.0127 | 0.9668 ± 0.0122 | 1.0325 ± 0.0146 |
| EntityIdBenchmark | – | 1,000,000 | 1.0186 ± 0.0272 | 0.9891 ± 0.0297 | 1.0298 ± 0.0162 |
| GroupOverheadBenchmark | – | 100 | 0.7929 ± 0.0324 | – | – |

## WorldChurnBenchmark (operations/s; no ratio)

One operation destroys an entity, creates one and adds two components.

| Entities | generic |
|---:|---:|
| 100,000 | 9,660,861.1 ± 216,824.0 |

## EngineBuildBenchmark (ms, one cold call per fork; no gate)

| Method | Time |
|---|---:|
| buildEngine | 14.702 ± 3.209 |
| createInjector | 25.563 ± 16.068 |

## Method

- A ratio is mean score / mean score; its relative error is √((e₁/s₁)² + (e₂/s₂)²), where e is JMH's error (the half-width of its 99.9 % confidence interval).
- A ratio that misses its threshold by less than its error is rerun once (the cell's every method, in a new session), and the rerun decides.
- `idiomaticBaseline` indexes the accessor shape's columns directly; `accessor` / `field` compares the shapes.

