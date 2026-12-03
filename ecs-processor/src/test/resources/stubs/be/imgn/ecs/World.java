package be.imgn.ecs;

public interface World {
    long create();

    void destroy(long entity);

    void add(long entity, Object component);

    void remove(long entity, Class<?> component);

    boolean has(long entity, Class<?> component);

    boolean isAlive(long entity);

    int entityCount();

    <C> C newValue(Class<C> component);
}
