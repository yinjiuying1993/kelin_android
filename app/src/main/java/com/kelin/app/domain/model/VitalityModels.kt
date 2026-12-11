package com.kelin.app.domain.model

/**
 * Server life-band codes (awareness). Client never derives these from elapsed time.
 * L0 worst … L4 best for hunger/energy 0..100 buckets.
 */
enum class LifeBand {
    L0,
    L1,
    L2,
    L3,
    L4,
}

/** Presentation tone for vitality / emotion chips — mapped to DesignTokens in UI. */
enum class VitalityTone {
    NEUTRAL,
    WARM,
    COLD,
    CAUTION,
    POSITIVE,
}
