package be.imgn.ecs.docs.examples.changedetection;

import be.imgn.ecs.Changed;
import be.imgn.ecs.Query;

public class Wounds {
    private int wounded;

    @Display
    void count(@Changed(Health.class) Query changed) {
        wounded = changed.count();
    }

    int wounded() {
        return wounded;
    }
}
