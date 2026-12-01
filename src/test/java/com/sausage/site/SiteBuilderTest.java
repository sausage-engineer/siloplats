package com.sausage.site;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SiteBuilderTest {
    @TempDir
    Path projectRoot;

    @Test
    void rendersModulesAsModuleScriptTags() throws Exception {
        Path sourceRoot = projectRoot.resolve("src");
        Files.createDirectories(sourceRoot);
        Files.writeString(sourceRoot.resolve("index.md"), """
                ---
                title: Modules
                scripts:
                  - assets/classic.js
                modules:
                  - assets/main.js
                ---
                # Modules
                """);

        SiteBuilder.build(projectRoot);

        String html = Files.readString(projectRoot.resolve("target/index.html"));
        assertTrue(html.contains("<script src=\"assets/classic.js\"></script>"));
        assertTrue(html.contains("<script type=\"module\" src=\"assets/main.js\"></script>"));
        assertFalse(html.contains("<meta name=\"modules\""));
    }
}
