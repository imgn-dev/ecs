package be.imgn.ecs.spi;

public final class Stamps {
    private Stamps() {}

    public static boolean newer(int stamp, int since) {
        return stamp - since > 0;
    }

    public static boolean within(int stamp, int since, int until) {
        return Integer.compareUnsigned(stamp - since - 1, until - since - 1) < 0;
    }
}
