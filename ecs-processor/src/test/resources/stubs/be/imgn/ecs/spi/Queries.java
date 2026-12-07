package be.imgn.ecs.spi;

import be.imgn.ecs.Query;

public final class Queries {
    private Queries() {}

    public static void begin(Query query) {}

    public static void begin(Query query, int since, int start) {}

    public static void reset(Query query) {}

    public static void end(Query query) {}
}
