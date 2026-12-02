# Siloplats Specification

## 1. Overview

Siloplats is a Java 25 static site generator for building content-driven websites from standalone Markdown pages. It is designed for developers and content authors who want fast, dependable publishing without a server runtime, database, or CMS backend.

The product generates a complete static site that can be deployed to any static host, such as GitHub Pages, Netlify, Cloudflare Pages, or any web server that serves HTML files. The application should be implemented as a Java 25 command-line tool with a simple, repeatable build and preview workflow. A popular Java Markdown library such as Flexmark is the preferred implementation choice for parsing and rendering Markdown content.

The primary site structure is a collection of top-level siloed sub-sites. Each silo is a self-contained sub-site rooted at a top-level folder under `src/`, such as `src/my-app/`, `src/docs/`, or `src/showcase/`. A page may use resources owned by its silo as well as any shared resources it needs from libraries in the root-level `lib/` registry. The root-level `lib/` directory is reserved for resources shared across silos; silo-local resources are expected to remain within their silo's folder and are copied as part of that silo's output. The generated site copies selected shared libraries into `target/<silo>/lib/<library-name>/`. The special root-page group uses `target/springboard/` as its resource directory, even though its generated HTML remains at the root of `target/`. This design supports collections of PWAs or static sub-sites that are isolated, independently deployable, and able to reuse shared resources.

Markdown files directly under `src/` belong to the site's root output, not to an output subdirectory. Their local resources come from the special `src/springboard/` folder, and their `libraries` references resolve against the root-level `lib/` registry. Root-level pages are generated directly under `target/`, while springboard resources and selected libraries are copied under `target/springboard/`. Each root-level page uses a base URL of `/springboard/`, so its `scripts`, `modules`, `stylesheets`, and other relative resource references resolve there. This keeps the root homepage at the site root while it behaves as though its resource scope is `/springboard`.

Each page is a single Markdown file. The project root contains a package repository: `lib/` stores top-level library folders such as `bootstrap/`, `fontawesome/`, `site-data/`, or any other asset bundle. A page's `libraries` front matter identifies which named library folders should be copied into the page's silo output. This selection only copies the folders; it does not add HTML tags. The page must separately list classic script paths in `scripts`, module script paths in `modules`, and stylesheet paths in `stylesheets` to generate `<script>`, `<script type="module">`, and `<link>` tags, respectively. There are no HTML templates or variable substitution features in the initial product. Each generated page is simply the rendered Markdown body placed into an HTML document that includes only the explicitly configured resource tags.

## 2. Problem Statement

Many small sites and personal projects need a simple way to publish content quickly without managing a backend system. Existing solutions are often either too heavy, too opinionated, or too difficult to customize.

Siloplats should provide a minimal but robust workflow:
- single-page Markdown content files
- predictable build output
- named library bundles for CSS and JavaScript assets
- easy local preview
- static deployment to common hosting providers

## 3. Product Goals

- Generate static HTML from standalone Markdown page files
- Support Markdown-based authoring with front matter
- Allow per-page selection from a top-level library registry
- Keep the build process deterministic and fast
- Provide a local preview workflow for development
- Produce deployable output with no runtime server requirements
- Avoid template engines and variable replacement in the initial product

## 4. Technology Constraints

The implementation must satisfy the following technical constraints:
- The application must be implemented in Java 25.
- The project should be built as a command-line application, not a web server or long-running daemon.
- Markdown content should be parsed and rendered using a reputable Java Markdown library, with Flexmark as the preferred default choice.
- The frontend for the initial version should use Bootstrap as the default UI library and asset bundle.
- The application should generate static HTML, CSS, and other static assets without requiring a runtime server.
- The build and preview workflow should be deterministic, repeatable, and suitable for local development and CI usage.

## 5. Non-Goals

