# Milestone 10: library benchmarks

## Machine

- JVM: OpenJDK 64-Bit Server VM 25.0.5+8-LTS (Eclipse Adoptium)
- CPU: Apple silicon (CPU implementer 0x61), SIMD: NEON (128-bit)
- Cores: 10
- OS: Linux 7.2.12-orbstack-00394-gbecdd6130068 aarch64
- Virtualization: OrbStack Linux VM

## Verdict on this machine

- Gated ratios met: 132 of 139.
- Not met: IterationBenchmark false at 10,000, accessor / accessorBaseline.
- Not met: IterationBenchmark true at 10,000, accessor / accessorBaseline.
- Not met: EmptyCommandsBenchmark at 100, accessor (with) / accessor (without).
- Not met: ProviderDispatchBenchmark, accessor / accessorBaseline.
- Not met: ObserverBenchmark CHURN_UNOBSERVED, accessor / accessorBaseline.
- Not met: ObserverBenchmark CHURN_UNOBSERVED, field / fieldBaseline.
- Not met: TemplateBenchmark SPAWN_WORLD, field / fieldBaseline.
- OrderBenchmark at 10,000 systems: 14.245 ms, **missed** (gate: under 10 ms).
- OrderBenchmark with provider edges at 10,000 systems: 23.580 ms, **missed** (gate: under 20 ms).
- Raised at the code review: QueryBenchmark PAIRS, accessor / accessorBaseline is below 0.50; a per-cursor cache is the proposed fix.
- Raised at the code review: QueryBenchmark PAIRS, field / fieldBaseline is below 0.50; a per-cursor cache is the proposed fix.
- An aarch64 machine: the thresholds gate on the aarch64 development machine.
- The x86-64 case (AVX2 or wider) is unmeasured by this report.
- Allocation: the benchmark allocation tests (`*AllocationTest`, part of `./mvnw verify`) count the benchmark thread's bytes exactly; this report does not run them.

## Gated ratios

