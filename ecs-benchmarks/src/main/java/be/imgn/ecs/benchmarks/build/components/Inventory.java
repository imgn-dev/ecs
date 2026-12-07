package be.imgn.ecs.benchmarks.build.components;

import be.imgn.ecs.Component;
import java.util.List;

/// An inventory, in the accessor shape, of a parameterized member type; not serialized, since a list is no type
/// snapshots hold.
@Component(serialized = false)
public interface Inventory {
    /// Returns the items.
    ///
    /// @return the items
    List<Item> items();

    /// Sets the items.
    ///
    /// @param items the items
    void items(List<Item> items);
}
