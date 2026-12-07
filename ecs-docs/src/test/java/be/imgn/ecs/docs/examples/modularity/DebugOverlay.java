package be.imgn.ecs.docs.examples.modularity;

import be.imgn.ecs.Read;
import be.imgn.inject.ConditionalOnProperty;

@ConditionalOnProperty(value = "game.debug", havingValue = "true")
public class DebugOverlay {
    @Show
    void outline(@Read Position position) {}
}
