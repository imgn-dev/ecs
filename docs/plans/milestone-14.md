# Plan: Milestone 14

Implements [Milestone 14](../milestones/milestone-14.md) (the guide) on the Milestone 13 code. The milestone document
is the specification; this plan settles how, and the details the milestone leaves open. It was written while the
benchmark steps of Milestones 5 to 13 were still running: `performance.md` gets its final numbers in step 3.

## Order of work

Milestone 14 starts once Milestone 13 is complete on `ecs-design`, the removal of the legacy contribution path
included, so the guide documents the final API. Branches off `ecs-design`, each a worktree under
`.claude/worktrees/`, squashed and merged back in this order:

1. `m14-skeleton` (step 1): the module, the generator and its tests, the example harness, the theme, `pages.txt` with
   every page, `index.md` and the first section of `systems.md` written in full, every other page a stub holding its
   title only, and the Javadoc links in `ecs`. It passes `./mvnw clean verify` alone.
2. `m14-pages-a`, `m14-pages-b` and `m14-pages-c` (step 2), in parallel, each writing its batch of pages with their
   example sources and tests:
   - **a**: `components.md`, `systems.md` (after its first section), `world.md`, `structural-changes.md`,
     `aspects-and-queries.md`, `scheduling.md`;
   - **b**: `handles-and-activation.md`, `provided-values.md`, `change-detection.md`, `observers.md`,
     `relationships.md`, `templates.md`;
   - **c**: `parallelism.md`, `serialization.md`, `modularity.md`, `testing.md`, `performance.md`, `questions.md`.

   A batch links only to pages and headings of its own batch, to `index.md`, to `systems.md`'s first section, and to
   page titles (every page exists from step 1); links to another batch's headings are added in step 3. Each batch
   touches only its own pages, its own example packages and its own tests, so the three merge without conflicts; each
   passes `./mvnw clean verify` alone and after each merge.
3. Step 3, on `ecs-design` once the benchmark results of Milestones 5–13 are in: cross-batch links, `performance.md`
   and `components.md`'s numbers from the latest reports, the entry-point and coverage checks green, a reading pass.
4. Review by a separate agent, fixes, then step 5 (records).

### Plan check amendments

The [plan check](../reviews/milestone-14-plan-check.md) found one blocker, resolved here; these points override the
steps below:

- **Build overrides for `ecs-docs`** (the owner approved everything on 2026-12-07; recorded as an amendment to
  [build-overrides](../decisions/build-overrides.md)):
  - test compilation adds `-Xlint:-processing`, as `ecs-tests` does;
  - a Checkstyle suppressions file lets example components under `examples/*/` use public fields, matching the
    example layout.
- **Publishing guard:** `ecs-docs` joins `excludeArtifacts` in `ecs-parent`'s `central-publishing-maven-plugin`
  configuration, beside `ecs-tests` and `ecs-benchmarks`.
- **Dependencies:** `ecs` and `ecs-testing` are declared once, at runtime scope; the test classpath includes them.
- **Generator source:** it starts from json's or toml's copy, the newest, whose `ApiLinks` accepts the exact module
  name `be.imgn.ecs` as well as `be.imgn.ecs.*`. gaia's copy rejects `be.imgn.ecs` itself.
- **Entry points in step 1:** step 1 writes all five entry-point paragraphs in full: `index.md`'s quick start,
  `systems.md`'s first section, and the opening sections of `scheduling.md`, `handles-and-activation.md` and
  `questions.md`. The batches extend those pages without touching those paragraphs, and `EntryPointsTest` passes from
  step 1.
- **Publishing:** `scripts/docs-site.sh` is written, as gaia and inject have it, but not run. Publishing stays the
  owner's action.
- **`java` blocks** are searched only under the page's own `examples/<page>/` package, `resources/modules` and
  `resources/invalid/<page>`.
- **`java invalid` blocks** compile in memory with `-Xlint:all -Werror -Xlint:-processing` and both processors, as
  `ChildOfModulePathTest` does.
- **`EntryPointsTest`** checks that each section's text contains `@System` and `java.lang.System`, and that it links
  to `GroupingAnnotation`, `PhaseAnnotation` and `Standalone` through `api:` and to `systems.md#declaring-systems`.
