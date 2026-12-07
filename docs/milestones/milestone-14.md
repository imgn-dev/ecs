# Milestone 14: The guide

## Scope

- **`ecs-docs`**: the user guide, written in Markdown and rendered to HTML, published to GitHub Pages at
  `https://imgn.dev/ecs/`, as the guides of gaia, inject, json and toml are. The module is never installed or
  deployed.
- **The generator** keeps the contract of those guides' generators:
  - `pages.txt` lists the pages in navigation order, and `index.md` is the home page;
  - every page has a level-1 heading, its title;
  - a link goes to another page, to a heading (by its GitHub identifier), to a class in the API documentation
    (`api:be.imgn.ecs.World`) or to a web page;
  - any other link, an image, or HTML outside code is an error;
  - every problem is reported at once and fails the build, so every build checks the guide.

  If gaia ships a shared generator by the time this milestone is planned, `ecs-docs` uses it instead of its own.
  Checked when this milestone was planned (2026-12-07): gaia ships none; gaia, inject, json and toml each hold a
  copy, so `ecs-docs` has its own, keeping the same contract.
- **The pages**, one per topic, in this order:
  1. `index.md`: what ecs is, the setup (the dependency and both processors on the processor path), and a quick start
     from one component to a ticked group.
  2. `components.md`: the shapes (accessor pairs, fields, or both), stored members, tags, constructors and default
     values, `world.newValue`, and what is a compile error.
  3. `systems.md`: declaring systems, parameters (`@Read`, `@Delta`, `@EntityId`, `Query`, provided values),
     system kinds (per-entity, no-entity, interval).
  4. `world.md`: entities, handles and generations, adding and removing components, the world outside a tick.
  5. `structural-changes.md`: `Commands`, provisional handles, `@Flush`, typed `Store<C>`.
  6. `aspects-and-queries.md`: aspects, `@Nullable` components, `Query`, `world.query`.
  7. `scheduling.md`: groups, phases, the shipped `@Update`/`@Render` lifecycle, the defined order, `@Before` and
     `@After`.
  8. `handles-and-activation.md`: `SystemHandle`, `HostHandle`, activation, `@Standalone`.
  9. `provided-values.md`, `change-detection.md`, `observers.md`, `relationships.md`, `templates.md`,
     `parallelism.md` and `serialization.md`: one page per feature of Milestones 6 to 12.
  10. `modularity.md`: several modules, the module path, `EngineConfig` filters, required groups, several engines.
  11. `testing.md`: `ecs-testing`.
  12. `performance.md`: why accessors are the faster shape, with the measured numbers and links to the benchmark
      reports; zero allocation and what keeps it.
  13. `questions.md`: the questions users ask first, starting with "Where is `@System`?".
- **Declaring systems is stated at every entry point.** There is no `@System` annotation, and readers look for one.
  Each of these says so, gives the reason (it would shadow `java.lang.System`), lists the three ways to declare a
  system (a group annotation, a phase annotation, `@Standalone`), and links to the first section of `systems.md`:
  - the quick start of `index.md`;
  - the first section of `systems.md`, which has a full example of each way;
  - `scheduling.md`, where groups and phases are introduced;
  - `handles-and-activation.md`, where `@Standalone` is introduced;
  - the first answer of `questions.md`.

  The Javadoc of `be.imgn.ecs`, `@GroupingAnnotation`, `@PhaseAnnotation` and `@Standalone` links to that section.
- **Steering towards accessors** (vision §6, point 1): `components.md` leads with accessor components, presents
  fields as fully supported, and gives the measured cost of each shape with a link to `performance.md`.
- **Examples are compiled.** Every `java` block of a page is taken verbatim from the module's test sources, which are
  compiled through both processors and run as tests. A block showing code that does not compile is marked
  `java invalid` and followed by the processor's message, which a test checks against the processor's output.

### What the pages document, as Milestones 1–13 built it

The pages use the API as it ships, not the milestone sketches; each milestone's "As built" subsection lists where the
two differ. In particular:

- **Setup** (`index.md`): `be.imgn.ecs:ecs` as a dependency, `be.imgn.ecs:ecs-processor` and
  `be.imgn.inject:inject-processor` on the compiler's `annotationProcessorPaths`; a module that exports a package
  holding hosts or components declares `requires transitive be.imgn.ecs`
  ([processor-on-ecs](../decisions/processor-on-ecs.md)).
- **Components:** `@Component(serialized = …)`, `world.newValue(Class)`; a serialized component's members are
  primitives, `String`, enums or `@EntityRef long`, other types `transient` or the component `serialized = false`.
- **Engine setup:** `EngineConfig.defaults()` with `cursorPoolDepth`, `workers(factory[, count])`,
  `parallel(group, boolean)`, `hostFilter`, `groupFilter` and `requireGroups`.
- **Templates:** `world.template()` returning a `Template.Builder`, `Template.derive()`, `world.spawn` and
  `commands.spawn`.
