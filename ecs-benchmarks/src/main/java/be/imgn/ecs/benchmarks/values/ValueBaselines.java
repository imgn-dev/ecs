package be.imgn.ecs.benchmarks.values;

import static be.imgn.ecs.benchmarks.Harness.BASELINE_GROUP;
import static be.imgn.ecs.benchmarks.Harness.intern;

import be.imgn.ecs.benchmarks.BaselineContribution;
import be.imgn.ecs.benchmarks.components.Position;
import be.imgn.ecs.benchmarks.components.PositionFields;
import be.imgn.ecs.benchmarks.components.Previous;
import be.imgn.ecs.benchmarks.components.PreviousFields;
import be.imgn.ecs.benchmarks.components.Sprite;
import be.imgn.ecs.benchmarks.components.SpriteFields;
import be.imgn.ecs.benchmarks.components.Visible;
import be.imgn.ecs.benchmarks.components.VisibleFields;
import be.imgn.ecs.spi.EngineContext;
import be.imgn.ecs.spi.GeneratedSystem;
import be.imgn.ecs.spi.MemberInfo;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.inject.Inject;
import be.imgn.inject.IntoSet;
import be.imgn.inject.Provider;
import java.util.ArrayList;
import java.util.List;

/// Contributes the baselines of the milestone 6 benchmarks, so the engine matches its tables to them as to the
/// generated systems.
@IntoSet(SystemContribution.class)
final class ValueBaselines extends BaselineContribution {
    private final Baselines baselines;
    private final Provider<AlphaHost> alphaHost;
    private final Provider<CameraHost> cameraHost;
    private int next;

    @Inject
    ValueBaselines(Baselines baselines, Provider<AlphaHost> alphaHost, Provider<CameraHost> cameraHost) {
        this.baselines = baselines;
        this.alphaHost = alphaHost;
        this.cameraHost = cameraHost;
    }

    @Override
    public List<MemberInfo> members() {
        var members = new ArrayList<MemberInfo>();
        members.add(info(members.size(), Sprite.class, Position.class, Previous.class));
        members.add(info(members.size(), SpriteFields.class, PositionFields.class, PreviousFields.class));
        members.add(info(members.size(), Sprite.class, Position.class, Previous.class));
        for (var nullable = 0; nullable < 2; nullable++) {
            members.add(info(members.size(), Visible.class, Position.class));
            members.add(info(members.size(), VisibleFields.class, PositionFields.class));
            members.add(info(members.size(), Visible.class, Position.class));
        }
        return members;
    }

    @Override
    public GeneratedSystem[] create(EngineContext context) {
        next = 0;
        var alpha = alphaHost.get();
        var sprite = id(context, Sprite.class);
        var position = id(context, Position.class);
        var previous = id(context, Previous.class);
        var spriteFields = id(context, SpriteFields.class);
        var positionFields = id(context, PositionFields.class);
        var previousFields = id(context, PreviousFields.class);
        var alphas = new GeneratedSystem[] {
            new Loops.AlphaAccessor(
                    info(Sprite.class, Position.class, Previous.class), alpha, sprite, position, previous),
            new Loops.AlphaField(
                    info(SpriteFields.class, PositionFields.class, PreviousFields.class),
                    alpha,
                    spriteFields,
                    positionFields,
                    previousFields),
            new Loops.AlphaIdiomatic(
                    info(Sprite.class, Position.class, Previous.class), alpha, sprite, position, previous)
        };
        var camera = cameraHost.get();
        var visible = id(context, Visible.class);
        var visibleFields = id(context, VisibleFields.class);
        var cameras = new GeneratedSystem[2][];
        for (var nullable = 0; nullable < 2; nullable++) {
            cameras[nullable] = new GeneratedSystem[] {
                new Loops.CameraAccessor(info(Visible.class, Position.class), camera, nullable == 1, visible, position),
                new Loops.CameraField(
                        info(VisibleFields.class, PositionFields.class),
                        camera,
                        nullable == 1,
                        visibleFields,
                        positionFields),
                new Loops.CameraIdiomatic(info(Visible.class, Position.class), camera, nullable == 1, visible, position)
            };
        }
        var systems = new ArrayList<GeneratedSystem>(List.of(alphas));
        systems.addAll(List.of(cameras[0]));
        systems.addAll(List.of(cameras[1]));
        baselines.set(alphas, cameras[0], cameras[1]);
        return systems.toArray(GeneratedSystem[]::new);
    }

    private static int id(EngineContext context, Class<?> component) {
        return context.componentId(component.getName());
    }

    // The metadata of the next baseline: a distinct method name and index per baseline of this contribution.
    private SystemInfo info(Class<?>... components) {
        return info(next++, components);
    }

    private static SystemInfo info(int index, Class<?>... components) {
        var names = new String[components.length];
        for (var i = 0; i < components.length; i++) {
            names[i] = components[i].getName();
        }
        return intern(
                new SystemInfo(ValueBaselines.class.getName(), "loop" + index, index, BASELINE_GROUP, false, names));
    }
}