- **`CoverageTest`** parses the two feature columns of `docs/milestones/index.md` instead of keeping a copied list.
- **Module examples:** the module-compile harness arrives in step 1, with `index.md`'s setup.
- **`xml` setup blocks** are asserted to name `be.imgn.ecs:ecs`, `ecs-processor` and `inject-processor`.

## Contract: pages and examples

- **Pages** are CommonMark with the tables extension, in `ecs-docs/src/main/markdown`, listed in `pages.txt` in
  navigation order (comment lines start with `#`), exactly the 19 pages of the milestone in its order.
- **Links**: `page.md`, `page.md#heading`, `#heading`, `api:be.imgn.ecs.World` (a class or annotation type; nested
  types with `$` or `.`; members not linkable, as in the sibling guides), or an `https://` URL. Anything else, an
  image, or raw HTML outside code fails the generator.
- **Heading identifiers** are GitHub's: lower-cased, punctuation other than `-` and `_` removed, spaces to `-`, a
  `-1`, `-2` suffix for duplicates within a page.
- **Example sources** live in `ecs-docs/src/test/java/be/imgn/ecs/docs/examples/<page>/`, one package per page
  (`page` with `-` removed: `structuralchanges`, `aspectsandqueries`, `handlesandactivation`, `providedvalues`,
  `changedetection`). They compile through `ecs-processor` and `inject-processor` under the parent's flags
  (`-Xlint:all -Werror`, Error Prone, NullAway, Checkstyle on test sources as for every module), and each package has
  a test `<Page>ExamplesTest` that runs what the page shows (builds the engine, ticks, asserts the outcome the text
  states).
- **`java` blocks**: every fenced block whose info string is `java` occurs verbatim in one file under
  `src/test/java` or `src/test/resources/modules`: the block's lines, with their common leading indentation
  removed, equal a run of consecutive lines of that file with the same common indentation removed. Blank lines count.
  The test reports every block not found, by page and line. No markers are needed in the sources, so they stay plain
  Java.
- **`java invalid` blocks**: the source is a complete compilation unit under
  `src/test/resources/invalid/<page>/<Name>.java` (resources, so the build never compiles it), and the block occurs
  verbatim in it, by the same rule. The block is followed directly by a `text` block holding one diagnostic message,
  without file or line. A test compiles each such file in memory through both processors against the test class
  path, with the parent's flags, and asserts that compilation fails and that one error's message equals the `text`
  block (after trimming). Every file under `invalid/` is used by exactly one block.
- **Other fences**: `xml` (the setup), `text` (messages), `shell`; no other info string, checked by the generator.
- **Entry points**: the five places the milestone lists each contain the sentence that there is no `@System`
  annotation, the reason (`java.lang.System`), the three ways (group annotation, phase annotation, `@Standalone`) and
  a link to `systems.md#declaring-systems`; a test checks each.
- **Coverage**: a test holds the list of features of the [milestone index](../milestones/index.md) (one entry per
  "Required features delivered" and "Also delivers" item), each mapped to a `page.md#heading`, and checks every
  heading exists.

## Step 1: skeleton (`m14-skeleton`)

### Module

`ecs-docs` joins the reactor after `ecs-tests`. Its POM:

- **Parent:** `ecs-parent`; packaging `jar`; no `module-info`.
- **Properties:** `maven.install.skip`, `maven.deploy.skip` and `gpg.skip` set to `true` (never installed or
  deployed), and `commonmark.version` set to the latest release, checked with
  `./mvnw versions:display-property-updates` (the sibling guides use 0.33.0).
- **Dependencies:**
  - compile: `org.commonmark:commonmark`, `org.commonmark:commonmark-ext-gfm-tables`, `org.jspecify:jspecify`;
  - runtime: `ecs`, `ecs-testing`, so `api:` links load their classes;
  - test: `ecs`, `ecs-testing`, `be.imgn.inject:inject`, `gaia-processing-testing` (in-memory compilation for the
    invalid blocks), `ecs-processor` and `inject-processor` (the in-memory compilations run them),
    `junit-jupiter`, `assertj-core`.
  - Every used artifact is declared, so `dependency:analyze` passes without ignores.