- user authentication or authorization
- database-backed content management
- server-side rendering
- HTML template systems or layout inheritance
- variable replacement or page interpolation at build time
- online visual CMS editing
- plugin marketplace or ecosystem at v1
- dynamic forms or comments systems
- multi-tenant hosting

## 6. Functional Requirements

### 6.1 Site Layout
The app uses a fixed root layout with three canonical top-level directories: `src/`, `lib/`, and `target/`. `src/` contains one or more silo folders, their Markdown pages, and their silo-local resources. `lib/` is exclusively the registry of shared resource bundles referenced by any silo during the build. `target/` is generated output and contains both the silo-local resources and the selected shared libraries copied into the appropriate silo output path.

By default, the generated output should be written to a `target` directory under the input project root. The application should treat `src/` as the canonical source root when present and otherwise allow direct page discovery from the project root.

#### 6.1.1 Siloed Sub-Site Model
The website is intended to be a collection of independent top-level silos. Each silo represents a distinct deployable sub-site, such as a PWA, a docs surface, or a marketing landing page, and sits at its own top-level folder under `src/`. The project root has three canonical top-level directories: `src/`, `lib/`, and `target/`. `src/` contains the silo folders and markdown pages, while `lib/` acts as a package repository from which any silo may pull shared libraries during the build. `target/` is generated output and contains the selected libraries copied into the appropriate silo output path.

Markdown files directly under `src/` form the special root-level springboard group. These files are generated directly under `target/`, preserving their root-level URLs. Their silo-local resources live under `src/springboard/` rather than alongside the root Markdown files, and are copied into `target/springboard/` while retaining their relative paths. They may also reference shared libraries from root `lib/`; selected libraries are copied into `target/springboard/lib/`. Generated root pages use `<base href="/springboard/">` so all of their relative script and stylesheet paths resolve from that directory.

This model keeps each sub-site self-contained at output time: the build must combine resources owned by the current silo with any requested libraries from the shared registry, copy them into the silo's output folder, and keep the generated HTML scoped to that silo's output path. Silo-local resources normally stay under `src/<silo>/`; root-level `lib/` is exclusively intended for resources shared by multiple silos and copied into their outputs at build time. A silo is not expected to keep its private resources in root-level `lib/`, even though no technical restriction prevents it from doing so.

This is especially useful for multi-PWA deployments where each app should have its own copy of all assets it requires at runtime, but where the authoring and package management stay centralized in the root-level `lib` repository. A silo may still contain nested pages and child directories under `src/<silo>/`; the top-level silo folder is the logical boundary for the URL and asset ownership.

### 6.2 Content Authoring
Each page must be authored as a single Markdown file. Each content item may include front matter metadata such as:
- title
- libraries: a list of named library folders to copy from the root `lib/` directory into the silo output
- scripts: a list of script paths to include as `<script>` tags
- modules: a list of module script paths to include as `<script type="module">` tags
- stylesheets: a list of stylesheet paths to include as `<link>` tags
- manifests: a list of web app manifest paths to include as `<link rel="manifest">` tags
- mounts: a list of IDs for mount-point divs in the generated HTML

Example front matter:
```yaml
---
title: Welcome
libraries:
  - bootstrap
  - site-data
scripts:
  - lib/bootstrap/js/bootstrap.js
modules:
  - js/app.js
stylesheets:
  - lib/bootstrap/css/bootstrap.css
manifests:
  - manifest.webmanifest
mounts:
  - app
  - root
---
```

The markdown file is the complete source for one page. There are no page templates, no shared layout wrappers, and no variable interpolation in the initial version.

