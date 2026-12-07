package be.imgn.ecs.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

/// The padding of every padded runtime class and of system classes, under the default object header and under
/// compact object headers. Excluded from the unpadded build (`-Punpadded`), which has no padding.
class PaddingLayoutTest {

    @Test
    void thePaddingHoldsUnderTheDefaultHeader() throws ClassNotFoundException {
        assertThat(PaddingLayout.violations()).isEmpty();
    }

    @Test
    void thePaddingHoldsUnderCompactObjectHeaders() throws Exception {
        var entries = new ArrayList<String>();
        for (var property : List.of("jdk.module.path", "java.class.path")) {
            var value = System.getProperty(property);
            if (value != null && !value.isEmpty()) {
                entries.add(value);
            }
        }
        var java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        var process = new ProcessBuilder(
                        java,
                        "-XX:+UseCompactObjectHeaders",
                        "-cp",
                        String.join(File.pathSeparator, entries),
                        PaddingLayout.class.getName())
                .redirectErrorStream(true)
                .start();
        var output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertThat(process.waitFor(60, TimeUnit.SECONDS)).isTrue();
        assertThat(process.exitValue()).as(output).isZero();
    }
}
