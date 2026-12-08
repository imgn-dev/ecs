# Changelog

One section per release, newest first. Within a section, entries are listed in
the order the changes landed, each referencing its commits.

## Unreleased

- **First release: `ecs`, `ecs-processor` and `ecs-testing`.** Components as
  accessor interfaces or field classes, stored column by column in one table
  per set of components; systems as plain methods, turned into loops by the
  annotation processor and wired by inject; groups, phases and a defined order;
  commands and flush points; aspects, optional components and queries;
  change detection; observers; provided values; relationships; templates;
  snapshots; parallel ticks on worker threads; several engines and modules
  composed by filters and conditions; `TestEngine` for tests. Ticking a warmed
  up group allocates nothing. The guide and the API documentation are at
  https://imgn.dev/ecs/.
  ([2302ae9](https://github.com/imgn-dev/ecs/commit/2302ae9))
