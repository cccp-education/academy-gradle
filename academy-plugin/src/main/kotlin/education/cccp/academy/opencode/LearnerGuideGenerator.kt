package education.cccp.academy.opencode

import education.cccp.academy.byok.ByokProviderCatalog

/**
 * Pure learner guide renderer (ACADEMY-5-1, BYOK-aware since ACADEMY-7-1) —
 * produces the `AGENTS.md` file, opencode's official project anchor (opencode
 * discovers `AGENTS.md` automatically at the project root).
 *
 * The guide teaches the real workflow: bring the stack up, open the agent,
 * then drive the formation pipeline through the exposed Gradle tasks. The task
 * inventory is read from [OpenCodeCatalog] so documentation and configuration
 * can never drift apart (single source of truth). Since ACADEMY-7 it also
 * states the **concrete** LLM configuration: provider, model, and the exact
 * name of the environment variable to export — never a value (D-ACADEMY-7-10).
 */
public object LearnerGuideGenerator {
    /** Renders the learner `AGENTS.md`. */
    public fun render(config: OpenCodeConfig): String {
        val taskInventory =
            OpenCodeCatalog.plugins.joinToString("\n") { plugin ->
                val tasks = plugin.tasks.joinToString(", ") { "`gradle $it`" }
                "- **${plugin.id}** — ${plugin.role}: $tasks"
            }
        val spec = ByokProviderCatalog.specFor(config.provider)
        val keyName = config.apiKeyEnvVar ?: spec.apiKeyEnvVar
        return """
            |# Academy Workspace — Learner Guide
            |
            |Welcome. This workspace is the hands-on experimentation track of the
            |CCCP education pipeline. You drive it locally, without any VPS.
            |
            |## 1. Start the stack
            |
            |```sh
            |docker compose up -d
            |```
            |
            |This starts Moodle (the course), PostgreSQL (its database),
            |${runtimeLine(config.localRuntimeEnabled)}
            |
            |## 2. Open the agent
            |
            |```sh
            |opencode
            |```
            |
            |The agent reads `AGENTS.md` (this file) and `opencode.json`, which
            |points it at the **${spec.displayName}** provider (id `${spec.id}`,
            |model `${config.model}`).
            |
            |## 3. Bring your own key (BYOK)
            |
            |${byokSection(keyName)}
            |
            |## 4. Drive the formation pipeline
            |
            |The agent exposes the public ecosystem tasks to you. A few entry points:
            |
            |```sh
            |gradle generateDeck
            |gradle bookPipeline
            |```
            |
            |${WorkflowGuideGenerator.render()}
            |
            |${bridgeSection(config.bridge)}
            |
            |## Exposed ecosystem tasks
            |
            |Only the public boroughs (`${OpenCodeCatalog.exposure().publicBoroughsRoot}`) are
            |invocable. The private boroughs — `training`, `edster`, `workspace`, `waiter`,
            |`quizz` — are never exposed to the learner.
            |
            |Each enabled borough is also exposed as an opencode tool (`cccp_<borough>`):
            |the agent can call it directly, and the tool runs the corresponding Gradle
            |task in this workspace.
            |
            |$taskInventory
            |
            |## Credentials
            |
            |Never put a key in this workspace. Provide your LLM provider key
            |through the environment — the agent reads it from there, never from
            |a file.
            |
            """.trimMargin()
    }

    /** The stack description must match the selected profile (ACADEMY-16 US-4). */
    private fun runtimeLine(localRuntimeEnabled: Boolean): String =
        if (localRuntimeEnabled) {
            "Ollama (the local LLM runtime) and Portainer (the Docker UI)."
        } else {
            "Portainer (the Docker UI). The LLM is provided by your cloud key (BYOK)."
        }

    /**
     * The webhook bridge section, rendered **only** when the bridge is enabled
     * (D-ACADEMY-8-9) — a disabled bridge is never documented.
     */
    private fun bridgeSection(bridge: BridgeGuide?): String {
        if (bridge == null) return ""
        val base = "http://${bridge.host}:${bridge.port}"
        return """
            |## 5. Webhook bridge (local)
            |
            |Start it with the opt-in task:
            |
            |```sh
            |gradle serveWebhookBridge
            |```
            |
            |It listens on `$base` (loopback only — never hosted). Probe it:
            |
            |```sh
            |curl $base/health
            |curl -X POST $base/events/moodle -H 'Content-Type: application/json' \
            |  -d '{"eventName":"course_module_completed","courseId":"academy-seed","userId":"learner-1"}'
            |```
            |
            |The bridge routes and acknowledges; the agent (opencode) executes.
            |
            """.trimMargin()
    }

    private fun byokSection(keyName: String?): String =
        if (keyName == null) {
            """
        |The default provider is the embedded Ollama runtime: it is local, so
        |**no key is required**. To use an external provider instead, regenerate
        |the workspace with the matching `openCodeProvider` and export its key.
            """.trimMargin()
        } else {
            """
        |Export your provider key before starting the agent — the workspace reads
        |the value from the environment, never from a file:
        |
        |```sh
        |export $keyName=your-key-here
        |```
        |
        |`opencode.json` only references `$keyName` (never its value).
            """.trimMargin()
        }
}