| Benchmark | Workload | Entities | Ratio | Value | Threshold | Rerun | Result |
|---|---|---:|---|---:|---:|---:|---|
| IterationBenchmark | false | 10,000 | accessor / accessorBaseline | 0.0311 ± 0.0014 | ≥ 0.90 | – | **missed** |
| IterationBenchmark | false | 10,000 | field / fieldBaseline | 1.0388 ± 0.8268 | ≥ 0.90 | – | met |
| IterationBenchmark | false | 100,000 | accessor / accessorBaseline | 0.9803 ± 0.3522 | ≥ 0.95 | – | met |
| IterationBenchmark | false | 100,000 | field / fieldBaseline | 1.3638 ± 0.1712 | ≥ 0.95 | – | met |
| IterationBenchmark | false | 1,000,000 | accessor / accessorBaseline | 0.9142 ± 0.2303 | ≥ 0.86 | – | met |
| IterationBenchmark | false | 1,000,000 | field / fieldBaseline | 1.3510 ± 0.2084 | ≥ 0.86 | – | met |
| IterationBenchmark | true | 10,000 | accessor / accessorBaseline | 0.5451 ± 0.0686 | ≥ 0.90 | – | **missed** |
| IterationBenchmark | true | 10,000 | field / fieldBaseline | 1.0214 ± 0.2062 | ≥ 0.90 | – | met |
| IterationBenchmark | true | 100,000 | accessor / accessorBaseline | 0.9129 ± 0.2847 | ≥ 0.87 | – | met |
| IterationBenchmark | true | 100,000 | field / fieldBaseline | 1.1746 ± 0.4177 | ≥ 0.87 | – | met |
| IterationBenchmark | true | 1,000,000 | accessor / accessorBaseline | 0.9447 ± 0.3463 | ≥ 0.89 | – | met |
| IterationBenchmark | true | 1,000,000 | field / fieldBaseline | 1.2011 ± 2.2767 | ≥ 0.89 | – | met |
| FragmentationBenchmark | – | 100,000 | accessor / accessorBaseline | 0.9732 ± 1.1686 | ≥ 0.90 | – | met |
| FragmentationBenchmark | – | 100,000 | field / fieldBaseline | 0.9815 ± 0.4711 | ≥ 0.90 | – | met |
| FragmentationBenchmark | – | 1,000,000 | accessor / accessorBaseline | 0.9891 ± 0.3616 | ≥ 0.90 | – | met |
| FragmentationBenchmark | – | 1,000,000 | field / fieldBaseline | 1.0032 ± 0.2664 | ≥ 0.90 | – | met |
| FieldKindsBenchmark | MIXED | 100,000 | accessor / accessorBaseline | 0.9259 ± 0.1108 | ≥ 0.85 | – | met |
| FieldKindsBenchmark | MIXED | 100,000 | field / fieldBaseline | 3.0565 ± 1.8406 | ≥ 0.85 | – | met |
| FieldKindsBenchmark | MIXED | 1,000,000 | accessor / accessorBaseline | 0.9319 ± 0.0961 | ≥ 0.95 | 0.9762 ± 0.6154 | met on rerun |
| FieldKindsBenchmark | MIXED | 1,000,000 | field / fieldBaseline | 2.8973 ± 1.0408 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 100,000 | accessor / accessorBaseline | 1.0320 ± 0.3681 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 100,000 | field / fieldBaseline | 1.1654 ± 0.5015 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 1,000,000 | accessor / accessorBaseline | 1.0094 ± 0.1134 | ≥ 0.95 | – | met |
| FieldKindsBenchmark | WIDE | 1,000,000 | field / fieldBaseline | 1.1145 ± 0.2247 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 100,000 | accessor / accessorBaseline | 0.9997 ± 0.0799 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 100,000 | field / fieldBaseline | 0.9931 ± 0.1303 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 1,000,000 | accessor / accessorBaseline | 0.9835 ± 0.1700 | ≥ 0.95 | – | met |
| EntityIdBenchmark | – | 1,000,000 | field / fieldBaseline | 1.0181 ± 0.1953 | ≥ 0.95 | – | met |
| StoreAccessBenchmark | – | 100,000 | accessor / accessorBaseline | 0.9083 ± 0.4035 | ≥ 0.90 | – | met |
| StoreAccessBenchmark | – | 100,000 | field / fieldBaseline | 1.0431 ± 0.8305 | ≥ 0.90 | – | met |
| StoreAccessBenchmark | – | 1,000,000 | accessor / accessorBaseline | 0.9447 ± 0.5587 | ≥ 0.90 | – | met |
| StoreAccessBenchmark | – | 1,000,000 | field / fieldBaseline | 0.9330 ± 1.7916 | ≥ 0.90 | – | met |
| AspectFilterBenchmark | – | 10,000 | accessor / accessorBaseline | 0.9760 ± 0.1633 | ≥ 0.90 | – | met |
| AspectFilterBenchmark | – | 10,000 | field / fieldBaseline | 0.9643 ± 0.1841 | ≥ 0.90 | – | met |
| AspectFilterBenchmark | – | 100,000 | accessor / accessorBaseline | 0.9996 ± 0.1227 | ≥ 0.95 | – | met |
| AspectFilterBenchmark | – | 100,000 | field / fieldBaseline | 1.1570 ± 0.2670 | ≥ 0.95 | – | met |
| AspectFilterBenchmark | – | 1,000,000 | accessor / accessorBaseline | 1.0163 ± 0.1283 | ≥ 0.95 | – | met |
| AspectFilterBenchmark | – | 1,000,000 | field / fieldBaseline | 1.1528 ± 0.0737 | ≥ 0.95 | – | met |
| OptionalComponentBenchmark | – | 100,000 | accessor / accessorBaseline | 1.1065 ± 0.3987 | ≥ 0.95 | – | met |
| OptionalComponentBenchmark | – | 100,000 | field / fieldBaseline | 1.2336 ± 0.2173 | ≥ 0.95 | – | met |
| OptionalComponentBenchmark | – | 1,000,000 | accessor / accessorBaseline | 1.0668 ± 0.6938 | ≥ 0.95 | – | met |
| OptionalComponentBenchmark | – | 1,000,000 | field / fieldBaseline | 1.2810 ± 0.0316 | ≥ 0.95 | – | met |
| QueryBenchmark | SCAN | 1,000 | accessor / accessorBaseline | 0.1478 ± 0.0623 | ≥ 0.10 | – | met |
| QueryBenchmark | SCAN | 1,000 | field / fieldBaseline | 0.2034 ± 0.0260 | ≥ 0.10 | – | met |
| QueryLookupBenchmark | CONTAINS, PARAMETER | 100,000 | accessor / accessorBaseline | 0.9383 ± 0.4507 | ≥ 0.90 | – | met |
| QueryLookupBenchmark | CONTAINS, WORLD | 100,000 | accessor / accessorBaseline | 1.0519 ± 1.6353 | ≥ 0.90 | – | met |
| QueryLookupBenchmark | COUNT, PARAMETER | 100,000 | accessor / accessorBaseline | 1.0035 ± 0.2340 | ≥ 0.90 | – | met |
| QueryLookupBenchmark | COUNT, WORLD | 100,000 | accessor / accessorBaseline | 0.9963 ± 0.0993 | ≥ 0.90 | – | met |
| CursorScanBenchmark | – | 100,000 | accessor / accessorBaseline | 0.2838 ± 0.1325 | ≥ 0.20 | – | met |
| CursorScanBenchmark | – | 100,000 | field / fieldBaseline | 0.2802 ± 0.2716 | ≥ 0.20 | – | met |
| NoEntitySystemBenchmark | – | – | accessor / accessorBaseline | 0.9134 ± 0.3101 | ≥ 0.90 | – | met |
| IntervalSystemBenchmark | – | 10,000 | accessor / accessorBaseline | 34.9841 ± 6.2644 | ≥ 0.95 | – | met |
| IntervalSystemBenchmark | – | 10,000 | field / fieldBaseline | 1.0022 ± 0.1679 | ≥ 0.95 | – | met |
| IntervalSystemBenchmark | – | 100,000 | accessor / accessorBaseline | 1.0039 ± 0.4032 | ≥ 0.95 | – | met |
| IntervalSystemBenchmark | – | 100,000 | field / fieldBaseline | 1.3621 ± 0.4807 | ≥ 0.95 | – | met |
| IntervalSystemBenchmark | – | 1,000,000 | accessor / accessorBaseline | 0.8696 ± 0.4188 | ≥ 0.84 | – | met |
| IntervalSystemBenchmark | – | 1,000,000 | field / fieldBaseline | 1.3669 ± 0.2358 | ≥ 0.84 | – | met |
| PhasedGroupBenchmark | – | 100,000 | library / shapeBaseline | 1.5371 ± 0.7032 | ≥ 0.95 | – | met |
| GroupOverheadBenchmark | – | 100 | accessor / accessorBaseline | 1.0485 ± 0.4624 | ≥ 0.90 | – | met |
| EmptyCommandsBenchmark | – | 100 | accessor (with) / accessor (without) | 0.9140 ± 0.5653 | ≥ 0.95 | 0.9160 ± 0.1205 | **missed on rerun** |
| CommandsBenchmark | ONE_PERCENT | 100,000 | library / shapeBaseline | 0.5240 ± 0.6172 | ≥ 0.45 | – | met |
| CommandsBenchmark | TEN_PERCENT | 100,000 | library / shapeBaseline | 0.4156 ± 0.2922 | ≥ 0.35 | – | met |
| WorldChurnBenchmark | – | 100,000 | typed / generic | 0.9841 ± 0.5496 | ≥ 0.95 | – | met |
| ActivationBenchmark | 0 | 10,000 | accessor / accessorBaseline | 1.0334 ± 0.2522 | ≥ 0.84 | – | met |
| ActivationBenchmark | 0 | 10,000 | field / fieldBaseline | 1.4944 ± 0.5080 | ≥ 0.84 | – | met |
| ActivationBenchmark | 0 | 100,000 | accessor / accessorBaseline | 0.9065 ± 0.0174 | ≥ 0.84 | – | met |
| ActivationBenchmark | 0 | 100,000 | field / fieldBaseline | 1.3637 ± 0.3361 | ≥ 0.84 | – | met |
| ActivationBenchmark | 16 | 10,000 | accessor / accessorBaseline | 0.9940 ± 0.0712 | ≥ 0.84 | – | met |
| ActivationBenchmark | 16 | 10,000 | field / fieldBaseline | 1.5013 ± 0.3183 | ≥ 0.84 | – | met |
| ActivationBenchmark | 16 | 100,000 | accessor / accessorBaseline | 0.8914 ± 0.1009 | ≥ 0.84 | – | met |
| ActivationBenchmark | 16 | 100,000 | field / fieldBaseline | 1.3646 ± 0.1993 | ≥ 0.84 | – | met |
| SystemTickBenchmark | false | 10,000 | accessor / accessorBaseline | 1.0732 ± 0.3362 | ≥ 0.85 | – | met |
| SystemTickBenchmark | false | 10,000 | field / fieldBaseline | 0.9871 ± 0.1781 | ≥ 0.85 | – | met |
| SystemTickBenchmark | false | 100,000 | accessor / accessorBaseline | 0.9909 ± 0.3963 | ≥ 0.85 | – | met |
| SystemTickBenchmark | false | 100,000 | field / fieldBaseline | 1.4302 ± 0.2359 | ≥ 0.85 | – | met |
| SystemTickBenchmark | false | 1,000,000 | accessor / accessorBaseline | 0.9379 ± 0.4353 | ≥ 0.85 | – | met |
| SystemTickBenchmark | false | 1,000,000 | field / fieldBaseline | 1.4167 ± 0.2025 | ≥ 0.85 | – | met |
| SystemTickBenchmark | true | 10,000 | accessor / accessorBaseline | 0.9048 ± 0.1432 | ≥ 0.85 | – | met |
| SystemTickBenchmark | true | 10,000 | field / fieldBaseline | 1.0245 ± 0.5048 | ≥ 0.85 | – | met |
| SystemTickBenchmark | true | 100,000 | accessor / accessorBaseline | 1.0081 ± 0.2431 | ≥ 0.85 | – | met |
| SystemTickBenchmark | true | 100,000 | field / fieldBaseline | 1.4151 ± 0.1215 | ≥ 0.85 | – | met |
| SystemTickBenchmark | true | 1,000,000 | accessor / accessorBaseline | 0.9356 ± 0.5063 | ≥ 0.85 | – | met |
| SystemTickBenchmark | true | 1,000,000 | field / fieldBaseline | 1.4126 ± 0.0883 | ≥ 0.85 | – | met |
| OwnTickBenchmark | – | – | ownTick / groupTick | 0.8912 ± 0.3656 | ≥ 0.83 | – | met |
| ProvidedValueBenchmark | – | 10,000 | accessor / accessorBaseline | 1.0324 ± 0.4688 | ≥ 0.90 | – | met |
| ProvidedValueBenchmark | – | 10,000 | field / fieldBaseline | 1.0327 ± 0.2390 | ≥ 0.90 | – | met |
| ProvidedValueBenchmark | – | 100,000 | accessor / accessorBaseline | 1.0471 ± 0.2445 | ≥ 0.95 | – | met |
| ProvidedValueBenchmark | – | 100,000 | field / fieldBaseline | 1.6880 ± 0.1835 | ≥ 0.95 | – | met |
| ProvidedValueBenchmark | – | 1,000,000 | accessor / accessorBaseline | 0.9600 ± 0.8796 | ≥ 0.86 | – | met |
| ProvidedValueBenchmark | – | 1,000,000 | field / fieldBaseline | 1.7029 ± 0.2235 | ≥ 0.86 | – | met |
| ObjectValueBenchmark | false | 100,000 | accessor / accessorBaseline | 1.0993 ± 1.0698 | ≥ 0.95 | – | met |
| ObjectValueBenchmark | false | 100,000 | field / fieldBaseline | 0.9864 ± 0.0595 | ≥ 0.95 | – | met |
| ObjectValueBenchmark | true | 100,000 | accessor / accessorBaseline | 0.9149 ± 2.1316 | ≥ 0.95 | 1.0242 ± 0.6924 | met on rerun |
| ObjectValueBenchmark | true | 100,000 | field / fieldBaseline | 1.0231 ± 0.1465 | ≥ 0.95 | – | met |
| ProviderDispatchBenchmark | – | – | accessor / accessorBaseline | 0.8108 ± 0.1270 | ≥ 0.90 | 0.8951 ± 0.1630 | **missed on rerun** |
| ChangeDetectionBenchmark | ADDED_SPARSE | – | accessor / accessorBaseline | 1.0382 ± 1.2835 | ≥ 0.55 | – | met |
| ChangeDetectionBenchmark | ADDED_SPARSE | – | field / fieldBaseline | 0.9795 ± 4.1394 | ≥ 0.55 | – | met |
| ChangeDetectionBenchmark | CHANGED_CLUSTERED | – | accessor / accessorBaseline | 0.9657 ± 0.1278 | ≥ 0.90 | – | met |
| ChangeDetectionBenchmark | CHANGED_CLUSTERED | – | field / fieldBaseline | 1.0317 ± 1.0666 | ≥ 0.90 | – | met |
| ChangeDetectionBenchmark | CHANGED_NONE | – | accessor / accessorBaseline | 17819.9332 ± 3622.3881 | ≥ 50.00 | – | met |
| ChangeDetectionBenchmark | CHANGED_NONE | – | field / fieldBaseline | 16787.9939 ± 3564.8356 | ≥ 50.00 | – | met |
| ChangeDetectionBenchmark | CHANGED_QUERY | – | accessor / accessorBaseline | 0.3273 ± 0.5926 | ≥ 0.30 | – | met |
| ChangeDetectionBenchmark | CHANGED_QUERY | – | field / fieldBaseline | 0.3349 ± 0.3549 | ≥ 0.30 | – | met |
| ChangeDetectionBenchmark | CHANGED_SPARSE | – | accessor / accessorBaseline | 1.1488 ± 1.3472 | ≥ 0.90 | – | met |
| ChangeDetectionBenchmark | CHANGED_SPARSE | – | field / fieldBaseline | 0.8910 ± 2.4385 | ≥ 0.90 | 1.0964 ± 0.5595 | met on rerun |
| ChangeDetectionBenchmark | STORE_WRITE_TRACKED | – | accessor / accessorBaseline | 0.4386 ± 0.1612 | ≥ 0.37 | – | met |
| ChangeDetectionBenchmark | STORE_WRITE_TRACKED | – | field / fieldBaseline | 0.4459 ± 0.3679 | ≥ 0.37 | – | met |
| ChangeDetectionBenchmark | WRITE_TRACKED_100K | – | accessor / accessorBaseline | 0.8511 ± 0.0866 | ≥ 0.80 | – | met |
| ChangeDetectionBenchmark | WRITE_TRACKED_100K | – | field / fieldBaseline | 0.9492 ± 0.1582 | ≥ 0.80 | – | met |
| ChangeDetectionBenchmark | WRITE_TRACKED_1M | – | accessor / accessorBaseline | 0.8715 ± 0.1476 | ≥ 0.80 | – | met |
| ChangeDetectionBenchmark | WRITE_TRACKED_1M | – | field / fieldBaseline | 0.9867 ± 0.4169 | ≥ 0.80 | – | met |
| ObserverBenchmark | BETWEEN_TICKS | – | accessor / accessorBaseline | 0.0774 ± 0.0484 | ≥ 0.05 | – | met |
| ObserverBenchmark | BETWEEN_TICKS | – | field / fieldBaseline | 0.0806 ± 0.0245 | ≥ 0.05 | – | met |
| ObserverBenchmark | CASCADE | – | accessor / accessorBaseline | 0.2286 ± 0.2420 | ≥ 0.19 | – | met |
| ObserverBenchmark | CASCADE | – | field / fieldBaseline | 0.2291 ± 0.1068 | ≥ 0.19 | – | met |
| ObserverBenchmark | CHURN_OBSERVED | – | accessor / accessorBaseline | 0.2469 ± 0.1084 | ≥ 0.16 | – | met |
| ObserverBenchmark | CHURN_OBSERVED | – | field / fieldBaseline | 0.2212 ± 0.0576 | ≥ 0.16 | – | met |
| ObserverBenchmark | CHURN_UNOBSERVED | – | accessor / accessorBaseline | 0.9424 ± 0.2501 | ≥ 0.95 | 0.9011 ± 0.1543 | **missed on rerun** |
| ObserverBenchmark | CHURN_UNOBSERVED | – | field / fieldBaseline | 0.9367 ± 0.2495 | ≥ 0.95 | 0.8761 ± 0.6011 | **missed on rerun** |
| RelationshipBenchmark | DESTROY_AND_RESPAWN | – | accessor / accessorBaseline | 0.0926 ± 0.0796 | ≥ 0.05 | – | met |
| RelationshipBenchmark | DESTROY_AND_RESPAWN | – | field / fieldBaseline | 0.1042 ± 0.0218 | ≥ 0.05 | – | met |
| RelationshipBenchmark | DESTROY_WITH_REMOVE | – | accessor / accessorBaseline | 0.1393 ± 0.0532 | ≥ 0.10 | – | met |
| RelationshipBenchmark | DESTROY_WITH_REMOVE | – | field / fieldBaseline | 0.1958 ± 0.0518 | ≥ 0.10 | – | met |
| RelationshipBenchmark | ITERATE_100K | – | accessor / accessorBaseline | 0.9806 ± 0.2230 | ≥ 0.90 | – | met |
| RelationshipBenchmark | ITERATE_100K | – | field / fieldBaseline | 1.0061 ± 0.0689 | ≥ 0.90 | – | met |
| RelationshipBenchmark | ITERATE_1M | – | accessor / accessorBaseline | 0.9632 ± 0.2496 | ≥ 0.90 | – | met |
| RelationshipBenchmark | ITERATE_1M | – | field / fieldBaseline | 0.9264 ± 0.2670 | ≥ 0.90 | – | met |
| RelationshipBenchmark | REPARENT | – | accessor / accessorBaseline | 0.3882 ± 0.2117 | ≥ 0.23 | – | met |
| RelationshipBenchmark | REPARENT | – | field / fieldBaseline | 0.2888 ± 0.1623 | ≥ 0.23 | – | met |
| RelationshipBenchmark | WALK_100K | – | accessor / accessorBaseline | 0.3918 ± 0.1433 | ≥ 0.33 | – | met |
| RelationshipBenchmark | WALK_100K | – | field / fieldBaseline | 0.5097 ± 0.2766 | ≥ 0.33 | – | met |
| RelationshipBenchmark | WALK_1M | – | accessor / accessorBaseline | 0.4431 ± 0.0534 | ≥ 0.33 | – | met |
| RelationshipBenchmark | WALK_1M | – | field / fieldBaseline | 0.4739 ± 0.2386 | ≥ 0.33 | – | met |
| TemplateBenchmark | SPAWN_COMMANDS | – | accessor / accessorBaseline | 0.3581 ± 0.2130 | ≥ 0.28 | – | met |
| TemplateBenchmark | SPAWN_COMMANDS | – | field / fieldBaseline | 0.3165 ± 0.1102 | ≥ 0.28 | – | met |
| TemplateBenchmark | SPAWN_OBSERVED_TRACKED | – | accessor / accessorBaseline | 0.4274 ± 0.2631 | ≥ 0.33 | – | met |
| TemplateBenchmark | SPAWN_OBSERVED_TRACKED | – | field / fieldBaseline | 0.3566 ± 0.1109 | ≥ 0.33 | – | met |
| TemplateBenchmark | SPAWN_WORLD | – | accessor / accessorBaseline | 0.3596 ± 0.2114 | ≥ 0.29 | – | met |
| TemplateBenchmark | SPAWN_WORLD | – | field / fieldBaseline | 0.2870 ± 0.0699 | ≥ 0.29 | 0.2612 ± 0.0258 | **missed on rerun** |

