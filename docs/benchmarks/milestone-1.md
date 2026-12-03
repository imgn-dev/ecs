# Milestone 1: library benchmarks

## Machine

- JVM: OpenJDK 64-Bit Server VM 25.0.5+8-LTS (Eclipse Adoptium)
- CPU: Apple silicon (CPU implementer 0x61), SIMD: NEON (128-bit)
- Cores: 10
- OS: Linux 7.2.12-orbstack-00394-gbecdd6130068 aarch64
- Virtualization: OrbStack Linux VM

## Verdict on this machine

- Gated ratios met: 23 of 23.
- An aarch64 machine: the thresholds gate on the aarch64 development machine.
- The x86-64 case (AVX2 or wider) is unmeasured by this report.
- Allocation: the benchmark allocation tests (`*AllocationTest`, part of `./mvnw verify`) count the benchmark thread's bytes exactly; this report does not run them.

## Gated ratios

| Benchmark | Workload | Entities | Ratio | Value | Threshold | Rerun | Result |
|---|---|---:|---|---:|---:|---:|---|
| IterationBenchmark | – | 10,000 | accessor / accessorBaseline | 1.0025 ± 0.0248 | ≥ 0.90 | – | met |
| IterationBenchmark | – | 10,000 | field / fieldBaseline | 0.9979 ± 0.0141 | ≥ 0.90 | – | met |
| IterationBenchmark | – | 100,000 | accessor / accessorBaseline | 0.9901 ± 0.0341 | ≥ 0.95 | – | met |
| IterationBenchmark | – | 100,000 | field / fieldBaseline | 0.9809 ± 0.0308 | ≥ 0.95 | – | met |
| IterationBenchmark | – | 1,000,000 | accessor / accessorBaseline | 0.9954 ± 0.0214 | ≥ 0.95 | – | met |
| IterationBenchmark | – | 1,000,000 | field / fieldBaseline | 0.9835 ± 0.0246 | ≥ 0.95 | – | met |
| FragmentationBenchmark | – | 100,000 | accessor / accessorBaseline | 1.0012 ± 0.0293 | ≥ 0.90 | – | met |
| FragmentationBenchmark | – | 100,000 | field / fieldBaseline | 0.9984 ± 0.0132 | ≥ 0.90 | – | met |
| FragmentationBenchmark | – | 1,000,000 | accessor / accessorBaseline | 1.0117 ± 0.0144 | ≥ 0.90 | – | met |
| FragmentationBenchmark | – | 1,000,000 | field / fieldBaseline | 0.9978 ± 0.0121 | ≥ 0.90 | – | met |
| FieldKindsBenchmark | MIXED | 100,000 | accessor / accessorBaseline | 1.0216 ± 0.0257 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | MIXED | 100,000 | field / fieldBaseline | 1.0036 ± 0.0144 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | MIXED | 1,000,000 | accessor / accessorBaseline | 0.9996 ± 0.0138 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | MIXED | 1,000,000 | field / fieldBaseline | 1.0146 ± 0.0172 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 100,000 | accessor / accessorBaseline | 1.0114 ± 0.0286 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 100,000 | field / fieldBaseline | 0.9816 ± 0.0259 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 1,000,000 | accessor / accessorBaseline | 0.9688 ± 0.0209 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 1,000,000 | field / fieldBaseline | 0.9629 ± 0.0364 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 100,000 | accessor / accessorBaseline | 1.0303 ± 0.0293 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 100,000 | field / fieldBaseline | 0.9572 ± 0.0218 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 1,000,000 | accessor / accessorBaseline | 1.0464 ± 0.0200 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 1,000,000 | field / fieldBaseline | 0.9871 ± 0.0221 | ≥ 0.95 | – | met |
| GroupOverheadBenchmark | – | 100 | accessor / accessorBaseline | 0.9980 ± 0.0212 | ≥ 0.90 | – | met |

## Scores (ticks/s, ± JMH's 99.9 % error; first run)

