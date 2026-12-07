package be.imgn.ecs.spi;

import be.imgn.ecs.Commands;
import java.util.Arrays;

public abstract class GeneratedSystem {
    protected Table[] tables = new Table[8];
    protected int tableCount;
    final SystemInfo info;
    final Object host;

    protected GeneratedSystem(SystemInfo info, Object host) {
        this.info = info;
        this.host = host;
    }

    public final SystemInfo info() {
        return info;
    }

    public final void addTable(Table table) {
        if (tableCount == tables.length) {
            tables = Arrays.copyOf(tables, tableCount * 2);
        }
        tables[tableCount++] = table;
    }

    public final int tableCount() {
        return tableCount;
    }

    public final Table table(int index) {
        return tables[index];
    }

    protected final int begin() {
        return 0;
    }

    protected final int since() {
        return 0;
    }

    public GeneratedSystem newWorkerInstance(EngineContext context) {
        throw new UnsupportedOperationException();
    }

    public boolean openNode(float delta) {
        throw new UnsupportedOperationException();
    }

    public void prepareChunks(GeneratedSystem primary) {
        throw new UnsupportedOperationException();
    }

    public void run(Table table, int fromRow, int toRow, Commands chunkCommands) {
        throw new UnsupportedOperationException();
    }

    public abstract void run(float delta);
}
