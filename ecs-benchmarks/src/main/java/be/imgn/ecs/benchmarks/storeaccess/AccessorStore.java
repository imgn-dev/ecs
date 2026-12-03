package be.imgn.ecs.benchmarks.storeaccess;

import be.imgn.ecs.benchmarks.components.Position;

/// `accessorBaseline`'s hand-written `@Read Store<Position>`: the generated store's `read`, over hand-written
/// records.
final class AccessorStore {
    private final Records records;
    private final int componentId;

    AccessorStore(Records records, int componentId) {
        this.records = records;
        this.componentId = componentId;
    }

    /// Copies an entity's position into a value, through the value's accessors.
    void read(long entity, Position into) {
        var location = records.locate(entity);
        var table = records.table((int) (location >>> Integer.SIZE));
        var column = table.column(componentId);
        if (column < 0) {
            throw new IllegalArgumentException("Entity " + entity + " lacks Position");
        }
        var row = (int) location;
        into.x(table.floats(column)[row]);
        into.y(table.floats(column + 1)[row]);
    }
}
