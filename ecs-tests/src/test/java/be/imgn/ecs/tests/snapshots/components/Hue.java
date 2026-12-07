package be.imgn.ecs.tests.snapshots.components;

import be.imgn.ecs.Component;
import be.imgn.ecs.EntityRef;
import org.jspecify.annotations.Nullable;

/// An accessor component: its pairs are serialized, each named after its accessors.
@Component
public interface Hue {
    /// Returns the red channel.
    ///
    /// @return the red channel
    float red();

    /// Sets the red channel.
    ///
    /// @param red the red channel
    void red(float red);

    /// Returns the mood.
    ///
    /// @return the mood
    @Nullable
    Mood mood();

    /// Sets the mood.
    ///
    /// @param mood the mood
    void mood(@Nullable Mood mood);

    /// Returns the name.
    ///
    /// @return the name
    @Nullable
    String name();

    /// Sets the name.
    ///
    /// @param name the name
    void name(@Nullable String name);

    /// Returns the owner.
    ///
    /// @return the owner's handle
    @EntityRef
    long owner();

    /// Sets the owner.
    ///
    /// @param owner the owner's handle
    void owner(long owner);
}
