package be.imgn.ecs.internal;

import be.imgn.ecs.SnapshotFormatException;
import be.imgn.ecs.spi.ColumnKind;
import be.imgn.ecs.spi.FieldKind;
import be.imgn.ecs.spi.SnapshotInput;
import be.imgn.ecs.spi.Table;
import java.io.DataInput;
import java.io.IOException;
import java.util.Arrays;

/// The runtime's per-kind column readers, for evolved layouts and skipped components: one switch per column, never
/// per row, except across a widening conversion, whose loop reads through a switch on the column's source kind.
///
/// One instance per snapshot reader; [#at(Table, int, int)] sets the rows the next columns are read into.
final class SnapshotColumns {

    private final SnapshotInput in;
    private Table table;
    private int first;
    private int last;

    SnapshotColumns(SnapshotInput in, Table table) {
        this.in = in;
        this.table = table;
    }

    /// Tells whether a column of a kind loads into a column of another: the same kind, or a widening primitive
    /// conversion of JLS §5.1.2 (`byte` → `char` is not one, and neither entity references nor booleans widen).
    static boolean loads(FieldKind from, FieldKind to) {
        if (from == to) {
            return true;
        }
        return switch (from) {
            case BYTE -> to == FieldKind.SHORT || numericWider(to);
            case SHORT, CHAR -> numericWider(to);
            case INT -> to == FieldKind.LONG || to == FieldKind.FLOAT || to == FieldKind.DOUBLE;
            case LONG -> to == FieldKind.FLOAT || to == FieldKind.DOUBLE;
            case FLOAT -> to == FieldKind.DOUBLE;
            default -> false;
        };
    }

    private static boolean numericWider(FieldKind to) {
        return to == FieldKind.INT || to == FieldKind.LONG || to == FieldKind.FLOAT || to == FieldKind.DOUBLE;
    }

    /// Sets the rows `[first, last)` of a table the next columns are read into.
    void at(Table table, int first, int last) {
        this.table = table;
        this.first = first;
        this.last = last;
    }

    /// Reads and drops a column of the current rows.
    void skip(FieldKind kind) throws IOException {
        var data = in.data();
        var rows = last - first;
        if (kind != FieldKind.STRING) {
            skipBytes(data, (long) width(kind) * rows);
            return;
        }
        for (var row = 0; row < rows; row++) {
            var count = data.readInt();
            if (count < -1) {
                throw new SnapshotFormatException("Invalid string length " + count);
            }
            if (count > 0) {
                skipBytes(data, (long) Character.BYTES * count);
            }
        }
    }

    // The bytes of one value of a fixed-width kind.
    private static int width(FieldKind kind) {
        return switch (kind) {
            case BOOLEAN, BYTE -> Byte.BYTES;
            case SHORT, CHAR -> Short.BYTES;
            case INT, FLOAT, ENUM -> Integer.BYTES;
            case LONG, DOUBLE, ENTITY_REF -> Long.BYTES;
            default -> throw new IllegalArgumentException("Not a fixed-width kind: " + kind);
        };
    }

    private static void skipBytes(DataInput data, long bytes) throws IOException {
        var remaining = bytes;
        while (remaining > 0) {
            var skipped = data.skipBytes((int) Math.min(remaining, Integer.MAX_VALUE));
            if (skipped <= 0) {
                data.readByte();
                skipped = 1;
            }
            remaining -= skipped;
        }
    }

    /// Reads a column of the current rows into a table column of a kind it loads into (see
    /// [#loads(FieldKind, FieldKind)]).
    ///
    /// @param column the table column
    /// @param target the component's column, for enum values
    void read(FieldKind from, FieldKind to, int column, int target) throws IOException {
        if (from == to) {
            switch (to) {
                case STRING -> readStrings(column);
                case ENUM -> readEnums(column, target);
                default -> readSame(to, column);
            }
        } else {
            readWidened(from, to, column);
        }
    }

    private void readStrings(int column) throws IOException {
        var c = table.references(column);
        for (var row = first; row < last; row++) {
            c[row] = in.readString();
        }
    }

    private void readEnums(int column, int target) throws IOException {
        var c = table.references(column);
        for (var row = first; row < last; row++) {
            c[row] = in.readEnum(target);
        }
    }

    private void readSame(FieldKind kind, int column) throws IOException {
        var data = in.data();
        switch (kind) {
            case BOOLEAN -> readBooleans(data, table.booleans(column));
            case BYTE -> readBytes(data, table.bytes(column));
            case SHORT -> readShorts(data, table.shorts(column));
            case CHAR -> readChars(data, table.chars(column));
            case INT -> readInts(data, table.ints(column));
            case LONG, ENTITY_REF -> readLongs(data, table.longs(column));
            case FLOAT -> readFloats(data, table.floats(column));
            case DOUBLE -> readDoubles(data, table.doubles(column));
            default -> throw new IllegalArgumentException("Not a primitive kind: " + kind);
        }
    }

    private void readBooleans(DataInput data, boolean[] c) throws IOException {
        for (var row = first; row < last; row++) {
            c[row] = data.readBoolean();
        }
    }

