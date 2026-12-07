package be.imgn.ecs.internal;

import static java.util.Objects.requireNonNull;

import be.imgn.ecs.OnTargetDestroyed;
import be.imgn.ecs.Store;
import be.imgn.ecs.spi.ColumnKind;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.FieldKind;
import be.imgn.ecs.spi.SerializedField;
import be.imgn.ecs.spi.SnapshotInput;
import be.imgn.ecs.spi.Snapshots;
import be.imgn.ecs.spi.StoreSupport;
import be.imgn.ecs.spi.Table;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutput;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/// Components for the snapshot tests: values held in an `Object[]`, described by a generic hand-written descriptor
/// whose columns, serialized or `transient`, are given per test; and a writer of hand-crafted snapshot bytes.
final class SnapshotFixtures {

    /// Every serialized kind, plus a `transient` int defaulting to 7.
    static final List<Col> SAMPLE = List.of(
            Col.of("flag", FieldKind.BOOLEAN, false),
            Col.of("small", FieldKind.BYTE, (byte) 0),
            Col.of("count", FieldKind.SHORT, (short) 0),
            Col.of("letter", FieldKind.CHAR, 'a'),
            Col.of("points", FieldKind.INT, 100),
            Col.of("big", FieldKind.LONG, 0L),
            Col.of("speed", FieldKind.FLOAT, 1.5f),
            Col.hidden("scratch", ColumnKind.INT, 7),
            Col.of("precise", FieldKind.DOUBLE, 0.0),
            Col.of("title", FieldKind.STRING, "none"),
            Col.of("facing", FieldKind.ENUM, Facing.NORTH),
            Col.of("owner", FieldKind.ENTITY_REF, 0L));

    static final List<Col> OTHER = List.of(Col.of("a", FieldKind.INT, 0), Col.of("b", FieldKind.INT, 0));

    static final List<Col> TIE =
            List.of(Col.of("target", FieldKind.ENTITY_REF, 0L), Col.of("weight", FieldKind.INT, 1));

    private SnapshotFixtures() {}

    static CellsDescriptor sampleDescriptor() {
        return new CellsDescriptor(Sample.class, Sample::new, SAMPLE, true, -1, null);
    }

    static CellsDescriptor otherDescriptor() {
        return new CellsDescriptor(Other.class, Other::new, OTHER, true, -1, null);
    }

    static CellsDescriptor markDescriptor() {
        return new CellsDescriptor(Mark.class, Mark::new, List.of(), true, -1, null);
    }

    static CellsDescriptor hiddenDescriptor() {
        return new CellsDescriptor(Hidden.class, Hidden::new, List.of(Col.of("x", FieldKind.INT, 0)), false, -1, null);
    }

    static CellsDescriptor tieDescriptor(OnTargetDestroyed policy) {
        return new CellsDescriptor(Tie.class, Tie::new, TIE, true, 0, policy);
    }

    static void write(DataOutput out, FieldKind kind, @Nullable Object value) throws IOException {
        switch (kind) {
            case BOOLEAN -> out.writeBoolean((Boolean) requireNonNull(value));
            case BYTE -> out.writeByte((Byte) requireNonNull(value));
            case SHORT -> out.writeShort((Short) requireNonNull(value));
            case CHAR -> out.writeChar((Character) requireNonNull(value));
            case INT -> out.writeInt((Integer) requireNonNull(value));
            case LONG, ENTITY_REF -> out.writeLong((Long) requireNonNull(value));
            case FLOAT -> out.writeFloat((Float) requireNonNull(value));
            case DOUBLE -> out.writeDouble((Double) requireNonNull(value));
            case STRING -> Snapshots.writeString(out, (String) value);
            default -> Snapshots.writeEnum(out, (Enum<?>) value);
        }
    }

    // Writes a cell without boxing, so the allocation test measures the runtime alone.
    static void writeCell(DataOutput out, FieldKind kind, Table table, int column, int row) throws IOException {
        switch (kind) {
            case BOOLEAN -> out.writeBoolean(table.booleans(column)[row]);
            case BYTE -> out.writeByte(table.bytes(column)[row]);
            case SHORT -> out.writeShort(table.shorts(column)[row]);
            case CHAR -> out.writeChar(table.chars(column)[row]);
            case INT -> out.writeInt(table.ints(column)[row]);
            case LONG, ENTITY_REF -> out.writeLong(table.longs(column)[row]);
            case FLOAT -> out.writeFloat(table.floats(column)[row]);
            case DOUBLE -> out.writeDouble(table.doubles(column)[row]);
            case STRING -> Snapshots.writeString(out, (String) table.references(column)[row]);
            default -> Snapshots.writeEnum(out, (Enum<?>) table.references(column)[row]);
        }
    }

