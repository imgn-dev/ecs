package be.imgn.ecs.spi;

import java.util.Arrays;

public abstract class GeneratedSystem {
    protected Table[] tables = new Table[8];
    protected int tableCount;
    final SystemInfo info;

    protected GeneratedSystem(SystemInfo info) {
        this.info = info;
    }

    public final void addTable(Table table) {
        if (tableCount == tables.length) {
            tables = Arrays.copyOf(tables, tableCount * 2);
        }
        tables[tableCount++] = table;
    }

    public abstract void run(float delta);
}
