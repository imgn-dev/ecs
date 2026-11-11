# Milestone 1: component-model spike

Results of the spike of vision §10.1 ([milestone 1](../milestones/milestone-1.md), *Spike*), measured on the aarch64
development machine. Everything from *Machine* onwards is written by the report tool
(`be.imgn.ecs.benchmarks.report.BenchmarkReport spike`); this first section adds the gate.

## Spike gate

- **Decision (the owner, at this gate):** accessors, on the aarch64 result alone
  ([accessor-components](../decisions/accessor-components.md)); allocation is gated by exact per-thread counts, JMH's
  `-prof gc` reported only ([benchmark-gates](../decisions/benchmark-gates.md)).
- **aarch64: accessors win.** G = 3.44, interval [3.27, 3.61]; every W1 cell favours accessors (r 1.90 to 3.27).
  W2 weighs heavily (r ≈ 50 to 175: a flyweight loads all 16 columns of `Wide`, accessors and the idiomatic loop
  touch 2), but without W2 (weights W1 0.4, W3 0.2, W4 0.2, renormalized) G is still about 1.59. Flyweights win only
  W3 at 10k and 100k (r 0.85, 0.76: the stamping cursor makes the accessor call sites bimorphic).
- **x86-64 with AVX2: unmeasured**; no such machine is reachable from this environment. By the decision rule the
  numbers therefore go to the owner, who either supplies x86-64 numbers or decides on the aarch64 result alone.
- **To measure x86-64**, from the repository root on that machine (JDK 25):
  `./mvnw clean verify && java -jar ecs-benchmarks/target/ecs-benchmarks-0.1.0-SNAPSHOT.jar spike spike-x86.md`
  (about 25 minutes; the report lands in `spike-x86.md`).
- **Allocation.** `SpikeAllocationTest` measures exactly 0 bytes on the benchmark thread for every shape and workload.
  The `alloc` column below is JMH's `-prof gc`, which counts every thread: JMH's own ~7 KB/s makes slow cells exceed
  0.01 B/op, the idiomatic loop's included, so it cannot apply the rule (see
  [implementation notes](../plans/milestone-1-notes.md)).
- **If accessors are chosen**, the work stops before any code generation: the vision, the records and Milestones 1–3
  are revised at this gate, and Milestones 4–13 before their plans.

## Measured on aarch64

### Machine

- JVM: OpenJDK 64-Bit Server VM 25.0.5+8-LTS (Eclipse Adoptium)
- CPU: Apple silicon (CPU implementer 0x61), SIMD: NEON (128-bit)
- Cores: 10
- OS: Linux 7.2.12-orbstack-00394-gbecdd6130068 aarch64
- Virtualization: OrbStack Linux VM

### Verdict on this machine

- G = 3.4409, interval [3.2694, 3.6123] (relative error 0.0498).
- G alone: accessors win.
- W1 check: no W1 cell favours flyweights beyond its interval.
- Allocation: `-prof gc` counts every thread, JMH's own included; the idiomatic loop, which allocates nothing, shows up to 7,005 B/s, so slow cells exceed 0.01 B/op whatever the shape. The rule (fix or disqualify a shape at 0.01 B/op or more) is applied by `SpikeAllocationTest`, which counts the benchmark thread alone, exactly.
- **Result for this machine: accessors.**
- The x86-64 case (AVX2 or wider) is unmeasured by this report.

### Cells (ticks/s, ± JMH's 99.9 % error; r = accessor / flyweight)

