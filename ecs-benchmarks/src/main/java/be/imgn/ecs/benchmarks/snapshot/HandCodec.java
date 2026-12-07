package be.imgn.ecs.benchmarks.snapshot;

import java.io.ByteArrayInputStream;
import java.io.DataInput;
import java.io.DataInputStream;
import java.io.DataOutput;
import java.io.IOException;
import java.util.Arrays;
import org.jspecify.annotations.Nullable;

/// The hand-written baselines of `SnapshotBenchmark`: a snapshot as preallocated arrays, written with the same
/// `DataOutput` calls as the engine's writer (header, catalogue, entity records, tables with their handle and data
/// columns, link order) and read back into the same arrays without allocating, except the strings of string columns.
/// The arrays are taken from a snapshot the engine wrote, so both write the same bytes.
final class HandCodec {

    static final int MAGIC = 0x45435357;
    static final int FORMAT = 2;
    static final int INT = 4;
    static final int LONG = 5;
    static final int FLOAT = 6;
    static final int STRING = 8;
    static final int ENUM = 9;
    static final int ENTITY_REF = 10;

    private static final int HASH = 31;

    private final Catalogue catalogue;
    private final int[] generations;
    private final int[] free;
    private final int[] retired;
    private final Tables tables;
    private final int[] linkPositions;
    private final long[] linkHandles;
    private final Column.Scratch scratch = new Column.Scratch();

    private HandCodec(Catalogue catalogue, int[][] records, Tables tables, int links) {
        this.catalogue = catalogue;
        generations = records[0];
        free = records[1];
        retired = records[2];
        this.tables = tables;
        linkPositions = new int[links];
        linkHandles = new long[links];
    }

    /// Takes the arrays of a snapshot the engine wrote.
    ///
    /// @param bytes the snapshot
    /// @return the codec holding it
    /// @throws IOException if the snapshot is malformed or holds a column kind the benchmark does not use
    static HandCodec of(byte[] bytes) throws IOException {
        var in = new DataInputStream(new ByteArrayInputStream(bytes));
        header(in);
        var catalogue = catalogue(in);
        var records = new int[][] {ints(in), ints(in), ints(in)};
        var count = in.readInt();
        var tables = new Tables(count);
        for (var table = 0; table < count; table++) {
            var positions = ints(in);
            tables.positions()[table] = positions;
            var rows = in.readInt();
            tables.handles()[table] = new long[rows];
            in.skipBytes(rows * Long.BYTES);
            var codes = Arrays.stream(positions)
                    .flatMap(position -> Arrays.stream(catalogue.codes()[position]))
                    .toArray();
            var columns = new Column[codes.length];
            for (var column = 0; column < codes.length; column++) {
                columns[column] = Column.of(codes[column], rows);
                columns[column].read(in, new Column.Scratch());
            }
            tables.columns()[table] = columns;
        }
        var codec = new HandCodec(catalogue, records, tables, in.readInt());
        codec.read(new DataInputStream(new ByteArrayInputStream(bytes)));
        return codec;
    }

    private static void header(DataInput in) throws IOException {
        if (in.readInt() != MAGIC || in.readInt() != FORMAT) {
            throw new IOException("Not a format " + FORMAT + " snapshot");
        }
    }

    private static Catalogue catalogue(DataInput in) throws IOException {
        var count = in.readInt();
        var catalogue = new Catalogue(count);
        var scratch = new Column.Scratch();
        for (var position = 0; position < count; position++) {
            catalogue.names()[position] = scratch.read(in);
            var fields = in.readInt();
            catalogue.fields()[position] = new String[fields];
            catalogue.codes()[position] = new int[fields];
            catalogue.enums()[position] = new EnumType[fields];
            for (var field = 0; field < fields; field++) {
                catalogue.fields()[position][field] = scratch.read(in);
                catalogue.codes()[position][field] = in.readByte();
                if (catalogue.codes()[position][field] == ENUM) {
                    var type = scratch.read(in);
                    var constants = new String[in.readInt()];
                    for (var constant = 0; constant < constants.length; constant++) {
                        constants[constant] = scratch.read(in);
                    }
                    catalogue.enums()[position][field] = new EnumType(type, constants);
                }
            }
        }
        return catalogue;
    }

    private static int[] ints(DataInput in) throws IOException {
        var values = new int[in.readInt()];
        for (var i = 0; i < values.length; i++) {
            values[i] = in.readInt();
        }
        return values;
    }

    /// Renames a column of a component in the catalogue the codec writes, so the snapshot holds a column the
    /// component no longer has and lacks one it has: an evolved layout.
    ///
    /// @param component the component's binary name
    /// @param column the column's name
    /// @param renamed the name written instead
    /// @throws IllegalArgumentException if the catalogue has no such column
    void rename(String component, String column, String renamed) {
        for (var position = 0; position < catalogue.names().length; position++) {
            var fields = catalogue.fields()[position];
            for (var field = 0; field < fields.length; field++) {
                if (catalogue.names()[position].equals(component) && fields[field].equals(column)) {
                    fields[field] = renamed;
                    return;
                }
            }
        }
        throw new IllegalArgumentException("No column " + column + " in " + component);
    }

