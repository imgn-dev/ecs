# Milestone 11 benchmark results

## Machine

- JVM: OpenJDK 64-Bit Server VM 25.0.5+8-LTS (Eclipse Adoptium)
- CPU: Apple silicon (CPU implementer 0x61), SIMD: NEON (128-bit)
- Cores: 10
- OS: Linux 7.2.12-orbstack-00394-gbecdd6130068 aarch64
- Virtualization: OrbStack Linux VM


### ParallelHeavyBenchmark

| Shape | Entities | P | Gate | Ratio | Error | Threshold | Outcome |
|---|---:|---:|---|---:|---:|---:|---|
| accessor | 100000 | 1 | r(P) | 0.994 | 0.035 | 0.900 | met |
| accessor | 100000 | 1 | library / idiomatic (reported) | 1.120 | 0.080 | – | reported |
| accessor | 100000 | 2 | r(P) | 1.028 | 0.064 | 0.900 | met |
| accessor | 100000 | 2 | S_e(P) / S_b(P) | 1.034 | 0.074 | 0.900 | met |
| accessor | 100000 | 2 | S_e(P) (reported) | 1.748 | 0.100 | – | reported |
| accessor | 100000 | 2 | library / idiomatic (reported) | 1.014 | 0.082 | – | reported |
| accessor | 100000 | 4 | r(P) | 1.563 | 0.141 | 0.900 | met |
| accessor | 100000 | 4 | S_e(P) / S_b(P) | 1.573 | 0.152 | 0.900 | met |
| accessor | 100000 | 4 | S_e(P) (reported) | 3.600 | 0.133 | – | reported |
| accessor | 100000 | 4 | library / idiomatic (reported) | 1.417 | 0.123 | – | reported |
| accessor | 100000 | 8 | r(P) | 1.285 | 0.419 | 0.900 | met |
| accessor | 100000 | 8 | S_e(P) / S_b(P) | 1.293 | 0.424 | 0.900 | met |
| accessor | 100000 | 8 | S_e(P) (reported) | 3.123 | 0.594 | – | reported |
| accessor | 100000 | 8 | library / idiomatic (reported) | 1.064 | 0.362 | – | reported |
| accessor | 1000000 | 1 | r(P) | 1.034 | 0.019 | 0.900 | met |
| accessor | 1000000 | 1 | library / idiomatic (reported) | 1.149 | 0.018 | – | reported |
| accessor | 1000000 | 2 | r(P) | 1.035 | 0.022 | 0.900 | met |
| accessor | 1000000 | 2 | S_e(P) / S_b(P) | 1.000 | 0.028 | 0.900 | met |
| accessor | 1000000 | 2 | S_e(P) (reported) | 1.893 | 0.025 | – | reported |
| accessor | 1000000 | 2 | library / idiomatic (reported) | 1.129 | 0.031 | – | reported |
| accessor | 1000000 | 4 | r(P) | 1.107 | 0.048 | 0.900 | met |
| accessor | 1000000 | 4 | S_e(P) / S_b(P) | 1.070 | 0.051 | 0.900 | met |
| accessor | 1000000 | 4 | S_e(P) (reported) | 3.706 | 0.062 | – | reported |
| accessor | 1000000 | 4 | library / idiomatic (reported) | 1.240 | 0.382 | – | reported |
| accessor | 1000000 | 8 | r(P) | 1.144 | 0.157 | 0.900 | met |
| accessor | 1000000 | 8 | S_e(P) / S_b(P) | 1.106 | 0.153 | 0.900 | met |
| accessor | 1000000 | 8 | S_e(P) (reported) | 5.920 | 0.583 | – | reported |
| accessor | 1000000 | 8 | library / idiomatic (reported) | 1.125 | 0.271 | – | reported |
| field | 100000 | 1 | r(P) | 0.952 | 0.004 | 0.900 | met |
| field | 100000 | 2 | r(P) | 1.035 | 0.084 | 0.900 | met |
| field | 100000 | 2 | S_e(P) / S_b(P) | 1.088 | 0.088 | 0.900 | met |
| field | 100000 | 2 | S_e(P) (reported) | 1.945 | 0.014 | – | reported |
| field | 100000 | 4 | r(P) | 1.447 | 0.199 | 0.900 | met |
| field | 100000 | 4 | S_e(P) / S_b(P) | 1.520 | 0.209 | 0.900 | met |
| field | 100000 | 4 | S_e(P) (reported) | 3.476 | 0.409 | – | reported |
| field | 100000 | 8 | r(P) | 1.307 | 0.067 | 0.900 | met |
| field | 100000 | 8 | S_e(P) / S_b(P) | 1.373 | 0.071 | 0.900 | met |
| field | 100000 | 8 | S_e(P) (reported) | 3.865 | 0.133 | – | reported |
| field | 1000000 | 1 | r(P) | 0.997 | 0.007 | 0.900 | met |
| field | 1000000 | 2 | r(P) | 1.007 | 0.039 | 0.900 | met |
| field | 1000000 | 2 | S_e(P) / S_b(P) | 1.010 | 0.040 | 0.900 | met |
| field | 1000000 | 2 | S_e(P) (reported) | 1.927 | 0.072 | – | reported |
| field | 1000000 | 4 | r(P) | 0.956 | 0.055 | 0.900 | met |
| field | 1000000 | 4 | S_e(P) / S_b(P) | 0.959 | 0.055 | 0.900 | met |
| field | 1000000 | 4 | S_e(P) (reported) | 3.487 | 0.197 | – | reported |
| field | 1000000 | 8 | r(P) | 0.996 | 0.043 | 0.900 | met |
| field | 1000000 | 8 | S_e(P) / S_b(P) | 0.999 | 0.044 | 0.900 | met |
| field | 1000000 | 8 | S_e(P) (reported) | 5.558 | 0.199 | – | reported |

