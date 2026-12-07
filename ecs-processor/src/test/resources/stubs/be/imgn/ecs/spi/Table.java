package be.imgn.ecs.spi;

public final class Table {
    private final long[] entities = new long[0];
    private final Object[] columns = new Object[0];
    private final int[] firstColumn = new int[0];
    private int size;

    public Columns columns() {
        return new Columns();
    }

    public int size() {
        return size;
    }

    public long[] entities() {
        return entities;
    }

    public int column(int componentId) {
        return firstColumn[componentId];
    }

    public boolean[] booleans(int column) {
        return (boolean[]) columns[column];
    }

    public byte[] bytes(int column) {
        return (byte[]) columns[column];
    }

    public short[] shorts(int column) {
        return (short[]) columns[column];
    }

    public char[] chars(int column) {
        return (char[]) columns[column];
    }

    public int[] ints(int column) {
        return (int[]) columns[column];
    }

    public long[] longs(int column) {
        return (long[]) columns[column];
    }

    public float[] floats(int column) {
        return (float[]) columns[column];
    }

    public double[] doubles(int column) {
        return (double[]) columns[column];
    }

    public Object[] references(int column) {
        return (Object[]) columns[column];
    }

    public int[] changedStamps(int componentId) {
        return new int[0];
    }

    public int[] addedStamps(int componentId) {
        return new int[0];
    }

    public int latestStamp(int componentId) {
        return 0;
    }

    public void raiseLatestStamp(int componentId, int stamp) {}
}
