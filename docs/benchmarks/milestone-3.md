# Milestone 3: library benchmarks

## Machine

- JVM: OpenJDK 64-Bit Server VM 25.0.5+8-LTS (Eclipse Adoptium)
- CPU: Apple silicon (CPU implementer 0x61), SIMD: NEON (128-bit)
- Cores: 10
- OS: Linux 7.2.12-orbstack-00394-gbecdd6130068 aarch64
- Virtualization: OrbStack Linux VM

## Verdict on this machine

- Gated ratios met: 49 of 49, against the thresholds set from this measurement for `QueryBenchmark` `SCAN` (≥ 0.10) and `CursorScanBenchmark` (≥ 0.20); 45 of 49 against the milestone's 0.70 for both ([benchmark-criteria](../decisions/benchmark-criteria.md)).
- Milestones 1 and 2's gates, re-run on this build: all met (below, among the gated ratios).
- Raised at the code review: QueryBenchmark PAIRS, accessor / accessorBaseline is below 0.50; a per-cursor cache is the proposed fix.
- Raised at the code review: QueryBenchmark PAIRS, field / fieldBaseline is below 0.50; a per-cursor cache is the proposed fix.
- Resolution: the per-cursor cache was assessed at about 0.14 and not implemented; the cursor loop dominates, and a counted iteration API is raised at the code gate ([benchmark-criteria](../decisions/benchmark-criteria.md)).
- An aarch64 machine: the thresholds gate on the aarch64 development machine.
- The x86-64 case (AVX2 or wider) is unmeasured by this report.
- Allocation: the benchmark allocation tests (`*AllocationTest`, part of `./mvnw verify`) count the benchmark thread's bytes exactly; this report does not run them.

## Gated ratios

