import build.CucumberTaskSpec
import build.workspace.WorkspaceCatalogCoordinates

plugins {
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.plugin.publish)
    // CNV-27 — ergonomic components facade: gradle-plugin, publishing, quality,
    // lint, kover and hygiene composed from the conventions source tree.
    id("education.cccp.build.components.plugin")
    id("education.cccp.build.functional-test")
    // CNV-19.2 — focused Cucumber runners registered by the convention.
    id("education.cccp.build.cucumber")
}

// CNV-HYG-3 — `academy-plugin/` is the Gradle build directory while the git
// repository root holds `.github/` and `CHANGELOG.md`.
hygieneConventions {
    actionsPinned {
        enabled = true
        rootDir = rootProject.projectDir.parentFile
    }
    changelog {
        enabled = true
        file = "../CHANGELOG.md"
    }
    evals {
        enabled = true
    }
}

group = "education.cccp"
version = "0.0.3"

// ACADEMY-16 — the workstation manifest records the academy version that
// produced it. The plugin reads it from its own jar manifest, so the value
// cannot drift from the published artifact.
tasks.jar {
    manifest {
        attributes("Implementation-Version" to project.version)
    }
}

// PINS-BOM-5 — channel-aware workspace-bom platform derived from the `ws` catalogue.
val workspaceBomPlatform: String =
    WorkspaceCatalogCoordinates.workspaceBomNotation(
        providers.gradleProperty("channel").getOrElse("central"),
        ws.versions.workspace.bom
            .get(),
    )

dependencies {
    compileOnly(platform(workspaceBomPlatform))
    testImplementation(platform(workspaceBomPlatform))

    implementation(libs.kotlin.gradle.plugin)

    // ACADEMY-7-1 — N0 formation runtime contracts (ByokLlmConfig, LlmProviderKind).
    // Supersedes D-ACADEMY-5-9 (zero compile dependency): ACADEMY-7 is the moment
    // designated to consume the contract. Transitive cost measured S-010:
    // opencode-session-contracts:0.0.2 + i18n-contracts:0.0.2, both on Central.
    implementation(ws.runtime.contracts)
    // ACADEMY-8-1 — the bridge consumes the N0 opencode session contracts
    // (SessionPrompt/SessionResponse). runtime-contracts declares them as
    // `implementation`, so the bridge must depend on them explicitly.
    implementation(ws.opencode.session.contracts)

    // ACADEMY-8-1 — local HTTP bridge (Ktor 3.2.0, D-ACADEMY-8-2/3).
    // Receiving JSON over HTTP requires real serialization (kotlinx), unlike the
    // literal-concatenation opencode.json renderer (D-ACADEMY-5-3).
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)

    testImplementation(libs.kotlin.test.junit5)
    testImplementation(libs.ktor.server.test.host)
    testImplementation(libs.cucumber.java)
    testImplementation(libs.cucumber.junit.platform.engine)
    testImplementation(libs.cucumber.java8)
    testImplementation(libs.junit.platform.suite)
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.assertj.core)
}

val cucumberTest =
    tasks.register<Test>("cucumberTest") {
        testClassesDirs =
            sourceSets.test
                .get()
                .output.classesDirs
        classpath = configurations.testRuntimeClasspath.get() +
            sourceSets.test.get().output +
            sourceSets.main.get().output +
            files(tasks.jar.get().archiveFile)
        useJUnitPlatform { excludeEngines("junit-jupiter") }
        systemProperty("cucumber.junit-platform.naming-strategy", "long")
        shouldRunAfter("test")
        failOnNoDiscoveredTests = false
    }

tasks.named<Test>("test") {
    filter { excludeTestsMatching("*.scenarios.*") }
}