### ParallelLightBenchmark

| Shape | Entities | P | Gate | Ratio | Error | Threshold | Outcome |
|---|---:|---:|---|---:|---:|---:|---|
| accessor | 1000000 | 1 | r(P) | 0.965 | 0.043 | 0.850 | met |
| accessor | 1000000 | 1 | library / idiomatic (reported) | 1.057 | 0.053 | – | reported |
| accessor | 1000000 | 2 | r(P) | 1.050 | 0.118 | 0.850 | met |
| accessor | 1000000 | 2 | S_e(P) / S_b(P) | 1.088 | 0.132 | 0.650 | met |
| accessor | 1000000 | 2 | S_e(P) (reported) | 1.218 | 0.084 | – | reported |
| accessor | 1000000 | 2 | library / idiomatic (reported) | 1.002 | 0.388 | – | reported |
| accessor | 1000000 | 4 | r(P) | 1.076 | 0.167 | 0.850 | met |
| accessor | 1000000 | 4 | S_e(P) / S_b(P) | 1.115 | 0.180 | 0.650 | met |
| accessor | 1000000 | 4 | S_e(P) (reported) | 1.280 | 0.103 | – | reported |
| accessor | 1000000 | 4 | library / idiomatic (reported) | 1.022 | 0.194 | – | reported |
| accessor | 1000000 | 8 | r(P) | 1.163 | 0.103 | 0.850 | met |
| accessor | 1000000 | 8 | S_e(P) / S_b(P) | 1.205 | 0.119 | 0.650 | met |
| accessor | 1000000 | 8 | S_e(P) (reported) | 1.502 | 0.100 | – | reported |
| accessor | 1000000 | 8 | library / idiomatic (reported) | 1.075 | 0.178 | – | reported |
| field | 1000000 | 1 | r(P) | 1.356 | 0.016 | 0.850 | met |
| field | 1000000 | 2 | r(P) | 0.952 | 0.051 | 0.850 | met |
| field | 1000000 | 2 | S_e(P) / S_b(P) | 0.702 | 0.039 | 0.650 | met |
| field | 1000000 | 2 | S_e(P) (reported) | 1.775 | 0.094 | – | reported |
| field | 1000000 | 4 | r(P) | 1.217 | 0.127 | 0.850 | met |
| field | 1000000 | 4 | S_e(P) / S_b(P) | 0.897 | 0.094 | 0.650 | met |
| field | 1000000 | 4 | S_e(P) (reported) | 3.220 | 0.327 | – | reported |
| field | 1000000 | 8 | r(P) | 1.576 | 0.426 | 0.850 | met |
| field | 1000000 | 8 | S_e(P) / S_b(P) | 1.162 | 0.314 | 0.650 | met |
| field | 1000000 | 8 | S_e(P) (reported) | 5.012 | 1.309 | – | reported |

