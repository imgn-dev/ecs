package be.imgn.ecs.tests.components;

import be.imgn.ecs.Component;

/// A creature: a mixed abstract class with fields (its own and its non-component superclass's) and an accessor
/// pair, whose package-private constructor sets a default through the pair's setter.
@Component
public abstract class Mob extends Body<Layer> {

    /// The speed a new value starts with.
    public static final float START_SPEED = 1.5f;

    /// The armor a new value starts with.
    public static final int START_ARMOR = 2;

    /// The mob's name.
    public String name = "mob";

    // Private: generated code reaches it through a VarHandle.
    private int level = 1;

    // The setter works here because the generated subclass assigns its columns before calling this constructor.
    Mob() {
        speed(START_SPEED);
        armor(START_ARMOR);
    }

    /// Returns the speed.
    ///
    /// @return the speed
    public abstract float speed();

    /// Sets the speed.
    ///
    /// @param speed the speed
    public abstract void speed(float speed);

    /// Returns the level.
    ///
    /// @return the level
    public int level() {
        return level;
    }

    /// Gains a level, which makes the mob faster: reads and writes a field and the accessor pair.
    public void levelUp() {
        level++;
        speed(speed() + level);
    }
}
