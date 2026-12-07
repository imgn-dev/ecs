package be.imgn.ecs.systems;

import be.imgn.ecs.components.HealthImpl;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// `Healing.heal(Health, @EntityId long)`, hand-written in the generated shape: load, call, store.
public final class HealSystem extends GeneratedSystem {
    private final Healing host;
    private final int health;
    private final HealthImpl healthImpl = new HealthImpl();

    public HealSystem(SystemInfo info, Healing host, int health) {
        super(info, host);
        this.host = host;
        this.health = health;
    }

    @Override
    public void run(float delta) {
        for (int t = 0, count = tableCount; t < count; t++) {
            var table = tables[t];
            var n = table.size();
            if (n == 0) {
                continue;
            }
            healthImpl.$attach(table, table.column(health));
            var entities = table.entities();
            for (var row = 0; row < n; row++) {
                healthImpl.$row(row);
                healthImpl.$load();
                host.heal(healthImpl, entities[row]);
                healthImpl.$store();
            }
        }
    }
}
