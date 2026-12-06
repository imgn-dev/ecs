package be.imgn.ecs.components;

import static java.util.Objects.requireNonNull;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Cursor;
import be.imgn.ecs.Store;
import be.imgn.ecs.spi.Columns;
import be.imgn.ecs.spi.Cursors;
import be.imgn.ecs.spi.StoreSupport;
import org.jspecify.annotations.Nullable;

/// `Frozen`'s store, hand-written in the generated shape of a tag: `read` and `write` stop after the column check,
/// adds only record.
public final class FrozenStore extends Store<Frozen> {
    private @Nullable Columns cursorColumns;

    public FrozenStore(StoreSupport support, int componentId, boolean readOnly, @Nullable Commands owner) {
        super(support, componentId, readOnly, owner);
    }

    @Override
    public void read(long entity, Frozen into) {
        requireNonNull(into, "into");
        checkAccess();
        long location = support().locate(entity);
        var table = support().table((int) (location >>> 32));
        if (table.column(componentId()) < 0) {
            throw support().missing(entity, componentId());
        }
    }

    @Override
    public void read(Cursor cursor, Frozen into) {
        requireNonNull(into, "into");
        checkAccess();
        var columns = Cursors.columns(cursor);
        if (columns != cursorColumns) {
            if (Cursors.table(cursor).column(componentId()) < 0) {
                throw support().missing(cursor.entity(), componentId());
            }
            cursorColumns = columns;
        }
    }

    @Override
    public void write(long entity, Frozen from) {
        requireNonNull(from, "from");
        checkWritable();
        checkOwnerRunning();
        checkAccess();
        long location = support().locate(entity);
        var table = support().table((int) (location >>> 32));
        if (table.column(componentId()) < 0) {
            throw support().missing(entity, componentId());
        }
    }

    @Override
    public boolean has(long entity) {
        checkAccess();
        return support().has(entity, componentId());
    }

    @Override
    public void add(Commands commands, long entity, Frozen value) {
        requireNonNull(commands, "commands");
        requireNonNull(value, "value");
        checkWritable();
        checkAccess();
        support().record(commands, entity, componentId());
    }

    @Override
    public void add(Commands commands, long entity) {
        requireNonNull(commands, "commands");
        checkWritable();
        checkAccess();
        support().record(commands, entity, componentId());
    }

    @Override
    public void add(long entity, Frozen value) {
        requireNonNull(value, "value");
        checkWritable();
        checkStructural();
        support().addValue(entity, componentId(), value);
    }

    @Override
    public void add(long entity) {
        checkWritable();
        checkStructural();
        support().addDefault(entity, componentId());
    }

    @Override
    public void remove(Commands commands, long entity) {
        requireNonNull(commands, "commands");
        checkWritable();
        checkAccess();
        support().recordRemove(commands, entity, componentId());
    }

    @Override
    public void remove(long entity) {
        checkWritable();
        checkStructural();
        support().remove(entity, componentId());
    }
}
