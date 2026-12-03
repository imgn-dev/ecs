package be.imgn.ecs.components;

import be.imgn.ecs.Component;
import java.util.List;

/// A field component whose private field has a parameterized type.
@Component
public class Inventory {
    private List<Item> items = List.of();

    public List<Item> items() {
        return items;
    }

    public void replace(List<Item> items) {
        this.items = items;
    }
}
