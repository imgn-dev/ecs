# ecs-processor runs on ecs's own main compilation

Milestone 4 (decision 1 of its [plan](../plans/milestone-4.md)); extended by Milestone 9 with `ChildOf`.

## Context

`ecs` ships declarations that need generated code: the four phases of the shipped lifecycle (`@PreUpdate`,
`@PostUpdate`, `@PreRender`, `@PostRender`) need their `$X$$Phase` descriptors, and `ChildOf` (Milestone 9) needs its
`$ChildOf$$Component` descriptor, `$ChildOf$$Impl` and `$ChildOf$$Store`. User modules' processor requires those
generated classes beside each declaration, with exactly the generated names and shapes.

## Alternatives considered

- **Hand-written descriptors in `ecs`**, checked against generated ones by an `ecs-tests` comparison test: the
  milestone's fallback. Every change to the generator would need a matching hand edit.
- **Running `ecs-processor` on `ecs`** from the reactor, through `annotationProcessorPaths`.

## Decision

- `ecs-processor` runs on `ecs`'s main compilation only, appended to the `default-compile` execution's
  `annotationProcessorPaths` (the append form of [build-overrides](build-overrides.md)). On `ecs`'s test sources it
  would generate again what the tests write by hand, so the test compilation does not run it.
- A test-scope dependency on `ecs-processor` gives the reactor order; the parent's dependency analysis ignores it
  (`ignoreNonCompile`).
- inject-processor generates the factories of the generated `@IntoSet` classes in a later round; `ecs`'s
  `module-info.java` lists them in `provides` under their escaped names (`$$0PreUpdate$0$0Phase$$Factory` and the
  three others, `$$0ChildOf$0$0Component$$Factory`, and `$Wiring$$valueDescriptors$$Factory` for Milestone 6's
  `@Default` set), and `ModuleDescriptorTest` lists them too.
- `ecs` declares `requires transitive be.imgn.inject`: the generated factories are public classes of the exported
  `be.imgn.ecs` package and use inject's types, which javac's `[exports]` lint (an error under `-Werror`) requires a
  module to re-export.
- Verified by a full reactor build and by `./mvnw -pl ecs -am verify`, both from a local repository holding no
  `be.imgn.ecs` artifact. The hand-written fallback is not needed.

## Reasons

One generator for user code and `ecs`'s own declarations: the shipped phases and `ChildOf` are exactly what users get,
and no comparison test has to chase the generator.

## Consequences

- A user module that exports a package holding hosts or components has the same constraint: its generated public
  classes use `ecs` and inject types, so it needs `requires transitive be.imgn.ecs` (which carries inject), or javac's
  `[exports]` lint fails the build under `-Werror`. A module that only `opens` the package does not.
- `ecs`'s build depends on the processor module being built first in the reactor; a release publishes both.
