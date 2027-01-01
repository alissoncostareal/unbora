package com.unbora.api.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class DotenvLoaderTest {

    @TempDir
    Path root;

    @Test
    void findsTheFileFromTheRepositoryRootAndFromTheBackendFolder() throws Exception {
        Path backend = Files.createDirectory(root.resolve("backend"));
        assertNull(DotenvLoader.find(root.toFile()));

        File env = Files.writeString(backend.resolve(".env"), "A=1").toFile();

        assertEquals(env, DotenvLoader.find(root.toFile()));
        assertEquals(env, DotenvLoader.find(backend.toFile()));
    }

    @Test
    void systemVariableWinsOverTheFile() {
        assertEquals("servidor", DotenvLoader.pick("servidor", "arquivo"));
        assertEquals("arquivo", DotenvLoader.pick(" ", "arquivo"));
        assertEquals("arquivo", DotenvLoader.pick(null, "arquivo"));
    }
}
