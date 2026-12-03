package be.imgn.ecs.spi;

import java.util.List;

public final class SystemInfo extends MemberInfo {
    private final String group;
    private final List<String> components;

    public SystemInfo(String host, String method, int declarationIndex, String group, String... components) {
        super(host, method, declarationIndex);
        this.group = group;
        this.components = List.of(components);
    }

    public String group() {
        return group;
    }

    public List<String> components() {
        return components;
    }
}
