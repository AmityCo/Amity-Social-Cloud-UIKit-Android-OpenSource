package com.amity.socialcloud.uikit.community.compose.story.view

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap

/**
 * Story comment counts that the user changed on this device and the SDK does not show yet (PDT-8030).
 *
 * The SDK story row does not go up when the user adds a story comment. The story page shows the
 * expected count from this store until the SDK count moves away from the baseline. The SDK count
 * moves when the SDK changes it locally (delete) or when the refreshed story arrives from the server.
 * Then the entry is removed and the SDK count shows again, so nothing is counted twice.
 */
object AmityStoryCommentCountStore {

    data class Entry(val baseline: Int, val expected: Int)

    private val lastSdkCounts = ConcurrentHashMap<String, Int>()

    private val _entries = MutableStateFlow<Map<String, Entry>>(emptyMap())
    val entries: StateFlow<Map<String, Entry>> = _entries.asStateFlow()

    /** The count to show: the expected count while an entry exists, otherwise the SDK count. */
    fun displayCount(entries: Map<String, Entry>, storyId: String, sdkCount: Int): Int {
        return entries[storyId]?.expected ?: sdkCount
    }

    /** The story page reports each SDK count it shows. An entry is removed when the SDK count moves. */
    fun onSdkCount(storyId: String, sdkCount: Int) {
        lastSdkCounts[storyId] = sdkCount
        _entries.update { current ->
            val entry = current[storyId]
            if (entry != null && entry.baseline != sdkCount) current - storyId else current
        }
    }

    /** Read before the SDK call. Returns null when the story page has not shown this story. */
    fun baselineFor(storyId: String): Int? {
        return _entries.value[storyId]?.baseline ?: lastSdkCounts[storyId]
    }

    /** Call after a successful add (+1) or delete (-1), with the baseline read before the SDK call. */
    fun onCommentCountChanged(storyId: String, baseline: Int, delta: Int) {
        _entries.update { current ->
            val entry = current[storyId] ?: Entry(baseline = baseline, expected = baseline)
            val updated = entry.copy(expected = (entry.expected + delta).coerceAtLeast(0))
            // The SDK already moved away from the baseline, so its count is up to date.
            if (lastSdkCounts[storyId] != updated.baseline) current - storyId else current + (storyId to updated)
        }
    }

    /** Remove the entries of these stories, for example when their story page closes. */
    fun clear(storyIds: Collection<String>) {
        storyIds.forEach { lastSdkCounts.remove(it) }
        _entries.update { it - storyIds.toSet() }
    }
}
