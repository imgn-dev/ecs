package be.imgn.ecs.internal;

/// A padded int cell: [IntCell] without
/// padding: the unpadded build's version (`-Punpadded`).
final class PaddedInt extends IntCell {

    PaddedInt(int value) {
        super(value);
    }
}
