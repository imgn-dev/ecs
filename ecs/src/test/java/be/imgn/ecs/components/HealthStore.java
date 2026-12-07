package be.imgn.ecs.components;

import static java.util.Objects.requireNonNull;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Cursor;
import be.imgn.ecs.Store;
import be.imgn.ecs.spi.Columns;
import be.imgn.ecs.spi.Cursors;
import be.imgn.ecs.spi.StoreSupport;
import org.jspecify.annotations.Nullable;

/// `Health`'s store, hand-written in the generated shape.
public final class HealthStore extends Store<Health> {
    private int stamp;
    private @Nullable Columns cursorColumns;
    private final HealthImpl cursorView = new HealthImpl();

    public HealthStore(StoreSupport support, int componentId, boolean readOnly, @Nullable Commands owner) {
        super(support, componentId, readOnly, owner);
    }

    @Override
    public void read(long entity, Health into) {
        requireNonNull(into, "into");
        checkAccess();
        long location = support().locate(entity);
        var table = support().table((int) (location >>> 32));
        int column = table.column(componentId());
        if (column < 0) {
            throw support().missing(entity, componentId());
        }
        HealthImpl.$copyOut(table, column, (int) location, into);
    }

    @Override
    public void read(Cursor cursor, Health into) {
        requireNonNull(into, "into");
        checkAccess();
        var columns = Cursors.columns(cursor);
        if (columns != cursorColumns) {
            attachCursor(cursor, columns);
        }
        cursorView.$row(Cursors.row(cursor));
        cursorView.$copyTo(into);
    }

    private void attachCursor(Cursor cursor, Columns columns) {
        int column = Cursors.table(cursor).column(componentId());
        if (column < 0) {
            throw support().missing(cursor.entity(), componentId());
        }
        cursorView.$attach(columns, column);
        cursorColumns = columns;
    }

    @Override
    public void write(long entity, Health from) {
        requireNonNull(from, "from");
        checkWritable();
        checkOwnerRunning();
        checkAccess();
        long location = support().locate(entity);
        var table = support().table((int) (location >>> 32));
        int column = table.column(componentId());
        if (column < 0) {
            throw support().missing(entity, componentId());
        }
        int row = (int) location;
        int[] changed = table.changedStamps(componentId());
        if (changed == null) {
            HealthImpl.$copyIn(from, table, column, row);
        } else if (HealthImpl.$copyInChanged(from, table, column, row)) {
            int stamp = owned() ? this.stamp : support().counter();
            changed[row] = stamp;
            table.raiseLatestStamp(componentId(), stamp);
        }
    }

    public void stamp(int start) {
        stamp = start;
    }

    @Override
    public boolean has(long entity) {
        checkAccess();
        return support().has(entity, componentId());
    }

    @Override
    public void add(Commands commands, long entity, Health value) {
        requireNonNull(commands, "commands");
        requireNonNull(value, "value");
        checkWritable();
        checkAccess();
        var buffer = support().record(commands, entity, componentId());
        var copied = false;
        try {
            HealthImpl.$copyIn(value, buffer, 0, buffer.size() - 1);
            copied = true;
        } finally {
            if (!copied) {
                support().unrecord(commands);
            }
        }
    }

    @Override
    public void add(Commands commands, long entity) {
        requireNonNull(commands, "commands");
        checkWritable();
        checkAccess();
        var buffer = support().record(commands, entity, componentId());
        HealthImpl.$copyIn((HealthImpl) support().defaults(componentId()), buffer, 0, buffer.size() - 1);
    }

    @Override
    public void add(long entity, Health value) {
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