### IndependentSystemsBenchmark

| Shape | Entities | P | Gate | Ratio | Error | Threshold | Outcome |
|---|---:|---:|---|---:|---:|---:|---|
| accessor | 100000 | 1 | r(P) | 0.959 | 0.014 | 0.900 | met |
| accessor | 100000 | 1 | library / idiomatic (reported) | 1.017 | 0.016 | – | reported |
| accessor | 100000 | 2 | r(P) | 1.001 | 0.063 | 0.900 | met |
| accessor | 100000 | 2 | S_e(P) / S_b(P) | 1.043 | 0.067 | 0.900 | met |
| accessor | 100000 | 2 | S_e(P) (reported) | 1.944 | 0.106 | – | reported |
| accessor | 100000 | 2 | library / idiomatic (reported) | 1.034 | 0.057 | – | reported |
| accessor | 100000 | 4 | r(P) | 1.132 | 0.112 | 0.900 | met |
| accessor | 100000 | 4 | S_e(P) / S_b(P) | 1.180 | 0.118 | 0.900 | met |
| accessor | 100000 | 4 | S_e(P) (reported) | 3.816 | 0.048 | – | reported |
| accessor | 100000 | 4 | library / idiomatic (reported) | 1.101 | 0.379 | – | reported |
| accessor | 100000 | 8 | r(P) | 1.748 | 0.087 | 0.900 | met |
| accessor | 100000 | 8 | S_e(P) / S_b(P) | 1.822 | 0.094 | 0.900 | met |
| accessor | 100000 | 8 | S_e(P) (reported) | 6.821 | 0.147 | – | reported |
| accessor | 100000 | 8 | library / idiomatic (reported) | 1.261 | 0.462 | – | reported |

### ChainsBenchmark

| Shape | Entities | P | Gate | Ratio | Error | Threshold | Outcome |
|---|---:|---:|---|---:|---:|---:|---|
| accessor | 100000 | 1 | r(P) | 1.015 | 0.044 | 0.900 | met |
| accessor | 100000 | 1 | library / idiomatic (reported) | 1.043 | 0.038 | – | reported |
| accessor | 100000 | 2 | r(P) | 1.060 | 0.111 | 0.900 | met |
| accessor | 100000 | 2 | S_e(P) / S_b(P) | 1.044 | 0.118 | 0.900 | met |
| accessor | 100000 | 2 | S_e(P) (reported) | 1.903 | 0.070 | – | reported |
| accessor | 100000 | 2 | library / idiomatic (reported) | 1.029 | 0.030 | – | reported |
| accessor | 100000 | 4 | r(P) | 0.999 | 0.080 | 0.900 | met |
| accessor | 100000 | 4 | S_e(P) / S_b(P) | 0.984 | 0.090 | 0.900 | met |
| accessor | 100000 | 4 | S_e(P) (reported) | 3.525 | 0.259 | – | reported |
| accessor | 100000 | 4 | library / idiomatic (reported) | 1.004 | 0.110 | – | reported |
| accessor | 100000 | 8 | r(P) | 1.032 | 0.103 | 0.900 | met |
| accessor | 100000 | 8 | S_e(P) / S_b(P) | 1.017 | 0.110 | 0.900 | met |
| accessor | 100000 | 8 | S_e(P) (reported) | 3.538 | 0.323 | – | reported |
| accessor | 100000 | 8 | library / idiomatic (reported) | 0.989 | 0.088 | – | reported |

| Gate | Ratio | Error | Threshold | Outcome |
|---|---:|---:|---:|---|
| `chains` S_e(8) / S_e(4) | 1.004 | 0.118 | 0.950 | met |

### CoordinationBenchmark (µs per tick)

| Method | P | Mean | Error | Limit | p99 | Outcome |
|---|---:|---:|---:|---:|---:|---|
| backToBack | 4 | 2.944 | 0.584 | 5.000 | – | met |
| afterGap | 4 | 15.761 | 1.594 | 30.000 | 51.805 | met |
| backToBack | 8 | 5.408 | 0.679 | 8.000 | – | met |
| afterGap | 8 | 22.367 | 1.038 | 60.000 | 55.734 | met |

### SmallGroupBenchmark

| Gate | Ratio | Error | Threshold | Outcome |
|---|---:|---:|---:|---|
| tick(P = 4) / tick(no workers) | 0.603 | 0.976 | 0.900 | within error |
| tick(P = 8) / tick(no workers) | 1.656 | 1.228 | 0.900 | met |