| Benchmark | Workload | Entities | accessor | accessorBaseline | field | fieldBaseline | idiomaticBaseline |
|---|---|---:|---:|---:|---:|---:|---:|
| IterationBenchmark | – | 10,000 | 408,319.4 ± 9,088.8 | 407,294.8 ± 4,399.8 | 154,868.3 ± 1,567.1 | 155,195.8 ± 1,522.6 | 417,412.2 ± 9,691.1 |
| IterationBenchmark | – | 100,000 | 32,662.3 ± 986.8 | 32,990.3 ± 548.4 | 10,094.0 ± 206.1 | 10,290.5 ± 245.9 | 33,644.6 ± 563.5 |
| IterationBenchmark | – | 1,000,000 | 3,396.6 ± 43.3 | 3,412.3 ± 59.2 | 960.3 ± 7.3 | 976.4 ± 23.3 | 3,145.3 ± 69.8 |
| FragmentationBenchmark | – | 100,000 | 34,806.2 ± 772.8 | 34,764.1 ± 663.8 | 15,749.8 ± 90.9 | 15,775.0 ± 187.0 | 34,129.8 ± 728.2 |
| FragmentationBenchmark | – | 1,000,000 | 2,816.6 ± 30.8 | 2,783.9 ± 25.6 | 1,480.4 ± 14.6 | 1,483.7 ± 10.4 | 2,846.2 ± 42.0 |
| FieldKindsBenchmark | MIXED | 100,000 | 14,895.1 ± 121.9 | 14,580.4 ± 347.1 | 2,613.9 ± 23.0 | 2,604.4 ± 29.5 | 11,799.5 ± 44.7 |
| FieldKindsBenchmark | MIXED | 1,000,000 | 1,455.7 ± 17.3 | 1,456.2 ± 10.2 | 258.0 ± 2.8 | 254.3 ± 3.3 | 1,137.5 ± 14.8 |
| FieldKindsBenchmark | WIDE | 100,000 | 80,366.9 ± 1,325.8 | 79,462.6 ± 1,826.6 | 686.1 ± 17.5 | 699.0 ± 4.6 | 83,965.1 ± 497.9 |
| FieldKindsBenchmark | WIDE | 1,000,000 | 7,765.8 ± 101.9 | 8,016.0 ± 137.4 | 61.5 ± 2.2 | 63.8 ± 0.8 | 8,307.0 ± 175.6 |
| EntityIdBenchmark | – | 100,000 | 7,375.0 ± 95.5 | 7,157.9 ± 181.4 | 6,802.4 ± 121.7 | 7,106.9 ± 100.4 | 7,299.6 ± 85.3 |
| EntityIdBenchmark | – | 1,000,000 | 723.5 ± 8.0 | 691.4 ± 10.8 | 679.6 ± 11.0 | 688.4 ± 10.6 | 720.7 ± 6.6 |
| GroupOverheadBenchmark | – | 100 | 353,087.2 ± 4,594.5 | 353,787.8 ± 5,921.9 | – | – | 457,039.8 ± 3,663.3 |

## Reported ratios (first run)

| Benchmark | Workload | Entities | accessor / idiomaticBaseline | field / idiomaticBaseline | accessor / field |
|---|---|---:|---:|---:|---:|
| IterationBenchmark | – | 10,000 | 0.9782 ± 0.0315 | 0.3710 ± 0.0094 | 2.6366 ± 0.0645 |
| IterationBenchmark | – | 100,000 | 0.9708 ± 0.0335 | 0.3000 ± 0.0079 | 3.2358 ± 0.1180 |
| IterationBenchmark | – | 1,000,000 | 1.0799 ± 0.0276 | 0.3053 ± 0.0072 | 3.5368 ± 0.0524 |
| FragmentationBenchmark | – | 100,000 | 1.0198 ± 0.0314 | 0.4615 ± 0.0102 | 2.2099 ± 0.0507 |
| FragmentationBenchmark | – | 1,000,000 | 0.9896 ± 0.0182 | 0.5201 ± 0.0092 | 1.9026 ± 0.0280 |
| FieldKindsBenchmark | MIXED | 100,000 | 1.2623 ± 0.0114 | 0.2215 ± 0.0021 | 5.6984 ± 0.0684 |
| FieldKindsBenchmark | MIXED | 1,000,000 | 1.2797 ± 0.0225 | 0.2268 ± 0.0039 | 5.6428 ± 0.0911 |
| FieldKindsBenchmark | WIDE | 100,000 | 0.9571 ± 0.0168 | 0.0082 ± 0.0002 | 117.1382 ± 3.5633 |
| FieldKindsBenchmark | WIDE | 1,000,000 | 0.9348 ± 0.0233 | 0.0074 ± 0.0003 | 126.3446 ± 4.8110 |
| EntityIdBenchmark | – | 100,000 | 1.0103 ± 0.0176 | 0.9319 ± 0.0199 | 1.0842 ± 0.0239 |
| EntityIdBenchmark | – | 1,000,000 | 1.0039 ± 0.0144 | 0.9429 ± 0.0175 | 1.0646 ± 0.0209 |
| GroupOverheadBenchmark | – | 100 | 0.7726 ± 0.0118 | – | – |

## WorldChurnBenchmark (operations/s; no ratio)

One operation destroys an entity, creates one and adds two components.

| Entities | generic |
|---:|---:|
| 100,000 | 9,777,879.2 ± 145,070.0 |

## EngineBuildBenchmark (ms, one cold call per fork; no gate)

| Method | Time |
|---|---:|
| buildEngine | 11.873 ± 1.793 |
| createInjector | 21.564 ± 5.075 |

## Method

- A ratio is mean score / mean score; its relative error is √((e₁/s₁)² + (e₂/s₂)²), where e is JMH's error (the half-width of its 99.9 % confidence interval).
- A ratio that misses its threshold by less than its error is rerun once (the cell's every method, in a new session), and the rerun decides.
- `idiomaticBaseline` indexes the accessor shape's columns directly; `accessor` / `field` compares the shapes.

