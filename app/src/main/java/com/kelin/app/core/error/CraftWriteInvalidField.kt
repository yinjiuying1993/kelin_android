package com.kelin.app.core.error

/**
 * `INVALID_INPUT` details.field for a craft write.
 * Values match `CraftContentRejected.field` in the server skill body.
 */
enum class CraftWriteInvalidField {
    TITLE,
    KEYWORDS,
    DETAIL,
    REFERENCE_LINKS,
    ;

    val hint: String
        get() = when (this) {
            TITLE -> "标题需要再改一改。"
            KEYWORDS -> "关键词需要再改一改。"
            DETAIL -> "正文需要再改一改。"
            REFERENCE_LINKS -> "参考链接需要再改一改。"
        }

    companion object {
        fun fromApi(field: String): CraftWriteInvalidField? = when (field) {
            "title" -> TITLE
            "keywords" -> KEYWORDS
            "detail" -> DETAIL
            "reference_links" -> REFERENCE_LINKS
            else -> null
        }
    }
}