## Scores (ticks/s, ± JMH's 99.9 % error; first run)

| Benchmark | Workload | Entities | accessor | accessorBaseline | field | fieldBaseline | idiomaticBaseline |
|---|---|---:|---:|---:|---:|---:|---:|
| IterationBenchmark | false | 10,000 | 12,654.3 ± 493.6 | 406,407.2 ± 9,591.7 | 152,575.7 ± 13,365.6 | 146,880.3 ± 116,198.4 | 412,387.4 ± 29,894.2 |
| IterationBenchmark | false | 100,000 | 32,351.3 ± 8,651.6 | 33,000.2 ± 7,914.9 | 13,861.4 ± 1,478.8 | 10,163.7 ± 672.2 | 33,209.9 ± 4,690.6 |
| IterationBenchmark | false | 1,000,000 | 3,084.4 ± 390.0 | 3,374.0 ± 735.4 | 1,346.8 ± 174.0 | 996.9 ± 84.1 | 3,152.2 ± 433.7 |
| IterationBenchmark | true | 10,000 | 5,988.7 ± 177.9 | 10,985.6 ± 1,343.9 | 56,543.5 ± 7,897.1 | 55,356.2 ± 8,069.3 | 186,851.9 ± 45,727.3 |
| IterationBenchmark | true | 100,000 | 12,947.6 ± 3,044.1 | 14,183.1 ± 2,907.1 | 5,028.6 ± 1,606.0 | 4,281.2 ± 669.4 | 14,816.0 ± 913.3 |
| IterationBenchmark | true | 1,000,000 | 1,259.9 ± 454.7 | 1,333.7 ± 86.0 | 507.4 ± 961.8 | 422.5 ± 11.5 | 1,391.4 ± 310.5 |
| FragmentationBenchmark | – | 100,000 | 30,936.1 ± 30,399.5 | 31,788.4 ± 21,936.2 | 14,951.6 ± 6,738.7 | 15,232.8 ± 2,514.2 | 31,727.1 ± 3,661.4 |
| FragmentationBenchmark | – | 1,000,000 | 2,707.3 ± 644.5 | 2,737.2 ± 759.5 | 1,434.3 ± 262.1 | 1,429.8 ± 275.5 | 2,732.8 ± 882.2 |
| FieldKindsBenchmark | MIXED | 100,000 | 13,855.1 ± 843.5 | 14,963.6 ± 1,541.2 | 7,689.2 ± 996.1 | 2,515.7 ± 1,479.5 | 13,571.4 ± 801.2 |
| FieldKindsBenchmark | MIXED | 1,000,000 | 1,321.3 ± 78.0 | 1,417.8 ± 119.8 | 717.2 ± 202.5 | 247.5 ± 55.0 | 1,252.1 ± 969.1 |
| FieldKindsBenchmark | WIDE | 100,000 | 82,596.1 ± 9,088.0 | 80,032.0 ± 27,154.5 | 763.8 ± 77.8 | 655.5 ± 274.0 | 82,718.3 ± 4,766.1 |
| FieldKindsBenchmark | WIDE | 1,000,000 | 7,891.3 ± 85.3 | 7,818.1 ± 874.4 | 67.7 ± 13.0 | 60.8 ± 3.8 | 7,507.0 ± 5,679.6 |
| EntityIdBenchmark | – | 100,000 | 6,641.2 ± 445.4 | 6,643.2 ± 288.7 | 6,707.5 ± 805.6 | 6,754.4 ± 357.0 | 6,603.2 ± 3,761.5 |
| EntityIdBenchmark | – | 1,000,000 | 651.9 ± 92.4 | 662.9 ± 65.5 | 669.2 ± 63.9 | 657.3 ± 109.3 | 662.6 ± 28.9 |
| StoreAccessBenchmark | – | 100,000 | 924.6 ± 312.1 | 1,018.0 ± 294.1 | 989.7 ± 106.1 | 948.8 ± 748.6 | 6,912.3 ± 182.5 |
| StoreAccessBenchmark | – | 1,000,000 | 25.1 ± 9.9 | 26.5 ± 11.7 | 26.6 ± 48.6 | 28.5 ± 16.8 | 495.2 ± 177.9 |
| AspectFilterBenchmark | – | 10,000 | 2,967,651.8 ± 309,656.8 | 3,040,595.2 ± 397,792.3 | 849,783.5 ± 115,930.6 | 881,244.3 ± 117,702.1 | 3,711,061.0 ± 1,095,536.5 |
| AspectFilterBenchmark | – | 100,000 | 198,345.8 ± 7,114.8 | 198,420.4 ± 23,290.7 | 96,458.8 ± 13,599.5 | 83,367.3 ± 15,230.6 | 250,930.3 ± 48,849.2 |
| AspectFilterBenchmark | – | 1,000,000 | 19,969.8 ± 2,308.3 | 19,648.7 ± 994.8 | 9,316.5 ± 520.5 | 8,081.5 ± 251.7 | 25,293.0 ± 9,455.9 |
| OptionalComponentBenchmark | – | 100,000 | 19,668.0 ± 3,422.6 | 17,774.7 ± 5,608.0 | 18,492.3 ± 3,018.6 | 14,991.1 ± 991.6 | 67,333.1 ± 17,503.8 |
| OptionalComponentBenchmark | – | 1,000,000 | 1,798.0 ± 1,121.9 | 1,685.5 ± 308.8 | 1,673.4 ± 22.9 | 1,306.4 ± 26.8 | 6,234.0 ± 3,347.8 |
| QueryBenchmark | PAIRS | 1,000 | 94.2 ± 12.0 | 969.2 ± 47.4 | 123.4 ± 11.2 | 1,223.4 ± 88.7 | 1,599.1 ± 121.0 |
| QueryBenchmark | SCAN | 1,000 | 231.6 ± 45.2 | 1,567.5 ± 585.1 | 326.9 ± 41.1 | 1,607.3 ± 35.9 | 1,581.1 ± 1,116.6 |
| QueryLookupBenchmark | CONTAINS, PARAMETER | 100,000 | 1,359.3 ± 627.5 | 1,448.8 ± 192.4 | – | – | 5,190.8 ± 1,079.9 |
| QueryLookupBenchmark | CONTAINS, WORLD | 100,000 | 5,161.2 ± 399.8 | 4,906.3 ± 7,617.5 | – | – | 5,269.7 ± 3,094.1 |
| QueryLookupBenchmark | COUNT, PARAMETER | 100,000 | 1,441.2 ± 329.1 | 1,436.1 ± 67.5 | – | – | 1,425.1 ± 59.5 |
| QueryLookupBenchmark | COUNT, WORLD | 100,000 | 1,478.6 ± 92.2 | 1,484.0 ± 115.3 | – | – | 1,450.8 ± 465.7 |
| CursorScanBenchmark | – | 100,000 | 2,354.9 ± 771.3 | 8,297.4 ± 2,759.1 | 2,634.9 ± 2,148.1 | 9,403.9 ± 4,932.6 | 9,339.1 ± 1,610.9 |
| NoEntitySystemBenchmark | – | – | 4,493,620.0 ± 1,519,377.1 | 4,919,539.9 ± 151,808.9 | – | – | 20,564,381.9 ± 7,858,624.3 |
| IntervalSystemBenchmark | – | 10,000 | 801,155.0 ± 13,465.5 | 22,900.5 ± 4,082.6 | 308,137.2 ± 4,960.8 | 307,471.6 ± 51,285.9 | 803,066.7 ± 164,006.8 |
| IntervalSystemBenchmark | – | 100,000 | 64,472.6 ± 11,342.8 | 64,224.2 ± 23,185.6 | 27,645.9 ± 3,250.1 | 20,297.1 ± 6,754.1 | 66,722.8 ± 5,685.7 |
| IntervalSystemBenchmark | – | 1,000,000 | 6,009.8 ± 2,864.3 | 6,911.3 ± 480.9 | 2,702.3 ± 278.6 | 1,976.9 ± 273.3 | 6,244.7 ± 1,657.6 |
| GroupOverheadBenchmark | – | 100 | 369,452.7 ± 61,420.2 | 352,364.5 ± 143,941.0 | – | – | 447,344.4 ± 17,394.6 |
| ActivationBenchmark | 0 | 10,000 | 13,177.0 ± 1,101.8 | 12,750.5 ± 2,923.4 | 4,786.8 ± 209.6 | 3,203.2 ± 1,079.8 | 12,258.9 ± 560.7 |
| ActivationBenchmark | 0 | 100,000 | 1,038.6 ± 9.3 | 1,145.6 ± 19.4 | 418.2 ± 39.6 | 306.7 ± 69.8 | 1,030.2 ± 194.1 |
| ActivationBenchmark | 16 | 10,000 | 719.7 ± 34.4 | 724.0 ± 38.5 | 9,620.2 ± 328.4 | 6,407.9 ± 1,341.1 | 25,741.4 ± 10,639.0 |
| ActivationBenchmark | 16 | 100,000 | 2,042.0 ± 225.3 | 2,290.7 ± 57.2 | 850.0 ± 96.2 | 622.9 ± 57.5 | 2,083.1 ± 68.0 |
| ActivationBenchmark | 32 | 10,000 | 98,821,985.0 ± 15,854,822.7 | 123,575,202.4 ± 10,021,956.7 | 99,444,815.9 ± 16,754,815.3 | 124,326,607.8 ± 4,264,214.4 | 121,466,652.5 ± 34,096,409.0 |
| ActivationBenchmark | 32 | 100,000 | 100,186,300.0 ± 11,088,814.3 | 123,026,663.3 ± 37,873,861.4 | 96,875,925.9 ± 65,668,129.5 | 122,353,194.9 ± 43,028,483.3 | 123,609,889.1 ± 27,915,027.9 |
| SystemTickBenchmark | false | 10,000 | 416,043.7 ± 52,586.4 | 387,660.4 ± 111,119.3 | 152,769.8 ± 23,744.8 | 154,769.1 ± 14,190.3 | 400,574.0 ± 49,358.1 |
| SystemTickBenchmark | false | 100,000 | 32,530.5 ± 6,058.3 | 32,829.7 ± 11,618.2 | 13,714.3 ± 1,616.0 | 9,589.1 ± 1,106.3 | 32,546.3 ± 6,492.5 |
| SystemTickBenchmark | false | 1,000,000 | 3,095.3 ± 818.7 | 3,300.4 ± 1,259.0 | 1,341.9 ± 64.8 | 947.2 ± 127.4 | 3,178.8 ± 107.5 |
| SystemTickBenchmark | true | 10,000 | 11,482.3 ± 1,610.7 | 12,690.4 ± 930.1 | 151,918.0 ± 12,849.4 | 148,290.5 ± 71,981.5 | 418,138.0 ± 164,586.7 |
| SystemTickBenchmark | true | 100,000 | 32,660.8 ± 969.4 | 32,398.2 ± 7,754.1 | 13,752.5 ± 616.2 | 9,718.2 ± 711.9 | 33,166.9 ± 13,818.4 |
| SystemTickBenchmark | true | 1,000,000 | 3,050.0 ± 873.1 | 3,260.1 ± 1,497.3 | 1,345.1 ± 7.5 | 952.2 ± 59.3 | 3,118.4 ± 666.8 |
| ProvidedValueBenchmark | – | 10,000 | 271,565.3 ± 19,647.6 | 263,042.2 ± 117,921.7 | 135,948.2 ± 17,077.9 | 131,637.5 ± 25,588.6 | 267,174.7 ± 21,974.5 |
| ProvidedValueBenchmark | – | 100,000 | 23,667.4 ± 5,026.8 | 22,603.3 ± 2,193.0 | 11,509.0 ± 563.1 | 6,818.0 ± 661.8 | 25,867.8 ± 9,068.6 |
| ProvidedValueBenchmark | – | 1,000,000 | 2,065.9 ± 1,863.4 | 2,151.9 ± 345.5 | 1,128.2 ± 57.1 | 662.5 ± 80.2 | 2,226.8 ± 550.1 |
| ObjectValueBenchmark | false | 100,000 | 29,984.2 ± 2,102.7 | 27,276.0 ± 26,475.1 | 15,576.9 ± 751.2 | 15,791.1 ± 571.3 | 31,332.3 ± 3,773.2 |
| ObjectValueBenchmark | true | 100,000 | 26,319.6 ± 60,029.1 | 28,768.7 ± 13,695.2 | 15,689.8 ± 1,023.8 | 15,335.1 ± 1,954.4 | 30,874.9 ± 4,937.2 |
| ProviderDispatchBenchmark | – | – | 8,602,239.6 ± 589,744.0 | 10,610,214.6 ± 1,494,761.9 | – | – | – |
| ChangeDetectionBenchmark | ADDED_SPARSE | – | 1,180.8 ± 1,320.9 | 1,137.3 ± 598.5 | 1,175.2 ± 3,155.9 | 1,199.8 ± 3,915.2 | 1,254.0 ± 788.7 |
| ChangeDetectionBenchmark | CHANGED_CLUSTERED | – | 9,411.3 ± 1,123.8 | 9,746.0 ± 555.9 | 8,670.8 ± 8,427.4 | 8,404.7 ± 2,962.5 | 10,123.2 ± 5,627.0 |
| ChangeDetectionBenchmark | CHANGED_NONE | – | 18,696,445.2 ± 1,589,735.4 | 1,049.2 ± 193.7 | 17,803,406.8 ± 3,707,647.8 | 1,060.5 ± 44.0 | 13,173,153.2 ± 649,029.7 |
| ChangeDetectionBenchmark | CHANGED_QUERY | – | 1,118.3 ± 1,583.3 | 3,416.4 ± 3,854.9 | 1,169.3 ± 1,196.5 | 3,491.2 ± 959.7 | 3,643.0 ± 568.3 |
| ChangeDetectionBenchmark | CHANGED_SPARSE | – | 3,726.7 ± 537.6 | 3,244.0 ± 3,775.5 | 2,968.4 ± 5,704.7 | 3,331.6 ± 6,491.9 | 3,277.6 ± 3,877.0 |
| ChangeDetectionBenchmark | STORE_WRITE_TRACKED | – | 1,117.6 ± 385.6 | 2,548.0 ± 322.5 | 1,131.7 ± 751.6 | 2,537.8 ± 1,242.6 | 1,110,344,302.5 ± 86,650,478.7 |
| ChangeDetectionBenchmark | WRITE_TRACKED_100K | – | 7,278.4 ± 214.6 | 8,552.2 ± 832.4 | 5,746.7 ± 375.1 | 6,054.2 ± 928.2 | 11,577.7 ± 3,052.7 |
| ChangeDetectionBenchmark | WRITE_TRACKED_1M | – | 658.5 ± 90.8 | 755.6 ± 74.2 | 547.0 ± 39.1 | 554.3 ± 230.8 | 1,099.4 ± 56.7 |
| ChangeDetectionBenchmark | WRITE_UNTRACKED_100K | – | 33,479.5 ± 7,443.2 | 35,817.6 ± 7,544.8 | 14,343.3 ± 3,960.9 | 14,183.9 ± 6,098.9 | 33,207.4 ± 24,071.2 |
| ChangeDetectionBenchmark | WRITE_UNTRACKED_1M | – | 3,052.1 ± 1,089.3 | 3,326.4 ± 80.9 | 1,339.0 ± 78.2 | 979.9 ± 197.5 | 3,015.8 ± 771.8 |
| ObserverBenchmark | BETWEEN_TICKS | – | 4,421.3 ± 2,299.8 | 57,141.0 ± 19,824.4 | 4,578.2 ± 236.6 | 56,796.5 ± 17,001.3 | 58,829.1 ± 3,050.0 |
| ObserverBenchmark | CASCADE | – | 1,244.2 ± 869.5 | 5,443.0 ± 4,329.7 | 1,342.1 ± 336.7 | 5,859.1 ± 2,302.7 | 4,813.9 ± 617.2 |
| ObserverBenchmark | CHURN_OBSERVED | – | 2,343.2 ± 899.8 | 9,489.5 ± 2,018.6 | 2,015.5 ± 117.5 | 9,112.5 ± 2,314.4 | 9,294.6 ± 4,959.1 |
| ObserverBenchmark | CHURN_UNOBSERVED | – | 2,595.6 ± 672.2 | 2,754.1 ± 159.2 | 2,279.7 ± 296.7 | 2,433.8 ± 565.5 | 2,732.3 ± 243.4 |
| RelationshipBenchmark | DESTROY_AND_RESPAWN | – | 1,913.5 ± 644.2 | 20,673.0 ± 16,363.5 | 2,067.2 ± 125.4 | 19,829.4 ± 3,977.2 | 19,090.7 ± 17,012.2 |
| RelationshipBenchmark | DESTROY_BETWEEN_TICKS | – | 35,713.2 ± 3,273.7 | 349,105.9 ± 24,059.1 | 35,950.7 ± 8,898.0 | 352,833.1 ± 32,357.0 | 332,916.3 ± 40,098.6 |
| RelationshipBenchmark | DESTROY_WITH_REMOVE | – | 1,643.6 ± 327.6 | 11,801.1 ± 3,848.0 | 1,835.9 ± 445.3 | 9,374.2 ± 990.8 | 11,584.4 ± 6,420.7 |
| RelationshipBenchmark | ITERATE_100K | – | 32,849.6 ± 6,844.7 | 33,498.2 ± 3,054.9 | 14,491.1 ± 539.0 | 14,403.0 ± 828.1 | 33,792.3 ± 427.1 |
| RelationshipBenchmark | ITERATE_1M | – | 2,965.5 ± 566.0 | 3,078.8 ± 539.7 | 1,247.1 ± 356.6 | 1,346.2 ± 48.3 | 3,049.2 ± 1,112.2 |
| RelationshipBenchmark | REPARENT | – | 3,874.7 ± 2,108.0 | 9,980.6 ± 377.1 | 2,857.6 ± 360.8 | 9,896.2 ± 5,420.9 | 9,799.3 ± 6,685.5 |
| RelationshipBenchmark | WALK_100K | – | 287.4 ± 105.1 | 733.5 ± 4.1 | 359.4 ± 88.1 | 705.2 ± 341.3 | 831.4 ± 64.1 |
| RelationshipBenchmark | WALK_1M | – | 28.4 ± 3.3 | 64.0 ± 2.3 | 33.3 ± 11.5 | 70.2 ± 25.6 | 65.3 ± 119.9 |
| TemplateBenchmark | SPAWN_COMMANDS | – | 2,459.0 ± 313.7 | 6,867.8 ± 3,990.6 | 2,234.6 ± 159.9 | 7,059.7 ± 2,405.9 | 7,047.5 ± 2,049.7 |
| TemplateBenchmark | SPAWN_OBSERVED_TRACKED | – | 2,020.1 ± 320.8 | 4,726.8 ± 2,811.1 | 1,874.0 ± 279.5 | 5,255.8 ± 1,434.2 | 5,128.2 ± 764.5 |
| TemplateBenchmark | SPAWN_VERSUS_ADDS | – | 2,215.8 ± 119.6 | 6,668.4 ± 814.9 | 2,122.2 ± 231.1 | 6,699.6 ± 1,539.2 | 6,632.0 ± 2,827.1 |
| TemplateBenchmark | SPAWN_WORLD | – | 3,670.0 ± 702.6 | 10,205.0 ± 5,672.5 | 3,574.0 ± 613.8 | 12,452.1 ± 2,148.1 | 13,188.4 ± 2,254.2 |

