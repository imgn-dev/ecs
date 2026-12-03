package be.imgn.ecs.systems;

import be.imgn.ecs.components.Health;
import java.util.ArrayList;
import java.util.List;

/// A host with a field system: writes the public field, reads the private ones through a concrete method.
public final class Healing {
    private final List<String> seen = new ArrayList<>();

    void heal(Health health, long entity) {
        health.points += 1;
        seen.add(entity + "=" + health.describe());
    }

    public List<String> seen() {
        return seen;
    }
}
