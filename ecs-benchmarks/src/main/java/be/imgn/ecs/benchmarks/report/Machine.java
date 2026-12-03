package be.imgn.ecs.benchmarks.report;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/// The machine a report was measured on: JVM, CPU, core count, OS and any virtualization layer.
///
/// @param jvm the JVM's name and version
/// @param cpu the CPU, as far as the OS describes it
/// @param cores the available processors
/// @param os the OS name, version and architecture
/// @param virtualization the virtualization layer detected, or "none detected"
/// @param vectorWidth the widest SIMD extension the CPU reports
record Machine(String jvm, String cpu, int cores, String os, String virtualization, String vectorWidth) {

    private static final String APPLE_IMPLEMENTER = "0x61";

    static Machine current() {
        var cpuInfo = cpuInfo();
        var osVersion = System.getProperty("os.version", "");
        return new Machine(
                System.getProperty("java.vm.name") + " " + Runtime.version() + " (" + System.getProperty("java.vendor")
                        + ")",
                cpu(cpuInfo),
                Runtime.getRuntime().availableProcessors(),
                System.getProperty("os.name") + " " + osVersion + " " + System.getProperty("os.arch"),
                virtualization(osVersion, cpuInfo),
                vectorWidth(cpuInfo));
    }

    boolean isAarch64() {
        return os.endsWith("aarch64");
    }

    /// The report section naming the machine.
    String markdown() {
        return "## Machine\n\n- JVM: " + jvm + "\n- CPU: " + cpu + ", SIMD: " + vectorWidth + "\n- Cores: " + cores
                + "\n- OS: " + os + "\n- Virtualization: " + virtualization + "\n\n";
    }

    boolean isX86WithAvx2() {
        return vectorWidth.startsWith("AVX");
    }

    private static List<String> cpuInfo() {
        try {
            return Files.readAllLines(Path.of("/proc/cpuinfo"));
        } catch (IOException e) {
            return List.of();
        }
    }

    private static String field(List<String> cpuInfo, String name) {
        return cpuInfo.stream()
                .filter(line -> line.startsWith(name))
                .map(line -> line.substring(line.indexOf(':') + 1).strip())
                .findFirst()
                .orElse("");
    }

    private static String cpu(List<String> cpuInfo) {
        var model = field(cpuInfo, "model name");
        if (!model.isEmpty()) {
            return model;
        }
        var implementer = field(cpuInfo, "CPU implementer");
        if (implementer.equals(APPLE_IMPLEMENTER)) {
            return "Apple silicon (CPU implementer " + implementer + ")";
        }
        return implementer.isEmpty() ? "unknown" : "CPU implementer " + implementer;
    }

    private static String virtualization(String osVersion, List<String> cpuInfo) {
        if (osVersion.toLowerCase(Locale.ROOT).contains("orbstack")) {
            return "OrbStack Linux VM";
        }
        var flags = " " + field(cpuInfo, "flags") + " ";
        return flags.contains(" hypervisor ") ? "virtual machine (hypervisor flag)" : "none detected";
    }

    private static String vectorWidth(List<String> cpuInfo) {
        var flags = " " + field(cpuInfo, "flags") + " " + field(cpuInfo, "Features") + " ";
        if (flags.contains(" avx512f ")) {
            return "AVX-512";
        }
        if (flags.contains(" avx2 ")) {
            return "AVX2";
        }
        if (flags.contains(" sve ")) {
            return "SVE";
        }
        return flags.contains(" asimd ") ? "NEON (128-bit)" : "unknown";
    }
}
