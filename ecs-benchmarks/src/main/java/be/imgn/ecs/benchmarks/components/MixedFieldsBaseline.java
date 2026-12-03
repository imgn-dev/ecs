package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.spi.Table;
import java.util.Objects;

/// The field baselines' `MixedFields`: the structure of the generated `$MixedFields$$Impl`, the column arrays
/// attached per table, the row placed per row, the fields copied from the row and written back.
///
/// The generated write-back compares a reference with `!=` before storing it; this one compares the `String` with
/// [Objects#equals(Object, Object)], since Error Prone rejects `!=` on strings in hand-written code. With the
/// references unchanged, as the workload has them, both stop at the identity test.
public final class MixedFieldsBaseline extends MixedFields {
    private boolean[] activeColumn = new boolean[1];
    private int[] countColumn = new int[1];
    private double[] energyColumn = new double[1];
    private char[] glyphColumn = new char[1];
    private Kind[] kindColumn = new Kind[1];
    private byte[] levelColumn = new byte[1];
    private String[] nameColumn = new String[1];
    private short[] rankColumn = new short[1];
    private float[] speedColumn = new float[1];
    private long[] ticksColumn = new long[1];
    private int row;

    /// Creates a cursor with one-row columns of its own.
    public MixedFieldsBaseline() {}

    /// Fetches the columns of a table.
    ///
    /// @param table the table
    /// @param first the component's first column in it
    public void attach(Table table, int first) {
        // One column after the other, in layout order: the generated `first + 9` is a magic number to Checkstyle.
        var column = first;
        activeColumn = table.booleans(column++);
        countColumn = table.ints(column++);
        energyColumn = table.doubles(column++);
        glyphColumn = table.chars(column++);
        kindColumn = (Kind[]) table.references(column++);
        levelColumn = table.bytes(column++);
        nameColumn = (String[]) table.references(column++);
        rankColumn = table.shorts(column++);
        speedColumn = table.floats(column++);
        ticksColumn = table.longs(column++);
    }

    /// Places the cursor on a row.
    ///
    /// @param row the row
    public void row(int row) {
        this.row = row;
    }

    /// Copies the row into the fields.
    public void load() {
        active = activeColumn[row];
        count = countColumn[row];
        energy = energyColumn[row];
        glyph = glyphColumn[row];
        kind = kindColumn[row];
        level = levelColumn[row];
        name = nameColumn[row];
        rank = rankColumn[row];
        speed = speedColumn[row];
        ticks = ticksColumn[row];
    }

    /// Writes the fields back into the row, comparing references first.
    public void store() {
        activeColumn[row] = active;
        countColumn[row] = count;
        energyColumn[row] = energy;
        glyphColumn[row] = glyph;
        if (kindColumn[row] != kind) {
            kindColumn[row] = kind;
        }
        levelColumn[row] = level;
        if (!Objects.equals(nameColumn[row], name)) {
            nameColumn[row] = name;
        }
        rankColumn[row] = rank;
        speedColumn[row] = speed;
        ticksColumn[row] = ticks;
    }
}