// ── CNV-19.2 — focused Cucumber runners, declarative (pattern S-082) ───────────
// The `cucumber` convention registers each runner (classpath, Cucumber engine,
// runner filter, feature path, tags, group, description, always-rerun) and wires
// it to `check` (`additionalTasksInCheck = true`). The aggregate `cucumberTest`
// is kept manual (it includes the jar + failOnNoDiscoveredTests=false).
cucumberConventions {
    registerBaseTask = false
    additionalTasksInCheck = true
    additionalTasks =
        listOf(
            CucumberTaskSpec(
                name = "cucumberTestInstaller",
                runnerClass = "education.cccp.academy.bdd.AcademyInstallerCucumberRunner",
                features = listOf("src/test/resources/features/academy_installer.feature"),
                tags = listOf("@installer", "not @wip", "not @integration"),
                description = "Runs the academy_installer.feature Cucumber suite (ACADEMY-1-2)",
                alwaysRerun = true,
            ),
            CucumberTaskSpec(
                name = "cucumberTestOpenCode",
                runnerClass = "education.cccp.academy.bdd.AcademyOpenCodeCucumberRunner",
                features = listOf("src/test/resources/features/academy_opencode.feature"),
                tags = listOf("@opencode", "not @wip", "not @integration"),
                description = "Runs the academy_opencode.feature Cucumber suite (ACADEMY-5-1)",
                alwaysRerun = true,
            ),
            CucumberTaskSpec(
                name = "cucumberTestByok",
                runnerClass = "education.cccp.academy.bdd.AcademyByokCucumberRunner",
                features = listOf("src/test/resources/features/academy_byok.feature"),
                tags = listOf("@byok", "not @wip", "not @integration"),
                description = "Runs the academy_byok.feature Cucumber suite (ACADEMY-7-3)",
                alwaysRerun = true,
            ),
            CucumberTaskSpec(
                name = "cucumberTestBridge",
                runnerClass = "education.cccp.academy.bdd.AcademyBridgeCucumberRunner",
                features = listOf("src/test/resources/features/academy_bridge.feature"),
                tags = listOf("@bridge", "not @wip", "not @integration"),
                description = "Runs the academy_bridge.feature Cucumber suite (ACADEMY-8-3)",
                alwaysRerun = true,
            ),
            CucumberTaskSpec(
                name = "cucumberTestMaterial",
                runnerClass = "education.cccp.academy.bdd.AcademyMaterialCucumberRunner",
                features = listOf("src/test/resources/features/academy_material.feature"),
                tags = listOf("@material", "not @wip", "not @integration"),
                description = "Runs the academy_material.feature Cucumber suite (ACADEMY-4-3)",
                alwaysRerun = true,
            ),
            CucumberTaskSpec(
                name = "cucumberTestMoodle",
                runnerClass = "education.cccp.academy.bdd.AcademyMoodleCucumberRunner",
                features = listOf("src/test/resources/features/academy_moodle.feature"),
                tags = listOf("@moodle", "not @wip", "not @integration"),
                description = "Runs the academy_moodle.feature Cucumber suite (ACADEMY-11-3)",
                alwaysRerun = true,
            ),
            CucumberTaskSpec(
                name = "cucumberTestEnv",
                runnerClass = "education.cccp.academy.bdd.AcademyEnvCucumberRunner",
                features = listOf("src/test/resources/features/academy_env.feature"),
                tags = listOf("@env", "not @wip", "not @integration"),
                description = "Runs the academy_env.feature Cucumber suite (ACADEMY-12-1)",
                alwaysRerun = true,
            ),
            CucumberTaskSpec(
                name = "cucumberTestA11y",
                runnerClass = "education.cccp.academy.bdd.AcademyA11yCucumberRunner",
                features = listOf("src/test/resources/features/academy_a11y.feature"),
                tags = listOf("@a11y", "not @wip", "not @integration"),
                description = "Runs the academy_a11y.feature Cucumber suite (ACADEMY-15)",
                alwaysRerun = true,
            ),
            CucumberTaskSpec(
                name = "cucumberTestMoodleA11y",
                runnerClass = "education.cccp.academy.bdd.AcademyMoodleA11yCucumberRunner",
                features = listOf("src/test/resources/features/academy_moodle_a11y.feature"),
                tags = listOf("@moodle-a11y", "not @wip", "not @integration"),
                description = "Runs the academy_moodle_a11y.feature Cucumber suite (ACADEMY-15 / GBL-011-5)",
                alwaysRerun = true,
            ),
            CucumberTaskSpec(
                name = "cucumberTestAcceptance",
                runnerClass = "education.cccp.academy.bdd.AcademyAcceptanceCucumberRunner",
                features = listOf("src/test/resources/features/academy_acceptance.feature"),
                tags = listOf("@acceptance", "not @wip", "not @integration"),
                description = "Runs the academy_acceptance.feature Cucumber suite (ACADEMY-15 / GBL-011-5)",
                alwaysRerun = true,
            ),
        )
}

gradlePlugin {
    website.set("https://github.com/cccp-education/academy-gradle")
    vcsUrl.set("https://github.com/cccp-education/academy-gradle.git")
    plugins {
        register("academy") {
            id = "education.cccp.academy"
            displayName = "Academy Gradle Plugin"
            description = "Learner experience as a Gradle plugin — Moodle LMS archive (no VPS), opencode agent, BYOK LLM. Single-user build artefact."
            implementationClass = "education.cccp.academy.AcademyPlugin"
            tags = listOf("cccp", "academy", "education", "learning", "lms", "opencode")
        }
    }
}

publishingConventions {
    pomName = "Academy Gradle Plugin"
    pomDescription =
        "Academy Plugin — learner experience consumer via Moodle LMS archive, " +
        "opencode agent and BYOK LLM. No VPS — single-user build artefact."
    developerEmail = "cccp.edu@gmail.com"
}