## Reported ratios (first run)

| Benchmark | Workload | Entities | accessor / idiomaticBaseline | field / idiomaticBaseline | accessor / field |
|---|---|---:|---:|---:|---:|
| IterationBenchmark | false | 10,000 | 0.0307 ± 0.0025 | 0.3700 ± 0.0421 | 0.0829 ± 0.0080 |
| IterationBenchmark | false | 100,000 | 0.9741 ± 0.2946 | 0.4174 ± 0.0739 | 2.3339 ± 0.6720 |
| IterationBenchmark | false | 1,000,000 | 0.9785 ± 0.1828 | 0.4272 ± 0.0806 | 2.2902 ± 0.4140 |
| IterationBenchmark | true | 10,000 | 0.0321 ± 0.0079 | 0.3026 ± 0.0853 | 0.1059 ± 0.0151 |
| IterationBenchmark | true | 100,000 | 0.8739 ± 0.2124 | 0.3394 ± 0.1104 | 2.5748 ± 1.0211 |
| IterationBenchmark | true | 1,000,000 | 0.9055 ± 0.3842 | 0.3647 ± 0.6960 | 2.4829 ± 4.7906 |
| FragmentationBenchmark | – | 100,000 | 0.9751 ± 0.9647 | 0.4713 ± 0.2192 | 2.0691 ± 2.2368 |
| FragmentationBenchmark | – | 1,000,000 | 0.9907 ± 0.3974 | 0.5248 ± 0.1947 | 1.8876 ± 0.5665 |
| FieldKindsBenchmark | MIXED | 100,000 | 1.0209 ± 0.0866 | 0.5666 ± 0.0807 | 1.8019 ± 0.2579 |
| FieldKindsBenchmark | MIXED | 1,000,000 | 1.0552 ± 0.8191 | 0.5728 ± 0.4719 | 1.8422 ± 0.5314 |
| FieldKindsBenchmark | WIDE | 100,000 | 0.9985 ± 0.1240 | 0.0092 ± 0.0011 | 108.1314 ± 16.2152 |
| FieldKindsBenchmark | WIDE | 1,000,000 | 1.0512 ± 0.7954 | 0.0090 ± 0.0070 | 116.5384 ± 22.3504 |
| EntityIdBenchmark | – | 100,000 | 1.0058 ± 0.5769 | 1.0158 ± 0.5914 | 0.9901 ± 0.1362 |
| EntityIdBenchmark | – | 1,000,000 | 0.9839 ± 0.1460 | 1.0099 ± 0.1060 | 0.9743 ± 0.1666 |
| StoreAccessBenchmark | – | 100,000 | 0.1338 ± 0.0453 | 0.1432 ± 0.0158 | 0.9343 ± 0.3309 |
| StoreAccessBenchmark | – | 1,000,000 | 0.0506 ± 0.0271 | 0.0537 ± 0.1000 | 0.9427 ± 1.7625 |
| AspectFilterBenchmark | – | 10,000 | 0.7997 ± 0.2504 | 0.2290 ± 0.0745 | 3.4922 ± 0.5998 |
| AspectFilterBenchmark | – | 100,000 | 0.7904 ± 0.1565 | 0.3844 ± 0.0924 | 2.0563 ± 0.2991 |
| AspectFilterBenchmark | – | 1,000,000 | 0.7895 ± 0.3090 | 0.3683 ± 0.1392 | 2.1435 ± 0.2752 |
| OptionalComponentBenchmark | – | 100,000 | 0.2921 ± 0.0914 | 0.2746 ± 0.0843 | 1.0636 ± 0.2538 |
| OptionalComponentBenchmark | – | 1,000,000 | 0.2884 ± 0.2374 | 0.2684 ± 0.1442 | 1.0745 ± 0.6706 |
| QueryBenchmark | PAIRS | 1,000 | 0.0589 ± 0.0087 | 0.0771 ± 0.0091 | 0.7638 ± 0.1195 |
| QueryBenchmark | SCAN | 1,000 | 0.1465 ± 0.1073 | 0.2068 ± 0.1483 | 0.7085 ± 0.1646 |
| QueryLookupBenchmark | CONTAINS, PARAMETER | 100,000 | 0.2619 ± 0.1326 | – | – |
| QueryLookupBenchmark | CONTAINS, WORLD | 100,000 | 0.9794 ± 0.5801 | – | – |
| QueryLookupBenchmark | COUNT, PARAMETER | 100,000 | 1.0113 ± 0.2348 | – | – |
| QueryLookupBenchmark | COUNT, WORLD | 100,000 | 1.0191 ± 0.3333 | – | – |
| CursorScanBenchmark | – | 100,000 | 0.2521 ± 0.0933 | 0.2821 ± 0.2351 | 0.8937 ± 0.7852 |
| NoEntitySystemBenchmark | – | – | 0.2185 ± 0.1115 | – | – |
| IntervalSystemBenchmark | – | 10,000 | 0.9976 ± 0.2044 | 0.3837 ± 0.0786 | 2.6000 ± 0.0605 |
| IntervalSystemBenchmark | – | 100,000 | 0.9663 ± 0.1889 | 0.4143 ± 0.0602 | 2.3321 ± 0.4935 |
| IntervalSystemBenchmark | – | 1,000,000 | 0.9624 ± 0.5250 | 0.4327 ± 0.1232 | 2.2239 ± 1.0845 |
| GroupOverheadBenchmark | – | 100 | 0.8259 ± 0.1410 | – | – |
| ActivationBenchmark | 0 | 10,000 | 1.0749 ± 0.1024 | 0.3905 ± 0.0247 | 2.7528 ± 0.2598 |
| ActivationBenchmark | 0 | 100,000 | 1.0081 ± 0.1902 | 0.4060 ± 0.0856 | 2.4833 ± 0.2363 |
| ActivationBenchmark | 16 | 10,000 | 0.0280 ± 0.0116 | 0.3737 ± 0.1550 | 0.0748 ± 0.0044 |
| ActivationBenchmark | 16 | 100,000 | 0.9803 ± 0.1128 | 0.4080 ± 0.0480 | 2.4024 ± 0.3797 |
| ActivationBenchmark | 32 | 10,000 | 0.8136 ± 0.2630 | 0.8187 ± 0.2680 | 0.9937 ± 0.2312 |
| ActivationBenchmark | 32 | 100,000 | 0.8105 ± 0.2038 | 0.7837 ± 0.5600 | 1.0342 ± 0.7103 |
| SystemTickBenchmark | false | 10,000 | 1.0386 ± 0.1833 | 0.3814 ± 0.0756 | 2.7233 ± 0.5456 |
| SystemTickBenchmark | false | 100,000 | 0.9995 ± 0.2728 | 0.4214 ± 0.0976 | 2.3720 ± 0.5228 |
| SystemTickBenchmark | false | 1,000,000 | 0.9737 ± 0.2596 | 0.4221 ± 0.0249 | 2.3067 ± 0.6202 |
| SystemTickBenchmark | true | 10,000 | 0.0275 ± 0.0115 | 0.3633 ± 0.1463 | 0.0756 ± 0.0124 |
| SystemTickBenchmark | true | 100,000 | 0.9847 ± 0.4113 | 0.4146 ± 0.1738 | 2.3749 ± 0.1276 |
| SystemTickBenchmark | true | 1,000,000 | 0.9781 ± 0.3495 | 0.4313 ± 0.0923 | 2.2675 ± 0.6493 |
| ProvidedValueBenchmark | – | 10,000 | 1.0164 ± 0.1113 | 0.5088 ± 0.0764 | 1.9976 ± 0.2896 |
| ProvidedValueBenchmark | – | 100,000 | 0.9149 ± 0.3750 | 0.4449 ± 0.1575 | 2.0564 ± 0.4482 |
| ProvidedValueBenchmark | – | 1,000,000 | 0.9277 ± 0.8676 | 0.5066 ± 0.1277 | 1.8312 ± 1.6543 |
| ObjectValueBenchmark | false | 100,000 | 0.9570 ± 0.1334 | 0.4972 ± 0.0645 | 1.9249 ± 0.1638 |
| ObjectValueBenchmark | true | 100,000 | 0.8525 ± 1.9490 | 0.5082 ± 0.0878 | 1.6775 ± 3.8276 |
| ChangeDetectionBenchmark | ADDED_SPARSE | – | 0.9417 ± 1.2084 | 0.9372 ± 2.5848 | 1.0048 ± 2.9231 |
| ChangeDetectionBenchmark | CHANGED_CLUSTERED | – | 0.9297 ± 0.5285 | 0.8565 ± 0.9590 | 1.0854 ± 1.0629 |
| ChangeDetectionBenchmark | CHANGED_NONE | – | 1.4193 ± 0.1395 | 1.3515 ± 0.2892 | 1.0502 ± 0.2362 |
| ChangeDetectionBenchmark | CHANGED_QUERY | – | 0.3070 ± 0.4372 | 0.3210 ± 0.3322 | 0.9564 ± 1.6707 |
| ChangeDetectionBenchmark | CHANGED_SPARSE | – | 1.1370 ± 1.3549 | 0.9057 ± 2.0438 | 1.2555 ± 2.4196 |
| ChangeDetectionBenchmark | STORE_WRITE_TRACKED | – | 0.0000 ± 0.0000 | 0.0000 ± 0.0000 | 0.9875 ± 0.7390 |
| ChangeDetectionBenchmark | WRITE_TRACKED_100K | – | 0.6287 ± 0.1668 | 0.4964 ± 0.1348 | 1.2665 ± 0.0907 |
| ChangeDetectionBenchmark | WRITE_TRACKED_1M | – | 0.5989 ± 0.0882 | 0.4975 ± 0.0438 | 1.2038 ± 0.1870 |
| ChangeDetectionBenchmark | WRITE_UNTRACKED_100K | – | 1.0082 ± 0.7644 | 0.4319 ± 0.3350 | 2.3342 ± 0.8275 |
| ChangeDetectionBenchmark | WRITE_UNTRACKED_1M | – | 1.0120 ± 0.4445 | 0.4440 ± 0.1165 | 2.2794 ± 0.8244 |
| ObserverBenchmark | BETWEEN_TICKS | – | 0.0752 ± 0.0393 | 0.0778 ± 0.0057 | 0.9657 ± 0.5048 |
| ObserverBenchmark | CASCADE | – | 0.2585 ± 0.1836 | 0.2788 ± 0.0785 | 0.9270 ± 0.6883 |
| ObserverBenchmark | CHURN_OBSERVED | – | 0.2521 ± 0.1657 | 0.2168 ± 0.1164 | 1.1626 ± 0.4516 |
| ObserverBenchmark | CHURN_UNOBSERVED | – | 0.9499 ± 0.2602 | 0.8344 ± 0.1316 | 1.1385 ± 0.3300 |
| RelationshipBenchmark | DESTROY_AND_RESPAWN | – | 0.1002 ± 0.0955 | 0.1083 ± 0.0967 | 0.9256 ± 0.3166 |
| RelationshipBenchmark | DESTROY_BETWEEN_TICKS | – | 0.1073 ± 0.0162 | 0.1080 ± 0.0297 | 0.9934 ± 0.2622 |
| RelationshipBenchmark | DESTROY_WITH_REMOVE | – | 0.1419 ± 0.0836 | 0.1585 ± 0.0959 | 0.8953 ± 0.2810 |
| RelationshipBenchmark | ITERATE_100K | – | 0.9721 ± 0.2029 | 0.4288 ± 0.0168 | 2.2669 ± 0.4798 |
| RelationshipBenchmark | ITERATE_1M | – | 0.9726 ± 0.4004 | 0.4090 ± 0.1896 | 2.3779 ± 0.8175 |
| RelationshipBenchmark | REPARENT | – | 0.3954 ± 0.3450 | 0.2916 ± 0.2023 | 1.3559 ± 0.7573 |
| RelationshipBenchmark | WALK_100K | – | 0.3457 ± 0.1292 | 0.4323 ± 0.1111 | 0.7996 ± 0.3520 |
| RelationshipBenchmark | WALK_1M | – | 0.4341 ± 0.7980 | 0.5094 ± 0.9512 | 0.8521 ± 0.3112 |
| TemplateBenchmark | SPAWN_COMMANDS | – | 0.3489 ± 0.1108 | 0.3171 ± 0.0950 | 1.1005 ± 0.1610 |
| TemplateBenchmark | SPAWN_OBSERVED_TRACKED | – | 0.3939 ± 0.0858 | 0.3654 ± 0.0771 | 1.0780 ± 0.2348 |
| TemplateBenchmark | SPAWN_VERSUS_ADDS | – | 0.3341 ± 0.1436 | 0.3200 ± 0.1408 | 1.0441 ± 0.1269 |
| TemplateBenchmark | SPAWN_WORLD | – | 0.2783 ± 0.0714 | 0.2710 ± 0.0657 | 1.0269 ± 0.2641 |

