package com.fearmikey.rf_reapr.domain.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The active project (engagement) and its parsed scope. */
data class EngagementContext(
    val projectId: String,
    val name: String,
    val scopeText: String,
    val scope: ScopeMatcher
)

/**
 * Process-wide view of the active engagement, like [ActiveTaskMonitor]. Written only by
 * ActiveProjectStore; read by repositories (to tag logs/scans/findings) and by the
 * shared out-of-scope warning composable.
 */
object ActiveEngagement {
    private val _current = MutableStateFlow<EngagementContext?>(null)
    val current: StateFlow<EngagementContext?> = _current.asStateFlow()

    fun check(target: String): ScopeMatcher.Verdict =
        _current.value?.scope?.check(target) ?: ScopeMatcher.Verdict.NO_SCOPE

    internal fun publish(context: EngagementContext?) {
        _current.value = context
    }

    private val _strictScope = MutableStateFlow(false)

    /** Settings > Strict scope: active tools refuse out-of-scope targets (see [ScopeGate]). */
    val strictScope: StateFlow<Boolean> = _strictScope.asStateFlow()

    fun setStrictScope(enabled: Boolean) {
        _strictScope.value = enabled
    }
}

/**
 * Strict-scope enforcement for tools that send traffic to a target. With strict scope on
 * and a project scope defined, a target that is out of scope or explicitly excluded is
 * refused; without strict scope the tools only show ScopeWarning.
 *
 * Targets the scope can't judge without DNS ([ScopeMatcher.Verdict.UNKNOWN], e.g. a
 * hostname when the scope lists only IP ranges) are allowed: resolving them here would
 * itself be traffic, and refusing them would block every hostname.
 */
object ScopeGate {
    fun isBlocked(target: String): Boolean = isBlocked(ActiveEngagement.check(target), ActiveEngagement.strictScope.value)

    fun isBlocked(verdict: ScopeMatcher.Verdict, strict: Boolean): Boolean =
        strict && (verdict == ScopeMatcher.Verdict.OUT_OF_SCOPE || verdict == ScopeMatcher.Verdict.EXCLUDED)

    /** Shown when a tool refuses to start (view models surface it as their error text). */
    fun blockedMessage(target: String): String =
        "$target is outside the authorized scope. Strict scope is on, so it was not contacted."
}
