package com.amity.socialcloud.uikit.community.compose.story.target.global

import androidx.compose.runtime.mutableStateOf
import androidx.paging.LoadState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.compose.collectAsLazyPagingItems
import com.amity.socialcloud.sdk.model.social.story.AmityStoryTarget
import com.amity.socialcloud.uikit.common.ui.base.AmityBaseComponent
import com.amity.socialcloud.uikit.common.ui.elements.AmityNewsFeedDivider
import com.amity.socialcloud.uikit.common.ui.theme.AmityTheme
import com.amity.socialcloud.uikit.common.utils.shimmerBackground
import com.amity.socialcloud.uikit.community.compose.AmitySocialBehaviorHelper
import com.amity.socialcloud.uikit.community.compose.livestream.room.view.AmityRoomPlayerPageActivity
import com.amity.socialcloud.uikit.community.compose.story.target.elements.AmityStoryTargetElement
import com.amity.socialcloud.uikit.community.compose.story.target.utils.toRingUiState
import com.amity.socialcloud.uikit.community.compose.story.view.AmityViewStoryPageType
import kotlinx.coroutines.flow.MutableStateFlow

@Composable
fun AmityStoryGlobalTabComponent(
    modifier: Modifier = Modifier,
    refreshEventFlow: MutableStateFlow<Boolean> = MutableStateFlow(false),
    onStateChanged: (AmityStoryGlobalTabViewModel.TargetListState) -> Unit = {},
) {
    val context = LocalContext.current
    val behavior by lazy {
        AmitySocialBehaviorHelper.storyTabComponentBehavior
    }

    val isRefreshing by refreshEventFlow.collectAsState()

    val viewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current) {
        "No ViewModelStoreOwner was provided via LocalViewModelStoreOwner"
    }
    val viewModel =
        viewModel<AmityStoryGlobalTabViewModel>(viewModelStoreOwner = viewModelStoreOwner)

    LaunchedEffect(Unit) {
        viewModel.getLives()
    }

    // PDT-8055: each refresh builds a new list instead of calling targets.refresh().
    // The SDK's SMART query loads unseen targets and then seen targets, and its mediator does not
    // reset after the seen step. A refresh on the same list therefore asks for seen targets only,
    // so a new unseen story never shows and an unseen ring disappears. A new list gets a new
    // mediator, which starts again from the unseen step.
    var targetsGeneration by remember { mutableIntStateOf(0) }
    val targets = remember(targetsGeneration) {
        viewModel.getTargets()
    }.collectAsLazyPagingItems()
    val livePosts by viewModel.livePosts.collectAsState()

    // A new list reports "not loading, 0 items" before its server request starts. Reporting that
    // as EMPTY hides the row for a moment. On For You the list then keeps its position on the
    // first post, so the row stays scrolled out of view after it comes back. Report EMPTY only
    // after this list's server refresh has started and finished.
    var hasMediatorStarted by remember(targetsGeneration) { mutableStateOf(false) }
    val mediatorRefreshState = targets.loadState.mediator?.refresh
    LaunchedEffect(targetsGeneration, mediatorRefreshState) {
        if (mediatorRefreshState is LoadState.Loading) hasMediatorStarted = true
    }
    val hasRefreshFinished = targets.loadState.mediator == null ||
            (hasMediatorStarted && mediatorRefreshState is LoadState.NotLoading)

    val targetListState by viewModel.targetListState.collectAsState()

    LaunchedEffect(targets.itemSnapshotList.items) {
        AmityStorySharedGlobalTargetsObject.setTargets(targets.itemSnapshotList.items)
    }

    LaunchedEffect(targets.itemCount) {
        viewModel.prefetchStoriesFromTargets(targets.itemSnapshotList.items)
    }

    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            targetsGeneration++
            viewModel.getLives()
        }
    }

    AmityBaseComponent(componentId = "story_tab_component") {
        AmityStoryGlobalTabViewModel.TargetListState.from(
            loadState = targets.loadState,
            itemCount = targets.itemCount,
            livePostCount = livePosts.size
        ).let {
            if (it == AmityStoryGlobalTabViewModel.TargetListState.EMPTY && !hasRefreshFinished) {
                AmityStoryGlobalTabViewModel.TargetListState.LOADING
            } else {
                it
            }
        }.let {
            onStateChanged(it)
            viewModel.setTargetListState(it)
        }
        Column(
            modifier = modifier.fillMaxWidth()
        ) {
            if (
                targetListState == AmityStoryGlobalTabViewModel.TargetListState.LOADING
                || targetListState == AmityStoryGlobalTabViewModel.TargetListState.SUCCESS
            ) {
                AmityNewsFeedDivider(modifier)
            }
            LazyRow(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp),
                modifier = modifier
                    .fillMaxWidth()
            ) {
                when (targetListState) {

                    AmityStoryGlobalTabViewModel.TargetListState.EMPTY -> {

                    }

                    AmityStoryGlobalTabViewModel.TargetListState.LOADING -> {
                        items(6) {
                            AmityStoryShimmer(modifier)
                        }
                    }

                    AmityStoryGlobalTabViewModel.TargetListState.SUCCESS -> {

//                        items(count = 1){
//                            // mock
//                            AmityLiveRoomTarget(
//                                post = null,
//                                onClick = {}
//                            )
//                        }

                        items(livePosts) { post ->

                                AmityLiveRoomTarget(
                                    post = post,
                                ) {
                                    val intent = AmityRoomPlayerPageActivity.newIntent(
                                        context = context,
                                        post = post
                                    )
                                    context.startActivity(intent)
                                }

                        }


                        items(
                            count = targets.itemCount,
                            key = { targets[it]?.getTargetId() ?: it }
                        ) { index ->
                            val target = targets[index]
                            val community = if (target is AmityStoryTarget.COMMUNITY) {
                                target.getCommunity()
                            } else {
                                null
                            }
                            if (target == null || community == null) return@items

                            AmityStoryTargetElement(
                                modifier = modifier,
                                componentScope = getComponentScope(),
                                community = community,
                                ringUiState = target.toRingUiState(),
                                isCommunityTarget = false,
                                hasManageStoryPermission = false,
                            ) {
                                AmityStorySharedGlobalTargetsObject.setSelectedTarget(
                                    index = index,
                                    target = target
                                )

                                behavior.goToViewStoryPage(
                                    context = context,
                                    type = AmityViewStoryPageType.GlobalFeed(
                                        communityId = target.getTargetId()
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AmityStoryShimmer(
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.size(width = 72.dp, height = 118.dp)
    ) {
        Box(
            modifier = modifier
                .size(72.dp)
                .shimmerBackground(
                    color = AmityTheme.colors.baseShade4,
                    shape = RoundedCornerShape(64.dp)
                )
        )
        Box(
            Modifier
                .padding(top = 8.dp)
                .width(64.dp)
                .height(8.dp)
                .shimmerBackground(
                    color = AmityTheme.colors.baseShade4,
                    shape = RoundedCornerShape(12.dp)
                )
        )
    }
}

@Preview
@Composable
fun PreviewAmityStoryGlobalTargetTabComponent() {
    AmityStoryGlobalTabComponent()
}