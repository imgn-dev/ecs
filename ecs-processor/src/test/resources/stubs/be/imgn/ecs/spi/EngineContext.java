package be.imgn.ecs.spi;

import be.imgn.ecs.Commands;
import be.imgn.ecs.World;

public interface EngineContext {
    int componentId(String binaryName);

    World world();

    StoreSupport stores();

    Commands commands(MemberInfo member);
}
