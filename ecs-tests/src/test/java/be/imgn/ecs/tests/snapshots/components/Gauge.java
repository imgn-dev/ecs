package be.imgn.ecs.tests.snapshots.components;

import be.imgn.ecs.Component;
import be.imgn.ecs.EntityRef;
import org.jspecify.annotations.Nullable;

/// A field class with one field of every column kind, an entity reference, and a `transient` field.
@Component
public class Gauge {
    /// A boolean.
    public boolean flag;
    /// A byte.
    public byte tiny;
    /// A short.
    public short small;
    /// A char.
    public char letter;
    /// An int.
    public int count;
    /// A long.
    public long big;
    /// A float.
    public float ratio;
    /// A double.
    public double precise;
    /// A string, `null` included.
    public @Nullable String label;
    /// An enum, `null` included.
    public @Nullable Mood mood;
    /// Another entity, remapped by a load into a non-empty world.
    @EntityRef
    public long friend;
    /// Left out of snapshots: a loaded row holds the initializer's value.
    public transient int scratch = 3;
}
