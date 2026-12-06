package be.imgn.ecs.spi;

public final class Columns {
    private final Object[] arrays = new Object[0];

    public boolean[] booleans(int column) {
        return (boolean[]) arrays[column];
    }

    public byte[] bytes(int column) {
        return (byte[]) arrays[column];
    }

    public short[] shorts(int column) {
        return (short[]) arrays[column];
    }

    public char[] chars(int column) {
        return (char[]) arrays[column];
    }

    public int[] ints(int column) {
        return (int[]) arrays[column];
    }

    public long[] longs(int column) {
        return (long[]) arrays[column];
    }

    public float[] floats(int column) {
        return (float[]) arrays[column];
    }

    public double[] doubles(int column) {
        return (double[]) arrays[column];
    }

    public Object[] references(int column) {
        return (Object[]) arrays[column];
    }
}
