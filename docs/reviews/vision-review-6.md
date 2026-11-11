# Vision review, round 6

Reviewer: separate agent. Scope: the owner's gate requests (unique system names, per-system `@Before`/`@After`
including within a class, a graph per group for parallelism, `SystemHandle<H>` with `bean()`, `@Standalone`
systems). Verdict: requests applied faithfully; graph sound and allocation-free; 0 blockers, 3 majors, 9 minors.
All addressed in the revision that follows this record.

| # | Severity | Finding | Resolution |
|---|---|---|---|
| M1 | major | Default order still defined per class; per-system targets make it ambiguous | Per-system order: topological sort of constraint edges, tie-break (host binary name, declaration index); example in §3.2; §7.9, scheduling, system-ordering |
| M2 | major | Group annotations with `SOURCE` retention defeat cross-module target checks | Processor rejects `@Retention(SOURCE)` on group and aspect annotations; group-annotations retention rule superseded by system-ordering |
| M3 | major | Toggle, flush and change-counter rules still assume only group ticks | §7.1, §7.3, §7.7 cover standalone ticks; change-detection and deferred-commands statuses point to standalone-systems |
| m1 | minor | `<H> SystemHandle<H>` lookup needs an unchecked cast | Typed view built at setup with `host.cast`; sealed subtypes with final internal implementations |
| m2 | minor | `commands.activate` takes two unrelated handle types | Sealed supertype `Activatable` |
| m3 | minor | Filters by group do not reach standalone systems; lookups throw for excluded features | Filters by host only; `engine.hasSystem(host, method)` (§7.18) |
| m4 | minor | Class literals in generated constants fail when a feature module is absent | Targets recorded by binary name |
| m5 | minor | §3.1 graph wording | "graph of the systems of each group" |
| m6 | minor | §2 and §7.8 mention only group ticks | Standalone systems added |
| m7 | minor | `engine.systems(Standalone.class)` returns an empty group | Throws `IllegalArgumentException` |
| m8 | minor | Ready queue not specified as lock- and allocation-free | `AtomicIntegerArray` counts and queue sized to the node count, atomic head and tail |
| m9 | minor | system-kinds points to a superseded record and says overloads throw | Points to typed-system-handles (record text kept as written, status updated) |
