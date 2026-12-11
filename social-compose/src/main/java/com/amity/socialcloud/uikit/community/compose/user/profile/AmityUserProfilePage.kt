package com.amity.socialcloud.uikit.community.compose.user.profile

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.amity.socialcloud.uikit.common.config.AmityUIKitConfigController
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.waterfall
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.amity.socialcloud.sdk.api.core.AmityCoreClient
import com.amity.socialcloud.sdk.api.social.post.query.AmityFeedSource
import com.amity.socialcloud.sdk.model.core.error.AmityError
import com.amity.socialcloud.sdk.model.core.file.AmityImage
import com.amity.socialcloud.sdk.model.core.follow.AmityFollowStatus
import com.amity.socialcloud.sdk.model.core.user.AmityUser
import com.amity.socialcloud.uikit.common.ui.base.AmityBaseComponent
import com.amity.socialcloud.uikit.common.ui.base.AmityBaseElement
import com.amity.socialcloud.uikit.common.ui.base.AmityBasePage
import com.amity.socialcloud.uikit.common.ui.elements.AmityAlertDialog
import com.amity.socialcloud.uikit.common.ui.elements.AmityToolBar
import com.amity.socialcloud.uikit.common.ui.elements.AmityUserAvatarPreviewDialog
import com.amity.socialcloud.uikit.common.ui.theme.AmityTheme
import com.amity.socialcloud.uikit.common.utils.clickableWithoutRipple
import com.amity.socialcloud.uikit.common.utils.closePage
import com.amity.socialcloud.uikit.common.utils.closePageWithResult
import com.amity.socialcloud.uikit.common.utils.isSignedIn
import com.amity.socialcloud.uikit.common.utils.resolvedAvatarUrl
import com.amity.socialcloud.uikit.community.compose.AmitySocialBehaviorHelper
import com.amity.socialcloud.uikit.common.R as CommonR
import com.amity.socialcloud.uikit.common.compose.R as CommonComposeR
import com.amity.socialcloud.uikit.community.compose.clip.view.AmityClipFeedPageType
import com.amity.socialcloud.uikit.community.compose.community.profile.element.AmityVideoAndClipChipSelector
import com.amity.socialcloud.uikit.community.compose.localization.DefaultAmitySocialStringProvider
import com.amity.socialcloud.uikit.community.compose.paging.feed.user.amityUserClipFeedLLS
import com.amity.socialcloud.uikit.community.compose.paging.feed.user.amityUserFeedLLS
import com.amity.socialcloud.uikit.community.compose.paging.feed.user.amityUserImageFeedLLS
import com.amity.socialcloud.uikit.community.compose.paging.feed.user.amityUserVideoFeedLLS
import com.amity.socialcloud.uikit.community.compose.post.composer.poll.AmityPollPostTypeSelectionBottomSheet
import com.amity.socialcloud.uikit.community.compose.user.profile.components.AmityUserProfileHeaderComponent
import com.amity.socialcloud.uikit.community.compose.user.profile.elements.AmityFeedFilterBottomSheet
import com.amity.socialcloud.uikit.community.compose.user.profile.elements.AmityUserActionsBottomSheet
import com.amity.socialcloud.uikit.community.compose.user.profile.elements.AmityUserMenuBottomSheet
import com.amity.socialcloud.uikit.community.compose.user.profile.elements.AmityUserProfileHeaderShimmer
import com.amity.socialcloud.uikit.community.compose.user.profile.elements.AmityUserProfileTabRow
import com.amity.socialcloud.uikit.community.compose.user.profile.elements.AmityUserUnfollowBottomSheet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.amity.socialcloud.uikit.common.ui.theme.amityColorWhite
import com.amity.socialcloud.uikit.community.compose.post.autoplay.AmityFeedAutoPlayHost
import com.amity.socialcloud.uikit.community.compose.post.autoplay.amityFeedAutoPlayCover

// The social home feed holds its pull-to-refresh indicator this long
// (AmitySocialHomePageViewModel.setGlobalFeedRefreshing).
private const val PULL_REFRESH_INDICATOR_DURATION_MS = 1500L