## NoEntitySystemBenchmark: dispatch cost per system (ns; first run)

One tick's time divided by its 64 systems.

| accessor | accessorBaseline | idiomaticBaseline |
|---:|---:|---:|
| 3.48 | 3.18 | 0.76 |

## PhasedGroupBenchmark (ticks/s, ± JMH's 99.9 % error; first run)

| Entities | library | shapeBaseline | idiomaticBaseline | library / idiomaticBaseline |
|---:|---:|---:|---:|---:|
| 100,000 | 734.0 ± 195.4 | 477.6 ± 177.7 | 1,012.2 ± 127.6 | 0.7252 ± 0.2136 |

## OrderBenchmark (ms per computation, single shot after warm-up; first run)

Gate: under 10 ms at 10,000 systems. Allocation is reported only, by a `-prof gc` run.

| Systems | Time | Result |
|---:|---:|---|
| 1,000 | 2.992 ± 3.389 | – |
| 10,000 | 14.245 ± 24.067 | **missed** |
| 1,000 | 4.844 ± 7.365 | – |
| 10,000 | 23.580 ± 9.364 | **missed** |

## Cross-cell and cost gates (first run)

| Gate | Value | Threshold | Result |
|---|---:|---:|---|
| ActivationBenchmark at 10,000, ns per inactive system | 0.2376 | ≤ 2.00 | met |
| ActivationBenchmark at 100,000, ns per inactive system | 0.2336 | ≤ 2.00 | met |
| ChangeDetectionBenchmark WRITE_TRACKED_100K / WRITE_UNTRACKED_100K, accessor | 0.2174 | ≥ 0.18 | met |
| ChangeDetectionBenchmark WRITE_TRACKED_100K / WRITE_UNTRACKED_100K, field | 0.4007 | ≥ 0.18 | met |
| ChangeDetectionBenchmark WRITE_TRACKED_1M / WRITE_UNTRACKED_1M, accessor | 0.2157 | ≥ 0.18 | met |
| ChangeDetectionBenchmark WRITE_TRACKED_1M / WRITE_UNTRACKED_1M, field | 0.4085 | ≥ 0.18 | met |
| TemplateBenchmark SPAWN_COMMANDS / SPAWN_VERSUS_ADDS, accessor | 1.1098 | ≥ 1.00 | met |
| TemplateBenchmark SPAWN_COMMANDS / SPAWN_VERSUS_ADDS, field | 1.0529 | ≥ 1.00 | met |