- **Compiler:** `ecs-processor` and `inject-processor` appended to `annotationProcessorPaths`, as in `ecs-tests`, and
  `ecs-processor` declared as a test dependency for the reactor order, as `ecs` does
  ([processor-on-ecs](../decisions/processor-on-ecs.md)).
- **Generation:** `exec-maven-plugin` (version from the parent), goal `java` at `package`, `skip` false,
  `classpathScope` `test`, main class `be.imgn.ecs.docs.SiteGenerator`, arguments `src/main/markdown`,
  `src/main/theme`, `target/guide`. The generator runs after the tests, so `verify` both checks the examples and
  writes the guide.

### Generator (`be.imgn.ecs.docs`)

`SiteGenerator`, `Page`, `ApiLinks`, as in the sibling guides (gaia's copy, the newest of the four, is the starting
point; ecs needs nothing they lack except the info-string check). It:

- reads `pages.txt`, renders each page with the template (`{{title}}`, `{{navigation}}`, `{{content}}`), copies the
  theme's `style.css`;
- collects every problem (missing or duplicate page in `pages.txt`, a Markdown file not listed, a page without a
  level-1 title or with two, a broken page, heading or `api:` link, an image, raw HTML outside code, an unknown fence
  info string) and fails once with all of them;
- renders `java invalid` as a Java block with the class `invalid`, which the theme marks.

