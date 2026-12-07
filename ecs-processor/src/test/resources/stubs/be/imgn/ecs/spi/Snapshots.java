package be.imgn.ecs.spi;

import java.io.DataOutput;
import java.io.IOException;

public final class Snapshots {
    private Snapshots() {}

    public static void writeString(DataOutput out, String value) throws IOException {}

    public static void writeEnum(DataOutput out, Enum<?> value) throws IOException {}
}
