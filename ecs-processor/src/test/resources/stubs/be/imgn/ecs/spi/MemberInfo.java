package be.imgn.ecs.spi;

public abstract sealed class MemberInfo permits SystemInfo, ObserverInfo {
    private final String host;
    private final String method;
    private final int declarationIndex;

    MemberInfo(String host, String method, int declarationIndex) {
        this.host = host;
        this.method = method;
        this.declarationIndex = declarationIndex;
    }

    public final String host() {
        return host;
    }

    public final String method() {
        return method;
    }

    public final int declarationIndex() {
        return declarationIndex;
    }
}
