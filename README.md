# siloplats

A Java 25 static site generator that turns Markdown files into simple HTML pages.

## Quick start

1. Build the application:
   ```bash
   mvn package
   ```

2. Build a site from a project directory:
   ```bash
   java -jar target/siloplats-0.1.0.jar build demo-site
   ```

3. Preview locally:
   ```bash
   java -jar target/siloplats-0.1.0.jar preview demo-site
   ```

The build output defaults to `<project-root>/target`.

The site is treated as a collection of top-level silos. Each silo is a self-contained sub-site rooted at its own top-level folder under `src/`, such as `src/my-app/`, `src/docs/`, or `src/marketing/`. The project root contains the shared `lib/` package registry, whose named folders may be copied into any silo during the build. Silo-local resources remain with the silo under `src/<silo>/`. Generated output lands under `target/<silo>/...` with the requested libraries copied into the silo's `lib/` directory.

Each generated HTML page includes a base tag that resolves to its resource scope. Pages in an ordinary silo use the silo's directory name followed by a trailing slash, such as `<base href="holiday-app/">`, regardless of page depth. Root-level pages use `<base href="springboard/">`. That allows `lib/bootstrap/css/bootstrap.css` and other resource paths to resolve consistently without repeating relative path logic in front matter.

Markdown files directly under `src/` stay at the site root and compile directly into `target/`. Their local resources come from `src/springboard/` and their `libraries` resolve against the shared root `lib/` registry. Those resources copy under `target/springboard/`, and the generated root HTML uses `<base href="springboard/">` so relative resource paths resolve there.

## Project layout

- `src/my-app/` or another top-level folder under `src/` is a silo root; each silo is a standalone sub-site
- the project root contains the shared `lib/` registry of named libraries such as `bootstrap/` or `site-data/`
- `target/` is the generated static site output, with root-page resources under `target/springboard/` and ordinary silo resources under `target/<silo>/`

Each Markdown file may include front matter like:

```yaml
---
title: Welcome
libraries:
  - bootstrap
  - site-data
scripts:
  - assets/app.js
  - lib/bootstrap/js/bootstrap.js
modules:
  - assets/main.js
stylesheets:
  - assets/app.css
  - lib/bootstrap/css/bootstrap.css
mounts:
  - app
---
```

The `libraries` list only copies the named folders into the current silo's output. The `scripts` and `modules` lists separately produce classic `<script>` and `<script type="module">` tags, respectively, while `stylesheets` produces `<link>` tags. Each `mounts` item becomes a `<div id="..."></div>` that included JavaScript can target.
