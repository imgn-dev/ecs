package be.imgn.ecs.components;

import be.imgn.ecs.Store;
import be.imgn.ecs.spi.ColumnKind;
import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.StoreSupport;
import be.imgn.ecs.spi.Table;
import java.util.List;

/// `Inventory`'s descriptor, hand-written in the generated shape: its reference column is created as `List<?>[]`.
public final class InventoryDescriptor extends ComponentDescriptor {
    public InventoryDescriptor() {
        super(Inventory.class, ColumnKind.REFERENCE);
    }

    @Override
    public long layoutHash() {
        return 0x5eed000000000003L;
    }

    @Override
    public Object newValue() {
        return new InventoryImpl();
    }

    @Override
    public void copyIn(Object value, Table table, int column, int row) {
        InventoryImpl.$copyIn((Inventory) value, table, column, row);
    }

    @Override
    public void copyOut(Table table, int column, int row, Object into) {
        InventoryImpl.$copyOut(table, column, row, (Inventory) into);
    }

    @Override
    public Store<?> newStore(StoreSupport support, int componentId) {
        return new InventoryStore(support, componentId, false, null);
    }

    @Override
    public Object[] newReferenceColumn(int column, int capacity) {
        if (column == 0) {
            return new List<?>[capacity];
        }
        throw new IllegalArgumentException("Not a reference column: " + column);
    }
}
