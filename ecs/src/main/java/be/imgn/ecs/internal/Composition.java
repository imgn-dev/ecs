package be.imgn.ecs.internal;

import static java.util.Objects.requireNonNull;

import be.imgn.ecs.spi.ComponentDescriptor;
import be.imgn.ecs.spi.LayoutUse;
import be.imgn.ecs.spi.MemberInfo;
import be.imgn.ecs.spi.SystemContribution;
import be.imgn.ecs.spi.SystemInfo;
import be.imgn.ecs.spi.ValueUse;
import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

/// The members an engine builds, decided before any contribution creates one: the contributions in host-name order,
/// those whose host the host filter rejects left out and never asked anything else; then, among the members the
/// others list, those the group filter lets through.
///
/// A contribution whose [SystemContribution#hostType()] is `null`, generated before engine composition existed, is
/// a legacy one: no filter applies to it, its members are seen only once created, and none of its layouts is
/// checked.
final class Composition {

    private static final Comparator<SystemContribution> BY_HOST = Comparator.comparing(
            contribution -> requireNonNull(contribution.hostType()).getName());

    private final List<SystemContribution> included = new ArrayList<>();
    private final List<SystemContribution> legacy = new ArrayList<>();
    // Every member the included contributions list, and those built, by identity.
    private final Set<MemberInfo> listed = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<MemberInfo> built = Collections.newSetFromMap(new IdentityHashMap<>());
    private final List<SystemInfo> known = new ArrayList<>();
    private final List<SystemInfo> builtSystems = new ArrayList<>();
    private final Set<String> builtObservers = new HashSet<>();

    /// Orders the contributions and applies the host filter.
    ///
    /// @param contributions every contribution
    /// @param hosts the host filter, or `null` for none
    Composition(Collection<SystemContribution> contributions, @Nullable Predicate<? super Class<?>> hosts) {
        for (var contribution : contributions) {
            var host = contribution.hostType();
            if (host == null) {
                legacy.add(contribution);
            } else if (hosts == null || hosts.test(host)) {
                included.add(contribution);
            }
        }
        included.sort(BY_HOST);
        for (var contribution : included) {
            for (var member : contribution.members()) {
                requireNonNull(member, "A contribution's members() holds null");
                listed.add(member);
                if (member instanceof SystemInfo info) {
                    known.add(info);
                }
            }
        }
    }

    /// Decides the members built: a grouped system whose group passes the group filter; a standalone system and an
    /// observer, whose host passed.
    ///
    /// @param groups the group filter, or `null` for none
    /// @throws IllegalStateException if a group filter is set and a grouped system has no group type
    void decide(@Nullable Predicate<? super Class<? extends Annotation>> groups) {
        for (var contribution : included) {
            for (var member : contribution.members()) {
                if (member instanceof SystemInfo info && info.group() != null && groups != null) {
                    var type = info.groupType();
                    if (type == null) {
                        throw new IllegalStateException("System " + info + " has no group type, which the group"
                                + " filter is given: recompile " + info.host() + " with ecs-processor");
                    }
                    if (!groups.test(type)) {
                        continue;
                    }
                }
                built.add(member);
                if (member instanceof SystemInfo info) {
                    builtSystems.add(info);
                } else {
                    builtObservers.add(member.host() + "#" + member.method());
                }
            }
        }
    }

    /// Checks the layout every built member was compiled against with the layout of the component on the path.
    ///
    /// @param world the world, whose descriptors are on the path
    /// @throws IllegalStateException if a component has no descriptor, or another layout hash, naming the
    /// member, the component, both hashes and where the member's code comes from
    void checkLayouts(WorldImpl world) {
        for (var contribution : included) {
            var methods = builtMethods(contribution);
            for (var use : contribution.layouts()) {
                if (!methods.contains(use.method())) {
                    continue;
                }
                var host = requireNonNull(contribution.hostType());
                var descriptor = world.descriptor(use.component());
                if (descriptor == null) {
                    throw new IllegalStateException(name(host, use) + " (" + origin(host) + ") uses component "
                            + use.component() + ", which has no descriptor on the path: add its module or recompile "
                            + hint(host));
                }
                var actual = layoutHash(descriptor, use.component());
                if (actual != use.layoutHash()) {
                    throw new IllegalStateException(String.format(
                            "%s (%s) was compiled against component %s with layout 0x%016x, but %s on the path has"
                                    + " layout 0x%016x: recompile %s",
                            name(host, use),
                            origin(host),
                            use.component(),
                            use.layoutHash(),
                            use.component(),
                            actual,
                            hint(host)));
                }
            }
        }
    }

