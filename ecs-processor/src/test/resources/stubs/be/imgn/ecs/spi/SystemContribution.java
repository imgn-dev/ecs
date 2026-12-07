package be.imgn.ecs.spi;

import java.util.List;

public abstract class SystemContribution {
    public abstract GeneratedSystem[] create(EngineContext context);

    public List<ValueUse> values() {
        return List.of();
    }
}
