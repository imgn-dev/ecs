package be.imgn.ecs.docs.examples.serialization;

import be.imgn.ecs.World;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

final class SaveGame {
    private SaveGame() {}

    static void save(World world, Path path) throws IOException {
        try (var out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(path)))) {
            world.writeSnapshot(out);
        }
    }

    static void load(World world, Path path) throws IOException {
        try (var in = new DataInputStream(new BufferedInputStream(Files.newInputStream(path)))) {
            world.readSnapshot(in);
        }
    }
}
