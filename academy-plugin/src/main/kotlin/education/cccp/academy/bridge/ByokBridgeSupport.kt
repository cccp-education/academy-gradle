package education.cccp.academy.bridge

import contracts.runtime.LlmProviderKind
import education.cccp.academy.byok.ByokProviderCatalog

/**
 * Small pure adapter between the BYOK domain (ACADEMY-7) and the bridge
 * (ACADEMY-8-1): resolves the descriptive provider id the health probe reports,
 * and renders the documented route list for the task log.
 *
 * No credential ever crosses here — only the provider **id** (never its key).
 */
public object ByokBridgeSupport {
    /** The opencode provider id for [kind] (e.g. `ollama`, `google`). */
    public fun providerIdFor(kind: LlmProviderKind): String = ByokProviderCatalog.specFor(kind).id

    /** The route list as a single log line, read from [BridgeRoutes] (single source). */
    public fun describeRoutes(): String = BridgeRoutes.routes.joinToString(", ") { "${it.method} ${it.path}" }
}