| Benchmark | Workload | Entities | Ratio | Value | Threshold | Rerun | Result |
|---|---|---:|---|---:|---:|---:|---|
| IterationBenchmark | – | 10,000 | accessor / accessorBaseline | 1.0003 ± 0.0138 | ≥ 0.90 | – | met |
| IterationBenchmark | – | 10,000 | field / fieldBaseline | 1.0005 ± 0.0186 | ≥ 0.90 | – | met |
| IterationBenchmark | – | 100,000 | accessor / accessorBaseline | 1.0096 ± 0.0174 | ≥ 0.95 | – | met |
| IterationBenchmark | – | 100,000 | field / fieldBaseline | 0.9911 ± 0.0350 | ≥ 0.95 | – | met |
| IterationBenchmark | – | 1,000,000 | accessor / accessorBaseline | 1.0069 ± 0.0194 | ≥ 0.95 | – | met |
| IterationBenchmark | – | 1,000,000 | field / fieldBaseline | 0.9718 ± 0.0196 | ≥ 0.95 | – | met |
| FragmentationBenchmark | – | 100,000 | accessor / accessorBaseline | 1.0095 ± 0.0340 | ≥ 0.90 | – | met |
| FragmentationBenchmark | – | 100,000 | field / fieldBaseline | 1.0032 ± 0.0067 | ≥ 0.90 | – | met |
| FragmentationBenchmark | – | 1,000,000 | accessor / accessorBaseline | 0.9993 ± 0.0159 | ≥ 0.90 | – | met |
| FragmentationBenchmark | – | 1,000,000 | field / fieldBaseline | 0.9954 ± 0.0215 | ≥ 0.90 | – | met |
| FieldKindsBenchmark | MIXED | 100,000 | accessor / accessorBaseline | 1.0105 ± 0.0136 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | MIXED | 100,000 | field / fieldBaseline | 0.9957 ± 0.0171 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | MIXED | 1,000,000 | accessor / accessorBaseline | 1.0090 ± 0.0102 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | MIXED | 1,000,000 | field / fieldBaseline | 0.9998 ± 0.0149 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 100,000 | accessor / accessorBaseline | 1.0069 ± 0.0124 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 100,000 | field / fieldBaseline | 0.9997 ± 0.0092 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 1,000,000 | accessor / accessorBaseline | 1.0235 ± 0.0196 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 1,000,000 | field / fieldBaseline | 1.0082 ± 0.0235 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 100,000 | accessor / accessorBaseline | 1.0022 ± 0.0070 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 100,000 | field / fieldBaseline | 0.9927 ± 0.0265 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 1,000,000 | accessor / accessorBaseline | 0.9997 ± 0.0078 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 1,000,000 | field / fieldBaseline | 0.9974 ± 0.0133 | ≥ 0.95 | – | met |
| StoreAccessBenchmark | – | 100,000 | accessor / accessorBaseline | 0.9104 ± 0.0212 | ≥ 0.90 | – | met |
| StoreAccessBenchmark | – | 100,000 | field / fieldBaseline | 1.0058 ± 0.0154 | ≥ 0.90 | – | met |
| StoreAccessBenchmark | – | 1,000,000 | accessor / accessorBaseline | 0.9423 ± 0.0720 | ≥ 0.90 | – | met |
| StoreAccessBenchmark | – | 1,000,000 | field / fieldBaseline | 1.0007 ± 0.0517 | ≥ 0.90 | – | met |
| AspectFilterBenchmark | – | 10,000 | accessor / accessorBaseline | 0.9911 ± 0.0218 | ≥ 0.90 | – | met |
| AspectFilterBenchmark | – | 10,000 | field / fieldBaseline | 1.1720 ± 0.0416 | ≥ 0.90 | – | met |
| AspectFilterBenchmark | – | 100,000 | accessor / accessorBaseline | 0.9939 ± 0.0154 | ≥ 0.95 | – | met |
| AspectFilterBenchmark | – | 100,000 | field / fieldBaseline | 1.1489 ± 0.0380 | ≥ 0.95 | – | met |
| AspectFilterBenchmark | – | 1,000,000 | accessor / accessorBaseline | 1.0086 ± 0.0257 | ≥ 0.95 | – | met |
| AspectFilterBenchmark | – | 1,000,000 | field / fieldBaseline | 0.9941 ± 0.0139 | ≥ 0.95 | – | met |
| OptionalComponentBenchmark | – | 100,000 | accessor / accessorBaseline | 0.9995 ± 0.0054 | ≥ 0.95 | – | met |
| OptionalComponentBenchmark | – | 100,000 | field / fieldBaseline | 1.0060 ± 0.0129 | ≥ 0.95 | – | met |
| OptionalComponentBenchmark | – | 1,000,000 | accessor / accessorBaseline | 0.9923 ± 0.0203 | ≥ 0.95 | – | met |
| OptionalComponentBenchmark | – | 1,000,000 | field / fieldBaseline | 0.9963 ± 0.0130 | ≥ 0.95 | – | met |
| QueryBenchmark | SCAN | 1,000 | accessor / accessorBaseline | 0.1488 ± 0.0015 | ≥ 0.10 | – | met |
| QueryBenchmark | SCAN | 1,000 | field / fieldBaseline | 0.2080 ± 0.0020 | ≥ 0.10 | – | met |
| QueryLookupBenchmark | CONTAINS, PARAMETER | 100,000 | accessor / accessorBaseline | 0.9680 ± 0.0312 | ≥ 0.90 | – | met |
| QueryLookupBenchmark | CONTAINS, WORLD | 100,000 | accessor / accessorBaseline | 0.9629 ± 0.0093 | ≥ 0.90 | – | met |
| QueryLookupBenchmark | COUNT, PARAMETER | 100,000 | accessor / accessorBaseline | 1.0010 ± 0.0176 | ≥ 0.90 | – | met |
| QueryLookupBenchmark | COUNT, WORLD | 100,000 | accessor / accessorBaseline | 1.0001 ± 0.0163 | ≥ 0.90 | – | met |
| CursorScanBenchmark | – | 100,000 | accessor / accessorBaseline | 0.2594 ± 0.0080 | ≥ 0.20 | – | met |
| CursorScanBenchmark | – | 100,000 | field / fieldBaseline | 0.2978 ± 0.0081 | ≥ 0.20 | – | met |
| GroupOverheadBenchmark | – | 100 | accessor / accessorBaseline | 0.9730 ± 0.0176 | ≥ 0.90 | – | met |
| EmptyCommandsBenchmark | – | 100 | accessor (with) / accessor (without) | 0.9505 ± 0.0241 | ≥ 0.95 | – | met |
| CommandsBenchmark | ONE_PERCENT | 100,000 | library / shapeBaseline | 0.5108 ± 0.0141 | ≥ 0.45 | – | met |
| CommandsBenchmark | TEN_PERCENT | 100,000 | library / shapeBaseline | 0.4444 ± 0.0267 | ≥ 0.35 | – | met |
| WorldChurnBenchmark | – | 100,000 | typed / generic | 1.0455 ± 0.0327 | ≥ 0.95 | – | met |

