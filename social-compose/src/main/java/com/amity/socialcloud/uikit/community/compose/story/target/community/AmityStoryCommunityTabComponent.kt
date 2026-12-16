package com.amity.socialcloud.uikit.community.compose.story.target.community

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rxjava3.subscribeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.compose.collectAsLazyPagingItems
import com.amity.socialcloud.sdk.api.core.AmityCoreClient
import com.amity.socialcloud.sdk.api.social.AmitySocialClient
import com.amity.socialcloud.sdk.helper.core.coroutines.asFlow
import com.amity.socialcloud.sdk.model.social.story.AmityStory
import com.amity.socialcloud.sdk.model.social.story.AmityStoryTarget
import com.amity.socialcloud.uikit.common.ui.base.AmityBaseComponent
import com.amity.socialcloud.uikit.common.utils.isSignedIn
import com.amity.socialcloud.uikit.community.compose.AmitySocialBehaviorHelper
import com.amity.socialcloud.uikit.community.compose.livestream.room.view.AmityRoomPlayerPageActivity
import com.amity.socialcloud.uikit.community.compose.story.target.elements.AmityStoryTargetElement
import com.amity.socialcloud.uikit.community.compose.story.target.utils.AmityStoryTargetRingUiState
import com.amity.socialcloud.uikit.community.compose.story.target.utils.toRingUiState
import com.amity.socialcloud.uikit.community.compose.story.view.AmityViewStoryPageType
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

@Composable
fun AmityStoryCommunityTabComponent(
    modifier: Modifier = Modifier,
    communityId: String,
    refreshKey: Int = 0,
) {
    val context = LocalContext.current
    val behavior by lazy {
        AmitySocialBehaviorHelper.storyTabComponentBehavior
    }

    val viewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current) {
        "No ViewModelStoreOwner was provided via LocalViewModelStoreOwner"
    }
    val viewModel =
        viewModel<AmityStoryCommunityTabViewModel>(viewModelStoreOwner = viewModelStoreOwner)

    val hasManageStoryPermission by remember(viewModel, communityId) {
        viewModel.checkMangeStoryPermission(communityId)
    }.subscribeAsState(initial = false)

    val stories = remember(viewModel, communityId) {
        viewModel.getStories(communityId)
    }.collectAsLazyPagingItems()

    LaunchedEffect(refreshKey) {
        if (refreshKey > 0) stories.refresh()
    }

    val target by remember(viewModel, communityId) {
        viewModel.observeStoryTarget(communityId)
    }.subscribeAsState(initial = null)

    // Keyed on refreshKey: a new subscription fetches the live rooms again, so a live room that
    // started or ended shows in the story row after pull-to-refresh (PDT-8055).
    val livePosts by remember(viewModel, communityId, refreshKey) {
        viewModel.getLives(communityId)
    }.collectAsState(initial = emptyList())

    val storyTargetRingUiState by remember(target, stories.itemCount) {
        derivedStateOf {
            if (stories.itemCount == 0) {
                AmityStoryTargetRingUiState.NO_STORY
            } else {
                target?.toRingUiState() ?: AmityStoryTargetRingUiState.SEEN
            }
        }
    }

    val communityFromTarget by remember(target) {
        derivedStateOf {
            (target as? AmityStoryTarget.COMMUNITY)?.getCommunity()
        }
    }

    val communityDirect by remember(viewModel, communityId) {
        viewModel.getCommunity(communityId)
    }.subscribeAsState(initial = null)

    val community = communityFromTarget ?: communityDirect

    val isStoryEmpty by remember(stories.itemCount) {
        derivedStateOf {
            stories.itemCount == 0
        }
    }

    val hasLivePosts = livePosts.isNotEmpty()

    val allowAllUserStoryCreation by if (!AmityCoreClient.isSignedIn()) {
        remember { mutableStateOf(false) }
    } else {
        AmitySocialClient.getSettings()
            .asFlow()
            .map { it.getStorySettings().isAllowAllUserToCreateStory() }
            .catch {
                emit(false)
            }
            .collectAsState(initial = false)
    }

    val shouldShowStoryCreationButton by remember(
        allowAllUserStoryCreation,
        hasManageStoryPermission,
        community?.isJoined()
    ) {
        derivedStateOf {
            (allowAllUserStoryCreation || hasManageStoryPermission)
                    && (community?.isJoined() == true)
        }
    }

    if (!shouldShowStoryCreationButton && isStoryEmpty && !hasLivePosts) return
    if (community == null && !hasLivePosts) return

    AmityBaseComponent(componentId = "story_tab_component") {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp)
        ) {

            if(community != null && (shouldShowStoryCreationButton || !isStoryEmpty)) {
                item {
                    AmityStoryTargetElement(
                        modifier = Modifier,
                        componentScope = getComponentScope(),
                        community = community,
                        ringUiState = storyTargetRingUiState,
                        isCommunityTarget = true,
                        hasManageStoryPermission = shouldShowStoryCreationButton,
                    ) {
                        if (shouldShowStoryCreationButton && isStoryEmpty) {
                            behavior.goToCreateStoryPage(
                                context = context,
                                targetId = communityId,
                                targetType = AmityStory.TargetType.COMMUNITY,
                            )
                        } else {
                            behavior.goToViewStoryPage(
                                context = context,
                                type = AmityViewStoryPageType.CommunityFeed(
                                    communityId = target?.getTargetId() ?: ""
                                )
                            )
                        }
                    }
                }
            }

//            item {
//                // mock
//                AmityCommunityLiveRoomTarget(
//                    post = null,
//                    onClick = {}
//                )
//            }

            items(
                items = livePosts,
                key = { it.getPostId() }
            ) { post ->
                AmityCommunityLiveRoomTarget(
                    post = post,
                ) {
                    val intent = AmityRoomPlayerPageActivity.newIntent(
                        context = context,
                        post = post
                    )
                    context.startActivity(intent)
                }
            }
        }
    }
}

@Preview
@Composable
fun AmityStoryCommunityTargetTabComponentPreview() {
    AmityStoryCommunityTabComponent(
        communityId = ""
    )
}