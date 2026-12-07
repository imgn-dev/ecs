# Serialization

## Snapshots

A snapshot is the world's entities and component values, written to a `DataOutput` and read back from a
`DataInput`. Saving a game, or sending a world over the network, is one call each way:

```java
static void save(World world, Path path) throws IOException {
    try (var out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(path)))) {
        world.writeSnapshot(out);
    }
}

static void load(World world, Path path) throws IOException {
    try (var in = new DataInputStream(new BufferedInputStream(Files.newInputStream(path)))) {
        world.readSnapshot(in);
    }
}
```

Both are calls between ticks: during a tick, from an observer or while a cursor is open, they throw
`IllegalStateException`. [`writeSnapshot`](api:be.imgn.ecs.World) allocates nothing once the world has written its
first snapshot, so a game can save as often as it likes.

`readSnapshot` *adds* the snapshot's entities to the world. Into an empty world, they keep the handles they had when
they were saved, and later `world.create()` calls return the handles they would have returned in the saved world:
handles a game kept outside the world, in a save file's metadata for instance, stay valid.

## Loading into another world

Into a world that already holds entities, every loaded entity gets a new handle, and every entity reference is
remapped. A reference is a `long` member marked [`@EntityRef`](api:be.imgn.ecs.EntityRef), on a field or on the
getter of an accessor pair:

```java
@Component
public interface Target {
    @EntityRef
    long entity();

    void entity(long entity);
}
```

After the load, `entity()` names the new handle of the entity it named when saved, or `0L` if that entity was not
in the snapshot. A `long` without `@EntityRef` is copied as it is: the engine cannot tell a handle from a score.
[Relationships](relationships.md#declaring-a-relationship) are references too: they are remapped, and keep the
order in which their sources are walked.

## What is written

A snapshot starts with a catalogue: for each serialized component, its binary name, the name and kind of each
serialized column, and the names of the constants of each enum it uses. Then come the entity records (generations,
free and retired indices) and every non-empty table, column by column, and the order of each relationship's sources.

A serialized component's members are primitives, `String`, enums and `@EntityRef long`. Anything else is left out in
one of two ways:

```java
@Component
public class Sprite {
    public String name = "";
    public transient @Nullable Texture texture;
}
```

```java
@Component(serialized = false)
public interface Selected {}
```

A `transient` field stays a column of the component, so systems use it as any other, but it is not written; after a
load it holds the component's default, what its constructor sets. A component marked `serialized = false` is not
written at all, which suits state that only makes sense in the running game: a selection, a hover, a reference to a
GPU resource. An accessor pair of another type has no `transient` to fall back on, so it does not compile:

```java invalid
@Component
public interface Skin {
    Texture texture();

    void texture(Texture texture);
}
```

```text
Skin.texture: accessor pair of type be.imgn.ecs.docs.examples.serialization.Texture cannot be serialized; make the component @Component(serialized = false), or keep the value in a transient field of a class component
```

The engine's own state is not written either: templates, provided values, which systems are active, interval
accumulators and change stamps.

## Restoring what is not saved

Loaded rows count as added for [change detection](change-detection.md#changed-and-added), so a system filtered on
`@Added` sees every loaded entity on its next run. That is the place to rebuild what a snapshot leaves out:

```java
@Frame
@Added(Sprite.class)
void load(Sprite sprite) {
    sprite.texture = cache.get(sprite.name);
}
```

The same system resolves the texture of a sprite added in play, so loading needs no code path of its own. A load
is also one round for [observers](observers.md#rounds-and-order): once it is applied, the `@OnCreate` and `@OnAdd`
observers run, before `readSnapshot` returns. An `@OnAdd` observer that initializes the component it observes
therefore overwrites the loaded values; have it test the component's own state first, for example by setting only
a member still at its default, so that a loaded entity keeps what it was saved with.

## Evolving components

A game's components change between versions, and its players' save files do not. A snapshot holds names, not
positions, so it loads into a world whose components changed:

- Components are matched by binary name. One the world does not know, or now marked `serialized = false`, is skipped.
- Columns are matched by name. A column the snapshot lacks takes the component's default; a column the component no
  longer has is skipped. Renaming a member is therefore removing one and adding another.
- A column whose type changed loads only through a widening primitive conversion, `int` to `long` or `float` to
  `double` for instance; any other change fails the load.
- Enum values are matched by constant name, so constants may be added and reordered. A snapshot using a constant
  that no longer exists fails the load.

## When a load fails

A malformed snapshot, or one this world cannot load, throws
[`SnapshotFormatException`](api:be.imgn.ecs.SnapshotFormatException), an `IOException`; a stream that fails or ends
early throws its own `IOException`. Every count and index read is checked before it is used, and the catalogue is
matched before the world changes, so either way the world is left as it was: no entity is added, and later handles
are those it would have given. Only tables the load created, and grown capacities, remain.

## Templates

A [template](templates.md#building-a-template) is written and read the same way, with `writeTemplate` and
`readTemplate`, under the same matching rules. A template is immutable, so it may be written at any time, during
a tick included. The references it holds are read back as written, so a template holding them is read back only
in the world that wrote it.