## Scores (ticks/s, ± JMH's 99.9 % error; first run)

| Benchmark | Workload | Entities | accessor | accessorBaseline | field | fieldBaseline | idiomaticBaseline |
|---|---|---:|---:|---:|---:|---:|---:|
| IterationBenchmark | – | 10,000 | 380,399.7 ± 4,390.5 | 380,289.4 ± 2,849.3 | 154,629.4 ± 405.9 | 154,555.5 ± 2,843.3 | 387,865.8 ± 2,071.0 |
| IterationBenchmark | – | 100,000 | 33,331.9 ± 418.3 | 33,015.5 ± 388.2 | 10,135.7 ± 261.3 | 10,226.3 ± 247.3 | 33,437.5 ± 730.1 |
| IterationBenchmark | – | 1,000,000 | 3,373.3 ± 54.9 | 3,350.1 ± 34.7 | 974.1 ± 18.6 | 1,002.4 ± 6.6 | 3,099.4 ± 32.8 |
| FragmentationBenchmark | – | 100,000 | 33,618.8 ± 887.5 | 33,303.4 ± 697.4 | 15,612.0 ± 66.9 | 15,562.7 ± 80.5 | 33,063.8 ± 283.2 |
| FragmentationBenchmark | – | 1,000,000 | 2,718.4 ± 22.5 | 2,720.4 ± 37.0 | 1,441.3 ± 29.3 | 1,448.0 ± 10.6 | 2,730.8 ± 32.5 |
| FieldKindsBenchmark | MIXED | 100,000 | 15,343.1 ± 118.6 | 15,183.3 ± 168.1 | 2,598.6 ± 25.2 | 2,609.9 ± 37.0 | 13,875.7 ± 101.8 |
| FieldKindsBenchmark | MIXED | 1,000,000 | 1,404.4 ± 8.6 | 1,391.9 ± 11.1 | 254.8 ± 3.1 | 254.9 ± 2.2 | 1,287.6 ± 17.9 |
| FieldKindsBenchmark | WIDE | 100,000 | 81,597.5 ± 828.9 | 81,034.8 ± 559.7 | 696.6 ± 3.4 | 696.8 ± 5.5 | 84,236.1 ± 827.8 |
| FieldKindsBenchmark | WIDE | 1,000,000 | 8,019.1 ± 127.7 | 7,835.2 ± 83.8 | 63.2 ± 0.6 | 62.6 ± 1.3 | 8,143.2 ± 160.7 |
| EntityIdBenchmark | – | 100,000 | 6,801.4 ± 25.1 | 6,786.1 ± 40.5 | 6,720.8 ± 158.1 | 6,770.2 ± 85.0 | 6,770.0 ± 41.1 |
| EntityIdBenchmark | – | 1,000,000 | 666.0 ± 3.5 | 666.3 ± 3.8 | 664.1 ± 7.5 | 665.9 ± 4.8 | 666.0 ± 3.3 |
| StoreAccessBenchmark | – | 100,000 | 937.9 ± 21.3 | 1,030.2 ± 5.5 | 994.0 ± 8.0 | 988.3 ± 12.8 | 7,062.9 ± 51.6 |
| StoreAccessBenchmark | – | 1,000,000 | 22.4 ± 1.6 | 23.8 ± 0.6 | 25.9 ± 1.0 | 25.9 ± 0.9 | 506.9 ± 20.5 |
| AspectFilterBenchmark | – | 10,000 | 3,009,445.8 ± 47,604.6 | 3,036,320.8 ± 46,185.6 | 1,040,074.7 ± 36,464.2 | 887,401.1 ± 5,051.5 | 3,677,106.2 ± 52,590.4 |
| AspectFilterBenchmark | – | 100,000 | 200,560.4 ± 1,652.0 | 201,800.8 ± 2,648.4 | 95,762.7 ± 2,960.3 | 83,348.7 ± 976.1 | 255,073.4 ± 3,838.2 |
| AspectFilterBenchmark | – | 1,000,000 | 20,065.9 ± 267.1 | 19,895.5 ± 433.2 | 8,058.4 ± 87.9 | 8,105.9 ± 71.1 | 25,643.4 ± 505.9 |
| OptionalComponentBenchmark | – | 100,000 | 18,109.2 ± 30.3 | 18,117.8 ± 93.4 | 15,111.0 ± 146.2 | 15,021.0 ± 125.8 | 78,642.1 ± 890.1 |
| OptionalComponentBenchmark | – | 1,000,000 | 1,676.2 ± 23.9 | 1,689.3 ± 24.9 | 1,313.6 ± 11.2 | 1,318.5 ± 13.1 | 6,552.1 ± 108.2 |
| QueryBenchmark | PAIRS | 1,000 | 98.6 ± 0.9 | 983.8 ± 10.9 | 124.5 ± 2.9 | 1,238.3 ± 8.4 | 1,630.5 ± 12.4 |
| QueryBenchmark | SCAN | 1,000 | 238.8 ± 1.7 | 1,605.3 ± 11.6 | 337.7 ± 2.4 | 1,623.8 ± 10.7 | 1,631.7 ± 9.2 |
| QueryLookupBenchmark | CONTAINS, PARAMETER | 100,000 | 1,411.6 ± 22.4 | 1,458.2 ± 40.9 | – | – | 5,363.4 ± 104.3 |
| QueryLookupBenchmark | CONTAINS, WORLD | 100,000 | 5,448.5 ± 22.8 | 5,658.4 ± 49.1 | – | – | 5,408.8 ± 74.3 |
| QueryLookupBenchmark | COUNT, PARAMETER | 100,000 | 1,433.7 ± 22.0 | 1,432.3 ± 12.1 | – | – | 1,450.8 ± 5.5 |
| QueryLookupBenchmark | COUNT, WORLD | 100,000 | 1,456.0 ± 16.0 | 1,455.8 ± 17.6 | – | – | 1,445.5 ± 20.3 |
| CursorScanBenchmark | – | 100,000 | 2,243.3 ± 61.2 | 8,649.0 ± 122.4 | 2,851.3 ± 52.6 | 9,574.6 ± 190.8 | 9,627.5 ± 71.0 |
| GroupOverheadBenchmark | – | 100 | 344,841.8 ± 3,325.9 | 354,401.1 ± 5,409.6 | – | – | 452,945.2 ± 7,314.1 |