### 6.3 Page Generation and HTML Composition
The app must generate a standalone HTML document for each Markdown page. Generated items should include:
- rendered body content from the Markdown file
- stylesheet `<link>` tags for each path explicitly listed in `stylesheets`
- manifest `<link rel="manifest">` tags for each path explicitly listed in `manifests`
- script `<script>` tags for each path explicitly listed in `scripts`
- module script `<script type="module">` tags for each path explicitly listed in `modules`
- a copy of each selected library under the current output scope's `lib/<library-name>/` directory (`target/<silo>/lib/<library-name>/` for a silo or `target/springboard/lib/<library-name>/` for the root-level springboard group), including any structured payloads supplied by that library
- mount-point divs for each ID listed in the `mounts` front matter
- optional metadata in the document head when provided by front matter
- a generated filename and URL based on the page's source path

Each item in the `mounts` front matter must be converted into a placeholder div in the HTML output, with the item used as the div's `id`. For example, `mounts: [app, root]` emits `<div id="app"></div>` and `<div id="root"></div>`. These elements provide generic mount points that included scripts and modules, including React or Preact applications, can target. The placeholders should be inserted into the page body alongside the rendered Markdown content.

The resulting HTML document must be composed from the Markdown-rendered body plus the explicitly configured script, module script, stylesheet, and manifest references, without requiring HTML templates. Selecting a library only ensures its files are available in the silo output; it never implies that any particular script, module, stylesheet, or manifest should be included. Every generated page must include a base tag that resolves to its resource scope, so local resource paths remain stable regardless of page depth. For ordinary silos, the base href is a site-root-relative slash, the silo's top-level directory name, and a trailing slash. For example, pages in the `holiday-app` silo use `<base href="/holiday-app/">`. For a page generated at the site root, the base is `/springboard/`. For example, `stylesheets: [lib/bootstrap/css/bootstrap.css]` references the copied Bootstrap CSS without adding path logic to each front matter entry, while `manifests: [manifest.webmanifest]` emits `<link rel="manifest" href="/manifest.webmanifest">`.

### 6.4 Library Registry
The project must support a root-level `lib` directory that contains library folders. Each library is a self-contained folder, such as `lib/bootstrap/`, `lib/fontawesome/`, or `lib/site-data/`. The folder may contain nested CSS, JavaScript, fonts, images, JSON, CSV, YAML, or other assets in any structure it needs.

Bootstrap should be provided as a default library bundle in the initial product, and page front matter may reference it by name in the same way as any other library. When a page lists a named library in `libraries`, the build process must copy the entire corresponding library folder into `target/<silo>/lib/<library-name>/` for a silo or `target/springboard/lib/<library-name>/` for a root-level springboard page, preserving its internal structure. No `<script>` or `<link>` tags are generated from a `libraries` entry alone. The page's `scripts` and `modules` arrays independently control which classic and module JavaScript paths appear in the generated document, while `stylesheets` controls the CSS paths.

### 6.5 Asset Handling
The app must support copying static assets into the generated site, including:
- images
- CSS
- JavaScript
- fonts
- favicon files

Asset copying must respect page-local source and library configuration so each page receives the libraries named in its front matter.

### 6.6 Build and Preview
The app must provide at least two core commands:
- build: generate static output
- preview: run a local development server and rebuild on source changes

### 6.7 Deployment Readiness
The generated site must be deployable without requiring a running application server. Output should be static HTML/CSS/JS assets suitable for hosting on static providers.

## 7. Non-Functional Requirements

### 7.1 Performance
- builds should complete quickly for small and medium-sized sites
- local preview should respond promptly to source changes
- generated output should be lightweight and easy to serve

### 7.2 Reliability
- build output should be deterministic for the same input
- invalid content should fail clearly with actionable errors
- site generation should avoid silently dropping content

### 7.3 Simplicity
- configuration should be easy to read and edit
- defaults should be sensible
- the CLI should expose a minimal number of commands

### 7.4 Portability
- the project should run on common developer machines
- generated output should be portable across static hosting providers

## 8. Proposed Architecture

### 8.1 High-Level Components
- CLI entry points
- Configuration loader
- Content parser
- Front matter and metadata handling
- Markdown renderer
- Library asset resolver
- Asset pipeline
- Site builder
- Preview server