    static @Nullable Object read(SnapshotInput in, FieldKind kind, int column) throws IOException {
        var data = in.data();
        return switch (kind) {
            case BOOLEAN -> data.readBoolean();
            case BYTE -> data.readByte();
            case SHORT -> data.readShort();
            case CHAR -> data.readChar();
            case INT -> data.readInt();
            case LONG, ENTITY_REF -> data.readLong();
            case FLOAT -> data.readFloat();
            case DOUBLE -> data.readDouble();
            case STRING -> in.readString();
            case ENUM -> in.readEnum(column);
        };
    }

    static void set(Table table, int column, int row, ColumnKind kind, @Nullable Object value) {
        switch (kind) {
            case BOOLEAN -> table.booleans(column)[row] = (Boolean) requireNonNull(value);
            case BYTE -> table.bytes(column)[row] = (Byte) requireNonNull(value);
            case SHORT -> table.shorts(column)[row] = (Short) requireNonNull(value);
            case CHAR -> table.chars(column)[row] = (Character) requireNonNull(value);
            case INT -> table.ints(column)[row] = (Integer) requireNonNull(value);
            case LONG -> table.longs(column)[row] = (Long) requireNonNull(value);
            case FLOAT -> table.floats(column)[row] = (Float) requireNonNull(value);
            case DOUBLE -> table.doubles(column)[row] = (Double) requireNonNull(value);
            default -> table.references(column)[row] = value;
        }
    }

    static @Nullable Object get(Table table, int column, int row, ColumnKind kind) {
        return switch (kind) {
            case BOOLEAN -> table.booleans(column)[row];
            case BYTE -> table.bytes(column)[row];
            case SHORT -> table.shorts(column)[row];
            case CHAR -> table.chars(column)[row];
            case INT -> table.ints(column)[row];
            case LONG -> table.longs(column)[row];
            case FLOAT -> table.floats(column)[row];
            case DOUBLE -> table.doubles(column)[row];
            case REFERENCE -> table.references(column)[row];
        };
    }

    /// Reads a cell of an entity's component by column name.
    static @Nullable Object cell(WorldImpl world, long entity, Class<?> component, String name) {
        var id = world.componentId(component.getName());
        var descriptor = (CellsDescriptor) world.descriptors()[id];
        var table = world.tableOf(entity);
        for (var c = 0; c < descriptor.columns.size(); c++) {
            if (descriptor.columns.get(c).name().equals(name)) {
                return get(
                        table,
                        table.column(id) + c,
                        world.rowOf(entity),
                        descriptor.columns.get(c).kind());
            }
        }
        throw new IllegalArgumentException(name);
    }

    static Sample sample(int points, @Nullable String title, @Nullable Facing facing, long owner) {
        var sample = new Sample();
        for (var c = 0; c < SAMPLE.size(); c++) {
            sample.values()[c] = SAMPLE.get(c).defaultValue();
        }
        sample.values()[4] = points;
        sample.values()[7] = 42;
        sample.values()[9] = title;
        sample.values()[10] = facing;
        sample.values()[11] = owner;
        return sample;
    }

    static Other other(int a, int b) {
        var other = new Other();
        other.values()[0] = a;
        other.values()[1] = b;
        return other;
    }

    static Tie tie(long target, int weight) {
        var tie = new Tie();
        tie.values()[0] = target;
        tie.values()[1] = weight;
        return tie;
    }

