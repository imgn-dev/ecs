package be.imgn.ecs.docs.examples.parallelism;

import be.imgn.ecs.After;
import be.imgn.ecs.Reads;
import be.imgn.inject.Inject;

public class Publishing {
    private final ScoreBoard board;

    @Inject
    public Publishing(ScoreBoard board) {
        this.board = board;
    }

    @Sim
    @After(Scoring.class)
    @Reads(ScoreBoard.class)
    void publish() {
        board.publish();
    }
}
