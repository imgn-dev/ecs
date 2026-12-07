package be.imgn.ecs.spi;

import java.util.List;

public abstract class SystemContribution {
    public abstract GeneratedSystem[] create(EngineContext context);

    public List<ValueUse> values() {
        return List.of();
    }

    public GeneratedObserver[] observers(EngineContext context) {
        return new GeneratedObserver[0];
    }

    public Class<?> hostType() {
        throw new UnsupportedOperationException();
    }

    public List<MemberInfo> members() {
        return List.of();
    }

    public List<LayoutUse> layouts() {
        return List.of();
    }
}
