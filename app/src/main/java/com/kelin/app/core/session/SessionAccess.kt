package com.kelin.app.core.session

import com.kelin.app.domain.model.BootstrapSnapshot
import com.kelin.app.domain.model.SessionPatch

/** Feature ViewModels may only read the shared snapshot through this. */
interface SessionSnapshotReader {
    val snapshot: BootstrapSnapshot?
    val snapshotVersion: Int
    val needsBootstrapRefresh: Boolean
}

/**
 * Only bootstrap / network mutation paths may apply server patches.
 * Feature VMs must not hold a writable SessionStore.
 */
interface SessionPatchApplier {
    fun applyAuthoritativePatch(patch: SessionPatch)
}

fun SessionStore.asReader(): SessionSnapshotReader = object : SessionSnapshotReader {
    override val snapshot: BootstrapSnapshot?
        get() = this@asReader.snapshot
    override val snapshotVersion: Int
        get() = this@asReader.snapshotVersion
    override val needsBootstrapRefresh: Boolean
        get() = this@asReader.needsBootstrapRefresh
}

fun SessionStore.asPatchApplier(): SessionPatchApplier = object : SessionPatchApplier {
    override fun applyAuthoritativePatch(patch: SessionPatch) {
        apply(patch)
    }
}
