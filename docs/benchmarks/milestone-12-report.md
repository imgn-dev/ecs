# Milestone 12 benchmark results

## Machine

- JVM: OpenJDK 64-Bit Server VM 25.0.5+8-LTS (Eclipse Adoptium)
- CPU: Apple silicon (CPU implementer 0x61), SIMD: NEON (128-bit)
- Cores: 10
- OS: Linux 7.2.12-orbstack-00394-gbecdd6130068 aarch64
- Virtualization: OrbStack Linux VM


| Shape | Entities | Gate | Ratio | Error | Threshold | Outcome |
|---|---:|---|---:|---:|---:|---|
| accessor | 10000 | `write` / `writeBaseline` | 0.942 | 0.084 | 0.900 | met |
| accessor | 10000 | `readEmpty` / `readBaseline` | 0.742 | 0.039 | 0.640 | met |
| accessor | 10000 | `readNonEmpty` / `readEmpty` | 0.972 | 0.059 | 0.850 | met |
| accessor | 10000 | `readEvolved` / `readEmpty` | 1.018 | 0.053 | 0.700 | met |
| accessor | 100000 | `write` / `writeBaseline` | 1.014 | 0.133 | 0.900 | met |
| accessor | 100000 | `readEmpty` / `readBaseline` | 0.863 | 0.028 | 0.640 | met |
| accessor | 100000 | `readNonEmpty` / `readEmpty` | 0.991 | 0.018 | 0.850 | met |
| accessor | 100000 | `readEvolved` / `readEmpty` | 1.060 | 0.021 | 0.700 | met |
| accessor | 1000000 | `write` / `writeBaseline` | 1.026 | 0.144 | 0.900 | met |
| accessor | 1000000 | `readEmpty` / `readBaseline` | 0.780 | 0.105 | 0.640 | met |
| accessor | 1000000 | `readNonEmpty` / `readEmpty` | 0.899 | 0.113 | 0.850 | met |
| accessor | 1000000 | `readEvolved` / `readEmpty` | 0.937 | 0.119 | 0.700 | met |
| field | 10000 | `write` / `writeBaseline` | 0.916 | 0.088 | 0.900 | met |
| field | 10000 | `readEmpty` / `readBaseline` | 0.715 | 0.024 | 0.640 | met |
| field | 10000 | `readNonEmpty` / `readEmpty` | 0.987 | 0.050 | 0.850 | met |
| field | 10000 | `readEvolved` / `readEmpty` | 1.040 | 0.038 | 0.700 | met |
| field | 100000 | `write` / `writeBaseline` | 0.900 | 0.067 | 0.900 | met |
| field | 100000 | `readEmpty` / `readBaseline` | 0.861 | 0.028 | 0.640 | met |
| field | 100000 | `readNonEmpty` / `readEmpty` | 0.987 | 0.022 | 0.850 | met |
| field | 100000 | `readEvolved` / `readEmpty` | 1.056 | 0.023 | 0.700 | met |
| field | 1000000 | `write` / `writeBaseline` | 0.922 | 0.029 | 0.900 | met |
| field | 1000000 | `readEmpty` / `readBaseline` | 0.692 | 0.015 | 0.640 | met |
| field | 1000000 | `readNonEmpty` / `readEmpty` | 0.911 | 0.045 | 0.850 | met |
| field | 1000000 | `readEvolved` / `readEmpty` | 1.021 | 0.024 | 0.700 | met |

Reported: `writeStrings` and `readStrings`, operations per second.

| Shape | Entities | writeStrings | readStrings | write | readEmpty |
|---|---:|---:|---:|---:|---:|
| accessor | 10000 | 522 | 470 | 1295 | 1155 |
| accessor | 100000 | 53.938 | 50.638 | 138 | 134 |
| accessor | 1000000 | 5.465 | 4.580 | 15.107 | 11.906 |
| field | 10000 | 523 | 481 | 1190 | 1148 |
| field | 100000 | 50.776 | 50.968 | 128 | 134 |
| field | 1000000 | 5.691 | 4.476 | 14.667 | 11.250 |
Gates met: 24 of 24.
