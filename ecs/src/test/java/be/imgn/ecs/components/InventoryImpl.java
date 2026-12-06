package be.imgn.ecs.components;

import be.imgn.ecs.spi.Columns;
import be.imgn.ecs.spi.Table;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.List;

/// `Inventory`'s implementation, hand-written in the generated shape. The private field goes through a `VarHandle`,
/// which takes and returns the erasure, so the column keeps the wildcard form and needs no unchecked cast.
public final class InventoryImpl extends Inventory {
    private static final VarHandle ITEMS;

    static {
        try {
            ITEMS = MethodHandles.privateLookupIn(Inventory.class, MethodHandles.lookup())
                    .findVarHandle(Inventory.class, "items", List.class);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private List<?>[] c0;
    private int row;

    public InventoryImpl() {
        c0 = new List<?>[1];
        super();
    }

    public void $attach(Table table, int first) {
        c0 = (List<?>[]) table.references(first);
    }

    public void $attach(Columns columns, int first) {
        c0 = (List<?>[]) columns.references(first);
    }

    public void $copyTo(Inventory into) {
        ITEMS.set(into, c0[row]);
    }

    public void $row(int row) {
        this.row = row;
    }

    public void $load() {
        ITEMS.set((Inventory) this, c0[row]);
    }

    public void $store() {
        c0[row] = (List<?>) ITEMS.get((Inventory) this);
    }

    static void $copyIn(Inventory value, Table table, int first, int row) {
        table.references(first)[row] = (List<?>) ITEMS.get(value);
    }

    static void $copyOut(Table table, int first, int row, Inventory into) {
        ITEMS.set(into, (List<?>) table.references(first)[row]);
    }
}