### 8.2 Suggested Runtime Model
The app should follow a simple build-centric architecture:
1. load configuration
2. discover page Markdown files
3. parse metadata and content
4. resolve page-specific library folders from the `lib` directory
5. copy the selected library folders into the current output's `lib/<library-name>/`
6. render Markdown into HTML
7. assemble final page HTML without templates
8. write generated output to the project `target` directory by default

This model keeps the project understandable and reduces operational complexity.

## 9. Data Model

### 9.1 SiteLayout
- srcRoot: string
- libRoot: string
- outputRoot: string
- siloName: string

The project uses a fixed directory layout: `src/` stores silo content, `lib/` is the package repository, and `target/` holds generated output. There is no per-directory configuration file in the initial product.

### 9.2 ContentItem
- id: string
- title: string
- summary: string
- rawContent: string
- metadata: object
- draft: boolean
- libraries: array of strings
- scripts: array of resource paths
- modules: array of resource paths
- stylesheets: array of resource paths
- manifests: array of resource paths
- mounts: array of strings

### 9.3 LibraryBundle
- name: string
- path: string
- type: css | js | payload | asset
- files: array of file paths

### 9.4 Asset
- sourcePath: string
- targetPath: string
- kind: image | css | js | font | payload | other

### 9.5 PageRenderResult
- htmlBody: string
- cssLinks: array of href values
- jsSources: array of src values
- moduleSources: array of src values
- manifestPaths: array of href values
- libraryPaths: array of library paths
- mountIds: array of element IDs
- outputPath: string

## 10. User Experience Flow

### 10.1 Initial Setup
1. Create a project directory
2. Create `src/` and `lib/` directories
3. Add content files under top-level silo folders in `src/`
4. Add library folders, including any structured payloads, under the top-level `lib` directory
5. Run build
6. Verify output is generated in `<project-root>/target`

### 10.2 Local Preview
1. Run preview command
2. Start local server
3. Watch relevant Markdown and library files for changes
4. Rebuild site automatically
5. Refresh browser to inspect output

### 10.3 Deployment
1. Run production build
2. Upload generated static output to a static hosting provider
3. Configure domain or custom path if needed

## 11. Acceptance Criteria

The MVP will be considered successful if:
- a user can create a root `src/` and `lib/` layout
- a single Markdown file renders into a standalone HTML page
- a page can declare one or more named libraries from the `lib` directory
- the build command copies selected library folders into each silo's `target/<silo>/lib/<library-name>/`, using `target/springboard/lib/<library-name>/` for root-level pages
- the build command does not emit `<link>`, classic `<script>`, or `<script type="module">` tags solely because a library is listed
- the build command emits `<link>`, classic `<script>`, and `<script type="module">` tags only for paths declared in `stylesheets`, `scripts`, and `modules`, respectively
- the build command emits `<link rel="manifest" href="...">` tags for paths declared in `manifests`
- the copied library assets and explicitly referenced silo-local resources are served alongside the output
- the build output is written to `<project-root>/target` by default
- a preview command serves the site locally
- the output is deployable to a static hosting provider
- invalid content yields a clear error

## 12. Risks and Constraints

- scope creep from trying to support too many features early
- over-engineered asset or styling conventions too early in the project
- unclear content model if metadata requirements are not standardized
- inconsistent behavior between build and preview workflows

Mitigation:
- keep v1 focused on a small, clean feature set
- document config and content conventions clearly
- make preview and build share the same core rendering pipeline

## 13. Success Metrics

For the initial product, success will be measured by:
- ability to produce a valid static site in a single build command
- ease of creating and editing content files
- total setup time under a short onboarding flow
- minimal configuration required for basic use

## 14. Summary

Siloplats should be a simple, dependable static site generator focused on clarity, fast builds, and easy deployment. The initial version should solve the core publishing workflow without introducing runtime complexity or backend management.
