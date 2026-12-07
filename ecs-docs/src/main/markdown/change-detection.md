# Change detection

Most systems work on every entity of their aspect on every tick. Some only need the entities that changed: a health
bar redrawn when health changes, a spatial grid updated when a body appears, a network sync sending what moved.
Change detection runs such a system only for those entities, without the system keeping a copy of the previous
values to compare against.

## Changed and added

[`@Changed`](api:be.imgn.ecs.Changed) runs a system only for the entities whose listed components changed since the
system last started; [`@Added`](api:be.imgn.ecs.Added) only for those that gained them:

```java
@Display
@Changed(Health.class)
void refresh(@Read Health health, HealthBar bar) {
    bar.width(health.points() * 0.5f);
    refreshed++;
}
```

```java
@Display
@Added(Enemy.class)
void announce(@EntityId long entity) {
    latest = entity;
    announced++;
}
```

A component changes when a system or an observer writes it back with other bits, a store writes it with other bits,
or it is added. Writing the same value is no change; neither is reading. An addition is the entity gaining a
component it did not hold: adding it again overwrites it, which is a change, and removing it then adding it back is
an addition. Tags have no value to change, so they go in `@Added` only.

Within one annotation, an entity passes when any listed component changed, as with `@WithAny`; `@Changed` and
`@Added` on one system both apply. The listed components are required, as if listed in `@With`, so `announce` runs
for enemies only.

## The window of a run

A run sees the changes made after its system's previous start and before its current one. So a system never sees its
own writes, and sees each change exactly once, however often it ticks: a system ticked every second frame, an
interval system, or one inactive for a while sees everything that changed since it last ran. A system that never ran
sees every existing entity: `refresh` first draws every bar.

Changes made between ticks, through `World` and `world.store`, are seen on the next run. A system ordered after the
writer sees a write in the same tick; one ordered before it, in the next tick.

## Filtered queries

On a [`Query`](api:be.imgn.ecs.Query) parameter, the same annotations filter the query for the system's window: its
cursors, `count()` and `contains()` agree on the entities that changed:

```java
@Display
void count(@Changed(Health.class) Query changed) {
    wounded = changed.count();
}
```

[`world.query`](aspects-and-queries.md#queries) takes them too, as
`Aspect.with(Health.class).changed(Health.class)`: its window runs from one pass, the opening of its first cursor
while none is open, to the next.

## How changes are tracked

Every change carries a stamp from a counter the engine advances as systems start and flushes apply. A component that
a `@Changed` or `@Added` filter names anywhere in the engine is tracked, and so is one a later `world.query` with a
change filter names, from the moment that query is built: each table holding it keeps one stamp per row for changes
and one for additions, and a latest stamp for the whole table. A filtered system skips a table whose latest stamp is
older than its window in one comparison, then tests each row's stamp. Every system that writes a tracked component,
filtered or not, compares it with the values it read, member by member, and stamps it only when its bits differ.

A component no filter names is not tracked: its tables have no stamp column, its write-backs store without
comparing, and change detection costs it nothing. Provided values are never tracked.

The counter is an `int`. So that wrapping around never misorders two stamps, the engine periodically raises every
stamp older than about half a billion advances to a common floor, at the start of a tick. A system idle longer than
that may see some old changes once more; it never misses one.
