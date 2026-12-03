package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.spi.Table;

/// The accessor baselines' `Mixed`: the structure of the generated `$Mixed$$Impl`, the column arrays attached per
/// table and the row placed per row.
public final class MixedBaseline implements Mixed {
    private boolean[] active = new boolean[1];
    private int[] count = new int[1];
    private double[] energy = new double[1];
    private char[] glyph = new char[1];
    private Kind[] kind = new Kind[1];
    private byte[] level = new byte[1];
    private String[] name = new String[1];
    private short[] rank = new short[1];
    private float[] speed = new float[1];
    private long[] ticks = new long[1];
    private int row;

    /// Creates a cursor with one-row columns of its own.
    public MixedBaseline() {}

    /// Fetches the columns of a table.
    ///
    /// @param table the table
    /// @param first the component's first column in it
    public void attach(Table table, int first) {
        // One column after the other, in layout order: the generated `first + 9` is a magic number to Checkstyle.
        var column = first;
        active = table.booleans(column++);
        count = table.ints(column++);
        energy = table.doubles(column++);
        glyph = table.chars(column++);
        kind = (Kind[]) table.references(column++);
        level = table.bytes(column++);
        name = (String[]) table.references(column++);
        rank = table.shorts(column++);
        speed = table.floats(column++);
        ticks = table.longs(column++);
    }

    /// Places the cursor on a row.
    ///
    /// @param row the row
    public void row(int row) {
        this.row = row;
    }

    @Override
    public boolean active() {
        return active[row];
    }

    @Override
    public void active(boolean active) {
        this.active[row] = active;
    }

    @Override
    public int count() {
        return count[row];
    }

    @Override
    public void count(int count) {
        this.count[row] = count;
    }

    @Override
    public double energy() {
        return energy[row];
    }

    @Override
    public void energy(double energy) {
        this.energy[row] = energy;
    }

    @Override
    public char glyph() {
        return glyph[row];
    }

    @Override
    public void glyph(char glyph) {
        this.glyph[row] = glyph;
    }

    @Override
    public Kind kind() {
        return kind[row];
    }

    @Override
    public void kind(Kind kind) {
        this.kind[row] = kind;
    }

    @Override
    public byte level() {
        return level[row];
    }

    @Override
    public void level(byte level) {
        this.level[row] = level;
    }

    @Override
    public String name() {
        return name[row];
    }

    @Override
    public void name(String name) {
        this.name[row] = name;
    }

    @Override
    public short rank() {
        return rank[row];
    }

    @Override
    public void rank(short rank) {
        this.rank[row] = rank;
    }

    @Override
    public float speed() {
        return speed[row];
    }

    @Override
    public void speed(float speed) {
        this.speed[row] = speed;
    }

    @Override
    public long ticks() {
        return ticks[row];
    }

    @Override
    public void ticks(long ticks) {
        this.ticks[row] = ticks;
    }
}
