# Milestone 13 benchmark results

## Machine

- JVM: OpenJDK 64-Bit Server VM 25.0.5+8-LTS (Eclipse Adoptium)
- CPU: Apple silicon (CPU implementer 0x61), SIMD: NEON (128-bit)
- Cores: 10
- OS: Linux 7.2.12-orbstack-00394-gbecdd6130068 aarch64
- Virtualization: OrbStack Linux VM


A per-thread score is the aggregate score divided by the thread count.

| Shape | Gate | Ratio | Error | Threshold | Outcome |
|---|---|---:|---:|---:|---|
| accessor | (library 2T / 1T) / (baseline 2T / 1T) | 1.010 | 0.016 | 0.950 | met |
| accessor | library / baseline at two threads | 0.932 | 0.013 | 0.880 | met |
| accessor | library / idiomatic at two threads (reported) | 0.952 | 0.012 | – | reported |
| field | (library 2T / 1T) / (baseline 2T / 1T) | 1.007 | 0.019 | 0.950 | met |
| field | library / baseline at two threads | 0.914 | 0.014 | 0.860 | met |
| field | library / idiomatic at two threads (reported) | 0.408 | 0.006 | – | reported |

Engine build over 100 hosts of three systems (`CompositionBenchmark`, single shot, ms): none 93.331; filtered 78.755; 

Gates met: 4 of 4.
