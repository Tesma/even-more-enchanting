package io.github.tesma.evenmoreenchanting.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Keeps mod loader and client-only code out of {@code core}. See decision D2 in docs/decisions.md. */
class CoreBoundaryTest {
    private static final Path CORE =
            Path.of(System.getProperty("evenmoreenchanting.mainSources"), "io/github/tesma/evenmoreenchanting/core");
    private static final List<String> FORBIDDEN = List.of("net.neoforged.", "net.fabricmc.", "net.minecraft.client.");

    @Test
    void coreDoesNotUseLoaderOrClientCode() throws IOException {
        List<Path> files;
        try (Stream<Path> paths = Files.walk(CORE)) {
            files = paths.filter(path -> path.toString().endsWith(".java")).toList();
        }
        assertFalse(files.isEmpty(), "No source files found in " + CORE);

        List<String> violations = new ArrayList<>();
        for (Path file : files) {
            String source = Files.readString(file);
            for (String name : FORBIDDEN) {
                if (source.contains(name)) {
                    violations.add(CORE.relativize(file) + " uses " + name);
                }
            }
        }
        assertEquals(List.of(), violations);
    }
}
