package education.cccp.academy.a11y

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** ACADEMY-15 — the accessibility standard the report refers to. */
@Serializable
public enum class A11yStandard {
    WCAG_21_AA,
    RGAA_41,
}

/** ACADEMY-15 — the deliverable family a finding belongs to. */
@Serializable
public enum class A11yDeliverable {
    HTML,
    EPUB,
    PDF,
    VIDEO,
    MOODLE,
}

/** ACADEMY-15 — the finding severity. Only `ERROR` can fail the strict gate. */
@Serializable
public enum class A11ySeverity {
    ERROR,
    WARNING,
    INFO,
}

/** ACADEMY-15 — stable rule identifiers, shared with producer reports. */
public object A11yRules {
    public const val VIDEO_SUBTITLES_MISSING: String = "video-subtitles-missing"
    public const val VIDEO_TRANSCRIPT_MISSING: String = "video-transcript-missing"
    public const val AUDIO_DESCRIPTION_MISSING: String = "audio-description-missing"
    public const val PRODUCER_REPORT_MISSING: String = "producer-report-missing"
    public const val PRODUCER_REPORT_INCOMPLETE: String = "producer-report-incomplete"
    public const val PRODUCER_FINDING: String = "producer-finding"
    public const val PDF_NOT_TAGGED: String = "pdf-not-tagged"
    public const val MOODLE_LANG_MISSING: String = "moodle-lang-missing"
    public const val MOODLE_IMAGE_ALT_MISSING: String = "moodle-image-alt-missing"
    public const val MOODLE_FORM_CONTROL_LABEL_MISSING: String = "moodle-form-control-label-missing"
    public const val MOODLE_TABLE_HEADER_MISSING: String = "moodle-table-header-missing"
    public const val MOODLE_H1_MISSING: String = "moodle-h1-missing"
    public const val MOODLE_PAGE_UNREACHABLE: String = "moodle-page-unreachable"
}

/**
 * ACADEMY-15 — one accessibility finding.
 *
 * `rule` is a stable string, not an enum, so a producer report can carry a rule
 * academy does not know yet without breaking the reader.
 */
@Serializable
public data class A11yFinding(
    val deliverable: A11yDeliverable,
    val rule: String,
    val severity: A11ySeverity,
    val location: String,
    val message: String,
)

/** ACADEMY-15 — the overall verdict of one material audit. */
@Serializable
public enum class A11yReadiness {
    VERIFIED,
    DEGRADED,
    MISSING,
}

/**
 * ACADEMY-15 — the material accessibility report, written next to the audit.
 *
 * `limits` is part of the deliverable: a report that does not declare what it
 * did not check is a false promise.
 */
@Serializable
public data class MaterialA11yReport(
    val version: Int = 1,
    val standard: A11yStandard = A11yStandard.WCAG_21_AA,
    val readiness: A11yReadiness,
    val findings: List<A11yFinding> = emptyList(),
    val limits: List<String> = emptyList(),
) {
    public companion object {
        private val json =
            Json {
                prettyPrint = true
                ignoreUnknownKeys = true
            }

        public fun toJson(report: MaterialA11yReport): String = json.encodeToString(report)

        public fun fromJson(text: String): MaterialA11yReport = json.decodeFromString(text)
    }
}
