package com.amity.socialcloud.uikit.community.compose.story.view

import com.amity.socialcloud.uikit.community.compose.story.view.components.AmityStorySkeletonState
import androidx.paging.LoadState
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.exoplayer.ExoPlayer
import androidx.paging.compose.collectAsLazyPagingItems
import com.amity.socialcloud.sdk.api.core.AmityCoreClient
import com.amity.socialcloud.sdk.model.social.community.AmityCommunity
import com.amity.socialcloud.sdk.model.social.story.AmityStory
import com.amity.socialcloud.sdk.model.social.story.AmityStoryTarget
import com.amity.socialcloud.sdk.model.social.story.analytics
import com.amity.socialcloud.uikit.common.ad.AmityListItem
import com.amity.socialcloud.uikit.common.eventbus.AmityUIKitSnackbar
import com.amity.socialcloud.uikit.common.ui.base.AmityBasePage
import com.amity.socialcloud.uikit.common.ui.elements.AmityAlertDialog
import com.amity.socialcloud.uikit.common.ui.theme.AmityTheme
import com.amity.socialcloud.uikit.common.utils.closePage
import com.amity.socialcloud.uikit.common.utils.isSignedIn
import com.amity.socialcloud.uikit.community.compose.AmitySocialBehaviorHelper
import com.amity.socialcloud.uikit.common.R as CommonR
import com.amity.socialcloud.uikit.community.compose.localization.DefaultAmitySocialStringProvider
import com.amity.socialcloud.uikit.community.compose.story.view.components.AmityStoryAdView
import com.amity.socialcloud.uikit.community.compose.story.view.components.AmityStoryBodyRow
import com.amity.socialcloud.uikit.community.compose.story.view.components.AmityStoryBottomRow
import com.amity.socialcloud.uikit.community.compose.story.view.components.AmityStoryHeaderRow
import com.amity.socialcloud.uikit.community.compose.story.view.elements.AmityStoryModalBottomSheet
import com.amity.socialcloud.uikit.community.compose.utils.AmityStoryVideoPlayerHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.amity.socialcloud.uikit.common.ui.theme.amityMediaSurface
import com.amity.socialcloud.uikit.common.ui.theme.amityColorBlack

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AmityViewCommunityStoryPage(
    modifier: Modifier = Modifier,
    targetId: String,
    targetType: AmityStory.TargetType,
    exoPlayer: ExoPlayer? = null,
    isSingleTarget: Boolean = true,
    isTargetVisible: Boolean = true,
    shouldRestartTimer: Boolean = false,
    firstSegmentReached: () -> Unit = {},
    lastSegmentReached: () -> Unit = {},
    navigateToCommunityProfilePage: (AmityCommunity) -> Unit = {},
) {

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val behavior = remember {
        AmitySocialBehaviorHelper.viewStoryPageBehavior
    }

    val exoPlayer = remember(targetId) {
        ExoPlayer.Builder(context).build().also { player ->
            AmityStoryVideoPlayerHelper.setup(targetId, player)
        }
    }

    // Clean up this target's ExoPlayer when disposed
    DisposableEffect(targetId) {
        onDispose {
            AmityStoryVideoPlayerHelper.clear(targetId)
        }
    }

    val createStoryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        context.closePage()
    }

    val viewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current) {
        "No ViewModelStoreOwner was provided via LocalViewModelStoreOwner"
    }
    val viewModel =
        viewModel<AmityViewStoryPageViewModel>(viewModelStoreOwner = viewModelStoreOwner)

    val stories = remember(targetId, targetType, isSingleTarget) {
        viewModel.getActiveStories(targetId, targetType)
    }.collectAsLazyPagingItems()

    val storyPagerState = rememberPagerState {
        stories.itemCount
    }

    val currentData by remember(targetId, storyPagerState.targetPage, stories.itemCount) {
        derivedStateOf {
            try {
                stories[storyPagerState.targetPage]
            } catch (e: IndexOutOfBoundsException) {
                null
            }
        }
    }

    val currentStory by remember(currentData) {
        derivedStateOf {
            try {
                (currentData as? AmityListItem.StoryItem)?.story
            } catch (e: IndexOutOfBoundsException) {
                null
            }
        }
    }

    val currentAd by remember(currentData) {
        derivedStateOf {
            try {
                (currentData as? AmityListItem.AdItem)?.ad
            } catch (e: IndexOutOfBoundsException) {
                null
            }
        }
    }

    val currentTarget = remember(currentStory?.getTargetId()) {
        currentStory?.getTarget()
    }

    val community = remember(currentTarget?.getTargetId()) {
        if (currentTarget is AmityStoryTarget.COMMUNITY) {
            currentTarget.getCommunity()
        } else {
            null
        }
    }

    val isCommunityJoined = remember(viewModel, community) {
        community?.isJoined() == true
    }

    val isCommentCreateAllowed = remember(viewModel, community) {
        community?.getStorySettings()?.allowComment == true
    }

    val isShowingVideoStory by remember(currentStory) {
        derivedStateOf {
            currentStory?.getDataType() == AmityStory.DataType.VIDEO
        }
    }

    val moderators = remember(community?.getCommunityId()) {
        viewModel.searchModerators(community?.getCommunityId() ?: "")
    }.collectAsLazyPagingItems()

    val hasModeratorRole by remember(community?.getCommunityId(), moderators.itemCount) {
        derivedStateOf {
            moderators.itemSnapshotList.any { it?.getUserId() == AmityCoreClient.getUserId() }
        }
    }

    val scope = rememberCoroutineScope()
    val shouldPauseTimer by viewModel.shouldPauseTimer.collectAsState()

    var isAudioMuted by remember { mutableStateOf(false) }
    var shouldShowLoading by remember { mutableStateOf(false) }

    // PDT-8055: a story that was deleted or expired after the ring loaded comes back as an empty
    // list. Without this check the empty list counts as loading, so the spinner never stops.
    // The local list can finish empty before the server refresh starts, so wait until the server
    // refresh has started and finished. Without a remote mediator, use the local refresh.
    var hasMediatorStarted by remember(targetId) { mutableStateOf(false) }
    var hasSourceStarted by remember(targetId) { mutableStateOf(false) }
    val sourceRefreshState = stories.loadState.source.refresh
    val mediatorRefreshState = stories.loadState.mediator?.refresh
    LaunchedEffect(sourceRefreshState, mediatorRefreshState) {
        if (sourceRefreshState is LoadState.Loading) hasSourceStarted = true
        if (mediatorRefreshState is LoadState.Loading) hasMediatorStarted = true
    }
    val hasRefreshFinished = if (stories.loadState.mediator == null) {
        hasSourceStarted && sourceRefreshState is LoadState.NotLoading
    } else {
        hasMediatorStarted &&
                mediatorRefreshState is LoadState.NotLoading &&
                sourceRefreshState is LoadState.NotLoading
    }
    val isStoryUnavailable = hasRefreshFinished && stories.itemCount == 0
    var isMovedToUnseenStory by remember { mutableStateOf(false) }
    val isVideoPlaybackReady by AmityStoryVideoPlayerHelper.isVideoPlaybackReady.collectAsState()

    LaunchedEffect(isTargetVisible, isMovedToUnseenStory, currentStory?.getStoryId()) {
        if (isTargetVisible && isMovedToUnseenStory && AmityCoreClient.isSignedIn()) {
            currentStory?.analytics()?.markAsSeen()
        }
    }

    LaunchedEffect(targetId, stories.itemCount, stories.itemSnapshotList.items.size) {
        if (!isMovedToUnseenStory &&
            stories.itemCount > 0 &&
            stories.itemCount == stories.itemSnapshotList.items.size
        ) {
            if (storyPagerState.targetPage == 0) {
                stories.itemSnapshotList.items.indexOfFirst {
                    !((it as? AmityListItem.StoryItem)?.story?.isSeen() ?: true)
                }.let { index ->
                    if (index != -1) {
                        storyPagerState.scrollToPage(index)
                    }
                }
            }
            isMovedToUnseenStory = true
        }
    }

    LaunchedEffect(targetId, stories.itemSnapshotList.items.size, isTargetVisible) {
        shouldShowLoading = stories.itemSnapshotList.items.isEmpty()
        // Only add stories to video helper when this target is visible to avoid conflicts
        if (isTargetVisible) {
            AmityStoryVideoPlayerHelper.add(targetId, stories.itemSnapshotList.items)
        }
    }

    // Use a more stable approach to manage video playback
    LaunchedEffect(isTargetVisible, isShowingVideoStory, shouldPauseTimer) {
        val storyId = currentStory?.getStoryId()

        // Only start/stop video for visible targets to prevent interference
        if (isTargetVisible && isShowingVideoStory && storyId != null) {
            if (!shouldPauseTimer) {
                AmityStoryVideoPlayerHelper.playMediaItem(targetId, storyId = storyId, forcePlay = true)
            } else {
                // Ensure video is prepared but don't force play since timer is paused
                if (!AmityStoryVideoPlayerHelper.isVideoActive(targetId, storyId)) {
                    AmityStoryVideoPlayerHelper.playMediaItem(targetId, storyId = storyId, forcePlay = true)
                }
                // Timer pause effect will handle the actual pausing
            }
        } else if (isTargetVisible && !isShowingVideoStory) {
            // Only stop video if this is the visible target and it's not a video story
            android.util.Log.d("AmityStoryPage", "Visible target is not video story, stopping video")
            currentStory?.getStoryId()?.let { storyId ->
                AmityStoryVideoPlayerHelper.stopVideoIfActive(targetId, storyId)
            }
        }
        // Don't stop video for non-visible targets to prevent interference
    }

    // Separate effect to handle timer pausing - only pause video if timer should pause
    // but don't stop it completely, just pause playback
    LaunchedEffect(shouldPauseTimer, isTargetVisible, isShowingVideoStory) {
        // Only handle timer pause/resume for the currently visible target with video
        if (isTargetVisible && isShowingVideoStory) {
            val storyId = currentStory?.getStoryId()
            if (storyId != null && AmityStoryVideoPlayerHelper.isVideoActive(targetId, storyId)) {
                if (shouldPauseTimer) {
                    // Don't pause the ExoPlayer directly as it interferes with video management
                    // Just let the video continue playing since the timer will pause the progression
                } else {
                    // When timer resumes, ensure video is still playing
                    AmityStoryVideoPlayerHelper.playMediaItem(targetId, storyId, forcePlay = false)
                }
            }
        }
    }

    LaunchedEffect(isVideoPlaybackReady, isShowingVideoStory) {
        if (isShowingVideoStory) {
            shouldShowLoading = !isVideoPlaybackReady
            viewModel.handleSegmentTimer(shouldPause = shouldShowLoading)
        } else {
            viewModel.handleSegmentTimer(shouldPause = false)
            shouldShowLoading = false
        }
    }

    LaunchedEffect(community?.getCommunityId(), isTargetVisible) {
        if (isTargetVisible) {
            viewModel.setCommunity(community)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.handleSegmentTimer(shouldPause = false)
                    if (isShowingVideoStory) {
                        exoPlayer.play()
                    }
                }

                Lifecycle.Event.ON_PAUSE,
                Lifecycle.Event.ON_STOP -> {
                    viewModel.handleSegmentTimer(shouldPause = true)
                    if (isShowingVideoStory) {
                        exoPlayer.pause()
                    }
                }

                else -> {}
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            // Release the individual ExoPlayer for this target
            exoPlayer.release()
            AmityStoryVideoPlayerHelper.clear(targetId)
        }
    }

    val dialogState by viewModel.dialogUIState.collectAsState()

    // PDT-8030: the SDK does not update the story comment count after a new comment.
    // The bottom row shows the local count from AmityStoryCommentCountStore, and the list is
    // fetched again from the server when the comment sheet closes.
    val storyCommentCounts by AmityStoryCommentCountStore.entries.collectAsState()
    val sheetUIState by viewModel.sheetUIState.collectAsState()
    var commentTrayStoryId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(sheetUIState) {
        when (val state = sheetUIState) {
            is AmityStoryModalSheetUIState.OpenCommentTraySheet -> commentTrayStoryId = state.storyId
            AmityStoryModalSheetUIState.CloseSheet -> {
                val closedStoryId = commentTrayStoryId
                commentTrayStoryId = null
                val isThisTarget = closedStoryId != null && stories.itemSnapshotList.items.any {
                    (it as? AmityListItem.StoryItem)?.story?.getStoryId() == closedStoryId
                }
                if (isThisTarget) {
                    stories.refresh()
                }
            }
            else -> {}
        }
    }
    DisposableEffect(targetId) {
        onDispose {
            AmityStoryCommentCountStore.clear(
                stories.itemSnapshotList.items.mapNotNull {
                    (it as? AmityListItem.StoryItem)?.story?.getStoryId()
                }
            )
        }
    }

    AmityBasePage(pageId = "story_page") {
        val storyUnavailableMessage = DefaultAmitySocialStringProvider.getInstance()
            .getString("amity_social_toast_story_unavailable_toast_message")
        LaunchedEffect(isStoryUnavailable, isTargetVisible) {
            if (isStoryUnavailable && isTargetVisible) {
                getPageScope().showErrorSnackbar(storyUnavailableMessage)
            }
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(amityMediaSurface) // the color for the status bar background
                .statusBarsPadding()
                .navigationBarsPadding()
                .background(amityMediaSurface)
        ) {
            HorizontalPager(
                state = storyPagerState,
                beyondViewportPageCount = 3,
                userScrollEnabled = false,
                key = {
                    (stories[it] as? AmityListItem.StoryItem)?.story?.getStoryId() ?: it
                },
            ) { index ->
                when (val data = stories[index]) {
                    is AmityListItem.StoryItem -> {
                        val story = data.story

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center
                        ) {
                            AmityStoryBodyRow(
                                modifier = modifier
                                    .aspectRatio(9f / 16f),
                                exoPlayer = exoPlayer,
                                dataType = story.getDataType(),
                                data = story.getData(),
                                state = story.getState(),
                                items = story.getStoryItems(),
                                isVisible = storyPagerState.targetPage == index,
                                shouldShowVideoPlayer = true, // Always show video player with individual ExoPlayer instances
                                onTap = { isTapRight ->
                                    AmityStoryVideoPlayerHelper.resetPlaybackIndex(targetId)

                                    scope.launch {
                                        moveSegment(
                                            shouldMoveToNext = isTapRight,
                                            totalSegments = stories.itemCount,
                                            storyPagerState = storyPagerState,
                                            firstSegmentReached = firstSegmentReached,
                                            lastSegmentReached = lastSegmentReached,
                                        )
                                    }
                                },
                                onHold = {
                                    viewModel.handleSegmentTimer(shouldPause = it)
                                },
                                onSwipeUp = {
                                    viewModel.updateSheetUIState(
                                        AmityStoryModalSheetUIState.OpenCommentTraySheet(
                                            storyId = story.getStoryId(),
                                            community = viewModel.community,
                                            shouldAllowInteraction = isCommunityJoined,
                                            shouldAllowComment = isCommentCreateAllowed,
                                        )
                                    )
                                },
                                onSwipeDown = {
                                    context.closePage()
                                },
                                onHyperlinkClick = {
                                    scope.launch(Dispatchers.IO) {
                                        if(AmityCoreClient.isSignedIn()) {
                                            story.analytics().markLinkAsClicked()
                                        }
                                    }
                                }
                            )

                            val sdkCommentCount = story.getCommentCount()
                            LaunchedEffect(story.getStoryId(), sdkCommentCount) {
                                AmityStoryCommentCountStore.onSdkCount(story.getStoryId(), sdkCommentCount)
                            }

                            AmityStoryBottomRow(
                                modifier = modifier,
                                pageScope = getPageScope(),
                                storyId = story.getStoryId(),
                                story = story,
                                target = story.getTarget(),
                                state = story.getState(),
                                reachCount = story.getReach(),
                                commentCount = AmityStoryCommentCountStore.displayCount(
                                    storyCommentCounts,
                                    story.getStoryId(),
                                    sdkCommentCount,
                                ),
                                reactionCount = story.getReactionCount(),
                                isReactedByMe = story.getMyReactions().isNotEmpty(),
                                isCreatedByMe = story.getCreatorId() == AmityCoreClient.getUserId(),
                                hasModeratorRole = hasModeratorRole,
                            )
                        }
                    }

                    is AmityListItem.AdItem -> {
                        val ad = data.ad
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center
                        ) {
                            AmityStoryAdView(
                                modifier = modifier.aspectRatio(9f / 16f),
                                ad = ad,
                                onTap = { isTapRight ->
                                    AmityStoryVideoPlayerHelper.resetPlaybackIndex(targetId)

                                    scope.launch {
                                        moveSegment(
                                            shouldMoveToNext = isTapRight,
                                            totalSegments = stories.itemCount,
                                            storyPagerState = storyPagerState,
                                            firstSegmentReached = firstSegmentReached,
                                            lastSegmentReached = lastSegmentReached,
                                        )
                                    }
                                },
                                onHold = {
                                    viewModel.handleSegmentTimer(shouldPause = it)
                                },
                                onSwipeDown = {
                                    context.closePage()
                                },
                            )
                        }
                    }

                    else -> {}
                }
            }

            if (isStoryUnavailable) {
                AmityStorySkeletonState(
                    pageScope = getPageScope(),
                    onCloseClicked = { context.closePage() },
                )
            } else AmityStoryHeaderRow(
                pageScope = getPageScope(),
                story = currentStory,
                ad = currentAd,
                totalSegments = stories.itemCount,
                currentSegment = storyPagerState.targetPage,
                shouldPauseTimer = shouldPauseTimer || !isTargetVisible,
                shouldRestartTimer = shouldRestartTimer,
                isSingleTarget = isSingleTarget,
                moveToNextSegment = {
                    AmityStoryVideoPlayerHelper.resetPlaybackIndex(targetId)
                    scope.launch {
                        moveSegment(
                            shouldMoveToNext = true,
                            totalSegments = stories.itemCount,
                            storyPagerState = storyPagerState,
                            firstSegmentReached = firstSegmentReached,
                            lastSegmentReached = lastSegmentReached,
                        )
                    }
                },
                onCloseClicked = {
                    context.closePage()
                },
                navigateToCreatePage = {
                    behavior.goToCreateStoryPage(
                        context = context,
                        launcher = createStoryLauncher,
                        targetId = targetId,
                        targetType = targetType,
                    )
                },
                navigateToCommunityProfilePage = navigateToCommunityProfilePage,
            )

            if (isShowingVideoStory) {
                Box(
                    modifier = Modifier.size(48.dp, 120.dp)
                ) {
                    Image(
                        painter = painterResource(
                            id = if (isAudioMuted) CommonR.drawable.amity_ic_story_audio_mute
                            else CommonR.drawable.amity_ic_story_audio_unmute
                        ),
                        contentDescription = "Mute/Unmute Audio",
                        modifier = Modifier
                            .size(32.dp)
                            .align(Alignment.BottomEnd)
                            .clickable {
                                isAudioMuted = !isAudioMuted
                                exoPlayer.volume = if (isAudioMuted) 0f else 1f
                            }
                    )
                }
            }

            if (!isStoryUnavailable && (shouldShowLoading || !isMovedToUnseenStory)) {
                Box(
                    modifier = modifier
                        .fillMaxSize()
                        .background(amityColorBlack.copy(alpha = if (isMovedToUnseenStory) 0.5f else 1f))
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = AmityTheme.colors.primary
                    )
                }
            }

            if (isTargetVisible) {
                AmityStoryModalBottomSheet(modifier = modifier)
            }
        }

        // Dialog must live inside AmityBasePage so it composes within
        // AmityComposeTheme — otherwise it falls back to the default light
        // LocalAmityColors and shows a white background in dark mode.
        when (dialogState) {
            is AmityStoryModalDialogUIState.OpenConfirmDeleteDialog -> {
                if (isTargetVisible) {
                    viewModel.handleSegmentTimer(true)
                    val data = dialogState as AmityStoryModalDialogUIState.OpenConfirmDeleteDialog
                    AmityAlertDialog(
                        dialogTitle = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_delete_story_title"),
                        dialogText = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_modal_dialog_discard_story_body"),
                        confirmText = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_delete"),
                        dismissText = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_cancel"),
                        confirmTextColor = AmityTheme.colors.alert,
                        onConfirmation = {
                            shouldShowLoading = true
                            viewModel.deleteStory(
                                storyId = data.storyId,
                                onSuccess = {
                                    shouldShowLoading = false
                                    AmityUIKitSnackbar.publishSnackbarMessage(DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_delete_story_success"))
                                    viewModel.updateDialogUIState(AmityStoryModalDialogUIState.CloseDialog)
                                    viewModel.handleSegmentTimer(false)

                                    if (stories.itemCount <= 1) {
                                        context.closePage()
                                    } else {
                                        scope.launch {
                                            moveSegment(
                                                shouldMoveToNext = false,
                                                totalSegments = stories.itemCount,
                                                storyPagerState = storyPagerState,
                                                firstSegmentReached = firstSegmentReached,
                                                lastSegmentReached = lastSegmentReached,
                                            )
                                        }
                                    }
                                },
                                onError = {
                                    shouldShowLoading = false
                                    AmityUIKitSnackbar.publishSnackbarErrorMessage(DefaultAmitySocialStringProvider.getInstance().getString("amity_social_modal_dialog_something_went_wrong"))
                                    viewModel.updateDialogUIState(AmityStoryModalDialogUIState.CloseDialog)
                                    viewModel.handleSegmentTimer(false)
                                }
                            )
                        },
                        onDismissRequest = {
                            viewModel.updateDialogUIState(AmityStoryModalDialogUIState.CloseDialog)
                            viewModel.handleSegmentTimer(false)
                        }
                    )
                }
            }

            AmityStoryModalDialogUIState.CloseDialog -> {
                viewModel.updateDialogUIState(AmityStoryModalDialogUIState.CloseDialog)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private suspend fun moveSegment(
    shouldMoveToNext: Boolean,
    totalSegments: Int,
    storyPagerState: PagerState,
    firstSegmentReached: () -> Unit,
    lastSegmentReached: () -> Unit,
) {
    val currentSegment = storyPagerState.currentPage

    if (shouldMoveToNext) {
        if (currentSegment == totalSegments - 1) {  //  last segment
            lastSegmentReached()
        } else {    //  move to next segment
            storyPagerState.scrollToPage(currentSegment + 1)
        }
    } else {
        if (currentSegment == 0) {  //  first segment
            firstSegmentReached()
        } else {    //  move to previous segment
            storyPagerState.scrollToPage(currentSegment - 1)
        }
    }
}

@Preview
@Composable
fun AmityViewStoryPagePreview() {
//    AmityViewStoryPage {}
}