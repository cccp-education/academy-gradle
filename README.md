<!-- master source — keep this file in English (code artifact), governance docs stay in French -->
# academy-gradle — Consumer Guide

> Gradle plugin that turns a machine into a **single-user learner workstation** — a local Docker box (Moodle LMS + PostgreSQL + Portainer, optional Ollama) running the `opencode` agent with a BYOK LLM — and ships the installers, the offline bundle and the distributable workstation zip.

[![Maven Central](https://img.shields.io/static/v1?label=Maven%20Central&message=0.0.3&color=green)](https://central.sonatype.com/artifact/education.cccp/academy-plugin)
[![Gradle Plugin Portal](https://img.shields.io/gradle-plugin-portal/v/education.cccp.academy.svg?label=Plugin%20Portal)](https://plugins.gradle.org/plugin/education.cccp.academy)
[![CI](https://img.shields.io/github/actions/workflow/status/cccp-education/academy-gradle/test.yml?branch=main&label=CI)](https://github.com/cccp-education/academy-gradle/actions/workflows/test.yml)
[![License](https://img.shields.io/github/license/cccp-education/academy-gradle?label=License)](LICENSE)

- **Version**: `0.0.3` (Maven Central + Gradle Plugin Portal) · **Group**: `education.cccp` · **Plugin ID**: `education.cccp.academy`
- **Requires** (to run the plugin): Java 25+ · Gradle 9.9+ (Docker for the offline bundle and dogfooding)
- **Requires** (learner host): Docker only — no Java, no Gradle, no VPS
- **DAG**: N2 — consumed by the N3 runner, never imports N3
- **Docs**: governance in [`academy-plugin/.agents/INDEX.adoc`](academy-plugin/.agents/INDEX.adoc)

---

## What it does

`academy-gradle` is the **Bagdad** borough: it consumes the training material produced upstream and delivers the learner's environment. It does not produce content and does not sell anything.

```
build machine (Java 25 + Gradle + Docker)
        ↓  education.cccp.academy
installers (sh / bat)  ─┬─→  learner host: docker compose up
offline bundle (.tar)  ─┤      ├─ Moodle LMS          :8080
workstation zip        ─┘      ├─ PostgreSQL 16        (internal)
                               ├─ Portainer CE        :9000
                               ├─ Ollama (optional)   :11434
                               └─ workspace (opencode agent + Gradle toolchain)
```

Two audiences, two contracts:

| Audience | Host requirements | Produced by |
|----------|-------------------|-------------|
| **Trainer / vendor** (build machine) | Java 25, Gradle, Docker | `buildAllInstallers`, `buildOfflineBundle`, `buildLearnerWorkstation` |
| **Learner** (delivery host) | Docker only | the generated installers + the workstation zip |

Part of the CCCP Education multi-plugin ecosystem (`groupId: education.cccp`).

## Requirements

**Build machine** (to apply the plugin):

- **Java** 25+ (Kotlin 2.4.10 toolchain)
- **Gradle** 9.9+ (wrapper `9.9.3` in this repository)
- **Docker** — used to build the workspace image and the offline bundle

**Learner host** (to run the box):

- **Docker** — the only prerequisite. Java and Gradle live inside the `workspace` image, never on the host.
- A **provider key** if the workstation uses the cloud BYOK profile (supplied by the learner, never written to a file).

## Quick start

### 1. Apply the plugin

```kotlin
plugins {
    id("education.cccp.academy") version "0.0.3"
}
```

### 2. Configure

```kotlin
import contracts.runtime.LlmProviderKind
import education.cccp.academy.installer.TargetOs
import education.cccp.academy.workstation.WorkstationProfile

academyInstaller {
    applicationName.set("academy")
    targets.set(listOf(TargetOs.LINUX, TargetOs.WINDOWS, TargetOs.MACOS))
    outputDir.set(layout.buildDirectory.dir("academy/installers"))

    // opencode agent (ACADEMY-5 / ACADEMY-7)
    openCodeEnabled.set(true)
    openCodeModel.set("gpt-oss:120b-cloud")
    // With CLOUD_BYOK, a local provider is resolved to Ollama Cloud automatically.
    openCodeProvider.set(LlmProviderKind.OLLAMA_LOCAL)
    openCodeProviderUrl.set("http://ollama:11434/v1")

    // learner workstation (ACADEMY-16)
    workstationProfile.set(WorkstationProfile.CLOUD_BYOK) // or LOCAL_OLLAMA
    workstationModuleId.set("fpa-pilot")
    workstationModuleVersion.set("0.0.1")
}
```

### 3. Build the deliverables

```bash
./gradlew generateLinuxInstaller      # sh installer
./gradlew generateWindowsInstaller    # bat installer
./gradlew generateMacInstaller        # macOS installer
./gradlew buildAllInstallers          # all three targets
./gradlew buildLearnerWorkstation     # distributable zip (+ manifest)
```

The generated installer is **idempotent** and provisions the Docker engine per OS (`Linux` → engine, `macOS` → Colima, `Windows` → Docker Desktop / WSL2). The compose stack is written at install time.

## Available tasks

| Task | Gate | Description |
|------|------|-------------|
| `buildLearnerWorkstation` | on demand | Builds the distributable learner workstation zip (installers + project + material + README + `sha256` manifest) |
| `buildAllInstallers` | on demand | Aggregates `generateLinuxInstaller`, `generateWindowsInstaller`, `generateMacInstaller` |
| `generateLinuxInstaller` / `generateWindowsInstaller` / `generateMacInstaller` | on demand | One installer script per target OS |
| `inspectTrainingMaterial` | on demand (read-only) | Verifies the pulled material against the declared requirement (never pulls — the transport belongs to the bureau) |
| `checkContainerEngine` | wired to `check` | Reports the Docker provisioning strategy of the host (read-only) |
| `buildOfflineBundle` | opt-in | Builds the container image archive + JSON manifest for an offline host |
| `generateMoodleImport` | opt-in | Generates the Moodle injection plan + generic CLI script from the pulled material |
| `serveWebhookBridge` | opt-in | Serves the local HTTP bridge (Ktor) until interrupted — never opens a port by accident |
| `auditTrainingAccessibility` | opt-in / advisory | Audits the accessibility of the pulled material, writes a JSON report |
| `auditMoodleAccessibility` | opt-in / advisory | Audits the running Moodle box over HTTP, writes a JSON report |
| `auditAcademyAcceptance` | opt-in / advisory | Aggregates the material and Moodle audits into one box acceptance verdict |

Opt-in tasks are **disabled by default** (`false`) and never block the main pipeline. The accessibility tasks are **advisory** unless `*Strict` is enabled.

## The box (compose stack)

| Service | Image | Port | Role |
|---------|-------|------|------|
| `moodle` | `erseco/alpine-moodle:v5.2.3` | `8080` | LMS — the learner's course |
| `postgres` | `postgres:16` | internal | Moodle database (healthcheck `pg_isready`) |
| `workspace` | `cccp-education/academy-workspace:latest` | — | `opencode` agent + Gradle/JDK 25 toolchain, profile `agent` |
| `ollama` | `ollama/ollama` | `11434` | Local LLM runtime (only with the `LOCAL_OLLAMA` profile) |
| `portainer` | `portainer/portainer-ce` | `9000` | Container GUI (optional, layered on every OS) |
| `moodle-seed` | `postgres:16` | one-shot | Idempotent data-only course seed (`idnumber='academy-seed'`) |
| `moodle-material` | `postgres:16` | one-shot | Applies the generated material plan after Moodle creates its schema (opt-in) |

Volumes are named (`postgres-data`, `ollama-models`, `portainer-data`, `moodle-html`). The `workspace` service is behind the `agent` profile; secrets are passed through environment variables and left blank in the generated `.env` ("provided at runtime").

On the **networked** path, `compose up` builds the workspace image from the generated `Dockerfile` (base `gradle:9.7.1-jdk25`). The **offline** bundle ships that image pre-built, so an offline host never pulls or builds anything.

## Configuration

`academyInstaller { }` is a typed, lazy extension. Defaults:

| Property | Default |
|----------|---------|
| `applicationName` | `academy` |
| `applicationVersion` | the project version |
| `javaVersion` / `gradleVersion` | `25` / `9.7.1` (workspace image pin) |
| `targets` | `LINUX`, `WINDOWS`, `MACOS` |
| `outputDir` | `build/academy/installers` |
| `composeEnabled` | `true` |
| `openCodeEnabled` | `true` |
| `openCodeModel` | `gpt-oss:120b-cloud` |
| `openCodeProvider` | `OLLAMA_LOCAL` |
| `bridgeEnabled` | `false` (host `127.0.0.1`, port `8765`) |
| `materialDir` | `material` |
| `moodleImportEnabled` | `false` (course `academy-seed`) |
| `offlineBundleEnabled` | `false` |
| `a11yAuditEnabled` / `moodleA11yEnabled` / `acceptanceEnabled` | `false` (advisory) |
| `workstationProfile` | `CLOUD_BYOK` |
| `workstationModuleId` / `workstationModuleVersion` | `pilot` / `0.0.1` |
| `workstationOutputDir` | `build/academy/workstation` |

## Learner workstation (`buildLearnerWorkstation`)

The flagship deliverable: one immutable zip that talaria delivers after payment. It contains the installers, the generated learner project, the material, the offline files, a learner-facing README and a `workstation-manifest.json` with the **SHA-256 of every file** (no DRM — a verifiable, descriptive manifest).

Two LLM profiles:

| Profile | Compose | Default provider | Host |
|---------|---------|------------------|------|
| `CLOUD_BYOK` (default) | no Ollama service | Ollama Cloud (`OLLAMA_API_KEY`) | light |
| `LOCAL_OLLAMA` (opt-in) | embedded Ollama | `OLLAMA_LOCAL` (no key) | heavier |

The generated workstation exposes the **public** boroughs as `opencode` tools (a `cccp_<plugin>` wrapper per enabled plugin): `planner`, `codex`, `codebase`, `slider`, `document`, `capsule`, `plantuml`, `graphify`, `hyperframes`, `bakery`, `readme`. Only `foundry/public` plugins ever appear — `foundry/private` (training, edster, workspace, waiter, quizz) is never exposed to the learner.

The learner workflow is guided (SPG/SPD written by the candidate → slides → capsule → PDF → diagrams); exact tasks live in the generated `project/AGENTS.md`.

## Offline bundle (`buildOfflineBundle`)

Opt-in, never cached, takes a while (multi-GB). It archives every image the box needs — Moodle, PostgreSQL, Ollama, Portainer, the workspace base — plus the **built** `cccp-education/academy-workspace:latest` image (built on the online machine, so a fresh offline host never has to build or pull anything). Next to the `.tar` it writes a deterministic JSON manifest with digests, which the installer uses to `docker load` the archive before `compose up`.

The dedicated `offline-dogfood.yml` workflow proves it end to end: `compose --pull never --no-build` fails if an image is missing.

## Material and Moodle (consume, never produce)

- `inspectTrainingMaterial` reads the N0 `MaterialUpdateContract` requirement and verifies the pulled material against the EPIC K `metadata.json` pivots (`SPG`, `SPD`, `SLIDES`, `DOCUMENT`, `CAPSULE`, `QUIZ`). No material and no declared requirement is a legitimate `Empty` report; it fails only when a requirement is declared and unmet. **Academy never runs git** — the transport belongs to the bureau.
- `generateMoodleImport` turns the material into a staged plan + generic CLI script; the one-shot `moodle-material` service applies it after Moodle bootstraps (replay guarded by `sha256(plan.json)`).

## Webhook bridge (opt-in, local only)

A Ktor server that routes and acknowledges — it never thinks (no LLM in the bridge):

| Method | Route | Purpose |
|--------|-------|---------|
| `GET` | `/health` | Health probe reporting the resolved provider and model |
| `POST` | `/events/moodle` | Accepts an LMS event, maps it to an N0 session prompt, acknowledges |
| `POST` | `/session` | Accepts an N0 session prompt directly |

It is disabled by default; enable it in the DSL, then run the task:

```kotlin
academyInstaller {
    bridgeEnabled.set(true)
    bridgeHost.set("127.0.0.1")
    bridgePort.set(8765)
}
```

```bash
./gradlew serveWebhookBridge
```

## Environment provisioning (`checkContainerEngine`)

A pure decision function (no I/O in the domain; the task probes the host):

| Host | Strategy |
|------|----------|
| Docker already reachable | `AlreadyReady` |
| Linux | `InstallDockerEngine` |
| macOS | `InstallColima` |
| Windows + WSL2 | `InstallDockerDesktop` |
| Windows, no WSL2, admin | `BootstrapWsl2First` |
| Anything else | `Unsupported` (explained, never thrown) |

## Build & test (contributors)

The **build** is autonomous in `academy-plugin/` (its own wrapper and settings). Following the workspace rule *Local = Build, Tests = CI*: compile locally, let CI execute the test suites.

```bash
cd academy-plugin
./gradlew build -x test          # compile + validatePlugins, no test execution
./gradlew publishToMavenLocal    # local install
```

The CI (`test.yml`) runs `ci/run.sh test` → `./gradlew build`, which executes unit tests, `functionalTest` (TestKit) and the dedicated Cucumber runners (`@installer`, `@opencode`, `@byok`, `@bridge`, `@material`, `@moodle`, `@env`, `@a11y`, `@moodle-a11y`, `@acceptance`), then a keyless POM check.

Dogfooding (always the current commit, no publish):

```bash
./gradlew -p dogfood buildOfflineBundle generateLinuxInstaller
bash dogfood/build/academy/installers/linux/install.sh
```

## CI

| Workflow | Trigger | Job |
|----------|---------|-----|
| `test.yml` — Build & Test | push / PR / tag | `ci/run.sh test` in `academy-plugin/`, JUnit XML upload, failure annotations, keyless POM check |
| `test.yml` — Publish | `v*` tag or `workflow_dispatch` | Gradle Plugin Portal (default), Maven Central (opt-in target) — gated on `test` |
| `offline-dogfood.yml` | `workflow_dispatch` / weekly | builds the offline bundle, starts the box `--pull never --no-build`, proves no image is fetched or built |

The runtime image is pinned (`cccp-ci-base@sha256:…`, Node 26.13.1, JDK 25) and the wrapper version is verified by the shared action.

## Publication

Version `0.0.3` is published on **Maven Central** (`education.cccp:academy-plugin`) and the **Gradle Plugin Portal** (`education.cccp.academy`). Publication is tag-driven (`vX.Y.Z`) and gated on a green build; the publication channel is a build property (`-Pchannel=central|jitpack`, default `central`), never a branch. JitPack is kept disabled.

```bash
./gradlew publishPlugins                      # Gradle Plugin Portal
./gradlew publishAggregationToCentralPortal   # Maven Central (nmcp)
```

## Boundaries and governance

- **Bagdad borough**, DAG **N2** — a terminal consumer: it generates nothing and imports nothing from N3.
- **FPA and Qualiopi belong to training (Newark)**: academy consumes the material training produces and measures the box's accessibility; it carries **no compliance trace and no certification claim**.
- **The buyer is the learner**; sales, payment and delivery belong to **talaria.school**.
- **Single-user, no VPS**: the box is a local Docker artefact, never a multi-learner hosting platform.
- **Zero secrets in files**: provider keys flow through environment variables only (the config records the variable *name*, never the value).

## Module layout

```
academy-plugin/src/main/kotlin/education/cccp/academy/
├── AcademyPlugin.kt                # entry point — extension + task registration
├── AcademyInstallerExtension.kt    # typed academyInstaller { } DSL
├── installer/                      # pure generators: scripts, compose, offline bundle
│   └── offline/                    # image catalog + Docker process adapter
├── env/                            # pure Docker provisioning decider
├── opencode/                       # opencode.json, AGENTS.md, tools, plugin catalog
├── byok/                           # N0 LlmProviderKind → opencode provider mapping
├── bridge/                         # Ktor webhook bridge (domain + wire + server)
├── material/                       # material requirement/readiness inspector
├── moodle/                         # Moodle import plan + CLI generator
├── a11y/                           # material / Moodle / video accessibility audits
└── workstation/                    # manifest (sha256), profile resolver, project + README generators
```

## Documentation

- [`academy-plugin/.agents/INDEX.adoc`](academy-plugin/.agents/INDEX.adoc) — EPICs, roadmap, session dashboard
- [`academy-plugin/.agents/AGENT.adoc`](academy-plugin/.agents/AGENT.adoc) — absolute rules and boundaries
- [`academy-plugin/.agents/BACKLOG.adoc`](academy-plugin/.agents/BACKLOG.adoc) — detailed EPIC status
- Cadrage docs: `CADRAGE_EPIC_ACADEMY_*` (installer, opencode, BYOK, Ktor bridge, material, Moodle, Windows, Spring Boot, learner workstation)

## License

Apache License 2.0 — see [LICENSE](LICENSE).

---

_Part of the CCCP Education ecosystem — `groupId: education.cccp`._
