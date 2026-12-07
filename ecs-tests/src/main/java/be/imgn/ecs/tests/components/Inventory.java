package be.imgn.ecs.tests.components;

import be.imgn.ecs.Component;
import java.util.List;
import org.jspecify.annotations.Nullable;

/// The items an entity carries: an accessor pair of a parameterized type, whose typed column view needs the
/// generated, suppressed helper. Not serialized: a list is no type snapshots hold.
@Component(serialized = false)
public interface Inventory {

    /// Returns the items.
    ///
    /// @return the items, `null` for none
    @Nullable
    List<Item> items();

    /// Sets the items.
    ///
    /// @param items the items, `null` for none
    void items(@Nullable List<Item> items);
}