## Other scores (ops/s, ± JMH's 99.9 % error; first run)

| Benchmark | Workload | Entities | Method | Score |
|---|---|---:|---|---:|
| ActivationBenchmark | 0 | 10,000 | emptyGroup | 400,886,587.3 ± 549,956,058.2 |
| ActivationBenchmark | 0 | 100,000 | emptyGroup | 398,161,734.2 ± 732,534,546.6 |
| ActivationBenchmark | 16 | 10,000 | emptyGroup | 405,889,686.3 ± 619,719,922.4 |
| ActivationBenchmark | 16 | 100,000 | emptyGroup | 403,362,036.7 ± 584,658,303.8 |
| ActivationBenchmark | 32 | 10,000 | emptyGroup | 397,706,936.8 ± 542,298,534.3 |
| ActivationBenchmark | 32 | 100,000 | emptyGroup | 399,235,108.4 ± 563,846,979.4 |
| OwnTickBenchmark | – | – | groupTick | 199,291,416.3 ± 60,076,821.4 |
| OwnTickBenchmark | – | – | ownTick | 177,600,923.6 ± 49,429,575.1 |
| ToggleBenchmark | – | – | betweenTicks | 586,259,995.7 ± 54,565,602.1 |
| ToggleBenchmark | – | – | recorded | 19,258,619.6 ± 1,862,208.9 |
| ProvidedValueBenchmark | – | 10,000 | accessorHostField | 272,449.8 ± 13,531.3 |
| ProvidedValueBenchmark | – | 10,000 | fieldHostField | 131,272.6 ± 21,621.1 |
| ProvidedValueBenchmark | – | 100,000 | accessorHostField | 24,062.2 ± 993.7 |
| ProvidedValueBenchmark | – | 100,000 | fieldHostField | 11,529.1 ± 1,106.8 |
| ProvidedValueBenchmark | – | 1,000,000 | accessorHostField | 2,185.1 ± 382.2 |
| ProvidedValueBenchmark | – | 1,000,000 | fieldHostField | 1,116.4 ± 322.5 |
| ObjectValueBenchmark | false | 100,000 | accessorHostField | 29,606.8 ± 5,414.3 |
| ObjectValueBenchmark | false | 100,000 | fieldHostField | 15,560.0 ± 2,404.3 |
| ObjectValueBenchmark | true | 100,000 | accessorHostField | 29,517.2 ± 3,484.2 |
| ObjectValueBenchmark | true | 100,000 | fieldHostField | 15,085.6 ± 7,072.5 |