    static byte[] snapshot(WorldImpl world) {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            world.writeSnapshot(out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    static void load(WorldImpl world, byte[] bytes) throws IOException {
        world.readSnapshot(new DataInputStream(new ByteArrayInputStream(bytes)));
    }

    enum Facing {
        NORTH,
        EAST,
        SOUTH,
        WEST
    }

    /// A component value: one cell per column.
    static class Cells {
        private final @Nullable Object[] values;

        Cells(int columns) {
            values = new Object[columns];
        }

        @Nullable
        Object[] values() {
            return values;
        }
    }

    static class Sample extends Cells {
        Sample() {
            super(SAMPLE.size());
        }
    }

    static class Other extends Cells {
        Other() {
            super(2);
        }
    }

    static class Mark extends Cells {
        Mark() {
            super(0);
        }
    }

    static class Hidden extends Cells {
        Hidden() {
            super(1);
        }
    }

    static class Tie extends Cells {
        Tie() {
            super(2);
        }
    }

    /// A column: its name, its kind, what a snapshot stores (`null` for a `transient` field), its default value and,
    /// for a reference column, its element type.
    record Col(
            String name,
            ColumnKind kind,
            @Nullable FieldKind field,
            @Nullable Object defaultValue,
            @Nullable Class<?> type) {
        static Col of(String name, FieldKind field, @Nullable Object defaultValue) {
            var type = field == FieldKind.STRING ? String.class : field == FieldKind.ENUM ? Facing.class : null;
            return new Col(name, field.columnKind(), field, defaultValue, type);
        }

        static Col hidden(String name, ColumnKind kind, @Nullable Object defaultValue) {
            return new Col(name, kind, null, defaultValue, kind == ColumnKind.REFERENCE ? Object.class : null);
        }
    }

    /// A descriptor over [Cells] values, every column copied through the value's array.
    static class CellsDescriptor extends ComponentDescriptor {
        private final Supplier<Cells> factory;
        private final List<Col> columns;
        private final boolean serialized;
        private final List<SerializedField> fields;

        CellsDescriptor(
                Class<?> type,
                Supplier<Cells> factory,
                List<Col> columns,
                boolean serialized,
                int relationTarget,
                @Nullable OnTargetDestroyed policy) {
            super(type, kinds(columns), references(columns), relationTarget, policy);
            this.factory = factory;
            this.columns = columns;
            this.serialized = serialized;
            var fields = new ArrayList<SerializedField>();
            for (var c = 0; c < columns.size(); c++) {
                var col = columns.get(c);
                var field = col.field();
                if (field != null) {
                    fields.add(new SerializedField(
                            col.name(), field, c, field == FieldKind.ENUM ? Facing.class.getName() : null));
                }
            }
            this.fields = List.copyOf(fields);
        }

        @Override
        public long layoutHash() {
            return 0x5eed000000000006L;
        }

        private static ColumnKind[] kinds(List<Col> columns) {
            return columns.stream().map(Col::kind).toArray(ColumnKind[]::new);
        }

        private static boolean[] references(List<Col> columns) {
            var references = new boolean[columns.size()];
            for (var c = 0; c < references.length; c++) {
                references[c] = columns.get(c).field() == FieldKind.ENTITY_REF;
            }
            return references;
        }

        @Override
        public boolean serialized() {
            return serialized;
        }

        @Override
        public List<SerializedField> serializedFields() {
            return serialized ? fields : List.of();
        }

        @Override
        public Enum<?>[] enumConstants(int column) {
            if (columns.get(column).field() == FieldKind.ENUM) {
                return Facing.values();
            }
            return super.enumConstants(column);
        }

        @Override
        public Object newValue() {
            var value = factory.get();
            for (var c = 0; c < columns.size(); c++) {
                value.values()[c] = columns.get(c).defaultValue();
            }
            return value;
        }

        @Override
        public void copyIn(Object value, Table table, int column, int row) {
            var cells = (Cells) value;
            for (var c = 0; c < columns.size(); c++) {
                set(table, column + c, row, columns.get(c).kind(), cells.values()[c]);
            }
        }

        @Override
        public void copyOut(Table table, int column, int row, Object into) {
            var cells = (Cells) into;
            for (var c = 0; c < columns.size(); c++) {
                cells.values()[c] = get(table, column + c, row, columns.get(c).kind());
            }
        }

        @Override
        public Store<?> newStore(StoreSupport support, int componentId) {
            throw new UnsupportedOperationException("no store");
        }

        @Override
        public Object[] newReferenceColumn(int column, int capacity) {
            return (Object[])
                    Array.newInstance(requireNonNull(columns.get(column).type()), capacity);
        }

        @Override
        public void writeColumns(DataOutput out, Table table, int first, int from, int to) throws IOException {
            for (var f = 0; f < fields.size(); f++) {
                var field = fields.get(f);
                for (var row = from; row < to; row++) {
                    writeCell(out, field.kind(), table, first + field.column(), row);
                }
            }
        }

        @Override
        public void readColumns(SnapshotInput in, Table table, int first, int from, int to) throws IOException {
            for (var field : fields) {
                for (var row = from; row < to; row++) {
                    var value = read(in, field.kind(), field.column());
                    set(table, first + field.column(), row, field.kind().columnKind(), value);
                }
            }
        }
    }

    /// Hand-crafted snapshot bytes: header, catalogue, records and tables written call by call.
    static final class Bytes {
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private final DataOutputStream out = new DataOutputStream(bytes);

        Bytes ints(int... values) throws IOException {
            for (var value : values) {
                out.writeInt(value);
            }
            return this;
        }

        Bytes longs(long... values) throws IOException {
            for (var value : values) {
                out.writeLong(value);
            }
            return this;
        }

        Bytes string(@Nullable String value) throws IOException {
            Snapshots.writeString(out, value);
            return this;
        }

        Bytes kind(FieldKind kind) throws IOException {
            out.writeByte(SnapshotWriter.code(kind));
            return this;
        }

        Bytes rawByte(int value) throws IOException {
            out.writeByte(value);
            return this;
        }

        Bytes value(FieldKind kind, @Nullable Object value) throws IOException {
            write(out, kind, value);
            return this;
        }

        Bytes header() throws IOException {
            return ints(SnapshotWriter.SNAPSHOT_MAGIC, SnapshotWriter.FORMAT);
        }

        /// The records of `count` live entities at indices 0 to count − 1, generation 1, none free or retired.
        Bytes records(int count) throws IOException {
            ints(count);
            for (var i = 0; i < count; i++) {
                ints(1);
            }
            return ints(0, 0);
        }

        byte[] done() throws IOException {
            out.flush();
            return bytes.toByteArray();
        }
    }
}