The API documentation lives at `https://imgn.dev/ecs/api/latest/`; `api:` links point there, as the siblings do.
Publishing the guide to GitHub Pages (the `gh-pages` branch, a `docs-site.sh` script like the siblings') belongs with
the first release and is not part of this milestone.

### Tests (step 1)

- `SiteGeneratorTest`: every link kind, every error the milestone lists, navigation order, heading identifiers,
  the info-string check; on temporary directories, as the siblings test theirs.
- `ExampleBlocksTest`: the verbatim rule for `java` blocks over every page.
- `InvalidBlocksTest`: the `java invalid` rule; every file under `invalid/` used once.
- `EntryPointsTest`: the five entry points.
- `CoverageTest`: the feature list. In step 1 it lists every feature with its target heading and is disabled for
  headings not written yet; step 3 removes the exclusions.
- The `index` examples (quick start: a component, a system, an injector, a ticked group) and `systems`' first section
  (one example of each way to declare a system), with their tests.

### Javadoc links (`ecs`)

The package documentation of `be.imgn.ecs`, `@GroupingAnnotation`, `@PhaseAnnotation` and `@Standalone` each link to
`https://imgn.dev/ecs/systems.html#declaring-systems` in the paragraph that already says there is no `@System`.

## Step 2: pages (`m14-pages-a`, `-b`, `-c`)

Each page follows the milestone's topic list and its "What the pages document" subsection. Each page:

- opens with what the feature is for, then the declarations, then the rules a user trips on (compile errors as
  `java invalid` blocks with their messages, runtime exceptions named with their type);
- shows only code from its example package, compiled and run by its test;
- links to the Javadoc (`api:`) for the reference instead of repeating it;
- states what the feature costs when the milestone asks (zero allocation, the ratios), linking to `performance.md`.

Batch-specific points:

- **a**: `components.md` leads with accessor components, presents fields as fully supported, and gives each shape's
  measured cost from the latest reports (Milestone 1's spike and `IterationBenchmark` until step 3 refreshes them).
  `scheduling.md` carries the entry-point paragraph.
- **b**: `handles-and-activation.md` carries the entry-point paragraph where `@Standalone` is introduced.
- **c**: `questions.md` opens with "Where is `@System`?"; `modularity.md` covers the module path, the
  `requires transitive be.imgn.ecs` rule, filters, required groups, the layout check and several engines;
  `testing.md` uses `ecs-testing`; `performance.md` explains why accessors are faster, with the numbers of
  `docs/benchmarks/` and links to the reports on GitHub, and what keeps the hot path allocation-free.

## Step 3: final pass (`ecs-design`)

- Cross-batch links where a page mentions another batch's feature.
- `performance.md` and `components.md` numbers from the reports of every milestone, Milestones 5–13 included.
- `CoverageTest` with no exclusion; every feature of the milestone index has its heading.
- A reading pass for consistency of terms with the Javadoc and the vision.

## Step 4: review and fixes

A separate agent reviews the module, the pages and the examples against the milestone; fixes as before.

## Step 5: records

- `DECISIONS.md` line and decision record `guide.md`: own generator (gaia has none to share, candidate to move there),
  examples checked verbatim without markers, invalid examples as resources.
- The milestone's "As built" subsection; `docs/PROGRESS.md`.

## Decisions taken by this plan

1. **Own generator**, from gaia's copy: gaia ships no shared one. Moving the generator into gaia would serve five
   guides; that is a gaia candidate, recorded, not done here.
2. **Verbatim without markers**: the pages hold the code, a test finds each block in the test sources. Sources stay
   plain Java, and a page can show any run of lines.
3. **Invalid examples are resources**, complete compilation units compiled in memory by a test, so the build never
   sees code meant to fail, and the message checked is the processor's own.
4. **One example package per page** with one test, so a batch never edits another's sources.
5. **Every page exists from step 1** (stubs), so `pages.txt` and page links never conflict between batches.
6. **Publishing is out of scope** until the first release: the module only writes `target/guide`.
7. **Module examples are resources too.** `modularity.md`'s `module-info.java` cannot sit in the test sources without
   making them a module, so it lives in `src/test/resources/modules/<name>/`, the verbatim check searches there too,
   and `ModularityExamplesTest` compiles that module in memory on the module path through both processors, as
   `ecs-tests`' `ChildOfModulePathTest` does, and runs it in a `ModuleLayer`.

## Exit

- `./mvnw clean verify` passes and writes `ecs-docs/target/guide`; `ecs-docs` is not installed.
- Every test of the milestone passes: generator, verbatim blocks, invalid blocks, entry points, coverage, examples.
- The Javadoc links are in place.
- `performance.md` and `components.md` quote the latest numbers.
- An implementation review by a separate agent, its blockers and majors fixed.

## Skeleton notes for the batches

What step 1 built, binding on the page batches:

- **Example sources:** `ecs-docs/src/test/java/be/imgn/ecs/docs/examples/<package>/`, the page's name without `.md`
  and hyphens (`index`, `systems`, `structuralchanges`, …), with one `<Page>ExamplesTest`. Every host compiled in
  `ecs-docs` joins every engine its tests build, so each page declares its own components and observes only them.
  Comments in example code stand on their own line (Checkstyle's `TrailingComment`).
- **Module examples:** `src/test/resources/modules/<package>/<module>/`, a `module-info.java` and its sources,
  compiled on the module path through both processors by `Compilations.module(package, module, edit)`; `java`
  blocks of the page may come from them. Under `-Xlint:all`, a public host in an exported package declares its
  constructor, and the module requires `be.imgn.ecs` transitively.
- **Invalid examples:** `src/test/resources/invalid/<package>/<Name>.java`, one per `java invalid` block, the block
  followed by a `text` block holding the exact message; `InvalidBlocksTest` compiles each through
  `Compilations.onClassPath` and fails on an unused file.
- **Pages being written** hold the paragraph `This page is being written.`; a batch removes it from each page it
  finishes. `CoverageTest` checks the headings of every page without it; step 3 asserts no page has it.
- **Coverage maps:** `src/test/resources/coverage/<page>.txt`, one `feature => heading-identifier` line per feature
  of the milestone index; step 1 proposed every heading, and a batch edits only its own pages' maps, renaming
  headings as it writes them. Every feature of Milestones 1–13 is mapped exactly once.
- **Entry points** written in step 1, kept as they are: `index.md#quick-start`, `systems.md#declaring-systems`,
  `scheduling.md#groups-and-phases`, `handles-and-activation.md#standalone-systems`, `questions.md#where-is-system`.
- **Fences:** `java`, `java invalid`, `xml`, `text`, `shell`; anything else, and indented code, fails the generator.
