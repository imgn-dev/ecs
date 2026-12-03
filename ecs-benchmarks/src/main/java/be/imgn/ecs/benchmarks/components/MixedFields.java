package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// One member of each primitive type, an enum and a `String`, in the field shape.
@Component
public class MixedFields {
    /// The flag.
    public boolean active;

    /// The counter.
    public int count;

    /// The energy.
    public double energy;

    /// The glyph.
    public char glyph;

    /// The kind.
    public Kind kind = Kind.SMALL;

    /// The level.
    public byte level;

    /// The name.
    public String name = "";

    /// The rank.
    public short rank;

    /// The speed.
    public float speed;

    /// The tick count.
    public long ticks;
}