## Reported ratios (first run)

| Benchmark | Workload | Entities | accessor / idiomaticBaseline | field / idiomaticBaseline | accessor / field |
|---|---|---:|---:|---:|---:|
| IterationBenchmark | – | 10,000 | 0.9808 ± 0.0125 | 0.3987 ± 0.0024 | 2.4601 ± 0.0291 |
| IterationBenchmark | – | 100,000 | 0.9968 ± 0.0251 | 0.3031 ± 0.0102 | 3.2885 ± 0.0943 |
| IterationBenchmark | – | 1,000,000 | 1.0884 ± 0.0211 | 0.3143 ± 0.0069 | 3.4629 ± 0.0869 |
| FragmentationBenchmark | – | 100,000 | 1.0168 ± 0.0282 | 0.4722 ± 0.0045 | 2.1534 ± 0.0576 |
| FragmentationBenchmark | – | 1,000,000 | 0.9955 ± 0.0144 | 0.5278 ± 0.0124 | 1.8860 ± 0.0414 |
| FieldKindsBenchmark | MIXED | 100,000 | 1.1058 ± 0.0118 | 0.1873 ± 0.0023 | 5.9043 ± 0.0732 |
| FieldKindsBenchmark | MIXED | 1,000,000 | 1.0908 ± 0.0165 | 0.1979 ± 0.0037 | 5.5111 ± 0.0749 |
| FieldKindsBenchmark | WIDE | 100,000 | 0.9687 ± 0.0137 | 0.0083 ± 0.0001 | 117.1404 ± 1.3204 |
| FieldKindsBenchmark | WIDE | 1,000,000 | 0.9848 ± 0.0250 | 0.0078 ± 0.0002 | 126.9677 ± 2.3489 |
| EntityIdBenchmark | – | 100,000 | 1.0046 ± 0.0071 | 0.9927 ± 0.0241 | 1.0120 ± 0.0241 |
| EntityIdBenchmark | – | 1,000,000 | 1.0001 ± 0.0072 | 0.9973 ± 0.0122 | 1.0029 ± 0.0124 |
| StoreAccessBenchmark | – | 100,000 | 0.1328 ± 0.0032 | 0.1407 ± 0.0015 | 0.9435 ± 0.0227 |
| StoreAccessBenchmark | – | 1,000,000 | 0.0442 ± 0.0037 | 0.0511 ± 0.0028 | 0.8652 ± 0.0707 |
| AspectFilterBenchmark | – | 10,000 | 0.8184 ± 0.0175 | 0.2829 ± 0.0107 | 2.8935 ± 0.1113 |
| AspectFilterBenchmark | – | 100,000 | 0.7863 ± 0.0135 | 0.3754 ± 0.0129 | 2.0943 ± 0.0670 |
| AspectFilterBenchmark | – | 1,000,000 | 0.7825 ± 0.0186 | 0.3143 ± 0.0071 | 2.4900 ± 0.0428 |
| OptionalComponentBenchmark | – | 100,000 | 0.2303 ± 0.0026 | 0.1921 ± 0.0029 | 1.1984 ± 0.0118 |
| OptionalComponentBenchmark | – | 1,000,000 | 0.2558 ± 0.0056 | 0.2005 ± 0.0037 | 1.2761 ± 0.0212 |
| QueryBenchmark | PAIRS | 1,000 | 0.0605 ± 0.0007 | 0.0764 ± 0.0018 | 0.7920 ± 0.0197 |
| QueryBenchmark | SCAN | 1,000 | 0.1464 ± 0.0013 | 0.2070 ± 0.0019 | 0.7072 ± 0.0072 |
| QueryLookupBenchmark | CONTAINS, PARAMETER | 100,000 | 0.2632 ± 0.0066 | – | – |
| QueryLookupBenchmark | CONTAINS, WORLD | 100,000 | 1.0073 ± 0.0145 | – | – |
| QueryLookupBenchmark | COUNT, PARAMETER | 100,000 | 0.9882 ± 0.0156 | – | – |
| QueryLookupBenchmark | COUNT, WORLD | 100,000 | 1.0072 ± 0.0180 | – | – |
| CursorScanBenchmark | – | 100,000 | 0.2330 ± 0.0066 | 0.2962 ± 0.0059 | 0.7868 ± 0.0259 |
| GroupOverheadBenchmark | – | 100 | 0.7613 ± 0.0143 | – | – |

