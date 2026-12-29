package com.niclaw.reposttiktok.core.model

enum class OpenBehavior { HOME, IMPORT, PREVIEW }
enum class ImportPreference { KEEP_ORIGINAL, ASK_BEFORE_COPY, COPY_TO_APP }
enum class HashtagInsertionMode { APPEND_TO_CAPTION, SEPARATE_EDITABLE_SECTION }
data class Hashtag(val text: String, val enabled: Boolean = true)
data class AppSettings(
    val hashtags: List<Hashtag> = emptyList(),
    val defaultCaption: String = "",
    val hashtagInsertionMode: HashtagInsertionMode = HashtagInsertionMode.SEPARATE_EDITABLE_SECTION,
    val darkTheme: Boolean = true,
    val floatingBubbleEnabled: Boolean = false,
    val openBehavior: OpenBehavior = OpenBehavior.HOME,
    val importPreference: ImportPreference = ImportPreference.ASK_BEFORE_COPY,
    val cleanupTemporaryFiles: Boolean = true
)
