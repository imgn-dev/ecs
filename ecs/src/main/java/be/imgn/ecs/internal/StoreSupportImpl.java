package be.imgn.ecs.internal;

import be.imgn.ecs.Commands;
import be.imgn.ecs.spi.StoreSupport;
import be.imgn.ecs.spi.Table;

/// The world's side of the generated stores.
final class StoreSupportImpl extends StoreSupport {

    private static final ApiAccess.CommandsAccess COMMANDS = ApiAccess.commands();

    private final WorldImpl world;

    StoreSupportImpl(WorldImpl world) {
        this.world = world;
    }

    @Override
    public long locate(long entity) {
        return world.locate(entity);
    }

    @Override
    public Table table(int tableId) {
        return world.tables().get(tableId);
    }

    @Override
    public IllegalArgumentException missing(long entity, int componentId) {
        return new IllegalArgumentException(
                "Entity " + entity + " lacks component " + world.componentName(componentId));
    }

    @Override
    public boolean has(long entity, int componentId) {
        return world.hasComponent(entity, componentId);
    }

    @Override
    public Table record(Commands commands, long entity, int componentId) {
        return COMMANDS.buffer(commands).recordAdd(entity, componentId);
    }

    @Override
    public void unrecord(Commands commands) {
        COMMANDS.buffer(commands).unrecord();
    }

    @Override
    public void recordRemove(Commands commands, long entity, int componentId) {
        COMMANDS.buffer(commands).recordRemove(entity, componentId);
    }

    @Override
    public void checkReference(Commands commands, long handle) {
        COMMANDS.buffer(commands).checkProvisional(handle);
    }

    @Override
    public long firstSource(int componentId, long target) {
        return world.firstSource(componentId, target);
    }

    @Override
    public long nextSource(int componentId, long source) {
        return world.nextSource(componentId, source);
    }

    @Override
    public Object defaults(int componentId) {
        return world.defaults(componentId);
    }

    @Override
    public void addValue(long entity, int componentId, Object value) {
        world.checkAlive(entity);
        world.startCall();
        world.addValue(entity, componentId, value);
        world.endCall();
    }

    @Override
    public void addDefault(long entity, int componentId) {
        world.checkNotRelationship(componentId);
        world.checkAlive(entity);
        world.startCall();
        world.addValue(entity, componentId, world.defaults(componentId));
        world.endCall();
    }

    @Override
    public void remove(long entity, int componentId) {
        world.checkAlive(entity);
        world.startCall();
        world.removeComponent(entity, componentId);
        world.endCall();
    }

    @Override
    public boolean observing() {
        return world.observing();
    }

    @Override
    public boolean ticking() {
        return world.ticking();
    }

    @Override
    public boolean frozen() {
        return world.frozen();
    }

    /// Advances the world's change counter.
    int advanceCounter() {
        return advance();
    }

    /// Makes the world's change counter atomic, once the engine has workers.
    void concurrent() {
        concurrentCounter();
    }

    /// Sets the world's change counter, for tests of the clamp and the wrap-around.
    void seedCounter(int value) {
        seed(value);
    }
}
