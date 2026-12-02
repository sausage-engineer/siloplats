package com.sausage.site;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    @Test
    void rendersManifestsAsManifestLinkTags() throws Exception {
        Path sourceRoot = projectRoot.resolve("src");
        Files.createDirectories(sourceRoot);
        Files.writeString(sourceRoot.resolve("index.md"), """
                ---
                title: Manifest
                manifests:
                  - manifest.webmanifest
                ---
                # Manifest
                """);

        SiteBuilder.build(projectRoot);

        String html = Files.readString(projectRoot.resolve("target/index.html"));
        assertTrue(html.contains("<link rel=\"manifest\" href=\"/manifest.webmanifest\">"));
        assertFalse(html.contains("<meta name=\"manifests\""));
    }

    @Test
    void usesSiloDirectoryAsBaseHrefForEveryPageDepth() throws Exception {
        Path siloRoot = projectRoot.resolve("src/holiday-app");
        Files.createDirectories(siloRoot.resolve("subfolder"));
        Files.writeString(siloRoot.resolve("index.md"), "# Home");
        Files.writeString(siloRoot.resolve("subfolder/nested.md"), "# Nested");

        SiteBuilder.build(projectRoot);

        String rootPage = Files.readString(projectRoot.resolve("target/holiday-app/index.html"));
        String nestedPage = Files.readString(projectRoot.resolve("target/holiday-app/subfolder/nested.html"));
        assertTrue(rootPage.contains("<base href=\"/holiday-app/\">"));
        assertTrue(nestedPage.contains("<base href=\"/holiday-app/\">"));
    }

    @Test
    void servesModuleJavaScriptWithAJavaScriptMimeType() {
        assertEquals(
                "application/javascript; charset=utf-8",
                SiteBuilder.guessContentType(Path.of("assets/main.mjs")));
    }

    @Test
    void servesWebManifestsWithAManifestMimeType() {
        assertEquals(
                "application/manifest+json; charset=utf-8",
                SiteBuilder.guessContentType(Path.of("manifest.webmanifest")));
    }
}
