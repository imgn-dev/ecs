package be.imgn.ecs.tests.changes;

import java.util.ArrayList;
import java.util.List;

/// The entities a system saw, in the order it saw them, until the test takes them.
public final class Seen {

    private final List<Long> entities = new ArrayList<>();

    /// Creates an empty record.
    public Seen() {}

    /// Records an entity the system saw.
    ///
    /// @param entity the entity
    public void add(long entity) {
        entities.add(entity);
    }

    /// Returns the entities seen since the last call, and forgets them.
    ///
    /// @return the entities, in the order they were seen
    public List<Long> take() {
        var taken = List.copyOf(entities);
        entities.clear();
        return taken;
    }
}