@OptIn(
    ExperimentalFoundationApi::class,
    ExperimentalMaterial3Api::class
)
@Composable
fun AmityUserProfilePage(
    modifier: Modifier = Modifier,
    userId: String,
    content: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val lazyListState = rememberLazyListState()
    val viewModelKey = remember(userId) { "profile_$userId" }
    val viewModel = viewModel<AmityUserProfilePageViewModel>(
        key = viewModelKey,
        factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return AmityUserProfilePageViewModel(userId) as T
            }
        }
    )
    val coroutineScope = rememberCoroutineScope()

    val behavior by lazy {
        AmitySocialBehaviorHelper.userProfilePageBehavior
    }

    var showPollSelectionBottomSheet by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        context.closePageWithResult(Activity.RESULT_OK)
    }

    val state by viewModel.userProfileState.collectAsState()
    val user by remember(state) { derivedStateOf { state.user } }
    val isBlockedByMe by remember(state) { derivedStateOf { state.userFollowInfo?.getStatus() == AmityFollowStatus.BLOCKED } }
    val isFollowedByMe by remember(state) { derivedStateOf { state.userFollowInfo?.getStatus() == AmityFollowStatus.ACCEPTED } }
    var targetUser by remember(state) { mutableStateOf<AmityUser?>(null) }

    var isHeaderSticky by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var isPullRefreshing by remember { mutableStateOf(false) }
    var showAvatarPopupDialog by remember { mutableStateOf(false) }

    var showMenuSheet by remember { mutableStateOf(false) }
    var showUserActionSheet by remember { mutableStateOf(false) }
    var showBlockUserDialog by remember { mutableStateOf(false) }
    var showUnblockUserDialog by remember { mutableStateOf(false) }
    var showFeedFilterSheet by remember { mutableStateOf(false) }
    var selectedFilterIndex by remember { mutableIntStateOf(0) }
    var showUnfollowPopupDialog by remember { mutableStateOf(false) }
    var showUnfollowErrorDialog by remember { mutableStateOf(false) }
    var showUnfollowSheet by remember { mutableStateOf(false) }

    // PDT-6162: keyed on user.getUpdatedAt() before, so a refresh that returned a newer
    // user built a new, empty pager while refresh() went to the old one, and the feed
    // went blank. The follow status is what changes which posts the viewer may see.
    val followStatus = state.userFollowInfo?.getStatus()
    val userPosts = remember(userId, followStatus, selectedFilterIndex) {
        viewModel.getUserPosts()
    }.collectAsLazyPagingItems()
    val imagePosts = remember(
        userId,
        followStatus,
        selectedFilterIndex
    ) { viewModel.getUserImagePosts() }.collectAsLazyPagingItems()
    val videoPosts = remember(
        userId,
        followStatus,
        selectedFilterIndex
    ) { viewModel.getUserVideoPosts() }.collectAsLazyPagingItems()
    val clipPosts = remember(
        userId,
        followStatus,
        selectedFilterIndex
    ) { viewModel.getUserClipPosts() }.collectAsLazyPagingItems()

    val postListState by viewModel.postListState.collectAsState()
    val imagePostListState by viewModel.imagePostListState.collectAsState()
    val videoPostListState by viewModel.videoPostListState.collectAsState()
    val clipPostListState by viewModel.clipPostListState.collectAsState()
    val isFeedUnauthorized by remember(userPosts) {
        derivedStateOf {
            val feedError = AmityError.from(
                (userPosts.loadState.mediator?.refresh as? LoadState.Error)?.error
            )
            feedError == AmityError.UNAUTHORIZED_ERROR || feedError == AmityError.PERMISSION_DENIED
        }
    }
    val isPrivateFeed = postListState == AmityUserProfilePageViewModel.PostListState.ERROR &&
            isFeedUnauthorized


    val feedFilter = listOf(
        DefaultAmitySocialStringProvider.getInstance().getString("amity_social_label_user_profile_all_post_title"),
        DefaultAmitySocialStringProvider.getInstance().getString("amity_social_label_user_profile_feed_option_community"),
        DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_user_profile_feed_option_user"),
    )

    val error by remember(userId) {
        viewModel.getFetchErrorState()
    }.collectAsState()

    // PDT-6162: reload every feed here. The feeds used to reload from a LaunchedEffect
    // on state.isRefreshing, which missed the clip feed. Follow, block and unblock now
    // rebuild the feeds through the followStatus key instead.
    val onRefresh: () -> Unit = {
        refreshKey++
        viewModel.refresh()
        userPosts.refresh()
        imagePosts.refresh()
        videoPosts.refresh()
        clipPosts.refresh()
        // Hold the indicator as long as the social home feed does; it is dropped
        // after a fixed time there too, not on load completion.
        isPullRefreshing = true
        coroutineScope.launch {
            delay(PULL_REFRESH_INDICATOR_DURATION_MS)
            isPullRefreshing = false
        }
    }

    var selectedMediaTabIndex by remember { mutableIntStateOf(0) }
    val mediaTabTitles = listOf(DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_image"), DefaultAmitySocialStringProvider.getInstance().getString("amity_social_tab_tab_videos"), DefaultAmitySocialStringProvider.getInstance().getString("amity_social_tab_tab_clips"))

    AmityBasePage("user_profile_page") {
        val visibleTabs = visibleUserProfileTabs(pageScope = getPageScope())
        var selectedTab by remember(visibleTabs) {
            mutableStateOf(visibleTabs.firstOrNull() ?: AmityUserProfilePageTab.FEED)
        }
        if (selectedTab !in visibleTabs) {
            selectedTab = visibleTabs.firstOrNull() ?: AmityUserProfilePageTab.FEED
        }
        val isUserProfileContentVisible = remember {
            !AmityUIKitConfigController.isExcluded(
                "${getPageScope().getId()}/*/user_profile_content"
            )
        }

        PullToRefreshBox(
            isRefreshing = isPullRefreshing,
            onRefresh = onRefresh,
            modifier = modifier
                .fillMaxSize()
                .background(AmityTheme.colors.background)
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            LaunchedEffect(lazyListState) {
                snapshotFlow { lazyListState.firstVisibleItemIndex }
                    .collect { index ->
                        if (index > 2 && !isHeaderSticky) {
                            isHeaderSticky = true
                        } else if (index <= 2 && isHeaderSticky) {
                            isHeaderSticky = false
                        }
                    }
            }

            AmityFeedAutoPlayHost {
                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = 0.dp
                    )
                ) {
                    stickyHeader {
                        if (isHeaderSticky) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(AmityTheme.colors.background)
                                    .padding(horizontal = 12.dp, vertical = 16.dp)
                            ) {
                                Icon(
                                    painter = painterResource(CommonR.drawable.amity_ic_back),
                                    contentDescription = "Back",
                                    tint = AmityTheme.colors.base,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .align(Alignment.CenterStart)
                                        .clickableWithoutRipple {
                                            context.closePageWithResult(Activity.RESULT_CANCELED)
                                        }
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(horizontal = 48.dp)
                                ) {
                                    Text(
                                        text = user?.getDisplayName() ?: "",
                                        style = AmityTheme.typography.titleLegacy,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (user?.isBrand() == true) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Image(
                                            painter = painterResource(id = CommonComposeR.drawable.amity_ic_brand_badge),
                                            contentDescription = "Brand badge",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                Icon(
                                    painter = painterResource(CommonR.drawable.amity_ic_more_horiz),
                                    contentDescription = "Menu",
                                    tint = AmityTheme.colors.base,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .testTag("user_profile/menu_button")
                                        .align(Alignment.CenterEnd)
                                        .clickableWithoutRipple {
                                            showMenuSheet = true
                                        }
                                )
                            }

                            AmityUserProfileTabRow(
                                modifier = Modifier.amityFeedAutoPlayCover(),
                                tabs = visibleTabs,
                                selected = selectedTab,
                                onSelect = {
                                    selectedTab = it
                                },
                                currentFilter = feedFilter[selectedFilterIndex],
                                onFilterLaunch = {
                                    showFeedFilterSheet = true
                                },
                                showFilter = !isBlockedByMe && !isPrivateFeed
                            )
                        }
                    }

                    item {
                        AmityToolBar(
                            onBackClick = {
                                context.closePageWithResult(Activity.RESULT_CANCELED)
                            }
                        ) {
                            if (AmityCoreClient.isSignedIn()) {
                                Icon(
                                    painter = painterResource(CommonR.drawable.amity_ic_more_horiz),
                                    contentDescription = "Close",
                                    tint = AmityTheme.colors.base,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .testTag("user_profile/menu_button")
                                        .clickableWithoutRipple {
                                            showMenuSheet = true
                                        }
                                )
                            }
                        }
                    }
                    item {
                        if (user == null) {
                            AmityUserProfileHeaderShimmer()
                        } else {
                            AmityUserProfileHeaderComponent(
                                pageScope = getPageScope(),
                                user = user!!,
                                onAvatarClick = {
                                    if (user?.resolvedAvatarUrl() != null) {
                                        showAvatarPopupDialog = true
                                    }
                                },
                                onMenuClick = {
                                    showMenuSheet = true
                                }
                            )
                        }
                    }
                    item {
                        AmityBaseElement(
                            pageScope = getPageScope(),
                            elementId = "user_profile_content",
                        ) {
                            AmityUserProfileTabRow(
                                tabs = visibleTabs,
                                selected = selectedTab,
                                onSelect = { it ->
                                    selectedTab = it
                                },
                                currentFilter = feedFilter[selectedFilterIndex],
                                onFilterLaunch = {
                                    showFeedFilterSheet = true
                                },
                                showFilter = !isBlockedByMe && !isPrivateFeed
                            )

                        }
                    }
                    if (isUserProfileContentVisible) {
                        when (selectedTab) {
                        AmityUserProfilePageTab.FEED -> {
                            AmityUserProfilePageViewModel.PostListState.from(
                                loadState = userPosts.loadState.refresh,
                                itemCount = userPosts.itemCount
                            ).let(viewModel::setPostListState)

                            amityUserFeedLLS(
                                modifier = Modifier,
                                context = context,
                                pageScope = getPageScope(),
                                userPosts = userPosts,
                                onClipClick = {
                                    behavior.goToClipFeedPage(
                                        context = context,
                                        postId = it.getPostId(),
                                        type = AmityClipFeedPageType.UserNewsFeed(it.getPostId())
                                    )
                                },
                                postListState = postListState,
                                isBlockedByMe = isBlockedByMe,
                                refreshKey = refreshKey,
                            )
                        }

                        AmityUserProfilePageTab.MEDIA -> {
                            item {
                                AmityBaseComponent(
                                    componentId = "user_video_feed",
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
                                    AmityUserProfilePageViewModel.PostListState.from(
                                        loadState = imagePosts.loadState.refresh,
                                        itemCount = imagePosts.itemCount
                                    ).let(viewModel::setImagePostListState)

                                    amityUserImageFeedLLS(
                                        modifier = Modifier,
                                        pageScope = getPageScope(),
                                        imagePosts = imagePosts,
                                        postListState = imagePostListState,
                                        isBlockedByMe = isBlockedByMe,
                                        onPostClick = { postId ->
                                            behavior.goToPostDetailPage(
                                                context = context,
                                                postId = postId,
                                            )
                                        }
                                    )
                                }

                                1 -> {
                                    AmityUserProfilePageViewModel.PostListState.from(
                                        loadState = videoPosts.loadState.refresh,
                                        itemCount = videoPosts.itemCount
                                    ).let(viewModel::setVideoPostListState)

                                    amityUserVideoFeedLLS(
                                        modifier = Modifier,
                                        pageScope = getPageScope(),
                                        videoPosts = videoPosts,
                                        postListState = videoPostListState,
                                        isBlockedByMe = isBlockedByMe,
                                        onViewPost = { postId, _ ->
                                            behavior.goToPostDetailPage(
                                                context = context,
                                                postId = postId,
                                            )
                                        }
                                    )
                                }

                                2 -> {
                                    AmityUserProfilePageViewModel.PostListState.from(
                                        loadState = clipPosts.loadState.refresh,
                                        itemCount = clipPosts.itemCount
                                    ).let(viewModel::setClipPostListState)

                                    amityUserClipFeedLLS(
                                        modifier = Modifier,
                                        pageScope = getPageScope(),
                                        clipPosts = clipPosts,
                                        postListState = clipPostListState,
                                        isBlockedByMe = isBlockedByMe,
                                        // In AmityUserProfilePage onClipClick
                                        onClipClick = { postId ->
                                            coroutineScope.launch {
                                                val selectedIndex =
                                                    clipPosts.itemSnapshotList.items.indexOfFirst {
                                                        it.getPostId() == postId
                                                    }

                                                if (selectedIndex >= clipPosts.itemCount && selectedIndex >= 0) {
                                                    // Wait for more data to load
                                                    val targetPage = selectedIndex / 20
                                                    val currentPage = clipPosts.itemCount / 20

                                                    if (targetPage > currentPage) {
                                                        // Show loading indicator
                                                        // Access items to trigger loading
                                                        repeat(targetPage - currentPage) {
                                                            val triggerIndex = clipPosts.itemCount
                                                            if (triggerIndex < selectedIndex) {
                                                                clipPosts[triggerIndex] // Trigger next page load
                                                                delay(500) // Wait for load
                                                            }
                                                        }
                                                    }
                                                }

                                                behavior.goToClipFeedPage(
                                                    context = context,
                                                    postId = postId,
                                                    userId = userId,
                                                    clipPagingData = viewModel.getUserClipPosts(),
                                                    selectedIndex = maxOf(
                                                        0,
                                                        minOf(selectedIndex, clipPosts.itemCount - 1)
                                                    ),
                                                    type = AmityClipFeedPageType.UserClipFeed(userId)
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

            if (state.isMyUserProfile()) {
                AmityBaseElement(
                    pageScope = getPageScope(),
                    elementId = "create_post_button",
                ) {
                    FloatingActionButton(
                        onClick = {
                            showUserActionSheet = true
                        },
                        shape = RoundedCornerShape(size = 32.dp),
                        containerColor = AmityTheme.colors.primary,
                        modifier = Modifier
                            .padding(16.dp)
                            .size(64.dp)
                            .align(Alignment.BottomEnd)
                    ) {
                        Icon(
                            painter = painterResource(id = CommonR.drawable.amity_ic_plus),
                            contentDescription = "create post",
                            tint = amityColorWhite,
                            modifier = Modifier
                                .size(32.dp)
                                .padding(4.dp)
                        )
                    }
                }
            }

            if (showAvatarPopupDialog) {
                AmityUserAvatarPreviewDialog(
                    avatarUrl = user?.resolvedAvatarUrl(AmityImage.Size.LARGE)
                ) {
                    showAvatarPopupDialog = false
                }
            }

            if (showMenuSheet && user != null) {
                AmityUserMenuBottomSheet(
                    pageScope = getPageScope(),
                    user = user!!,
                    isBlockedByMe = isBlockedByMe,
                    isFollowedByMe = isFollowedByMe,
                    onCloseSheet = {
                        showMenuSheet = false
                    },
                    onBlockUser = {
                        showBlockUserDialog = true
                    },
                    onUnblockUser = {
                        showUnblockUserDialog = true
                    },
                    onUnfollow = {
                        targetUser = it
                        showUnfollowPopupDialog = true
                    }
                )
            }

            if (showUserActionSheet && user != null) {
                AmityUserActionsBottomSheet(
                    user = user!!,
                    pageScope = getPageScope(),
                    showPollTypeSelectionSheet = {
                        showPollSelectionBottomSheet = true
                    }
                ) {
                    showUserActionSheet = false
                }
            }

            if (showBlockUserDialog && user != null) {
                AmityAlertDialog(
                    dialogTitle = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_modal_dialog_title_block_user"),
                    dialogText = buildAnnotatedString {
                        val displayName = user?.getDisplayName() ?: ""
                        append(displayName)
                        addStyle(
                            style = SpanStyle(AmityTheme.colors.base),
                            start = 0,
                            end = displayName.length,
                        )
                        append(" won't be able to see posts and comments that you've created. They won't be notified that you've blocked them.")
                    },
                    confirmText = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_block"),
                    dismissText = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_cancel"),
                    confirmTextColor = AmityTheme.colors.alert,
                    onConfirmation = {
                        showBlockUserDialog = false

                        viewModel.blockUser(
                            targetUserId = user!!.getUserId(),
                            onSuccess = {
                                getPageScope().showSnackbar(
                                    message = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_user_blocked"),
                                    drawableRes = CommonComposeR.drawable.amity_ic_snack_bar_success,
                                )
                            },
                            onError = {
                                getPageScope().showErrorSnackbar(
                                    message = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_toast_user_block_failed"),
                                    drawableRes = CommonComposeR.drawable.amity_ic_snack_bar_warning
                                )
                            }
                        )
                    },
                    onDismissRequest = {
                        showBlockUserDialog = false
                    }
                )
            }

            if (showUnblockUserDialog && user != null) {
                AmityAlertDialog(
                    dialogTitle = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_modal_dialog_title_unblock_user"),
                    dialogText = buildAnnotatedString {
                        val displayName = user?.getDisplayName() ?: ""
                        append(displayName)
                        addStyle(
                            style = SpanStyle(AmityTheme.colors.base),
                            start = 0,
                            end = displayName.length,
                        )
                        append(" will now be able to see posts and comments that you've created. They won't be notified that you've unblocked them.")
                    },
                    confirmText = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_unblock"),
                    dismissText = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_cancel"),
                    confirmTextColor = AmityTheme.colors.alert,
                    onConfirmation = {
                        showUnblockUserDialog = false

                        viewModel.unblockUser(
                            targetUserId = user!!.getUserId(),
                            onSuccess = {
                                getPageScope().showSnackbar(
                                    message = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_user_unblocked"),
                                    drawableRes = CommonComposeR.drawable.amity_ic_snack_bar_success,
                                )
                            },
                            onError = {
                                getPageScope().showErrorSnackbar(
                                    message = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_toast_user_unblock_failed"),
                                    drawableRes = CommonComposeR.drawable.amity_ic_snack_bar_warning
                                )
                            }
                        )
                    },
                    onDismissRequest = {
                        showUnblockUserDialog = false
                    }
                )
            }

            if (showPollSelectionBottomSheet) {
                user?.let {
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
                                behavior.goToPollComposerPage(
                                    context = context,
                                    userId = it.getUserId(),
                                    pollType = selectedType
                                )
                            }
                        )
                    }
                }
            }

            if (showFeedFilterSheet) {
                AmityFeedFilterBottomSheet(
                    feedFilters = feedFilter,
                    selectedFilterIndex = selectedFilterIndex,
                    onFilterSelected = { newIndex ->
                        if (newIndex == selectedFilterIndex) return@AmityFeedFilterBottomSheet
                        val filter = when (newIndex) {
                            0 -> listOf(AmityFeedSource.USER, AmityFeedSource.COMMUNITY)
                            1 -> listOf(AmityFeedSource.COMMUNITY)
                            2 -> listOf(AmityFeedSource.USER)
                            else -> listOf(AmityFeedSource.USER, AmityFeedSource.COMMUNITY)
                        }
                        viewModel.filter = filter
                        selectedFilterIndex = newIndex
                    },
                    onCloseSheet = {
                        showFeedFilterSheet = false
                    }
                )
            }


            if (showUnfollowSheet) {
                AmityUserUnfollowBottomSheet(
                    user = targetUser,
                    onDismiss = {
                        showUnfollowSheet = false
                    },
                    onUnfollow = {
                        showUnfollowPopupDialog = true
                    }
                )
            }

            if (showUnfollowPopupDialog) {
                AmityAlertDialog(
                    dialogTitle = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_modal_dialog_title_unfollow_user"),
                    dialogText = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_modal_dialog_unfollow_description"),
                    confirmText = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_unfollow"),
                    dismissText = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_cancel"),
                    confirmTextColor = AmityTheme.colors.alert,
                    onConfirmation = {
                        showUnfollowPopupDialog = false
                        user?.getUserId()?.let {
                            viewModel.unfollowUser(
                                targetUserId = it,
                                onError = {
                                    showUnfollowErrorDialog = true
                                }
                            )
                        }
                    },
                    onDismissRequest = {
                        showUnfollowPopupDialog = false
                    }
                )
            }
        }

        if (AmityError.from(error) == AmityError.ITEM_NOT_FOUND || user?.isDeleted() == true) {
            val title = if (user?.isDeleted() == true) {
                DefaultAmitySocialStringProvider.getInstance().getString("amity_social_modal_invalid_user_dialog_title")
            } else {
                DefaultAmitySocialStringProvider.getInstance().getString("amity_social_modal_deleted_user_dialog_title")
            }
            AmityAlertDialog(
                dialogTitle = title,
                dialogText = "",
                dismissText = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_ok"),
                onDismissRequest = {
                    context.closePage()
                }
            )
        }

        if (showUnfollowErrorDialog) {
            AmityAlertDialog(
                dialogTitle = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_failed_to_unfollow_user"),
                dialogText = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_modal_dialog_generic_error"),
                dismissText = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_ok"),
                onDismissRequest = {
                    showUnfollowErrorDialog = false
                }
            )
        }
    }
}