### breakEven (`parallelLight`, accessor shape, reported)

| Entities | S_e(4) |
|---:|---:|
| 1000 | 0.489 |
| 10000 | 2.768 |
| 100000 | 2.435 |

### FalseSharingBenchmark (G1)

| Workload | Variant | P | Shape | r(P) | Error | Threshold | Outcome |
|---|---|---:|---|---:|---:|---:|---|
| light | asBuilt | 4 | accessor | 0.992 | 0.043 | 0.850 | met |
| light | asBuilt | 4 | field | 1.179 | 0.153 | 0.850 | met |
| light | asBuilt | 8 | accessor | 1.199 | 0.132 | 0.850 | met |
| light | asBuilt | 8 | field | 1.232 | 0.148 | 0.850 | met |
| light | afterYoungGcs | 4 | accessor | 0.987 | 0.167 | 0.850 | met |
| light | afterYoungGcs | 4 | field | 1.235 | 0.363 | 0.850 | met |
| light | afterYoungGcs | 8 | accessor | 1.051 | 0.204 | 0.850 | met |
| light | afterYoungGcs | 8 | field | 1.401 | 0.552 | 0.850 | met |
| light | afterFullGc | 4 | accessor | 1.053 | 0.169 | 0.850 | met |
| light | afterFullGc | 4 | field | 1.156 | 0.392 | 0.850 | met |
| light | afterFullGc | 8 | accessor | 1.128 | 0.127 | 0.850 | met |
| light | afterFullGc | 8 | field | 1.257 | 0.228 | 0.850 | met |
| independent | asBuilt | 4 | accessor | 2.624 | 0.693 | 0.850 | met |
| independent | asBuilt | 4 | field | 2.384 | 0.298 | 0.850 | met |
| independent | asBuilt | 8 | accessor | 3.302 | 0.834 | 0.850 | met |
| independent | asBuilt | 8 | field | 2.254 | 0.821 | 0.850 | met |
| independent | afterYoungGcs | 4 | accessor | 2.637 | 0.459 | 0.850 | met |
| independent | afterYoungGcs | 4 | field | 2.147 | 0.667 | 0.850 | met |
| independent | afterYoungGcs | 8 | accessor | 3.116 | 1.975 | 0.850 | met |
| independent | afterYoungGcs | 8 | field | 2.082 | 1.187 | 0.850 | met |
| independent | afterFullGc | 4 | accessor | 2.636 | 0.369 | 0.850 | met |
| independent | afterFullGc | 4 | field | 1.841 | 0.574 | 0.850 | met |
| independent | afterFullGc | 8 | accessor | 2.711 | 0.391 | 0.850 | met |
| independent | afterFullGc | 8 | field | 2.182 | 0.792 | 0.850 | met |

### FalseSharingParallelGcBenchmark (Parallel)

| Workload | Variant | P | Shape | r(P) | Error | Threshold | Outcome |
|---|---|---:|---|---:|---:|---:|---|
| light | asBuilt | 4 | accessor | 0.897 | 0.080 | 0.710 | met |
| light | asBuilt | 4 | field | 1.197 | 0.515 | 0.710 | met |
| light | asBuilt | 8 | accessor | 1.090 | 0.317 | 0.710 | met |
| light | asBuilt | 8 | field | 1.355 | 0.996 | 0.710 | met |
| light | afterYoungGcs | 4 | accessor | 1.037 | 0.124 | 0.710 | met |
| light | afterYoungGcs | 4 | field | 1.303 | 0.167 | 0.710 | met |
| light | afterYoungGcs | 8 | accessor | 1.302 | 0.199 | 0.710 | met |
| light | afterYoungGcs | 8 | field | 1.182 | 0.672 | 0.710 | met |
| light | afterFullGc | 4 | accessor | 0.766 | 0.061 | 0.710 | met |
| light | afterFullGc | 4 | field | 1.188 | 0.208 | 0.710 | met |
| light | afterFullGc | 8 | accessor | 0.927 | 0.254 | 0.710 | met |
| light | afterFullGc | 8 | field | 1.674 | 0.509 | 0.710 | met |
| independent | asBuilt | 4 | accessor | 2.129 | 0.389 | 0.710 | met |
| independent | asBuilt | 4 | field | 1.956 | 0.915 | 0.710 | met |
| independent | asBuilt | 8 | accessor | 3.183 | 1.912 | 0.710 | met |
| independent | asBuilt | 8 | field | 1.312 | 0.409 | 0.710 | met |
| independent | afterYoungGcs | 4 | accessor | 2.358 | 0.398 | 0.710 | met |
| independent | afterYoungGcs | 4 | field | 1.300 | 0.182 | 0.710 | met |
| independent | afterYoungGcs | 8 | accessor | 2.674 | 0.836 | 0.710 | met |
| independent | afterYoungGcs | 8 | field | 1.382 | 0.251 | 0.710 | met |
| independent | afterFullGc | 4 | accessor | 2.452 | 0.843 | 0.710 | met |
| independent | afterFullGc | 4 | field | 1.510 | 0.183 | 0.710 | met |
| independent | afterFullGc | 8 | accessor | 2.884 | 1.950 | 0.710 | met |
| independent | afterFullGc | 8 | field | 1.389 | 0.229 | 0.710 | met |

