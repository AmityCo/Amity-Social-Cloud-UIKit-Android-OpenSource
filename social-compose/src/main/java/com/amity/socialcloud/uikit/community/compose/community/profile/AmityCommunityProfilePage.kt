import android.annotation.SuppressLint
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.waterfall
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.amity.socialcloud.sdk.api.core.AmityCoreClient
import com.amity.socialcloud.sdk.api.social.AmitySocialClient
import com.amity.socialcloud.sdk.helper.core.coroutines.asFlow
import com.amity.socialcloud.sdk.model.core.permission.AmityPermission
import com.amity.socialcloud.sdk.model.social.community.AmityCommunityPostSettings
import com.amity.socialcloud.sdk.model.social.post.AmityPost
import com.amity.socialcloud.uikit.common.eventbus.AmityUIKitSnackbar
import com.amity.socialcloud.uikit.common.ui.base.AmityBaseComponent
import com.amity.socialcloud.uikit.common.ui.base.AmityBaseElement
import com.amity.socialcloud.uikit.common.ui.base.AmityBasePage
import com.amity.socialcloud.uikit.common.ui.theme.AmityTheme
import com.amity.socialcloud.uikit.common.utils.closePage
import com.amity.socialcloud.uikit.common.utils.getIcon
import com.amity.socialcloud.uikit.common.utils.isSignedIn
import com.amity.socialcloud.uikit.common.utils.isVisitor
import com.amity.socialcloud.uikit.community.compose.AmitySocialBehaviorHelper
import com.amity.socialcloud.uikit.community.compose.R
import com.amity.socialcloud.uikit.community.compose.localization.DefaultAmitySocialStringProvider
import com.amity.socialcloud.uikit.community.compose.clip.view.AmityClipFeedPageType
import com.amity.socialcloud.uikit.community.compose.community.profile.AmityCommunityModalSheetUIState
import com.amity.socialcloud.uikit.community.compose.community.profile.AmityCommunityProfilePageBehavior
import com.amity.socialcloud.uikit.community.compose.community.profile.AmityCommunityProfileViewModel
import com.amity.socialcloud.uikit.community.compose.community.profile.component.amityCommunityEventFeed
import com.amity.socialcloud.uikit.community.compose.community.profile.component.AmityCommunityHeaderComponent
import com.amity.socialcloud.uikit.community.compose.community.profile.component.AmityCommunityHeaderStyle
import com.amity.socialcloud.uikit.community.compose.community.profile.element.AmityCommunityModalBottomSheet
import com.amity.socialcloud.uikit.community.compose.community.profile.element.AmityCommunityProfileActionsBottomSheet
import com.amity.socialcloud.uikit.community.compose.community.profile.element.communityCreateActions
import com.amity.socialcloud.uikit.community.compose.community.profile.element.AmityCommunityProfileShimmer
import com.amity.socialcloud.uikit.community.compose.community.profile.AmityCommunityProfilePageTab
import com.amity.socialcloud.uikit.community.compose.community.profile.visibleCommunityProfileTabs
import com.amity.socialcloud.uikit.community.compose.community.profile.element.AmityCommunityProfileTabRow
import com.amity.socialcloud.uikit.community.compose.community.profile.element.AmityVideoAndClipChipSelector
import com.amity.socialcloud.uikit.community.compose.livestream.errorhandling.AmityPostErrorPage
import com.amity.socialcloud.uikit.community.compose.paging.feed.community.amityCommunityAnnouncementFeedLLS
import com.amity.socialcloud.uikit.community.compose.paging.feed.community.amityCommunityClipFeedLLS
import com.amity.socialcloud.uikit.community.compose.paging.feed.community.amityCommunityFeedLLS
import com.amity.socialcloud.uikit.community.compose.paging.feed.community.amityCommunityImageFeedLLS
import com.amity.socialcloud.uikit.community.compose.paging.feed.community.amityCommunityPinnedFeedLLS
import com.amity.socialcloud.uikit.community.compose.paging.feed.community.amityCommunityVideoFeedLLS
import com.amity.socialcloud.uikit.community.compose.post.composer.poll.AmityPollPostTypeSelectionBottomSheet
import com.amity.socialcloud.uikit.community.compose.post.detail.AmityPostCategory
import com.amity.socialcloud.uikit.community.compose.post.detail.components.AmityPostShimmer
import com.amity.socialcloud.uikit.community.compose.ui.components.feed.community.AmityCommunityPrivateView
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.compareTo
import kotlin.div
import kotlin.text.compareTo
import kotlin.text.get
import com.amity.socialcloud.uikit.common.ui.theme.amityColorWhite
import com.amity.socialcloud.uikit.community.compose.post.autoplay.AmityFeedAutoPlayHost
import com.amity.socialcloud.uikit.community.compose.post.autoplay.amityFeedAutoPlayCover