## QueryBenchmark PAIRS (first run; reported, no threshold)

Three reads in four follow a read in another table, so a store's single-entry `Columns` cache refreshes on each of them. A ratio below 0.50 is raised at the code review, with a per-cursor cache as the proposed fix.

| Entities | Ratio | Value | Below the flag |
|---:|---|---:|---|
| 1,000 | accessor / accessorBaseline | 0.1002 ± 0.0015 | **yes** |
| 1,000 | field / fieldBaseline | 0.1006 ± 0.0024 | **yes** |

## CommandsBenchmark (ticks/s, ± JMH's 99.9 % error; first run)

| Workload | Entities | library | shapeBaseline | idiomaticBaseline | library / idiomaticBaseline |
|---|---:|---:|---:|---:|---:|
| ONE_PERCENT | 100,000 | 3,074.1 ± 26.5 | 6,018.4 ± 158.3 | 7,652.3 ± 175.5 | 0.4017 ± 0.0098 |
| TEN_PERCENT | 100,000 | 708.7 ± 39.2 | 1,595.0 ± 37.6 | 2,681.4 ± 39.9 | 0.2643 ± 0.0151 |

## EmptyCommandsBenchmark (ticks/s, ± JMH's 99.9 % error; first run)

| Commands | Entities | accessor | accessorBaseline | idiomaticBaseline | accessor / accessorBaseline | accessor / idiomaticBaseline |
|---|---:|---:|---:|---:|---:|---:|
| with | 100 | 327,058.9 ± 4,607.3 | 354,210.3 ± 3,510.7 | 450,088.8 ± 6,518.9 | 0.9233 ± 0.0159 | 0.7267 ± 0.0147 |
| without | 100 | 344,108.2 ± 7,275.4 | 354,964.9 ± 4,478.6 | 455,107.6 ± 4,737.4 | 0.9694 ± 0.0239 | 0.7561 ± 0.0178 |

## WorldChurnBenchmark (operations/s, ± JMH's 99.9 % error; first run)

One operation destroys an entity, creates one and adds two components and a tag: `generic` through `world.add`, `typed` through the world's stores.

| Entities | generic | typed | typed / generic |
|---:|---:|---:|---:|
| 100,000 | 9,266,829.3 ± 247,468.3 | 9,688,180.0 ± 157,688.0 | 1.0455 ± 0.0327 |

## EngineBuildBenchmark (ms, one cold call per fork; no gate)

