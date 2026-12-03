package be.imgn.ecs.benchmarks.storeaccess;

import be.imgn.ecs.benchmarks.components.PositionFields;

/// `fieldBaseline`'s hand-written `@Read Store<PositionFields>`: the generated store's `read`, over hand-written
/// records.
final class FieldStore {
    private final Records records;
    private final int componentId;

    FieldStore(Records records, int componentId) {
        this.records = records;
        this.componentId = componentId;
    }

    /// Copies an entity's position into a value, through the value's fields.
    void read(long entity, PositionFields into) {
        var location = records.locate(entity);
        var table = records.table((int) (location >>> Integer.SIZE));
        var column = table.column(componentId);
        if (column < 0) {
            throw new IllegalArgumentException("Entity " + entity + " lacks PositionFields");
        }
        var row = (int) location;
        into.x = table.floats(column)[row];
        into.y = table.floats(column + 1)[row];
    }
}
