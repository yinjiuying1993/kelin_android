package com.kelin.app.data.network

/**
 * Contract fingerprints for A1 DTO work.
 *
 * - S1 reviewed OpenAPI SHA (V1 scope lock, `1_plan/v1_phases/STATUS.md`)
 * - Current server fixture export fingerprint (`4_server/fixtures/manifest.json`)
 *
 * A1-T03 bootstrap fixtures follow current `app/schemas/bootstrap.py`
 * (no onboarding / no five-round hatching third state).
 * `no_spirit.json` is copied from `GET_api_v1_bootstrap/success.json`.
 * `just_created.json` / `full_user.json` are derived from SpiritPublic + RoomPublic
 * + MemoryPublic shapes used by the same export (not the outdated iOS draft envelopes
 * that still carry closeness/bond/report/primary_emotion_label).
 */
object ContractVersions {
    const val S1_REVIEWED_OPENAPI_SHA256 =
        "b2983c42ecfdfc75b2544b4d3007f74c075819739c187584e5867cb6b190f328"

    const val FIXTURE_MANIFEST_OPENAPI_SHA256 =
        "6c231c2e6332f1e79780e85be24a4b9fb93d8fe0884b93050cb066b17c43bc49"

    const val BOOTSTRAP_FIXTURE_SET = "no_spirit|just_created|full_user"

    /** A5-T06 memory fixture set fingerprint label (see MemoryContractManifest). */
    const val MEMORY_FIXTURE_SET = MemoryContractManifest.MEMORY_FIXTURE_SET
}
