package be.imgn.ecs.spi;

import java.util.List;

public final class SystemInfo extends MemberInfo {
    private final String group;
    private final boolean flush;
    private final List<String> components;

    public SystemInfo(String host, String method, int declarationIndex, String group, String... components) {
        this(host, method, declarationIndex, group, false, components);
    }

    public SystemInfo(
            String host, String method, int declarationIndex, String group, boolean flush, String... components) {
        super(host, method, declarationIndex);
        this.group = group;
        this.flush = flush;
        this.components = List.of(components);
    }

    public String group() {
        return group;
    }

    public boolean flush() {
        return flush;
    }

    public List<String> components() {
        return components;
    }
}