- **Snapshots:** `world.writeSnapshot`, `readSnapshot`, `writeTemplate`, `readTemplate`, `SnapshotFormatException`;
  the format keeps relationship walk order.
- **Relationships:** `@Relation(onTargetDestroyed = …)`, `ChildOf`, `RelationStore` and `world.relationStore`.
- **Parallelism:** `@Parallel`, `@Reads`, `@Writes`, `Engine.close()`.

### As built

Where the guide differs from the text above ([plan](../plans/milestone-14.md), its plan check amendments and skeleton
notes; [guide](../decisions/guide.md)):

- The generator is `ecs-docs`' own, started from json's copy; it also rejects a second level-1 heading, `http://`
  links, empty links, indented code and fences other than `java`, `java invalid`, `xml`, `text` and `shell`.
- Examples live in one package per page under `src/test/java/be/imgn/ecs/docs/examples/`, invalid examples under
  `src/test/resources/invalid/<page>/`, module examples under `src/test/resources/modules/<page>/<module>/`; each page
  has its `<Page>ExamplesTest`.
- Coverage is one map per page, `src/test/resources/coverage/<page>.txt`, parsed against the two feature columns of
  the milestone index; `CoverageTest` also fails on a page still holding a placeholder paragraph.
- `ecs-docs` joins `excludeArtifacts`; its test compilation adds `-Xlint:-processing`, and a Checkstyle suppression
  lets example components use public fields ([build-overrides](../decisions/build-overrides.md)).
- `performance.md` quotes the latest reports by name (Milestone 4 run 2, Milestones 5–10 runs 2 to 4, Milestones
  11–13 and their sweep), with a section on the paths slower than hand-written code and why, and sections on
  parallelism and snapshots.
- Publishing: `scripts/docs-site.sh` is written; the owner runs it.

## Non-goals

- Reference documentation: the Javadoc stays the reference, and the guide links to it rather than repeating it.
- Versioned guides (one per release), search, translations.
- A sample game or a tutorial series.
- Hosting the Javadoc.

## Modules

- **`ecs-docs`** (`ecs/ecs-docs/`, no JPMS module, not published): the pages in `src/main/markdown`, the theme in
  `src/main/theme`, the generator in `src/main/java` (unless gaia's is used), and in `src/test/java` the generator's
  tests and the example sources with their tests. It depends on `ecs` and `ecs-testing` (the examples use both), with
  `ecs-processor` and `inject-processor` on its processor path, as `ecs-tests` has them.
- **`ecs`**: the package documentation of `be.imgn.ecs` and the annotations above link to the guide.

## Usage examples

The opening of `systems.md`:

````markdown
# Systems

## Declaring systems

There is no `@System` annotation: the name would shadow `java.lang.System` in every class that imports it. A system
is a method annotated in one of three ways:

- with a **group annotation**, an annotation type marked `@GroupingAnnotation`, such as the shipped `@Update`;
- with a **phase annotation**, an annotation type marked `@PhaseAnnotation`, such as the shipped `@PreUpdate`;
- with **`@Standalone`**, for a system outside any group, ticked through its handle.

```java
public class Movement {
    @Update
    void move(Position position, Velocity velocity, @Delta float delta) {
        position.x(position.x() + velocity.dx() * delta);
        position.y(position.y() + velocity.dy() * delta);
    }
}
```
````

## Dependencies

- Milestones 1 to 13: the guide documents the whole feature set.
- CommonMark for Java and its tables extension, at their latest release (checked with the Versions plugin when the
  module is written; the sibling guides use 0.33.0). gaia ships no shared generator.

## Prerequisites from gaia and inject

None. gaia, inject, json and toml each hold a copy of the same generator; moving it into gaia is a candidate, not a
prerequisite.

## Test requirements

- The generator: every link kind, every error (broken page, heading or `api:` link, image, HTML outside code, missing
  title, a page missing from `pages.txt` or listed twice), navigation order, heading identifiers.
- The examples: each page's example sources compile through `ecs-processor` and `inject-processor` with the parent's
  flags, warning-free, and run as tests.
- Every `java` block of every page occurs verbatim in the test sources, leading indentation aside.
- Every `java invalid` block fails to compile with the message that follows it: the block is followed by a `text`
  block holding the processor's message, which a test finds among the errors of compiling the source the block comes
  from.

## Acceptance criteria

### Functional

- `./mvnw verify` writes the guide to `ecs-docs/target/guide` and fails on any problem the generator finds.
- Every feature of the [index](index.md) has its section in the guide.
- Each entry point listed under "Declaring systems is stated at every entry point" says there is no `@System`
  annotation, gives the reason, lists the three ways and links to the first section of `systems.md`.
- `components.md` steers towards accessors as stated above, with the numbers of the latest benchmark reports.
- The Javadoc listed in the scope links to the guide.

### Performance

None: the guide adds no runtime code.