    private void readBytes(DataInput data, byte[] c) throws IOException {
        for (var row = first; row < last; row++) {
            c[row] = data.readByte();
        }
    }

    private void readShorts(DataInput data, short[] c) throws IOException {
        for (var row = first; row < last; row++) {
            c[row] = data.readShort();
        }
    }

    private void readChars(DataInput data, char[] c) throws IOException {
        for (var row = first; row < last; row++) {
            c[row] = data.readChar();
        }
    }

    private void readInts(DataInput data, int[] c) throws IOException {
        for (var row = first; row < last; row++) {
            c[row] = data.readInt();
        }
    }

    private void readLongs(DataInput data, long[] c) throws IOException {
        for (var row = first; row < last; row++) {
            c[row] = data.readLong();
        }
    }

    private void readFloats(DataInput data, float[] c) throws IOException {
        for (var row = first; row < last; row++) {
            c[row] = data.readFloat();
        }
    }

    private void readDoubles(DataInput data, double[] c) throws IOException {
        for (var row = first; row < last; row++) {
            c[row] = data.readDouble();
        }
    }

    // A widening conversion: from a byte to a short, or from an integral kind or a float to a wider numeric kind.
    private void readWidened(FieldKind from, FieldKind to, int column) throws IOException {
        var data = in.data();
        switch (to) {
            case SHORT -> readBytesAsShorts(data, table.shorts(column));
            case INT -> {
                var c = table.ints(column);
                for (var row = first; row < last; row++) {
                    c[row] = (int) integral(data, from);
                }
            }
            case LONG -> {
                var c = table.longs(column);
                for (var row = first; row < last; row++) {
                    c[row] = integral(data, from);
                }
            }
            case FLOAT -> {
                var c = table.floats(column);
                for (var row = first; row < last; row++) {
                    c[row] = (float) integral(data, from);
                }
            }
            case DOUBLE -> readAsDoubles(data, from, table.doubles(column));
            default -> throw new IllegalArgumentException("No widening from " + from + " to " + to);
        }
    }

    private void readBytesAsShorts(DataInput data, short[] c) throws IOException {
        for (var row = first; row < last; row++) {
            c[row] = data.readByte();
        }
    }

    private void readAsDoubles(DataInput data, FieldKind from, double[] c) throws IOException {
        if (from == FieldKind.FLOAT) {
            for (var row = first; row < last; row++) {
                c[row] = data.readFloat();
            }
        } else {
            for (var row = first; row < last; row++) {
                c[row] = (double) integral(data, from);
            }
        }
    }

    private static long integral(DataInput data, FieldKind kind) throws IOException {
        return switch (kind) {
            case BYTE -> data.readByte();
            case SHORT -> data.readShort();
            case CHAR -> data.readChar();
            case INT -> data.readInt();
            case LONG -> data.readLong();
            default -> throw new IllegalArgumentException("Not an integral kind: " + kind);
        };
    }

    /// Copies a column's cell in the first current row over the other current rows.
    void spread(ColumnKind kind, int column) {
        if (last - first < 2) {
            return;
        }
        var from = first + 1;
        switch (kind) {
            case BOOLEAN -> spreadBooleans(table.booleans(column), from);
            case BYTE -> spreadBytes(table.bytes(column), from);
            case SHORT -> spreadShorts(table.shorts(column), from);
            case CHAR -> spreadChars(table.chars(column), from);
            case INT -> spreadInts(table.ints(column), from);
            case LONG -> spreadLongs(table.longs(column), from);
            case FLOAT -> spreadFloats(table.floats(column), from);
            case DOUBLE -> spreadDoubles(table.doubles(column), from);
            default -> spreadReferences(table.references(column), from);
        }
    }

    private void spreadBooleans(boolean[] c, int from) {
        Arrays.fill(c, from, last, c[first]);
    }

    private void spreadBytes(byte[] c, int from) {
        Arrays.fill(c, from, last, c[first]);
    }

    private void spreadShorts(short[] c, int from) {
        Arrays.fill(c, from, last, c[first]);
    }

    private void spreadChars(char[] c, int from) {
        Arrays.fill(c, from, last, c[first]);
    }

    private void spreadInts(int[] c, int from) {
        Arrays.fill(c, from, last, c[first]);
    }

    private void spreadLongs(long[] c, int from) {
        Arrays.fill(c, from, last, c[first]);
    }

    private void spreadFloats(float[] c, int from) {
        Arrays.fill(c, from, last, c[first]);
    }

    private void spreadDoubles(double[] c, int from) {
        Arrays.fill(c, from, last, c[first]);
    }

    private void spreadReferences(Object[] c, int from) {
        Arrays.fill(c, from, last, c[first]);
    }

    /// Reads a non-negative count bounded above, or throws naming it.
    static int count(DataInput data, int max, String what) throws IOException {
        var count = data.readInt();
        if (count < 0 || count > max) {
            throw new SnapshotFormatException("Invalid " + what + " " + count + ": expected 0 to " + max);
        }
        return count;
    }

    /// Reads a string that must not be `null`.
    static String name(SnapshotInput in, String what) throws IOException {
        var name = in.readString();
        if (name == null) {
            throw new SnapshotFormatException("Missing " + what);
        }
        return name;
    }
}
