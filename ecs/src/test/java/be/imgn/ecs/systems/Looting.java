package be.imgn.ecs.systems;

import be.imgn.ecs.components.Inventory;
import be.imgn.ecs.components.Item;
import java.util.ArrayList;
import java.util.List;

/// A host reading a field of a parameterized type.
public final class Looting {
    private final List<List<Item>> seen = new ArrayList<>();

    void look(Inventory inventory) {
        seen.add(inventory.items());
    }

    public List<List<Item>> seen() {
        return seen;
    }
}
