package be.imgn.ecs.spi;

import java.io.DataInput;
import java.io.IOException;

public final class SnapshotInput {
    public DataInput data() {
        throw new UnsupportedOperationException();
    }

    public String readString() throws IOException {
        return null;
    }

    public Enum<?> readEnum(int column) throws IOException {
        return null;
    }
}
