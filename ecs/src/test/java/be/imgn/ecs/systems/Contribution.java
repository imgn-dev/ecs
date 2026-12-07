package be.imgn.ecs.systems;

import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.LayoutUse;
import be.imgn.ecs.spi.MemberInfo;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.ecs.spi.SystemInfo;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

/// A contribution listing the members a test gives it and creating whatever systems the test creates from them.
///
/// Its host type is this class whatever host its members name, so no host filter tells its members apart; it
/// declares no layout, so engine build checks none.
public final class Contribution extends SystemContribution {
    private final List<MemberInfo> members;
    private final Function<EngineContext, GeneratedSystem[]> systems;

    /// Creates a contribution listing `members`, whose `create` returns what `systems` creates: the systems of these
    /// very infos.
    public Contribution(List<? extends MemberInfo> members, Function<EngineContext, GeneratedSystem[]> systems) {
        this.members = List.copyOf(members);
        this.systems = systems;
    }

    /// Creates a contribution listing one system's info.
    public Contribution(SystemInfo info, Function<EngineContext, GeneratedSystem[]> systems) {
        this(List.of(info), systems);
    }

    /// Creates a contribution of systems created already.
    public static Contribution of(GeneratedSystem... systems) {
        return new Contribution(
                Arrays.stream(systems).map(GeneratedSystem::info).toList(), context -> systems.clone());
    }

    @Override
    public GeneratedSystem[] create(EngineContext context) {
        return systems.apply(context);
    }

    @Override
    public Class<?> hostType() {
        return Contribution.class;
    }

    @Override
    public List<MemberInfo> members() {
        return members;
    }

    @Override
    public List<LayoutUse> layouts() {
        return List.of();
    }
}
