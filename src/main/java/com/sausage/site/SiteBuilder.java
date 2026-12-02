package com.sausage.site;

import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.ast.Node;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.sun.net.httpserver.HttpServer;

public final class SiteBuilder {
    private static final Pattern FRONT_MATTER_PATTERN = Pattern.compile("^---\\R(.*?)\\R---\\R?", Pattern.DOTALL);

    private SiteBuilder() {
    }

    public static void build(Path projectRoot) throws IOException {
        Path normalizedProjectRoot = projectRoot.toAbsolutePath().normalize();
        Path outputRoot = normalizedProjectRoot.resolve("target");
        cleanOutputDirectory(outputRoot);
        Files.createDirectories(outputRoot);

        Path contentRoot = normalizedProjectRoot.resolve("src");
        if (!Files.exists(contentRoot)) {
            contentRoot = normalizedProjectRoot;
        }

        List<Path> markdownFiles = Files.walk(contentRoot)
                .filter(path -> path.toString().endsWith(".md"))
                .filter(path -> !path.startsWith(outputRoot))
                .filter(path -> !path.startsWith(normalizedProjectRoot.resolve("lib")))
                .sorted()
                .toList();

        Set<String> copiedSilos = new HashSet<>();
        for (Path markdownFile : markdownFiles) {
            SiloContext silo = resolveSiloContext(normalizedProjectRoot, markdownFile);
            if (copiedSilos.add(silo.name())) {
                copySiloResources(silo.resourceRoot(), silo.resourceOutputRoot());
            }
            Page page = parsePage(markdownFile);
            String relativeInput = silo.siloRoot().relativize(markdownFile).toString();
            String outputRelative = relativeInput.replaceFirst("\\.md$", ".html");
            Path outputFile = silo.outputRoot().resolve(outputRelative);
            Files.createDirectories(outputFile.getParent());

            StringBuilder cssLinks = new StringBuilder();
            StringBuilder manifestLinks = new StringBuilder();
            StringBuilder jsTags = new StringBuilder();

            for (String libraryName : page.libraries()) {
                copyLibraryAssets(normalizedProjectRoot, silo.resourceOutputRoot(), libraryName);
            }

            for (String stylesheet : page.stylesheets()) {
                cssLinks.append("<link rel=\"stylesheet\" href=\"")
                        .append(escapeHtml(stylesheet.replace('\\', '/')))
                        .append("\">\n");
            }
            for (String manifest : page.manifests()) {
                String manifestHref = "/" + manifest.replace('\\', '/').replaceFirst("^/+", "");
                manifestLinks.append("<link rel=\"manifest\" href=\"")
                        .append(escapeHtml(manifestHref))
                        .append("\">\n");
            }
            for (String script : page.scripts()) {
                jsTags.append("<script src=\"")
                        .append(escapeHtml(script.replace('\\', '/')))
                        .append("\"></script>\n");
            }
            for (String module : page.modules()) {
                jsTags.append("<script type=\"module\" src=\"")
                        .append(escapeHtml(module.replace('\\', '/')))
                        .append("\"></script>\n");
            }

            String renderedBody = renderMarkdown(page.body());
            StringBuilder mounts = new StringBuilder();
            for (String mount : page.mounts()) {
                mounts.append("<div id=\"").append(escapeHtml(mount)).append("\"></div>\n");
            }

            String title = page.metadata().getOrDefault("title", markdownFile.getFileName().toString().replaceFirst("\\.md$", ""));
            String metadataHead = buildHeadMetadata(page.metadata());
            String baseHref = "/" + silo.name() + "/";

            String html = "<!DOCTYPE html>\n"
                    + "<html lang=\"en\">\n"
                    + "<head>\n"
                    + "  <base href=\"" + baseHref + "\">\n"
                    + "  <meta charset=\"UTF-8\">\n"
                    + "  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n"
                    + "  <title>" + escapeHtml(title) + "</title>\n"
                    + metadataHead
                    + cssLinks
                    + manifestLinks
                    + "</head>\n"
                    + "<body>\n"
                    + "  <main class=\"container\">\n"
                    + renderedBody
                    + mounts
                    + "  </main>\n"
                    + jsTags
                    + "</body>\n"
                    + "</html>\n";

            Files.writeString(outputFile, html, StandardCharsets.UTF_8);
        }

        System.out.println("Built site to " + outputRoot.toAbsolutePath());
    }

