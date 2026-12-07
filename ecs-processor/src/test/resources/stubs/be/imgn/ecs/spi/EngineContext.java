package be.imgn.ecs.spi;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Query;
import be.imgn.ecs.World;

public interface EngineContext {
    int componentId(String binaryName);

    World world();

    StoreSupport stores();

    int storeComponentId(MemberInfo member, String binaryName);

    Commands commands(MemberInfo member);

    Query query(MemberInfo member, String[] all, String[] none, String[] any);

    Query query(MemberInfo member, String[] all, String[] none, String[] any, String[] changed, String[] added);

    ValueDescriptor value(String binaryName);

    boolean builds(MemberInfo member);
}
