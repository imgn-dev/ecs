package be.imgn.ecs.spi;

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

    public final void addTable(Table table) {
        if (tableCount == tables.length) {
            tables = Arrays.copyOf(tables, tableCount * 2);
        }
        tables[tableCount++] = table;
    }

    protected final int begin() {
        return 0;
    }

    protected final int since() {
        return 0;
    }

    public abstract void run(float delta);
}
