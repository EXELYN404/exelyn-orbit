package ai.exelyn.orbit.tabs

import ai.exelyn.orbit.browser.media.TabAudioState

data class TabPreview(
    val id: String,
    val title: String,
    val url: String,
    val isIncognito: Boolean,
    val profileId: String = "default",
    val audio: TabAudioState? = null,
    val groupId: String? = null,
    val isPinned: Boolean = false
)
