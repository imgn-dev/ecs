package be.imgn.ecs.tests.components;

import org.jspecify.annotations.Nullable;

/// A generic superclass that is not a component: its fields are stored by the components extending it.
///
/// @param <K> the type of the body's kind
public abstract class Body<K> {

    /// The armor, package-private: generated code in this package reaches it directly.
    int armor;

    // Private and typed by a type variable: reached through a VarHandle of the erased type.
    private @Nullable K kind;

    /// Creates a body.
    protected Body() {}

    /// Returns the armor.
    ///
    /// @return the armor
    public int armor() {
        return armor;
    }

    /// Sets the armor.
    ///
    /// @param armor the armor
    public void armor(int armor) {
        this.armor = armor;
    }

    /// Returns the kind.
    ///
    /// @return the kind, `null` when unset
    public @Nullable K kind() {
        return kind;
    }

    /// Sets the kind.
    ///
    /// @param kind the kind
    public void kind(K kind) {
        this.kind = kind;
    }
}
