package com.niclaw.reposttiktok.core.caption

import com.niclaw.reposttiktok.core.model.Hashtag

object HashtagComposer {
    private val tagPattern = Regex("[\\p{L}\\p{N}_]+")

    fun normalize(input: String): String? {
        val cleaned = input.trim().removePrefix("#").trim()
        if (cleaned.isBlank() || !tagPattern.matches(cleaned)) return null
        return "#$cleaned"
    }

    fun unique(tags: Iterable<String>): List<String> {
        val seen = linkedSetOf<String>()
        return tags.mapNotNull(::normalize).filter { seen.add(it.lowercase()) }
    }

    fun compose(caption: String, hashtags: List<Hashtag>): String {
        val selected = unique(hashtags.filter { it.enabled }.map { it.text })
        val existing = unique(Regex("#[\\p{L}\\p{N}_]+").findAll(caption).map { it.value }.toList())
        val additions = selected.filterNot { tag -> existing.any { it.equals(tag, ignoreCase = true) } }
        return listOf(caption.trim(), additions.joinToString(" ")).filter { it.isNotBlank() }.joinToString("\n\n")
    }
}