// The social home feed holds its pull-to-refresh indicator this long
// (AmitySocialHomePageViewModel.setGlobalFeedRefreshing).
private const val PULL_REFRESH_INDICATOR_DURATION_MS = 1500L

@OptIn(
    ExperimentalFoundationApi::class,
    ExperimentalLayoutApi::class,
    ExperimentalMaterial3Api::class
)
@SuppressLint("UnrememberedMutableState")
@Composable
fun AmityCommunityProfilePage(
    modifier: Modifier = Modifier,
    communityId: String,
    isCommunityJustCreated: Boolean = false,
) {
    val viewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current) {
        "No ViewModelStoreOwner was provided via LocalViewModelStoreOwner"
    }
    val viewModel =
        viewModel<AmityCommunityProfileViewModel>(
            viewModelStoreOwner = viewModelStoreOwner, factory =
                object : ViewModelProvider.Factory {
                    override fun <VM : androidx.lifecycle.ViewModel> create(
                        modelClass: Class<VM>,
                    ): VM {
                        return AmityCommunityProfileViewModel(communityId) as VM
                    }
                }
        )
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val lazyListState = rememberLazyListState()
    val state by remember { viewModel.communityProfileState }.collectAsState()
    val community by remember { derivedStateOf { state.community } }
    var expanded by remember { mutableStateOf(false) }

    var showPollSelectionBottomSheet by remember { mutableStateOf(false) }

    var isHeaderSticky by remember { mutableStateOf(false) }

    val bottomSheetUiState by viewModel.sheetUIState.collectAsState()

    val behavior = remember {
        AmitySocialBehaviorHelper.communityProfilePageBehavior
    }
    val announcementPosts =
        remember(communityId) { viewModel.getAnnouncement() }.collectAsLazyPagingItems()
    val communityPosts =
        remember(communityId) { viewModel.getCommunityPosts() }.collectAsLazyPagingItems()
    val pinPosts =
        remember(communityId) { viewModel.getPin() }.collectAsLazyPagingItems()
    val imagePosts =
        remember(communityId) { viewModel.getCommunityImagePosts() }.collectAsLazyPagingItems()
    val videoPosts =
        remember(communityId) { viewModel.getCommunityVideoPosts() }.collectAsLazyPagingItems()
    val clipPosts =
        remember(communityId) { viewModel.getCommunityClipPosts() }.collectAsLazyPagingItems()

    var eventFilterSelection by remember { mutableStateOf("Upcoming") }

    // Query events based on filter selection
    val upcomingEvents =
        remember(communityId) { viewModel.getCommunityUpcomingEvents() }.collectAsLazyPagingItems()
    val pastEvents =
        remember(communityId) { viewModel.getCommunityPastEvents() }.collectAsLazyPagingItems()
    val liveEvents =
        remember(communityId) { viewModel.getCommunityLiveEvents() }.collectAsLazyPagingItems()
    val allEvents =
        remember(communityId) { viewModel.getCommunityEvents() }.collectAsLazyPagingItems()

    var refreshKey by remember { mutableIntStateOf(0) }
    var isPullRefreshing by remember { mutableStateOf(false) }

    // PDT-6162: reload every feed here. The post feeds used to reload from a
    // LaunchedEffect on state.isRefreshing, but refresh() flips that true and back to
    // false before the next frame when the community comes from cache, so the effect
    // never ran and the pull did not reload posts, comments or reactions.
    val onRefresh: () -> Unit = {
        refreshKey++
        viewModel.refresh()
        announcementPosts.refresh()
        communityPosts.refresh()
        pinPosts.refresh()
        imagePosts.refresh()
        videoPosts.refresh()
        clipPosts.refresh()
        liveEvents.refresh()
        upcomingEvents.refresh()
        pastEvents.refresh()
        allEvents.refresh()
        // Hold the indicator as long as the social home feed does; it is dropped
        // after a fixed time there too, not on load completion.
        isPullRefreshing = true
        coroutineScope.launch {
            delay(PULL_REFRESH_INDICATOR_DURATION_MS)
            isPullRefreshing = false
        }
    }


    // Use the appropriate event list based on filter
    val events = when (eventFilterSelection) {
        "Upcoming" -> upcomingEvents
        "Past" -> pastEvents
        else -> allEvents
    }

    // Check if user is creator or has moderator permission (for admin-only post setting)
    val isCreator by remember(community?.getCreatorId()) {
        derivedStateOf {
            AmityCoreClient.getUserId() == community?.getCreatorId()
        }
    }

    val hasModeratorPermission by if (!AmityCoreClient.isSignedIn()) {
        remember { mutableStateOf(false) }
    } else {
        AmityCoreClient.hasPermission(AmityPermission.REVIEW_COMMUNITY_POST)
            .atCommunity(communityId)
            .check()
            .asFlow()
            .catch {
                emit(false)
            }
            .collectAsState(initial = false)
    }

    val hasCreatePrivilege by remember(isCreator, hasModeratorPermission) {
        derivedStateOf {
            isCreator || hasModeratorPermission
        }
    }

    val hasManageStoryPermission by if (!AmityCoreClient.isSignedIn()) {
        remember { mutableStateOf(false) }
    } else {
        AmityCoreClient.hasPermission(AmityPermission.MANAGE_COMMUNITY_STORY)
            .atCommunity(communityId)
            .check()
            .asFlow()
            .catch {
                emit(false)
            }
            .collectAsState(initial = false)
    }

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

    val hasEventCreationPermission by if (!AmityCoreClient.isSignedIn()) {
        remember { mutableStateOf(false) }
    } else {
        AmityCoreClient.hasPermission(AmityPermission.CREATE_EVENT)
            .atCommunity(communityId)
            .check()
            .asFlow()
            .catch {
                emit(false)
            }
            .collectAsState(initial = false)
    }

    val isOnlyAdminCanPost by remember(community?.getPostSettings()) {
        derivedStateOf {
            community?.getPostSettings() == AmityCommunityPostSettings.ADMIN_CAN_POST_ONLY
        }
    }

    val shouldShowPostCreationButton by remember(
        isOnlyAdminCanPost,
        hasCreatePrivilege,
        community?.isJoined()
    ) {
        derivedStateOf {
            (!isOnlyAdminCanPost || hasCreatePrivilege)
                    && (community?.isJoined() == true)
        }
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

    // Reload the feeds when the user transitions to a member (invitation accepted OR
    // join request approved). Private-community posts are inaccessible before joining,
    // so the paging sources must re-query once membership flips true. Covers both join
    // paths without relying on isRefreshing (which the approval path never sets).
    var previouslyJoined by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(community?.getCommunityId(), community?.isJoined()) {
        val joined = community?.isJoined()
        if (joined != null) {
            if (previouslyJoined == false && joined) {
                announcementPosts.refresh()
                communityPosts.refresh()
                pinPosts.refresh()
                imagePosts.refresh()
                videoPosts.refresh()
                clipPosts.refresh()
            }
            previouslyJoined = joined
        }
    }

    var isShowCompleteCreatedCommunity by remember { mutableStateOf(false) }
    LaunchedEffect(isCommunityJustCreated) {
        isShowCompleteCreatedCommunity = isCommunityJustCreated
        if (isShowCompleteCreatedCommunity) {
            AmityUIKitSnackbar.publishSnackbarMessage(DefaultAmitySocialStringProvider.getInstance().getString("amity_social_toast_community_setup_toast_create_success"))
        }
        delay(200L)
        isShowCompleteCreatedCommunity = false
    }

    var selectedMediaTabIndex by remember { mutableIntStateOf(0) }
    val mediaTabTitles = listOf(DefaultAmitySocialStringProvider.getInstance().getString("amity_social_tab_tab_photos"), DefaultAmitySocialStringProvider.getInstance().getString("amity_social_tab_tab_videos"), DefaultAmitySocialStringProvider.getInstance().getString("amity_social_tab_tab_clips"))

    // PDT-4672: closing a community only finished the settings page, dropping the user back onto
    // this page, which then saw a deleted community and rendered "Something went wrong". There is
    // nothing left to show once the community is gone, so leave and let the caller -- My
    // Communities -- come back to the front. state.error still gets the error page: a failed fetch
    // is recoverable and must not silently close the page.
    val isCommunityClosed = state.community?.isDeleted() == true
    LaunchedEffect(isCommunityClosed) {
        if (isCommunityClosed) {
            context.closePage()
        }
    }

    AmityBasePage(pageId = "community_profile_page") {
        val visibleTabs = visibleCommunityProfileTabs(pageScope = getPageScope())
        var selectedTab by remember(visibleTabs) {
            mutableStateOf(visibleTabs.firstOrNull() ?: AmityCommunityProfilePageTab.FEED)
        }
        // A tab can vanish under the selection — a host that flips a module at
        // runtime, or a config that arrives after the first composition. Landing
        // on the first tab still there beats rendering a body with no tab.
        if (selectedTab !in visibleTabs) {
            selectedTab = visibleTabs.firstOrNull() ?: AmityCommunityProfilePageTab.FEED
        }
        Scaffold { padding ->
            if (isCommunityClosed) {
                AmityPostErrorPage()
            } else if (state.error != null) {
                // PDT-6162: a failed load is recoverable, so the error page must take a
                // pull. PullToRefreshBox reads the pull from a scrolling child, hence the
                // one-item LazyColumn.
                PullToRefreshBox(
                    isRefreshing = isPullRefreshing,
                    onRefresh = onRefresh,
                    modifier = modifier
                        .padding(PaddingValues(bottom = padding.calculateBottomPadding()))
                        .fillMaxSize(),
                ) {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        item {
                            Box(modifier = Modifier.fillParentMaxSize()) {
                                AmityPostErrorPage()
                            }
                        }
                    }
                }
            } else {
                PullToRefreshBox(
                    isRefreshing = isPullRefreshing,
                    onRefresh = onRefresh,
                    modifier = modifier
                        .padding(PaddingValues(bottom = padding.calculateBottomPadding()))
                        .fillMaxSize()
                        .background(AmityTheme.colors.newsfeedDivider),
                ) {
                    LaunchedEffect(lazyListState) {
                        snapshotFlow { lazyListState.firstVisibleItemIndex }
                            .collect { index ->
                                if (index > 1 && !isHeaderSticky) {
                                    isHeaderSticky = true
                                } else if (index <= 1 && isHeaderSticky) {
                                    isHeaderSticky = false
                                }
                            }
                    }

                    AmityFeedAutoPlayHost {
                        LazyColumn(
                            state = lazyListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(AmityTheme.colors.background),
                        ) {
                            // Only show the full-page shimmer during the genuine initial load
                            // (no community data yet). Gating it on isRefreshing too made the
                            // whole page flash to shimmer on every state change / refresh
                            // (e.g. accepting an invitation). Refreshes keep the content and
                            // use the pull-to-refresh spinner instead.
                            if (community == null) {
                                item {
                                    AmityCommunityProfileShimmer()
                                }
                            } else {
                                stickyHeader {
                                    if (isHeaderSticky) {
                                        AmityCommunityHeaderComponent(
                                            pageScope = getPageScope(),
                                            community = community!!,
                                            style = AmityCommunityHeaderStyle.COLLAPSE,
                                        )
                                        AmityCommunityProfileTabRow(
                                            modifier = Modifier.amityFeedAutoPlayCover(),
                                            pageScope = getPageScope(),
                                            tabs = visibleTabs,
                                            selected = selectedTab,
                                        ) { tab ->
                                            selectedTab = tab
                                        }
                                    }
                                }

                                item {
                                    AmityCommunityHeaderComponent(
                                        pageScope = getPageScope(),
                                        community = community!!,
                                        style = AmityCommunityHeaderStyle.EXPANDED,
                                        refreshKey = refreshKey,
                                    )
                                }
                            }
                            item {
                                AmityCommunityProfileTabRow(
                                    pageScope = getPageScope(),
                                    tabs = visibleTabs,
                                    selected = selectedTab,
                                ) { tab ->
                                    selectedTab = tab
                                }
                            }
                            val hasAnnouncementPin = announcementPosts
                                .itemSnapshotList
                                .items
                                .firstOrNull()
                                ?.postId
                                ?.let { announcementId ->
                                    pinPosts.itemSnapshotList.items
                                        .map {
                                            it.postId
                                        }
                                        .contains(announcementId)
                                } ?: false
                            val shouldShowAnnouncement = announcementPosts.itemCount > 0
                                    && (selectedTab == AmityCommunityProfilePageTab.FEED
                                    || (selectedTab == AmityCommunityProfilePageTab.PIN && hasAnnouncementPin))
                            // Gate on !state.isMember (genuine membership), not isRefreshing.
                            // Keying on isRefreshing made the private view blink out during any
                            // refresh; isMember is set true optimistically on accept, so the
                            // private view disappears immediately on join without a flash.
                            if (!state.isMember && community?.isJoined() == false && community?.isPublic() == false) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .height(360.dp),
                                    ) {
                                        AmityCommunityPrivateView()
                                    }
                                }
                            } else {
                                if (shouldShowAnnouncement) {
                                    amityCommunityAnnouncementFeedLLS(
                                        modifier = Modifier,
                                        pageScope = getPageScope(),
                                        announcementPosts = announcementPosts,
                                        hasAnnouncementPin = hasAnnouncementPin,
                                        onClick = {
                                            behavior.goToPostDetailPage(
                                                AmityCommunityProfilePageBehavior.Context(
                                                    pageContext = context,
                                                    community = community,
                                                ),
                                                postId = it.getPostId(),
                                                category = if (hasAnnouncementPin) {
                                                    AmityPostCategory.PIN_AND_ANNOUNCEMENT
                                                } else {
                                                    AmityPostCategory.ANNOUNCEMENT
                                                }
                                            )
                                        },
                                        refreshKey = refreshKey,
                                    )
                                }
                                when (selectedTab) {
                                    AmityCommunityProfilePageTab.FEED -> {
                                        if (communityPosts.loadState.refresh == LoadState.Loading && communityPosts.itemCount == 0) {
                                            repeat(4) {
                                                item {
                                                    AmityPostShimmer()
                                                }
                                            }
                                        } else {
                                            amityCommunityFeedLLS(
                                                modifier = Modifier,
                                                pageScope = getPageScope(),
                                                communityPosts = communityPosts,
                                                pinPosts = pinPosts,
                                                announcementPosts = announcementPosts,
                                                onClipClick = {
                                                    behavior.goToClipFeedPage(
                                                        AmityCommunityProfilePageBehavior.Context(
                                                            pageContext = context,
                                                        ),
                                                        postId = it.getPostId(),
                                                        communityId = communityId,
                                                        type = AmityClipFeedPageType.CommunityFeed(
                                                            postId = it.getPostId(),
                                                            communityId = communityId
                                                        )
                                                    )
                                                },
                                                onClick = { post, category ->
                                                    behavior.goToPostDetailPage(
                                                        AmityCommunityProfilePageBehavior.Context(
                                                            pageContext = context,
                                                            community = community,
                                                        ),
                                                        postId = post.getPostId(),
                                                        category = category,
                                                        autoFocusCommentInput = true,
                                                    )
                                                },
                                                refreshKey = refreshKey,
                                            )
                                        }
                                    }

                                    AmityCommunityProfilePageTab.PIN -> {
                                        amityCommunityPinnedFeedLLS(
                                            modifier = Modifier,
                                            pageScope = getPageScope(),
                                            pinPosts = pinPosts,
                                            announcementPosts = announcementPosts,
                                            onClick = {
                                                behavior.goToPostDetailPage(
                                                    AmityCommunityProfilePageBehavior.Context(
                                                        pageContext = context,
                                                        community = community,
                                                    ),
                                                    postId = it.getPostId(),
                                                    category = AmityPostCategory.PIN
                                                )
                                            },
                                            refreshKey = refreshKey,
                                        )
                                    }

                                    AmityCommunityProfilePageTab.EVENTS -> {
                                        amityCommunityEventFeed(
                                            modifier = Modifier,
                                            pageScope = getPageScope(),
                                            communityId = communityId,
                                            liveEvents = liveEvents,
                                            events = events,
                                            selectedFilter = eventFilterSelection,
                                            onFilterChange = { filter ->
                                                eventFilterSelection = filter
                                            },
                                            onEventClick = { event ->
                                                behavior.goToEventDetailPage(
                                                    AmityCommunityProfilePageBehavior.Context(
                                                        pageContext = context,
                                                        community = community,
                                                    ),
                                                    eventId = event.getEventId()
                                                )
                                            }
                                        )
                                    }

                                    AmityCommunityProfilePageTab.MEDIA -> {
                                        item {
                                            AmityBaseComponent(
                                                componentId = "community_video_feed",
                                                pageScope = getPageScope()
                                            ) {
                                                AmityVideoAndClipChipSelector(
                                                    tabTitles = mediaTabTitles,
                                                    selectedTabIndex = selectedMediaTabIndex,
                                                    onTabSelected = { index ->
                                                        selectedMediaTabIndex = index
                                                    },
                                                    componentScope = getComponentScope()
                                                )
                                            }
                                        }
                                        when (selectedMediaTabIndex) {
                                            0 -> {
                                                amityCommunityImageFeedLLS(
                                                    modifier = Modifier,
                                                    imagePosts = imagePosts,
                                                    onViewPost = { postId, category ->
                                                        behavior.goToPostDetailPage(
                                                            AmityCommunityProfilePageBehavior.Context(
                                                                pageContext = context,
                                                            ),
                                                            postId = postId,
                                                            category = category,
                                                        )
                                                    }
                                                )
                                            }

                                            1 -> {
                                                amityCommunityVideoFeedLLS(
                                                    modifier = Modifier,
                                                    videoPosts = videoPosts,
                                                    onViewPost = { postId, category ->
                                                        behavior.goToPostDetailPage(
                                                            AmityCommunityProfilePageBehavior.Context(
                                                                pageContext = context,
                                                                community = community,
                                                            ),
                                                            postId = postId,
                                                            category = category,
                                                        )
                                                    }
                                                )
                                            }

                                            2 -> {
                                                amityCommunityClipFeedLLS(
                                                    modifier = Modifier,
                                                    clipPosts = clipPosts,
                                                    onClipClicked = { postId ->
                                                        coroutineScope.launch {
                                                            val selectedIndex =
                                                                clipPosts.itemSnapshotList.items.indexOfFirst {
                                                                    it.getPostId() == postId
                                                                }

                                                            if (selectedIndex >= clipPosts.itemCount && selectedIndex >= 0) {
                                                                // Wait for more data to load
                                                                val targetPage = selectedIndex / 20
                                                                val currentPage =
                                                                    clipPosts.itemCount / 20

                                                                if (targetPage > currentPage) {
                                                                    // Access items to trigger loading
                                                                    repeat(targetPage - currentPage) {
                                                                        val triggerIndex =
                                                                            clipPosts.itemCount
                                                                        if (triggerIndex < selectedIndex) {
                                                                            clipPosts[triggerIndex] // Trigger next page load
                                                                            delay(500) // Wait for load
                                                                        }
                                                                    }
                                                                }
                                                            }

                                                            behavior.goToClipFeedPage(
                                                                context = AmityCommunityProfilePageBehavior.Context(
                                                                    pageContext = context,
                                                                ),
                                                                postId = postId,
                                                                communityId = communityId,
                                                                clipPagingData = viewModel.getCommunityClipPosts(),
                                                                selectedIndex = maxOf(
                                                                    0,
                                                                    minOf(
                                                                        selectedIndex,
                                                                        clipPosts.itemCount - 1
                                                                    )
                                                                ),
                                                                type = AmityClipFeedPageType.CommunityClipFeed(
                                                                    communityId
                                                                )
                                                            )
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    AmityBaseElement(
                        pageScope = getPageScope(),
                        elementId = "community_create_post_button",
                    ) {
                        // The "+" belongs to no module (PDT-5617): it is drawn while
                        // the sheet it opens has a row, read from the list the sheet
                        // draws. Checking post and story alone left an Event-only
                        // community with no way in, and a "+" over an empty sheet.
                        val createActions = communityCreateActions(
                            pageScope = getPageScope(),
                            componentScope = null,
                            canCreatePost = shouldShowPostCreationButton,
                            canCreateStory = shouldShowStoryCreationButton,
                            canCreateEvent = hasEventCreationPermission,
                        )
                        if (createActions.isNotEmpty()) {

                            FloatingActionButton(
                                onClick = {
                                    expanded = true
                                },
                                shape = RoundedCornerShape(size = 32.dp),
                                containerColor = AmityTheme.colors.primary,
                                modifier = Modifier
                                    .padding(16.dp)
                                    .size(64.dp)
                                    .align(Alignment.BottomEnd)
                            ) {
                                Icon(
                                    painter = painterResource(id = getConfig().getIcon()),
                                    contentDescription = "create post",
                                    tint = amityColorWhite,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                    }
                    if (community != null) {
                        AmityCommunityProfileActionsBottomSheet(
                            modifier = Modifier,
                            community = community!!,
                            shouldShow = expanded,
                            shouldShowPostCreationButton = shouldShowPostCreationButton,
                            shouldShowStoryCreationButton = shouldShowStoryCreationButton,
                            shouldShowEventCreationButton = hasEventCreationPermission,
                            showPollTypeSelectionSheet = {
                                showPollSelectionBottomSheet = true
                            },
                            onDismiss = { expanded = false },
                            pageScope = getPageScope()
                        )
                    }
                    if (bottomSheetUiState !is AmityCommunityModalSheetUIState.CloseSheet) {
                        community?.let {
                            AmityCommunityModalBottomSheet(
                                community = it,
                                behavior = behavior,
                                viewModel = viewModel,
                            )
                        }
                    }

                    if (showPollSelectionBottomSheet) {
                        ModalBottomSheet(
                            onDismissRequest = {
                                showPollSelectionBottomSheet = false
                            },
                            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                            containerColor = AmityTheme.colors.background,
                            contentWindowInsets = { WindowInsets.waterfall },
                            modifier = Modifier
                                .navigationBarsPadding()
                                .statusBarsPadding()
                        ) {
                            AmityPollPostTypeSelectionBottomSheet(
                                onCloseSheet = {
                                    showPollSelectionBottomSheet = false
                                },
                                onNextClicked = { selectedType ->
                                    behavior.goToCreatePollPage(
                                        AmityCommunityProfilePageBehavior.Context(
                                            pageContext = context,
                                            community = community,
                                        ),
                                        pollType = selectedType
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}