## QueryBenchmark PAIRS (first run; reported, no threshold)

Three reads in four follow a read in another table, so a store's single-entry `Columns` cache refreshes on each of them. A ratio below 0.50 is raised at the code review, with a per-cursor cache as the proposed fix.

| Entities | Ratio | Value | Below the flag |
|---:|---|---:|---|
| 1,000 | accessor / accessorBaseline | 0.0972 ± 0.0132 | **yes** |
| 1,000 | field / fieldBaseline | 0.1008 ± 0.0117 | **yes** |

## CommandsBenchmark (ticks/s, ± JMH's 99.9 % error; first run)

| Workload | Entities | library | shapeBaseline | idiomaticBaseline | library / idiomaticBaseline |
|---|---:|---:|---:|---:|---:|
| ONE_PERCENT | 100,000 | 2,977.6 ± 254.4 | 5,681.9 ± 6,674.3 | 7,297.6 ± 3,625.6 | 0.4080 ± 0.2057 |
| TEN_PERCENT | 100,000 | 663.4 ± 239.7 | 1,596.1 ± 962.8 | 2,740.8 ± 299.0 | 0.2420 ± 0.0913 |

## EmptyCommandsBenchmark (ticks/s, ± JMH's 99.9 % error; first run)

| Commands | Entities | accessor | accessorBaseline | idiomaticBaseline | accessor / accessorBaseline | accessor / idiomaticBaseline |
|---|---:|---:|---:|---:|---:|---:|
| with | 100 | 334,847.4 ± 191,114.2 | 341,575.3 ± 23,324.8 | 450,436.3 ± 5,656.1 | 0.9803 ± 0.5635 | 0.7434 ± 0.4244 |
| without | 100 | 366,355.9 ± 87,304.1 | 352,625.9 ± 109,516.6 | 450,244.5 ± 32,826.3 | 1.0389 ± 0.4067 | 0.8137 ± 0.2028 |

## WorldChurnBenchmark (operations/s, ± JMH's 99.9 % error; first run)

One operation destroys an entity, creates one and adds two components and a tag: `generic` through `world.add`, `typed` through the world's stores.

| Entities | generic | typed | typed / generic |
|---:|---:|---:|---:|
| 100,000 | 3,240,205.9 ± 611,720.0 | 3,188,530.6 ± 1,675,992.2 | 0.9841 ± 0.5496 |

## EngineBuildBenchmark (ms, one cold call per fork; no gate)

| Method | Time |
|---|---:|
| buildEngine | 0.933 ± 3.315 |
| createInjector | 1.314 ± 2.985 |

## Method

- A ratio is mean score / mean score; its relative error is √((e₁/s₁)² + (e₂/s₂)²), where e is JMH's error (the half-width of its 99.9 % confidence interval).
- A ratio that misses its threshold by less than its error is rerun once (the cell's every method, in a new session), and the rerun decides.
- `idiomaticBaseline` indexes the accessor shape's columns directly; `accessor` / `field` compares the shapes.
- `EmptyCommandsBenchmark`'s `commands` parameter is part of its methods' names, so `with` and `without` form one cell: they run in the same session, and are rerun together.