| Method | Time |
|---|---:|
| buildEngine | 17.132 ± 8.451 |
| createInjector | 17.480 ± 1.362 |

## Non-regression (after / before; ops/s, ± JMH's 99.9 % error)

Milestone 2's `WorldChurnBenchmark` and `CommandsBenchmark`, with this milestone's open-cursor checks, against the
build before it (`e5725d8`): both builds in one session on this machine, their forks alternating (three each, one fork
per JMH run, default iterations); each mean and error is over the 15 measured iterations of a build. Gate: after /
before ≥ 0.95, with the rerun rule. Met: 8 of 8, one on rerun.

| Benchmark | Method | Workload | Entities | before | after | after / before | Result |
|---|---|---|---:|---:|---:|---:|---|
| CommandsBenchmark | library | ONE_PERCENT | 100,000 | 3,073.4 ± 63.1 | 3,024.2 ± 122.7 | 0.9840 ± 0.0447 | met |
| CommandsBenchmark | library | TEN_PERCENT | 100,000 | 694.8 ± 27.8 | 730.4 ± 20.1 | 1.0513 ± 0.0511 | met |
| CommandsBenchmark | shapeBaseline | ONE_PERCENT | 100,000 | 6,063.8 ± 86.9 | 6,108.3 ± 143.0 | 1.0073 ± 0.0277 | met |
| CommandsBenchmark | shapeBaseline | TEN_PERCENT | 100,000 | 1,628.6 ± 22.6 | 1,608.2 ± 41.4 | 0.9875 ± 0.0289 | met |
| CommandsBenchmark | idiomaticBaseline | ONE_PERCENT | 100,000 | 7,607.6 ± 185.4 | 7,678.5 ± 143.9 | 1.0093 ± 0.0310 | met |
| CommandsBenchmark | idiomaticBaseline | TEN_PERCENT | 100,000 | 2,728.9 ± 42.8 | 2,663.2 ± 105.2 | 0.9759 ± 0.0415 | met |
| WorldChurnBenchmark | generic | – | 100,000 | 9,568,191.9 ± 257,186.5 | 9,478,254.4 ± 61,841.7 | 0.9906 ± 0.0274 | met |
| WorldChurnBenchmark | typed | – | 100,000 | 10,296,079.5 ± 61,194.9 | 9,620,308.0 ± 208,331.7 | 0.9344 ± 0.0210 | within error, rerun |
| WorldChurnBenchmark | typed (rerun) | – | 100,000 | 10,180,767.7 ± 151,737.5 | 9,711,701.5 ± 118,400.2 | 0.9539 ± 0.0184 | met on rerun |

`typed` (immediate adds through the world's stores) is the closest: each immediate store call now also tests the
open-cursor count (`StoreSupport.frozen()`) beside the tick flag. The rerun's `generic` measured 0.9736 ± 0.0185.

## Method

- A ratio is mean score / mean score; its relative error is √((e₁/s₁)² + (e₂/s₂)²), where e is JMH's error (the half-width of its 99.9 % confidence interval).
- A ratio that misses its threshold by less than its error is rerun once (the cell's every method, in a new session), and the rerun decides.
- `idiomaticBaseline` indexes the accessor shape's columns directly; `accessor` / `field` compares the shapes.
- `EmptyCommandsBenchmark`'s `commands` parameter is part of its methods' names, so `with` and `without` form one cell: they run in the same session, and are rerun together.
- The `QueryBenchmark` `SCAN` and `CursorScanBenchmark` rows show the thresholds set from this run's ratios after the
  milestone's perf pass (≥ 0.10 and ≥ 0.20; [benchmark-criteria](../decisions/benchmark-criteria.md)); the report ran
  against the milestone's 0.70 and marked the four rows missed, with the same values.
- `QueryBenchmark` `PAIRS`: the single-entry cache's refreshes are the smaller part of the gap; the cursor loop is the
  larger, as `SCAN` shows ([benchmark-criteria](../decisions/benchmark-criteria.md)).
- `AspectFilterBenchmark` `field` / `fieldBaseline` is 1.17 at 10,000 entities and 1.15 at 100,000, 0.99 at 1,000,000:
  the library is faster than a baseline that mirrors its loop, while both fit in cache. This run does not explain it
  (no inlining or compilation log was taken); if it persists, compare `-XX:+PrintCompilation` and the inlining of
  `field` and `fieldBaseline` before a later milestone reuses that baseline.
