package com.kelin.app.data.wizard

/**
 * Wizard request budgets (A5X-T23).
 * The four writes wait 120 seconds. List and detail stay on the short read budget.
 * Room chat is not in this table.
 */
object WizardTimeouts {
    const val WRITE_SECONDS: Long = 120

    const val READ_SECONDS: Long = 15

    /** Voice budget for `POST /chat`. It is not a wizard write. */
    const val CHAT_POST_SECONDS: Long = 80

    fun appliesTo(path: String): Boolean = classify(path) != null

    fun seconds(path: String): Long = when (requireNotNull(classify(path))) {
        Kind.WRITE -> WRITE_SECONDS
        Kind.READ -> READ_SECONDS
    }

    private fun classify(path: String): Kind? {
        val bare = path.substringBefore('?')
        return when {
            bare == WizardPaths.PEACH ||
                bare == WizardPaths.ZIWEI ||
                bare == WizardPaths.DIVINATION ||
                bare == WizardPaths.TAROT -> Kind.WRITE
            bare == WizardPaths.READINGS ||
                bare.startsWith("${WizardPaths.READINGS}/") -> Kind.READ
            else -> null
        }
    }

    private enum class Kind { WRITE, READ }
}
