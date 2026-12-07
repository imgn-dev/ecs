package be.imgn.ecs.systems;

import be.imgn.ecs.components.PositionImpl;
import be.imgn.ecs.components.VelocityImpl;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.SystemInfo;

/// `Movement.move(Position, @Read Velocity, @Delta float)`, hand-written in the generated shape.
public final class MoveSystem extends GeneratedSystem {
    private final Movement host;
    private final int position;
    private final int velocity;
    private final PositionImpl positionImpl = new PositionImpl();
    private final VelocityImpl velocityImpl = new VelocityImpl();

    public MoveSystem(SystemInfo info, Movement host, int position, int velocity) {
        super(info, host);
        this.host = host;
        this.position = position;
        this.velocity = velocity;
    }

    @Override
    public void run(float delta) {
        for (int t = 0, count = tableCount; t < count; t++) {
            var table = tables[t];
            var n = table.size();
            if (n == 0) {
                continue;
            }
            positionImpl.$attach(table, table.column(position));
            velocityImpl.$attach(table, table.column(velocity));
            for (var row = 0; row < n; row++) {
                positionImpl.$row(row);
                velocityImpl.$row(row);
                host.move(positionImpl, velocityImpl, delta);
            }
        }
    }

    public int tableCount() {
        return tableCount;
    }
}
