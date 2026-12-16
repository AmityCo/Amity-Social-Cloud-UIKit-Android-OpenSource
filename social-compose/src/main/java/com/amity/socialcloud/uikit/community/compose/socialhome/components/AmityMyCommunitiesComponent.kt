package com.amity.socialcloud.uikit.community.compose.socialhome.components

import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import androidx.paging.LoadState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.compose.collectAsLazyPagingItems
import com.amity.socialcloud.uikit.common.ui.base.AmityBaseComponent
import com.amity.socialcloud.uikit.common.ui.elements.AmityNewsFeedDivider
import com.amity.socialcloud.uikit.common.ui.scope.AmityComposePageScope
import com.amity.socialcloud.uikit.community.compose.AmitySocialBehaviorHelper
import com.amity.socialcloud.uikit.community.compose.socialhome.AmitySocialHomePageViewModel
import com.amity.socialcloud.uikit.community.compose.socialhome.elements.AmityCommunityView
import com.amity.socialcloud.uikit.community.compose.socialhome.elements.AmityCreateCommunityCard
import com.amity.socialcloud.uikit.community.compose.ui.shimmer.AmityCommunityListShimmer

// The same indicator time as the community profile page (AmityCommunityProfilePage).
private const val PULL_REFRESH_INDICATOR_DURATION_MS = 1500L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AmityMyCommunitiesComponent(
    modifier: Modifier = Modifier,
    pageScope: AmityComposePageScope? = null,
) {
    val context = LocalContext.current
    val behavior by lazy {
        AmitySocialBehaviorHelper.myCommunitiesComponentBehavior
    }

    val viewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current) {
        "No ViewModelStoreOwner was provided via LocalViewModelStoreOwner"
    }
    val viewModel =
        viewModel<AmitySocialHomePageViewModel>(viewModelStoreOwner = viewModelStoreOwner)

    val communities = remember { viewModel.getMyCommunities() }.collectAsLazyPagingItems()
    val communityListState by viewModel.communityListState.collectAsState()

    // PDT-8055: pull-to-refresh reloads the list, for example after the user joins or is added
    // to a community on another device.
    val scope = rememberCoroutineScope()
    var isPullRefreshing by remember { mutableStateOf(false) }
    val onRefresh: () -> Unit = {
        communities.refresh()
        isPullRefreshing = true
        scope.launch {
            delay(PULL_REFRESH_INDICATOR_DURATION_MS)
            isPullRefreshing = false
        }
    }
    Column(modifier = modifier.fillMaxSize()) {
        AmityNewsFeedDivider()
        Spacer(modifier.height(8.dp))
        AmityBaseComponent(
            pageScope = pageScope,
            componentId = "my_communities"
        ) {
            PullToRefreshBox(
                isRefreshing = isPullRefreshing,
                onRefresh = onRefresh,
                modifier = modifier.fillMaxSize(),
            ) {
            LazyColumn(
                modifier = modifier.fillMaxSize()
            ) {
                // Keep the loaded list on screen during a pull. Without this the refresh shows
                // the shimmer in place of the list.
                val refreshState = communities.loadState.refresh
                AmitySocialHomePageViewModel.CommunityListState.from(
                    loadState = if (refreshState is LoadState.Loading && communities.itemCount > 0) {
                        LoadState.NotLoading(endOfPaginationReached = false)
                    } else {
                        refreshState
                    },
                    itemCount = communities.itemCount,
                ).let(viewModel::setCommunityListState)

                // Add "Create community" card as the first item
                item(key = "create_community_card") {
                    AmityCreateCommunityCard(
                        modifier = modifier,
                        pageScope = pageScope,
                        componentScope = getComponentScope(),
                        onClick = {
                            behavior.goToCreateCommunityPage(context)
                        }
                    )
                }

                when (communityListState) {
                    AmitySocialHomePageViewModel.CommunityListState.SUCCESS -> {
                        items(
                            count = communities.itemCount,
                            key = { index -> "community_$index" }
                        ) { index ->
                            val community = communities[index] ?: return@items

                            AmityCommunityView(
                                modifier = modifier,
                                pageScope = pageScope,
                                componentScope = getComponentScope(),
                                community = community,
                            ) {
                                behavior.goToCommunityProfilePage(
                                    context = context,
                                    community = community,
                                )
                            }
                        }
                    }

                    AmitySocialHomePageViewModel.CommunityListState.LOADING -> {
                        item {
                            AmityCommunityListShimmer()
                        }
                    }

                    AmitySocialHomePageViewModel.CommunityListState.EMPTY -> {}
                    AmitySocialHomePageViewModel.CommunityListState.ERROR -> {}
                }
            }
            }
        }
    }
}