    /// Returns the value uses of the built members, and every use of the legacy contributions.
    List<ValueUse> valueUses() {
        var uses = new ArrayList<ValueUse>();
        for (var contribution : included) {
            var methods = builtMethods(contribution);
            for (var use : contribution.values()) {
                if (methods.contains(use.method())) {
                    uses.add(use);
                }
            }
        }
        for (var contribution : legacy) {
            uses.addAll(contribution.values());
        }
        return uses;
    }

    /// Answers [be.imgn.ecs.spi.EngineContext#builds(MemberInfo)].
    boolean builds(MemberInfo member) {
        requireNonNull(member, "member");
        if (!listed.contains(member)) {
            throw new IllegalArgumentException(
                    "No contribution lists " + member + " in its members(): pass one of the very instances it lists");
        }
        return built.contains(member);
    }

    /// Checks that a contribution created only members it was asked to build.
    ///
    /// @throws IllegalStateException naming the contribution and the member
    void checkCreated(SystemContribution contribution, MemberInfo member) {
        if (contribution.hostType() != null && !built.contains(member)) {
            throw new IllegalStateException(
                    "Contribution " + contribution.getClass().getName() + " created " + member
                            + ", which engine build did not decide to build: create a member only when"
                            + " EngineContext.builds answers true for the instance members() lists");
        }
    }

    /// Returns the included contributions, in host-name order, then the legacy ones.
    List<SystemContribution> contributions() {
        var all = new ArrayList<SystemContribution>(included);
        all.addAll(legacy);
        return all;
    }

    /// Tells whether a legacy contribution is present.
    boolean hasLegacy() {
        return !legacy.isEmpty();
    }

    /// Returns every system the included contributions list, built or not.
    List<SystemInfo> known() {
        return known;
    }

    /// Returns the systems built, in contribution then declaration order.
    List<SystemInfo> builtSystems() {
        return builtSystems;
    }

    /// Returns the observers built, as `host#method`.
    Set<String> builtObservers() {
        return builtObservers;
    }

    private Set<String> builtMethods(SystemContribution contribution) {
        var methods = new HashSet<String>();
        for (var member : contribution.members()) {
            if (built.contains(member)) {
                methods.add(member.method());
            }
        }
        return methods;
    }

    // A component compiled before layout hashes existed has a descriptor without the method: the default throws, and
    // once the method is abstract, the JVM throws AbstractMethodError. Both mean "recompile the component".
    private static long layoutHash(ComponentDescriptor descriptor, String component) {
        try {
            return descriptor.layoutHash();
        } catch (UnsupportedOperationException | AbstractMethodError e) {
            var type = descriptor.getClass();
            throw new IllegalStateException(
                    "Component " + component + " (" + origin(type) + ") has no layout hash: recompile " + hint(type),
                    e);
        }
    }

    private static String name(Class<?> host, LayoutUse use) {
        return host.getName() + "." + use.method();
    }

    // Where a host's code comes from: its module when named, else its code source.
    static String origin(Class<?> host) {
        var module = host.getModule();
        return module.isNamed() ? "module " + module.getName() : location(host);
    }

    private static String hint(Class<?> host) {
        var module = host.getModule();
        return module.isNamed() ? module.getName() : location(host);
    }

    private static String location(Class<?> host) {
        var source = host.getProtectionDomain().getCodeSource();
        var location = source == null ? null : source.getLocation();
        return location == null ? "an unknown location" : location.toString();
    }
}