    /// Writes the snapshot with the engine writer's calls.
    ///
    /// @param out the stream
    /// @throws IOException if the stream fails
    void write(DataOutput out) throws IOException {
        out.writeInt(MAGIC);
        out.writeInt(FORMAT);
        var names = catalogue.names();
        out.writeInt(names.length);
        for (var position = 0; position < names.length; position++) {
            writeString(out, names[position]);
            var fields = catalogue.fields()[position];
            out.writeInt(fields.length);
            for (var field = 0; field < fields.length; field++) {
                writeString(out, fields[field]);
                out.writeByte(catalogue.codes()[position][field]);
                var type = catalogue.enums()[position][field];
                if (type != null) {
                    writeString(out, type.name());
                    out.writeInt(type.constants().length);
                    for (var constant : type.constants()) {
                        writeString(out, constant);
                    }
                }
            }
        }
        writeInts(out, generations);
        writeInts(out, free);
        writeInts(out, retired);
        var positions = tables.positions();
        out.writeInt(positions.length);
        for (var table = 0; table < positions.length; table++) {
            writeInts(out, positions[table]);
            var rows = tables.handles()[table];
            out.writeInt(rows.length);
            for (var handle : rows) {
                out.writeLong(handle);
            }
            for (var column : tables.columns()[table]) {
                column.write(out);
            }
        }
        out.writeInt(linkPositions.length);
        for (var link = 0; link < linkPositions.length; link++) {
            out.writeInt(linkPositions[link]);
            out.writeLong(linkHandles[link]);
        }
    }

    private static void writeString(DataOutput out, String value) throws IOException {
        out.writeInt(value.length());
        out.writeChars(value);
    }

    private static void writeInts(DataOutput out, int[] values) throws IOException {
        out.writeInt(values.length);
        for (var value : values) {
            out.writeInt(value);
        }
    }

    /// Reads a snapshot of the codec's layout into its arrays: the catalogue's names are read and dropped, the
    /// records, handles and data columns are read into the preallocated arrays.
    ///
    /// @param in the stream
    /// @throws IOException if the stream fails or does not hold the codec's layout
    void read(DataInput in) throws IOException {
        header(in);
        var codes = catalogue.codes();
        expect(in.readInt(), codes.length);
        for (var position = 0; position < codes.length; position++) {
            skipString(in);
            expect(in.readInt(), codes[position].length);
            for (var code : codes[position]) {
                skipString(in);
                expect(in.readByte(), code);
                if (code == ENUM) {
                    skipString(in);
                    for (var constant = in.readInt(); constant > 0; constant--) {
                        skipString(in);
                    }
                }
            }
        }
        readInts(in, generations);
        readInts(in, free);
        readInts(in, retired);
        var positions = tables.positions();
        expect(in.readInt(), positions.length);
        for (var table = 0; table < positions.length; table++) {
            readInts(in, positions[table]);
            var rows = tables.handles()[table];
            expect(in.readInt(), rows.length);
            for (var row = 0; row < rows.length; row++) {
                rows[row] = in.readLong();
            }
            for (var column : tables.columns()[table]) {
                column.read(in, scratch);
            }
        }
        expect(in.readInt(), linkPositions.length);
        for (var link = 0; link < linkPositions.length; link++) {
            linkPositions[link] = in.readInt();
            linkHandles[link] = in.readLong();
        }
    }

    private static void expect(int read, int expected) throws IOException {
        if (read != expected) {
            throw new IOException("Read " + read + " where the layout holds " + expected);
        }
    }

    private static void readInts(DataInput in, int[] values) throws IOException {
        expect(in.readInt(), values.length);
        for (var i = 0; i < values.length; i++) {
            values[i] = in.readInt();
        }
    }

    private static void skipString(DataInput in) throws IOException {
        in.skipBytes(Math.max(0, in.readInt()) * Character.BYTES);
    }

    /// Returns a digest of the codec's records, handles and columns, to compare two reads.
    ///
    /// @return the digest
    int digest() {
        var digest = Arrays.hashCode(generations) * HASH + Arrays.hashCode(free);
        for (var table = 0; table < tables.positions().length; table++) {
            digest = digest * HASH + Arrays.hashCode(tables.handles()[table]);
            for (var column : tables.columns()[table]) {
                digest = digest * HASH + column.digest();
            }
        }
        return digest;
    }

    // The catalogue: per component its binary name, and per column its name and kind code.
    private static final class Catalogue {
        private final String[] names;
        private final String[][] fields;
        private final int[][] codes;
        // The enum columns' types, null for another kind.
        private final @Nullable EnumType[][] enums;

        Catalogue(int count) {
            names = new String[count];
            fields = new String[count][];
            codes = new int[count][];
            enums = new EnumType[count][];
        }

        String[] names() {
            return names;
        }

        String[][] fields() {
            return fields;
        }

        int[][] codes() {
            return codes;
        }

        @Nullable
        EnumType[][] enums() {
            return enums;
        }
    }

    // An enum column's type: its binary name and its constants' names in ordinal order.
    private static final class EnumType {
        private final String name;
        private final String[] constants;

        EnumType(String name, String[] constants) {
            this.name = name;
            this.constants = constants;
        }

        String name() {
            return name;
        }

        String[] constants() {
            return constants;
        }
    }

    // The tables: catalogue positions, handles and data columns in the order the snapshot writes them.
    private static final class Tables {
        private final int[][] positions;
        private final long[][] handles;
        private final Column[][] columns;

        Tables(int count) {
            positions = new int[count][];
            handles = new long[count][];
            columns = new Column[count][];
        }

        int[][] positions() {
            return positions;
        }

        long[][] handles() {
            return handles;
        }

        Column[][] columns() {
            return columns;
        }
    }
}
