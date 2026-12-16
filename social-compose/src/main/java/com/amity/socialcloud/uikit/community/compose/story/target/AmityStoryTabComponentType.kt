package com.amity.socialcloud.uikit.community.compose.story.target

import com.amity.socialcloud.uikit.community.compose.story.target.global.AmityStoryGlobalTabViewModel
import kotlinx.coroutines.flow.MutableStateFlow

sealed class AmityStoryTabComponentType {
    data class CommunityFeed(
        val communityId: String,
        // Increase it to reload the stories, for example on pull-to-refresh.
        val refreshKey: Int = 0,
    ) : AmityStoryTabComponentType()
    data class GlobalFeed(
        val refreshEventFlow: MutableStateFlow<Boolean> = MutableStateFlow(false),
        val onStateChanged: (AmityStoryGlobalTabViewModel.TargetListState) -> Unit = {}
    ) : AmityStoryTabComponentType()
}