| Workload | Entities | flyweight | accessor | idiomatic | r | r interval | alloc F / A / I (B/op) |
|---|---:|---:|---:|---:|---:|---|---|
| W1 | 10,000 | 163,711.9 ± 4,899.6 | 381,211.3 ± 19,408.3 | 399,095.4 ± 8,942.8 | 2.3286 | [2.1910, 2.4661] | 0.0424 / 0.0183 / 0.0174 |
| W1 | 100,000 | 11,826.9 ± 371.0 | 38,651.2 ± 1,258.8 | 34,740.2 ± 1,098.0 | 3.2681 | [3.1203, 3.4159] | 0.5912 / 0.1803 / 0.2001 |
| W1 | 1,000,000 | 836.8 ± 201.4 | 1,590.1 ± 248.7 | 2,846.9 ± 270.6 | 1.9001 | [1.3546, 2.4455] | 8.7717 / 4.4768 / 2.4572 |
| W2 | 10,000 | 28,583.4 ± 795.3 | 1,395,036.7 ± 43,138.0 | 1,498,077.7 ± 18,451.4 | 48.8058 | [46.7755, 50.8361] | 0.2432 / 0.0050 / 0.0046 |
| W2 | 100,000 | 1,581.9 ± 37.5 | 79,296.6 ± 1,326.4 | 81,820.8 ± 3,641.4 | 50.1281 | [48.6747, 51.5814] | 4.4054 / 0.0877 / 0.0851 |
| W2 | 1,000,000 | 32.7 ± 6.6 | 5,716.5 ± 801.9 | 7,034.0 ± 689.9 | 174.9277 | [132.0579, 217.7975] | 215.3213 / 1.2351 / 0.9958 |
| W3 | 10,000 | 117,716.0 ± 2,581.3 | 100,465.3 ± 2,547.4 | 177,428.6 ± 2,968.2 | 0.8535 | [0.8248, 0.8821] | 0.0591 / 0.0694 / 0.0391 |
| W3 | 100,000 | 11,458.4 ± 379.5 | 8,680.0 ± 1,784.4 | 17,098.8 ± 316.1 | 0.7575 | [0.5998, 0.9153] | 0.6098 / 0.8398 / 0.4064 |
| W3 | 1,000,000 | 887.0 ± 81.3 | 1,409.4 ± 100.5 | 1,305.0 ± 156.2 | 1.5890 | [1.4044, 1.7736] | 7.8536 / 4.9400 / 5.3666 |
| W4 | 10,000 | 19,201.6 ± 164.2 | 27,373.6 ± 648.9 | 30,284.5 ± 698.8 | 1.4256 | [1.3897, 1.4615] | 0.3628 / 0.2548 / 0.2296 |
| W4 | 100,000 | 2,047.5 ± 40.3 | 1,640.7 ± 423.5 | 3,152.6 ± 183.0 | 0.8013 | [0.5939, 1.0087] | 3.4034 / 4.4827 / 2.2097 |
| W4 | 1,000,000 | 192.1 ± 3.6 | 205.3 ± 27.8 | 273.4 ± 27.2 | 1.0686 | [0.9227, 1.2146] | 36.0958 / 34.3163 / 25.5109 |

### Ratios to the idiomatic loop

| Workload | Entities | flyweight / idiomatic | accessor / idiomatic |
|---|---:|---:|---:|
| W1 | 10,000 | 0.4102 ± 0.0153 | 0.9552 ± 0.0531 |
| W1 | 100,000 | 0.3404 ± 0.0152 | 1.1126 ± 0.0505 |
| W1 | 1,000,000 | 0.2939 ± 0.0761 | 0.5585 ± 0.1022 |
| W2 | 10,000 | 0.0191 ± 0.0006 | 0.9312 ± 0.0310 |
| W2 | 100,000 | 0.0193 ± 0.0010 | 0.9691 ± 0.0461 |
| W2 | 1,000,000 | 0.0046 ± 0.0010 | 0.8127 ± 0.1391 |
| W3 | 10,000 | 0.6635 ± 0.0183 | 0.5662 ± 0.0172 |
| W3 | 100,000 | 0.6701 ± 0.0254 | 0.5076 ± 0.1048 |
| W3 | 1,000,000 | 0.6797 ± 0.1025 | 1.0800 ± 0.1505 |
| W4 | 10,000 | 0.6340 ± 0.0156 | 0.9039 ± 0.0299 |
| W4 | 100,000 | 0.6495 ± 0.0398 | 0.5204 ± 0.1377 |
| W4 | 1,000,000 | 0.7027 ± 0.0712 | 0.7509 ± 0.1261 |

### Method

- r's relative error is √((e_a/s_a)² + (e_f/s_f)²); its interval is r·(1 ± error).
- G is the geometric mean of the cells' r weighted W1 0.4, W2 0.2, W3 0.2, W4 0.2, the sizes of a workload sharing its weight equally; its relative error is √(Σ (wᵢ·εᵢ)²).
- Accessors win if G's interval lies above 1, flyweights if it lies below 1; otherwise, or if any W1 cell's interval lies wholly on the side of the shape that loses G, the result is inconclusive.

