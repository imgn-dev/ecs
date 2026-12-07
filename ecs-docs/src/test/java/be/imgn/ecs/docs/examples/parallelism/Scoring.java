package be.imgn.ecs.docs.examples.parallelism;

import be.imgn.ecs.Read;
import be.imgn.ecs.Writes;
import be.imgn.inject.Inject;

public class Scoring {
    private final ScoreBoard board;

    @Inject
    public Scoring(ScoreBoard board) {
        this.board = board;
    }

    @Sim
    @Writes(ScoreBoard.class)
    void count(@Read Health health) {
        board.add(health.points());
    }
}
