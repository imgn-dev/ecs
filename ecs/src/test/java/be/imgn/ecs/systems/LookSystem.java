package be.imgn.ecs.systems;

import be.imgn.ecs.components.InventoryImpl;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// `Looting.look(@Read Inventory)`, hand-written in the generated shape: load, call, no store.
public final class LookSystem extends GeneratedSystem {
    private final Looting host;
    private final int inventory;
    private final InventoryImpl inventoryImpl = new InventoryImpl();

    public LookSystem(SystemInfo info, Looting host, int inventory) {
        super(info, host);
        this.host = host;
        this.inventory = inventory;
    }

    @Override
    public void run(float delta) {
        for (int t = 0, count = tableCount; t < count; t++) {
            var table = tables[t];
            var n = table.size();
            if (n == 0) {
                continue;
            }
            inventoryImpl.$attach(table, table.column(inventory));
            for (var row = 0; row < n; row++) {
                inventoryImpl.$row(row);
                inventoryImpl.$load();
                host.look(inventoryImpl);
            }
        }
    }
}
