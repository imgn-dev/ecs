package be.imgn.ecs.components;

import static java.util.Objects.requireNonNull;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Store;
import be.imgn.ecs.spi.StoreSupport;
import org.jspecify.annotations.Nullable;

/// `Velocity`'s store, hand-written in the generated shape.
public final class VelocityStore extends Store<Velocity> {
    public VelocityStore(StoreSupport support, int componentId, boolean readOnly, @Nullable Commands owner) {
        super(support, componentId, readOnly, owner);
    }

    @Override
    public void read(long entity, Velocity into) {
        requireNonNull(into, "into");
        checkAccess();
        long location = support().locate(entity);
        var table = support().table((int) (location >>> 32));
        int column = table.column(componentId());
        if (column < 0) {
            throw support().missing(entity, componentId());
        }
        VelocityImpl.$copyOut(table, column, (int) location, into);
    }

    @Override
    public void write(long entity, Velocity from) {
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
        VelocityImpl.$copyIn(from, table, column, (int) location);
    }

    @Override
    public boolean has(long entity) {
        checkAccess();
        return support().has(entity, componentId());
    }

    @Override
    public void add(Commands commands, long entity, Velocity value) {
        requireNonNull(commands, "commands");
        requireNonNull(value, "value");
        checkWritable();
        checkAccess();
        int slot = support().record(commands, entity, componentId());
        var copied = false;
        try {
            VelocityImpl.$copyIn(value, support().buffer(commands, componentId()), 0, slot);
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
        int slot = support().record(commands, entity, componentId());
        VelocityImpl.$copyIn(
                (VelocityImpl) support().defaults(componentId()), support().buffer(commands, componentId()), 0, slot);
    }

    @Override
    public void add(long entity, Velocity value) {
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
