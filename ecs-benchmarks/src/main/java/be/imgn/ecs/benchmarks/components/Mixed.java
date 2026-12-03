package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// One member of each primitive type, an enum and a `String`, in the accessor shape.
@Component
public interface Mixed {
    /// Returns the flag.
    ///
    /// @return the flag
    boolean active();

    /// Sets the flag.
    ///
    /// @param active the flag
    void active(boolean active);

    /// Returns the counter.
    ///
    /// @return the counter
    int count();

    /// Sets the counter.
    ///
    /// @param count the counter
    void count(int count);

    /// Returns the energy.
    ///
    /// @return the energy
    double energy();

    /// Sets the energy.
    ///
    /// @param energy the energy
    void energy(double energy);

    /// Returns the glyph.
    ///
    /// @return the glyph
    char glyph();

    /// Sets the glyph.
    ///
    /// @param glyph the glyph
    void glyph(char glyph);

    /// Returns the kind.
    ///
    /// @return the kind
    Kind kind();

    /// Sets the kind.
    ///
    /// @param kind the kind
    void kind(Kind kind);

    /// Returns the level.
    ///
    /// @return the level
    byte level();

    /// Sets the level.
    ///
    /// @param level the level
    void level(byte level);

    /// Returns the name.
    ///
    /// @return the name
    String name();

    /// Sets the name.
    ///
    /// @param name the name
    void name(String name);

    /// Returns the rank.
    ///
    /// @return the rank
    short rank();

    /// Sets the rank.
    ///
    /// @param rank the rank
    void rank(short rank);

    /// Returns the speed.
    ///
    /// @return the speed
    float speed();

    /// Sets the speed.
    ///
    /// @param speed the speed
    void speed(float speed);

    /// Returns the tick count.
    ///
    /// @return the tick count
    long ticks();

    /// Sets the tick count.
    ///
    /// @param ticks the tick count
    void ticks(long ticks);
}
