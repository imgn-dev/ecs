package be.imgn.ecs.spi;

public abstract class SystemContribution {
    public abstract GeneratedSystem[] create(EngineContext context);
}