    public static void preview(Path projectRoot) throws Exception {
        build(projectRoot);
        Path outputRoot = projectRoot.resolve("target");
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);
        server.createContext("/", exchange -> {
            String requestPath = exchange.getRequestURI().getPath();
            Path file = outputRoot.resolve(requestPath.substring(1).replace('/', FileSystems.getDefault().getSeparator().charAt(0)));
            if (file.toString().equals(outputRoot.toString()) || requestPath.equals("/")) {
                file = outputRoot.resolve("index.html");
            }
            if (Files.isDirectory(file)) {
                file = file.resolve("index.html");
            }
            if (Files.exists(file) && !Files.isDirectory(file)) {
                String contentType = guessContentType(file);
                exchange.getResponseHeaders().set("Content-Type", contentType);
                byte[] bytes = Files.readAllBytes(file);
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            } else {
                byte[] body = "404 Not Found".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(404, body.length);
                exchange.getResponseBody().write(body);
            }
            exchange.close();
        });
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        System.out.println("Preview server running at http://localhost:8080");
        System.out.println("Press Ctrl+C to stop.");
        Thread.currentThread().join();
    }

    private static String buildHeadMetadata(Map<String, String> metadata) {
        StringBuilder out = new StringBuilder();
        for (Map.Entry<String, String> entry : metadata.entrySet()) {
            String key = entry.getKey();
            if (key.equals("title")
                    || key.equals("libraries")
                    || key.equals("scripts")
                    || key.equals("modules")
                    || key.equals("stylesheets")
                    || key.equals("manifests")
                    || key.equals("mounts")
                    || key.equals("draft")) {
                continue;
            }
            out.append("  <meta name=\"" + escapeHtml(key) + "\" content=\"" + escapeHtml(entry.getValue()) + "\">\n");
        }
        return out.toString();
    }

    private static void copyLibraryAssets(Path projectRoot, Path outputDirectory, String libraryName) throws IOException {
        Path libraryRoot = projectRoot.resolve("lib").resolve(libraryName);
        Path outputLibraryDir = outputDirectory.resolve("lib").resolve(libraryName);

        if (!Files.isDirectory(libraryRoot)) {
            throw new IOException("Library '" + libraryName + "' was not found in " + projectRoot.resolve("lib"));
        }
        copyDirectory(libraryRoot, outputLibraryDir);
    }

    private static void copySiloResources(Path resourceRoot, Path outputRoot) throws IOException {
        if (!Files.isDirectory(resourceRoot)) {
            return;
        }
        try (var stream = Files.walk(resourceRoot)) {
            for (Path path : stream.toList()) {
                if (Files.isDirectory(path) || path.toString().endsWith(".md")) {
                    continue;
                }
                Path relative = resourceRoot.relativize(path);
                Path targetPath = outputRoot.resolve(relative);
                Files.createDirectories(targetPath.getParent());
                Files.copy(path, targetPath, StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    private static void cleanOutputDirectory(Path outputRoot) throws IOException {
        if (!Files.exists(outputRoot)) {
            return;
        }
        try (var stream = Files.walk(outputRoot)) {
            var paths = stream.sorted(Comparator.reverseOrder()).toList();
            for (Path path : paths) {
                if (!path.equals(outputRoot)) {
                    Files.deleteIfExists(path);
                }
            }
        }
    }

    private static void copyDirectory(Path source, Path target) throws IOException {
        Files.createDirectories(target);
        try (var stream = Files.walk(source)) {
            for (Path path : stream.toList()) {
                Path relative = source.relativize(path);
                Path targetPath = target.resolve(relative.toString().replace('\\', '/'));
                if (Files.isDirectory(path)) {
                    Files.createDirectories(targetPath);
                } else {
                    Files.createDirectories(targetPath.getParent());
                    Files.copy(path, targetPath, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }

    private static Page parsePage(Path markdownFile) throws IOException {
        String content = Files.readString(markdownFile, StandardCharsets.UTF_8);
        String body = content;
        Map<String, String> metadata = new HashMap<>();
        Matcher matcher = FRONT_MATTER_PATTERN.matcher(content);
        if (matcher.find()) {
            String frontMatter = matcher.group(1);
            body = content.substring(matcher.end());
            for (String line : frontMatter.split("\\R")) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                if (trimmed.startsWith("- ")) {
                    continue;
                }
                int idx = trimmed.indexOf(':');
                if (idx > 0) {
                    String key = trimmed.substring(0, idx).trim();
                    String value = trimmed.substring(idx + 1).trim();
                    if (value.isEmpty()) {
                        metadata.put(key, "");
                    } else {
                        metadata.put(key, value.replace("\"", ""));
                    }
                }
            }
            List<String> libs = new ArrayList<>();
            List<String> scripts = new ArrayList<>();
            List<String> modules = new ArrayList<>();
            List<String> stylesheets = new ArrayList<>();
            List<String> manifests = new ArrayList<>();
            List<String> mounts = new ArrayList<>();
            List<String> current = null;
            String currentKey = null;
            for (String line : frontMatter.split("\\R")) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                if (trimmed.startsWith("- ")) {
                    if (current != null) {
                        current.add(trimmed.substring(2).trim());
                    }
                    continue;
                }
                int idx = trimmed.indexOf(':');
                if (idx > 0) {
                    currentKey = trimmed.substring(0, idx).trim();
                    String value = trimmed.substring(idx + 1).trim();
                    if (value.isEmpty()) {
                        if ("libraries".equals(currentKey)) {
                            current = libs;
                        } else if ("scripts".equals(currentKey)) {
                            current = scripts;
                        } else if ("modules".equals(currentKey)) {
                            current = modules;
                        } else if ("stylesheets".equals(currentKey)) {
                            current = stylesheets;
                        } else if ("manifests".equals(currentKey)) {
                            current = manifests;
                        } else if ("mounts".equals(currentKey)) {
                            current = mounts;
                        } else {
                            current = null;
                        }
                    } else {
                        current = null;
                    }
                }
            }
            metadata.put("libraries", String.join(",", libs));
            metadata.put("scripts", String.join(",", scripts));
            metadata.put("modules", String.join(",", modules));
            metadata.put("stylesheets", String.join(",", stylesheets));
            metadata.put("manifests", String.join(",", manifests));
            metadata.put("mounts", String.join(",", mounts));
        }

        List<String> libraries = commaSeparatedValues(metadata, "libraries");
        List<String> scripts = commaSeparatedValues(metadata, "scripts");
        List<String> modules = commaSeparatedValues(metadata, "modules");
        List<String> stylesheets = commaSeparatedValues(metadata, "stylesheets");
        List<String> manifests = commaSeparatedValues(metadata, "manifests");
        List<String> mounts = commaSeparatedValues(metadata, "mounts");
        return new Page(body, metadata, libraries, scripts, modules, stylesheets, manifests, mounts);
    }

    private static List<String> commaSeparatedValues(Map<String, String> metadata, String key) {
        String raw = metadata.get(key);
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .toList();
    }

    private static String renderMarkdown(String markdown) {
        Parser parser = Parser.builder().build();
        Node document = parser.parse(markdown);
        return HtmlRenderer.builder().build().render(document);
    }

    private static String escapeHtml(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    static String guessContentType(Path file) {
        String name = file.getFileName().toString().toLowerCase();
        if (name.endsWith(".html")) return "text/html; charset=utf-8";
        if (name.endsWith(".css")) return "text/css; charset=utf-8";
        if (name.endsWith(".js") || name.endsWith(".mjs")) return "application/javascript; charset=utf-8";
        if (name.endsWith(".json")) return "application/json; charset=utf-8";
        if (name.endsWith(".webmanifest")) return "application/manifest+json; charset=utf-8";
        if (name.endsWith(".csv")) return "text/csv; charset=utf-8";
        if (name.endsWith(".yaml") || name.endsWith(".yml")) return "application/yaml; charset=utf-8";
        if (name.endsWith(".png")) return "image/png";
        if (name.endsWith(".jpg") || name.endsWith(".jpeg")) return "image/jpeg";
        if (name.endsWith(".svg")) return "image/svg+xml";
        return "application/octet-stream";
    }

    private static SiloContext resolveSiloContext(Path projectRoot, Path markdownFile) {
        Path file = markdownFile.toAbsolutePath().normalize();
        Path srcRoot = projectRoot.resolve("src").toAbsolutePath().normalize();
        if (!Files.exists(srcRoot)) {
            srcRoot = projectRoot.toAbsolutePath().normalize();
        }

        Path relative = srcRoot.relativize(file);
        String siloName;
        Path siloRoot;
        Path resourceRoot;

        if (relative.getNameCount() == 1) {
            siloName = "springboard";
            siloRoot = srcRoot;
            resourceRoot = srcRoot.resolve("springboard");
            return new SiloContext(siloName, siloRoot, resourceRoot,
                    projectRoot.resolve("target").normalize(),
                    projectRoot.resolve("target").resolve("springboard").normalize());
        } else {
            siloName = relative.getName(0).toString();
            siloRoot = srcRoot.resolve(siloName).normalize();
            resourceRoot = siloRoot;
        }

        Path outputRoot = projectRoot.resolve("target").resolve(siloName).normalize();
        return new SiloContext(siloName, siloRoot, resourceRoot, outputRoot, outputRoot);
    }

    public record Page(String body, Map<String, String> metadata, List<String> libraries, List<String> scripts,
            List<String> modules, List<String> stylesheets, List<String> manifests, List<String> mounts) {
    }

    private record SiloContext(String name, Path siloRoot, Path resourceRoot, Path outputRoot,
            Path resourceOutputRoot) {
    }
}
