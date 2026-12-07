# The guide: generator and checked examples

Milestone 14 ([plan](../plans/milestone-14.md), decisions 1 to 7 and the plan check amendments).

## Context

The user guide, module `ecs-docs`, renders Markdown pages to HTML for `https://imgn.dev/ecs/`, as the guides of gaia,
inject, json and toml do. Its examples must stay true as the library changes: a guide whose code no longer compiles,
or whose messages no longer match the processor, misleads more than no guide.

## Alternatives considered

- **A shared generator in gaia**: none exists; gaia, inject, json and toml each hold their own copy.
- **Starting from gaia's copy**: its `ApiLinks` accepts only modules whose name starts with `be.imgn.ecs.`, so it
  rejects `be.imgn.ecs` itself.
- **Examples marked in the test sources** (region comments copied into the pages by the generator): the sources then
  carry markers, and a page can only show a marked region.
- **Invalid examples in the test sources**, excluded from compilation: the build would hold code meant to fail.

## Decision

- **Own generator**, started from json's copy, whose `ApiLinks` accepts the exact module name. It also rejects any
  fence other than `java`, `java invalid`, `xml`, `text` and `shell`, indented code, a second level-1 heading,
  `http://` links and empty links; every problem is reported at once and fails the build.
- **Examples verbatim, without markers**: a test finds every `java` block's lines, indentation normalized, in the
  page's own example package (`src/test/java/.../examples/<page>/`) or its module examples, and each page's
  `<Page>ExamplesTest` runs what the page states.
- **Invalid examples are resources**, one complete compilation unit per `java invalid` block, compiled in memory
  through both processors with `-Xlint:all -Werror -Xlint:-processing`; the `text` block after it must be one of the
  processor's error messages, exactly.
- **Module examples are resources too**, compiled on the module path and run in a `ModuleLayer`.
- **Entry points, coverage and placeholders are tested**: the five sections stating there is no `@System`; every
  feature of the milestone index mapped to a heading that exists; no page holding the "being written" paragraph or a
  "Pending:" paragraph.
- **Publishing** goes through `scripts/docs-site.sh`, written as gaia's and inject's are, and run by the owner.

## Reasons

A page and its test cannot drift apart: changing an example's source without the page, or the page without the
source, fails the build, and so does a processor message that changed. Keeping examples as plain Java keeps them
readable and lets a page quote any run of lines.

## Consequences

- Every library change that alters an example's behavior or a processor message fails `ecs-docs`' tests until the
  guide follows.
- The generator is the fifth copy across the imgn guides; moving it into gaia is a candidate, not done.
- Numbers in `performance.md` and `components.md` are quoted from the benchmark reports by hand, naming the report;
  they are refreshed when a later milestone measures again.
