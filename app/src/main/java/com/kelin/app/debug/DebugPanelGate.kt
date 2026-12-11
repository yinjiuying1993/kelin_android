package com.kelin.app.debug

import com.kelin.app.core.log.KelinLogRedaction

/**
 * Debug panel facts (A10-T02).
 * Release passes isDebugBuild = false and gets no lines.
 * Lines stay on the log redline: no tokens, bodies, or audio paths.
 */
object DebugPanelGate {
    fun allows(isDebugBuild: Boolean): Boolean = isDebugBuild

    fun lines(environment: String, isDebugBuild: Boolean): List<String> {
        if (!allows(isDebugBuild)) return emptyList()
        val line = "env=$environment"
        if (KelinLogRedaction.hits(line).isNotEmpty()) return emptyList()
        return listOf(line)
    }
}
