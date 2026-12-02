import build.CucumberTaskSpec
import org.gradle.plugin.compatibility.compatibility
import org.gradle.plugins.signing.SigningExtension

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    `java-gradle-plugin`
    `maven-publish`
    alias(libs.plugins.plugin.publish)
    // LINT-ADOPT-13 (S-336) — static analysis gate; the CI runs `./gradlew build`
    // → `check` includes ktlintCheck, so the gate is free (no extra step).
    id("education.cccp.build.lint") version "0.0.24"
    // CNV-19.2 — focused Cucumber runners registered by the convention.
    id("education.cccp.build.cucumber") version "0.0.24"
}

group = "education.cccp"
version = "0.0.3"

java {
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
    withSourcesJar()
    withJavadocJar()
}

kotlin {
    jvmToolchain(25)
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict")
    }
}

// ACADEMY-16 — the workstation manifest records the academy version that
// produced it. The plugin reads it from its own jar manifest, so the value
// cannot drift from the published artifact.
tasks.jar {
    manifest {
        attributes("Implementation-Version" to project.version)
    }
}

repositories {
    mavenCentral()
    gradlePluginPortal()
    maven("https://jitpack.io")
}

val functionalTest by sourceSets.creating {
    java.srcDir("src/functionalTest/kotlin")
    resources.srcDir("src/functionalTest/resources")
}

sourceSets.test {
    java.srcDir("src/test/scenarios")
}

dependencies {
    compileOnly(gradleApi())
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

    add(functionalTest.implementationConfigurationName, gradleTestKit())
    add(functionalTest.implementationConfigurationName, libs.kotlin.test.junit5)
    add(functionalTest.implementationConfigurationName, libs.junit.jupiter)
    add(functionalTest.runtimeOnlyConfigurationName, libs.junit.platform.launcher)
}

val functionalTestTask =
    tasks.register<Test>("functionalTest") {
        testClassesDirs = functionalTest.output.classesDirs
        classpath = configurations[functionalTest.runtimeClasspathConfigurationName] + functionalTest.output
        useJUnitPlatform()
    }

gradlePlugin.testSourceSets.add(functionalTest)
tasks.check { dependsOn(functionalTestTask) }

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

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    testLogging {
        events("passed", "skipped", "failed")
        showStandardStreams = true
    }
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
            // ACADEMY-16 — Gradle Plugin Portal compatibility metadata.
            // Declared false until the plugin's tasks are proven with the
            // feature enabled (honest declaration, no badge claim).
            compatibility {
                features {
                    configurationCache.set(false)
                    isolatedProjects.set(false)
                }
            }
        }
    }
}

publishing {
    publications {
        withType<MavenPublication> {
            pom {
                name.set("Academy Gradle Plugin")
                description.set(
                    "Academy Plugin — consommateur d'expérience pédagogique via Moodle LMS archive, opencode agent et BYOK LLM. Aucun VPS - artefact de build mono-utilisateur.",
                )
                url.set("https://github.com/cccp-education/academy-gradle")
                licenses {
                    license {
                        name.set("Apache-2.0")
                        url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                    }
                }
                developers {
                    developer {
                        id.set("cccp-education")
                        name.set("CCCP Education")
                        email.set("cccp.edu@gmail.com")
                    }
                }
                scm {
                    connection.set("https://github.com/cccp-education/academy-gradle.git")
                    developerConnection.set("https://github.com/cccp-education/academy-gradle.git")
                    url.set("https://github.com/cccp-education/academy-gradle")
                }
            }
        }
    }
    repositories {
        mavenCentral()
    }
}

// CNV-16 — apply signing only when a signature is expected. plugin-publish
// auto-signs as soon as it sees the signing plugin, so applying it on JitPack
// (no GPG key) would fail publishToMavenLocal.
val jitpackBuild = providers.environmentVariable("JITPACK").orNull == "true"
val isPublishing = System.getenv("CCCP_PUBLISH") == "true"
val isCi = System.getenv("CI") == "true"
if (!jitpackBuild && (isPublishing || !isCi) && !version.toString().endsWith("-SNAPSHOT")) {
    apply(plugin = "signing")
    configure<SigningExtension> {
        useGpgCmd()
        sign(publishing.publications)
    }
}
