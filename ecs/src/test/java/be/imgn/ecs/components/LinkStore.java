package be.imgn.ecs.components;

import static java.util.Objects.requireNonNull;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Cursor;
import be.imgn.ecs.RelationStore;
import be.imgn.ecs.spi.StoreSupport;
import org.jspecify.annotations.Nullable;

/// The store of a test relationship, hand-written in the generated shape for the calls the tests make.
public final class LinkStore<L extends Link> extends RelationStore<L> {

    private final LinkDescriptor<L> descriptor;

    public LinkStore(
            StoreSupport support,
            int componentId,
            boolean readOnly,
            @Nullable Commands owner,
            LinkDescriptor<L> descriptor) {
        super(support, componentId, readOnly, owner);
        this.descriptor = descriptor;
    }

    @Override
    public void read(long entity, L into) {
        requireNonNull(into, "into");
        checkAccess();
        var location = support().locate(entity);
        var table = support().table((int) (location >>> 32));
        descriptor.copyOut(table, table.column(componentId()), (int) location, into);
    }

    @Override
    public void read(Cursor cursor, L into) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void write(long entity, L from) {
        requireNonNull(from, "from");
        checkWritable();
        checkAccess();
        checkOwnerRunning();
        var location = support().locate(entity);
        var table = support().table((int) (location >>> 32));
        descriptor.copyInBack(from, table, table.column(componentId()), (int) location);
    }

    @Override
    public boolean has(long entity) {
        checkAccess();
        return support().has(entity, componentId());
    }

    @Override
    public void add(Commands commands, long entity, L value) {
        requireNonNull(commands, "commands");
        requireNonNull(value, "value");
        checkWritable();
        checkAccess();
        var buffer = support().record(commands, entity, componentId());
        var row = buffer.size() - 1;
        var copied = false;
        try {
            descriptor.copyIn(value, buffer, 0, row);
            var r0 = buffer.longs(0)[row];
            if (r0 < 0L) {
                support().checkReference(commands, r0);
            }
            copied = true;
        } finally {
            if (!copied) {
                support().unrecord(commands);
            }
        }
    }

    @Override
    public void add(Commands commands, long entity) {
        throw new IllegalArgumentException(
                "A relationship is added with a value: " + descriptor.type().getName());
    }

    @Override
    public void add(long entity, L value) {
        requireNonNull(value, "value");
        checkWritable();
        checkAccess();
        checkStructural();
        support().addValue(entity, componentId(), value);
    }

    @Override
    public void add(long entity) {
        throw new IllegalArgumentException(
                "A relationship is added with a value: " + descriptor.type().getName());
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
        checkAccess();
        checkStructural();
        support().remove(entity, componentId());
    }
}
