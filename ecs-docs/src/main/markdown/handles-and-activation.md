# Handles and activation

## Standalone systems

A standalone system belongs to no group: it runs only when its handle is ticked, from
[`Engine.system`](api:be.imgn.ecs.Engine).

There is no `@System` annotation: the name would shadow `java.lang.System` in every class that imports it. A system
is a method annotated in one of three ways: with a group annotation, an annotation type marked
[`@GroupingAnnotation`](api:be.imgn.ecs.GroupingAnnotation) such as the shipped `@Update`; with a phase annotation,
an annotation type marked [`@PhaseAnnotation`](api:be.imgn.ecs.PhaseAnnotation) such as the shipped `@PreUpdate`; or
with [`@Standalone`](api:be.imgn.ecs.Standalone), for a system outside every group.
[Declaring systems](systems.md#declaring-systems) shows each way.

This page is being written.