### Padded against unpadded (library cells, padded / unpadded)

| Cell | Ratio | Error | Threshold | Outcome |
|---|---:|---:|---:|---|
| `ChainsBenchmark.accessor entities=100000 participants=1` | 1.021 | 0.027 | 0.810 | met |
| `ChainsBenchmark.accessor entities=100000 participants=2` | 0.973 | 0.034 | 0.810 | met |
| `ChainsBenchmark.accessor entities=100000 participants=4` | 0.975 | 0.097 | 0.810 | met |
| `ChainsBenchmark.accessor entities=100000 participants=8` | 1.087 | 0.191 | 0.810 | met |
| `FalseSharingBenchmark.accessor participants=4 variant=afterFullGc workload=independent` | 1.067 | 0.117 | 0.810 | met |
| `FalseSharingBenchmark.accessor participants=4 variant=afterFullGc workload=light` | 1.002 | 0.069 | 0.810 | met |
| `FalseSharingBenchmark.accessor participants=4 variant=afterYoungGcs workload=independent` | 1.095 | 0.401 | 0.810 | met |
| `FalseSharingBenchmark.accessor participants=4 variant=afterYoungGcs workload=light` | 0.998 | 0.166 | 0.810 | met |
| `FalseSharingBenchmark.accessor participants=4 variant=asBuilt workload=independent` | 1.010 | 0.310 | 0.810 | met |
| `FalseSharingBenchmark.accessor participants=4 variant=asBuilt workload=light` | 0.987 | 0.043 | 0.810 | met |
| `FalseSharingBenchmark.accessor participants=8 variant=afterFullGc workload=independent` | 0.922 | 1.008 | 0.810 | met |
| `FalseSharingBenchmark.accessor participants=8 variant=afterFullGc workload=light` | 1.004 | 0.139 | 0.810 | met |
| `FalseSharingBenchmark.accessor participants=8 variant=afterYoungGcs workload=independent` | 1.363 | 1.009 | 0.810 | met |
| `FalseSharingBenchmark.accessor participants=8 variant=afterYoungGcs workload=light` | 0.979 | 0.202 | 0.810 | met |
| `FalseSharingBenchmark.accessor participants=8 variant=asBuilt workload=independent` | 1.331 | 0.327 | 0.810 | met |
| `FalseSharingBenchmark.accessor participants=8 variant=asBuilt workload=light` | 1.120 | 0.376 | 0.810 | met |
| `FalseSharingBenchmark.field participants=4 variant=afterFullGc workload=independent` | 0.946 | 0.296 | 0.810 | met |
| `FalseSharingBenchmark.field participants=4 variant=afterFullGc workload=light` | 0.932 | 0.316 | 0.810 | met |
| `FalseSharingBenchmark.field participants=4 variant=afterYoungGcs workload=independent` | 1.067 | 0.370 | 0.810 | met |
| `FalseSharingBenchmark.field participants=4 variant=afterYoungGcs workload=light` | 1.021 | 0.346 | 0.810 | met |
| `FalseSharingBenchmark.field participants=4 variant=asBuilt workload=independent` | 1.217 | 0.307 | 0.810 | met |
| `FalseSharingBenchmark.field participants=4 variant=asBuilt workload=light` | 0.985 | 0.098 | 0.810 | met |
| `FalseSharingBenchmark.field participants=8 variant=afterFullGc workload=independent` | 0.913 | 0.286 | 0.810 | met |
| `FalseSharingBenchmark.field participants=8 variant=afterFullGc workload=light` | 0.742 | 0.266 | 0.810 | within error |
| `FalseSharingBenchmark.field participants=8 variant=afterYoungGcs workload=independent` | 0.977 | 0.506 | 0.810 | met |
| `FalseSharingBenchmark.field participants=8 variant=afterYoungGcs workload=light` | 0.822 | 0.347 | 0.810 | met |
| `FalseSharingBenchmark.field participants=8 variant=asBuilt workload=independent` | 1.044 | 0.431 | 0.810 | met |
| `FalseSharingBenchmark.field participants=8 variant=asBuilt workload=light` | 0.973 | 0.097 | 0.810 | met |
| `FalseSharingParallelGcBenchmark.accessor participants=4 variant=afterFullGc workload=independent` | 0.920 | 0.314 | 0.810 | met |
| `FalseSharingParallelGcBenchmark.accessor participants=4 variant=afterFullGc workload=light` | 0.864 | 0.056 | 0.810 | met |
| `FalseSharingParallelGcBenchmark.accessor participants=4 variant=afterYoungGcs workload=independent` | 0.981 | 0.382 | 0.810 | met |
| `FalseSharingParallelGcBenchmark.accessor participants=4 variant=afterYoungGcs workload=light` | 1.369 | 0.083 | 0.810 | met |
| `FalseSharingParallelGcBenchmark.accessor participants=4 variant=asBuilt workload=independent` | 0.803 | 0.184 | 0.810 | within error |
| `FalseSharingParallelGcBenchmark.accessor participants=4 variant=asBuilt workload=light` | 1.072 | 0.065 | 0.810 | met |
| `FalseSharingParallelGcBenchmark.accessor participants=8 variant=afterFullGc workload=independent` | 1.960 | 1.567 | 0.810 | met |
| `FalseSharingParallelGcBenchmark.accessor participants=8 variant=afterFullGc workload=light` | 1.211 | 0.376 | 0.810 | met |
| `FalseSharingParallelGcBenchmark.accessor participants=8 variant=afterYoungGcs workload=independent` | 2.231 | 1.365 | 0.810 | met |
| `FalseSharingParallelGcBenchmark.accessor participants=8 variant=afterYoungGcs workload=light` | 1.290 | 0.967 | 0.810 | met |
| `FalseSharingParallelGcBenchmark.accessor participants=8 variant=asBuilt workload=independent` | 1.774 | 3.336 | 0.810 | met |
| `FalseSharingParallelGcBenchmark.accessor participants=8 variant=asBuilt workload=light` | 1.045 | 0.261 | 0.810 | met |
| `FalseSharingParallelGcBenchmark.field participants=4 variant=afterFullGc workload=independent` | 1.292 | 0.171 | 0.810 | met |
| `FalseSharingParallelGcBenchmark.field participants=4 variant=afterFullGc workload=light` | 1.205 | 0.164 | 0.810 | met |
| `FalseSharingParallelGcBenchmark.field participants=4 variant=afterYoungGcs workload=independent` | 0.850 | 0.443 | 0.810 | met |
| `FalseSharingParallelGcBenchmark.field participants=4 variant=afterYoungGcs workload=light` | 1.451 | 0.501 | 0.810 | met |
| `FalseSharingParallelGcBenchmark.field participants=4 variant=asBuilt workload=independent` | 1.645 | 0.645 | 0.810 | met |
| `FalseSharingParallelGcBenchmark.field participants=4 variant=asBuilt workload=light` | 1.222 | 0.438 | 0.810 | met |
| `FalseSharingParallelGcBenchmark.field participants=8 variant=afterFullGc workload=independent` | 1.102 | 0.150 | 0.810 | met |
| `FalseSharingParallelGcBenchmark.field participants=8 variant=afterFullGc workload=light` | 2.036 | 0.758 | 0.810 | met |
| `FalseSharingParallelGcBenchmark.field participants=8 variant=afterYoungGcs workload=independent` | 1.105 | 0.188 | 0.810 | met |
| `FalseSharingParallelGcBenchmark.field participants=8 variant=afterYoungGcs workload=light` | 1.058 | 0.626 | 0.810 | met |
| `FalseSharingParallelGcBenchmark.field participants=8 variant=asBuilt workload=independent` | 1.083 | 0.181 | 0.810 | met |
| `FalseSharingParallelGcBenchmark.field participants=8 variant=asBuilt workload=light` | 1.441 | 1.057 | 0.810 | met |
| `IndependentSystemsBenchmark.accessor entities=100000 participants=1` | 0.991 | 0.011 | 0.810 | met |
| `IndependentSystemsBenchmark.accessor entities=100000 participants=2` | 1.033 | 0.105 | 0.810 | met |
| `IndependentSystemsBenchmark.accessor entities=100000 participants=4` | 1.196 | 0.229 | 0.810 | met |
| `IndependentSystemsBenchmark.accessor entities=100000 participants=8` | 1.914 | 0.119 | 0.810 | met |
| `ParallelHeavyBenchmark.accessor entities=100000 participants=1` | 0.957 | 0.016 | 0.810 | met |
| `ParallelHeavyBenchmark.accessor entities=100000 participants=2` | 0.974 | 0.177 | 0.810 | met |
| `ParallelHeavyBenchmark.accessor entities=100000 participants=4` | 1.314 | 0.228 | 0.810 | met |
| `ParallelHeavyBenchmark.accessor entities=100000 participants=8` | 1.076 | 0.412 | 0.810 | met |
| `ParallelHeavyBenchmark.accessor entities=1000000 participants=1` | 0.996 | 0.038 | 0.810 | met |
| `ParallelHeavyBenchmark.accessor entities=1000000 participants=2` | 0.992 | 0.070 | 0.810 | met |
| `ParallelHeavyBenchmark.accessor entities=1000000 participants=4` | 1.065 | 0.084 | 0.810 | met |
| `ParallelHeavyBenchmark.accessor entities=1000000 participants=8` | 1.090 | 0.183 | 0.810 | met |
| `ParallelHeavyBenchmark.field entities=100000 participants=1` | 1.017 | 0.023 | 0.810 | met |
| `ParallelHeavyBenchmark.field entities=100000 participants=2` | 1.030 | 0.024 | 0.810 | met |
| `ParallelHeavyBenchmark.field entities=100000 participants=4` | 0.999 | 0.133 | 0.810 | met |
| `ParallelHeavyBenchmark.field entities=100000 participants=8` | 1.049 | 0.075 | 0.810 | met |
| `ParallelHeavyBenchmark.field entities=1000000 participants=1` | 1.022 | 0.044 | 0.810 | met |
| `ParallelHeavyBenchmark.field entities=1000000 participants=2` | 1.021 | 0.044 | 0.810 | met |
| `ParallelHeavyBenchmark.field entities=1000000 participants=4` | 0.962 | 0.057 | 0.810 | met |
| `ParallelHeavyBenchmark.field entities=1000000 participants=8` | 0.991 | 0.039 | 0.810 | met |
| `ParallelLightBenchmark.accessor entities=1000000 participants=1` | 0.979 | 0.044 | 0.810 | met |
| `ParallelLightBenchmark.accessor entities=1000000 participants=2` | 1.086 | 0.105 | 0.810 | met |
| `ParallelLightBenchmark.accessor entities=1000000 participants=4` | 1.054 | 0.087 | 0.810 | met |
| `ParallelLightBenchmark.accessor entities=1000000 participants=8` | 1.022 | 0.092 | 0.810 | met |
| `ParallelLightBenchmark.field entities=1000000 participants=1` | 0.992 | 0.024 | 0.810 | met |
| `ParallelLightBenchmark.field entities=1000000 participants=2` | 0.890 | 0.048 | 0.810 | met |
| `ParallelLightBenchmark.field entities=1000000 participants=4` | 0.971 | 0.111 | 0.810 | met |
| `ParallelLightBenchmark.field entities=1000000 participants=8` | 1.788 | 0.492 | 0.810 | met |
| `SmallGroupBenchmark.tick entities=10000 participants=1` | 1.670 | 2.698 | 0.810 | met |
| `SmallGroupBenchmark.tick entities=10000 participants=4` | 0.503 | 0.816 | 0.810 | within error |
| `SmallGroupBenchmark.tick entities=10000 participants=8` | 1.392 | 1.043 | 0.810 | met |

Gates met: 190 of 194.
