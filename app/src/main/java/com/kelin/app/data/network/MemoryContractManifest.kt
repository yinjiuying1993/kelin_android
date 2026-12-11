package com.kelin.app.data.network

/**
 * A5-T06 memory fixture / endpoint lock.
 * S5 OpenAPI SHA in plan STATUS is still 待核实 — lock against fixture export + S1 reviewed SHA.
 */
object MemoryContractManifest {
    const val TASK_ID: String = "A5-T06"

    /** Same reviewed S1 SHA used by A1; S5 stage SHA not yet locked in STATUS. */
    const val DOCUMENT_REVIEWED_OPENAPI_SHA256: String =
        ContractVersions.S1_REVIEWED_OPENAPI_SHA256

    const val FIXTURE_MANIFEST_OPENAPI_SHA256: String =
        ContractVersions.FIXTURE_MANIFEST_OPENAPI_SHA256

    const val MEMORY_FIXTURE_SET: String =
        "list.success|list.pages|list.errors|mutations.success|mutations.conflicts"

    val requiredEndpoints: List<String> = listOf(
        "GET /api/v1/memories",
        "PATCH /api/v1/memories/{memory_id}",
        "DELETE /api/v1/memories/{memory_id}",
        "DELETE /api/v1/memories",
    )

    val memoryPublicRequiredKeys: List<String> = listOf(
        "id",
        "type",
        "summary",
        "salience",
        "confidence",
        "status",
        "version",
        "created_at",
    )

    val memoryPublicTypeValues: Set<String> = setOf(
        "preference",
        "knowledge",
        "emotion",
        "relationship",
    )

    val memoryPublicStatusValues: Set<String> = setOf(
        "active",
        "sealed",
        "deleted",
    )

    val forbiddenLegacyTypes: Set<String> = setOf("speech", "sight")

    val requiredListFixturePaths: List<String> = listOf(
        "fixtures/memories/list/success.json",
        "fixtures/memories/list/business_error.json",
        "fixtures/memories/list/missing_required_field.json",
        "fixtures/memories/list/page_empty.json",
        "fixtures/memories/list/page_first.json",
        "fixtures/memories/list/page_middle.json",
        "fixtures/memories/list/page_last.json",
        "fixtures/memories/list/invalid_or_expired_cursor.json",
        "fixtures/memories/list/filter_mismatch_cursor.json",
    )

    val requiredMutationFixturePaths: List<String> = listOf(
        "fixtures/memories/mutations/patch_correct_success.json",
        "fixtures/memories/mutations/patch_idempotency_conflict.json",
        "fixtures/memories/mutations/patch_version_conflict.json",
        "fixtures/memories/mutations/patch_not_found.json",
        "fixtures/memories/mutations/patch_illegal_state.json",
        "fixtures/memories/mutations/delete_success.json",
        "fixtures/memories/mutations/clear_success.json",
    )
}
