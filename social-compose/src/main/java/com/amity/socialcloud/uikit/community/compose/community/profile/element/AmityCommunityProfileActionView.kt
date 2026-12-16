package com.amity.socialcloud.uikit.community.compose.community.profile.element

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.paging.compose.collectAsLazyPagingItems
import com.amity.socialcloud.sdk.api.core.AmityCoreClient
import com.amity.socialcloud.sdk.api.social.AmitySocialClient
import com.amity.socialcloud.sdk.api.social.post.review.AmityReviewStatus
import com.amity.socialcloud.sdk.helper.core.coroutines.asFlow
import com.amity.socialcloud.sdk.model.core.permission.AmityPermission
import com.amity.socialcloud.sdk.model.social.community.AmityCommunity
import com.amity.socialcloud.sdk.model.social.community.AmityCommunityPostSettings
import com.amity.socialcloud.sdk.model.social.community.AmityJoinRequest
import com.amity.socialcloud.sdk.model.social.community.AmityJoinRequestStatus
import com.amity.socialcloud.sdk.model.social.community.AmityJoinResult
import com.amity.socialcloud.uikit.common.common.isNotEmptyOrBlank
import com.amity.socialcloud.uikit.common.compose.R
import com.amity.socialcloud.uikit.common.ui.base.AmityBaseElement
import com.amity.socialcloud.uikit.common.ui.scope.AmityComposeComponentScope
import com.amity.socialcloud.uikit.common.ui.scope.AmityComposePageScope
import com.amity.socialcloud.uikit.common.ui.theme.AmityTheme
import com.amity.socialcloud.uikit.common.utils.AmityNumberUtil.getNumberAbbreveation
import com.amity.socialcloud.uikit.common.utils.getIcon
import com.amity.socialcloud.uikit.common.utils.isSignedIn
import com.amity.socialcloud.uikit.common.utils.isVisitor
import com.amity.socialcloud.uikit.community.compose.AmitySocialBehaviorHelper
import com.amity.socialcloud.uikit.community.compose.localization.DefaultAmitySocialStringProvider
import com.amity.socialcloud.uikit.community.compose.community.profile.AmityCommunityProfilePageBehavior
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers
import io.reactivex.rxjava3.disposables.CompositeDisposable
import io.reactivex.rxjava3.schedulers.Schedulers
import com.amity.socialcloud.uikit.common.ui.theme.amityColorWhite
import com.amity.socialcloud.uikit.common.ui.theme.amityColorBlack
import com.amity.socialcloud.uikit.common.config.AmityUIKitDataGate
import com.amity.socialcloud.uikit.common.config.AmityUIKitFeature
import androidx.paging.PagingData
import kotlinx.coroutines.flow.flowOf
import com.amity.socialcloud.uikit.community.compose.dropGatedPostTypes

//@Composable
//fun AmityCommunityProfileActionView(
//    modifier: Modifier = Modifier,
//    pageScope: AmityComposePageScope? = null,
//    componentScope: AmityComposeComponentScope? = null,
//    community: AmityCommunity,
//) {
//    AmityCommunityPendingPost(
//        pageScope = pageScope,
//        componentScope = componentScope,
//        community = community
//    )
//    AmityCommunityJoinButton(
//        pageScope = pageScope,
//        componentScope = componentScope,
//        community = community
//    )
//}


@Composable
fun AmityCommunityPendingPost(
    modifier: Modifier = Modifier,
    pageScope: AmityComposePageScope? = null,
    componentScope: AmityComposeComponentScope? = null,
    community: AmityCommunity,
    refreshKey: Int = 0,
) {
    AmityBaseElement(
        pageScope = pageScope,
        componentScope = componentScope,
        elementId = "community_pending_post"
    ) {
        val behavior = remember {
            AmitySocialBehaviorHelper.communityProfilePageBehavior
        }
        val context = LocalContext.current
        // The pending-posts banner is gated on REVIEW_COMMUNITY_POST (the permission the
        // approve/decline actions need), not EDIT_COMMUNITY.
        val hasReviewPermission by AmityCoreClient.hasPermission(AmityPermission.REVIEW_COMMUNITY_POST)
            .atCommunity(community.getCommunityId())
            .check()
            .asFlow()
            .collectAsState(initial = false)

        // Reviewing join requests is gated on ADD_COMMUNITY_USER, not EDIT_COMMUNITY, so a role
        // that can approve members but not edit the community still sees the banner.
        val hasAddUserPermission by AmityCoreClient.hasPermission(AmityPermission.ADD_COMMUNITY_USER)
            .atCommunity(community.getCommunityId())
            .check()
            .asFlow()
            .collectAsState(initial = false)

        val pendingPosts = remember {
            if (!AmityUIKitDataGate.isOn(AmityUIKitFeature.POST)) {
                flowOf(PagingData.empty())
            } else AmitySocialClient.newFeedRepository()
                .getCommunityFeed(community.getCommunityId())
                .reviewStatus(AmityReviewStatus.UNDER_REVIEW)
                .dataTypes(AmitySocialBehaviorHelper.supportedPostTypes)
                .includeDeleted(false)
                .matchingOnlyParentPosts(true)
                .build()
                .query()
                .dropGatedPostTypes()
                .asFlow()
        }.collectAsLazyPagingItems()

        val joinRequest = remember {
            community.getJoinRequests(AmityJoinRequestStatus.PENDING).asFlow()
        }.collectAsLazyPagingItems()

        LaunchedEffect(refreshKey) {
            if (refreshKey > 0) {
                pendingPosts.refresh()
                joinRequest.refresh()
            }
        }

        val pendingPostItemCount by remember(pendingPosts) {
            derivedStateOf { pendingPosts.itemCount }
        }

        val joinRequestItemCount by remember(joinRequest) {
            derivedStateOf { joinRequest.itemCount }
        }

        val pendingRequestsStr = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_pending_requests")
        val communityPostLabelStr = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_label_post_label_singular")
        val communityPostsLabelStr = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_label_community_posts_label")
        val joinRequestLabelStr = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_label_community_join_request_label")
        val joinRequestsLabelStr = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_label_community_join_requests_label")
        val approvalLabelStr = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_community_require_approval")
        val requiresApprovalLabelStr = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_community_requires_approval")
        val postsPendingReviewStr = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_label_community_posts_pending_review")
        val andLabelStr = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_community_and")

        val bannerContent by remember(
            pendingPostItemCount,
            joinRequestItemCount,
            hasReviewPermission,
            hasAddUserPermission,
            community,
            pendingRequestsStr,
            communityPostLabelStr,
            communityPostsLabelStr,
            joinRequestLabelStr,
            joinRequestsLabelStr,
            approvalLabelStr,
            requiresApprovalLabelStr,
            postsPendingReviewStr,
            andLabelStr
        ) {
            derivedStateOf {
                val communityRequiresJoinApproval = community.requiresJoinApproval()
                val postReviewEnabled =
                    community.getPostSettings() == AmityCommunityPostSettings.ADMIN_REVIEW_POST_REQUIRED

                val hasPendingPosts = pendingPostItemCount > 0
                val hasPendingJoinRequests = joinRequestItemCount > 0

                // Conditions for showing each type of information
                val showPendingPostsInfo =
                    postReviewEnabled && hasPendingPosts && community.isJoined()
                val showJoinRequestsInfo =
                    communityRequiresJoinApproval && hasPendingJoinRequests &&
                            hasAddUserPermission

                var title = pendingRequestsStr
                var desc = ""

                val postLabel = if (pendingPostItemCount == 1)
                    communityPostLabelStr
                else
                    communityPostsLabelStr
                val postText = "${if (pendingPostItemCount > 10) "10+" else getNumberAbbreveation(pendingPostItemCount)} $postLabel"
                val joinRequestLabel = if (joinRequestItemCount == 1)
                    joinRequestLabelStr
                else
                    joinRequestsLabelStr
                val joinRequestText = "${if (joinRequestItemCount > 10) "10+" else getNumberAbbreveation(joinRequestItemCount)} $joinRequestLabel"

                val approvalLabel = approvalLabelStr
                val requiresApprovalLabel = requiresApprovalLabelStr
                val postsNeedApprovalText = if (pendingPostItemCount == 1) requiresApprovalLabel.format(postText) else approvalLabel.format(postText)
                val yourPostsPendingText = postsPendingReviewStr
                val joinRequestsText = if (joinRequestItemCount == 1) requiresApprovalLabel.format(joinRequestText) else approvalLabel.format(joinRequestText)

                if (showPendingPostsInfo && showJoinRequestsInfo) { // Both moderator-relevant items
                    val andLabel = andLabelStr
                    desc = approvalLabel.format("$postText $andLabel $joinRequestText")
                } else if (showPendingPostsInfo) { // Only Posts
                    desc = if (hasReviewPermission) postsNeedApprovalText else yourPostsPendingText
                } else if (showJoinRequestsInfo) { // Only Join Requests (implies ADD_COMMUNITY_USER)
                    desc = joinRequestsText
                }
                Pair(title, desc)
            }
        }

        val bannerTitle by remember { derivedStateOf { bannerContent.first } }
        val description by remember { derivedStateOf { bannerContent.second } }

        if (description.isNotEmptyOrBlank()) {
            Row(modifier = Modifier.padding(top = 12.dp, bottom = 12.dp, start = 16.dp, end = 16.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp)
                        .background(
                            color = AmityTheme.colors.baseShade4,
                            shape = RoundedCornerShape(size = 4.dp)
                        )
                        .clickable {
                            behavior.goToPendingRequestPage(
                                AmityCommunityProfilePageBehavior.Context(
                                    pageContext = context,
                                    community = community
                                )
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .padding(1.dp)
                                    .width(6.dp)
                                    .height(6.dp)
                                    .background(
                                        color = AmityTheme.colors.primary,
                                        shape = RoundedCornerShape(size = 3.dp)
                                    )
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = bannerTitle,
                                style = TextStyle(
                                    fontSize = 15.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight(600),
                                    color = AmityTheme.colors.base
                                )
                            )
                        }
                        Text(
                            text = description,
                            style = TextStyle(
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight(400),
                                color = AmityTheme.colors.baseShade1,
                                textAlign = TextAlign.Center,
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AmityCommunityJoinButton(
    modifier: Modifier = Modifier,
    pageScope: AmityComposePageScope? = null,
    componentScope: AmityComposeComponentScope? = null,
    community: AmityCommunity,
) {
    val behavior = remember {
        AmitySocialBehaviorHelper.communityProfilePageBehavior
    }
    var isPendingJoinRequest by remember { mutableStateOf<Boolean>(false) }
    var joinRequest by remember { mutableStateOf<AmityJoinRequest?>(null) }
    var isLoadingStatus by remember { mutableStateOf(true) }

    val compositeDisposable = remember { CompositeDisposable() }

    DisposableEffect(community) {
        if (AmityCoreClient.isSignedIn()) {
            community.getMyJoinRequest()
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe({ request ->
                    isPendingJoinRequest =
                        request != null && request.getStatus() == AmityJoinRequestStatus.PENDING
                    joinRequest =
                        if (request.getStatus() == AmityJoinRequestStatus.PENDING) request else null
                    isLoadingStatus = false
                }, { error ->
                    // Request failed or no join request exists
                    isPendingJoinRequest = false
                    isLoadingStatus = false
                })
                .apply {
                    compositeDisposable.add(this)
                }
        } else {
            // User is not signed in then loading should be successful immediately
            isLoadingStatus = false
            isPendingJoinRequest = false
        }

        onDispose {
            compositeDisposable.clear()
        }
    }

    AmityBaseElement(
        pageScope = pageScope,
        componentScope = componentScope,
        elementId = if (!community.isJoined() && isPendingJoinRequest) "community_cancel_request_button" else "community_join_button"
    ) {
        if (!community.isJoined() && !isLoadingStatus) {
            if (isPendingJoinRequest) {
                OutlinedButton(
                    onClick = {
                        if (AmityCoreClient.isVisitor()) {
                            behavior.handleVisitorUserAction()
                        } else {
                            joinRequest?.let { request ->
                                val disposable = request.cancel()
                                    .subscribeOn(Schedulers.io())
                                    .observeOn(AndroidSchedulers.mainThread())
                                    .doOnComplete {
                                        isPendingJoinRequest = false
                                    }
                                    .doOnError {
                                        pageScope?.showSnackbar(
                                            message = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_toast_cancel_request_failed"),
                                            drawableRes = R.drawable.amity_ic_snack_bar_warning,
                                        )
                                    }
                                    .subscribe()

                                compositeDisposable.add(disposable)
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, top = 10.dp, end = 16.dp, bottom = 10.dp),
                    enabled = true,
                    elevation = null,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(width = 1.dp, color = AmityTheme.colors.secondaryShade3),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = AmityTheme.colors.background,
                    ),
                    contentPadding = ButtonDefaults.ContentPadding
                ) {
                    Icon(
                        painter = painterResource(id = getConfig().getIcon()),
                        contentDescription = "Join community icon",
                        modifier = Modifier
                            .size(20.dp),
                        tint = AmityTheme.colors.base
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_cancel_request"),
                        style = AmityTheme.typography.bodyBold
                    )
                }
            } else {
                Row(modifier = modifier.padding(16.dp)) {
                    Box(
                        modifier = Modifier
                            .clickable {
                                if (AmityCoreClient.isVisitor()) {
                                    behavior.handleVisitorUserAction()
                                } else {
                                    isLoadingStatus = true
                                    community.join()
                                        .subscribeOn(Schedulers.io())
                                        .observeOn(AndroidSchedulers.mainThread())
                                        .doOnSuccess { result ->
                                            isLoadingStatus = false
                                            when (result) {
                                                is AmityJoinResult.Success -> {
                                                    // Successfully joined the community
                                                    isPendingJoinRequest = false
                                                    pageScope?.showSnackbar(
                                                        message = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_label_joined_community").format(community.getDisplayName()),
                                                        drawableRes = R.drawable.amity_ic_snack_bar_success,
                                                    )
                                                }

                                                is AmityJoinResult.Pending -> {
                                                    // Join request is pending
                                                    joinRequest = result.request
                                                    isPendingJoinRequest = true
                                                    pageScope?.showSnackbar(
                                                        message = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_label_join_request_sent"),
                                                        drawableRes = R.drawable.amity_ic_snack_bar_success,
                                                    )
                                                }
                                            }
                                        }
                                        .doOnError {
                                            isLoadingStatus = false
                                            pageScope?.showSnackbar(
                                                message = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_toast_join_community_failed"),
                                                drawableRes = R.drawable.amity_ic_snack_bar_warning,
                                            )
                                        }
                                        .subscribe()
                                        .apply {
                                            compositeDisposable.add(this)
                                        }
                                }
                            }
                            .fillMaxWidth()
                            .height(40.dp)
                            .background(
                                color = AmityTheme.colors.primary,
                                shape = RoundedCornerShape(size = 8.dp)
                            )
                            .padding(start = 12.dp, top = 10.dp, end = 16.dp, bottom = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = getConfig().getIcon()),
                                contentDescription = "Join community icon",
                                modifier = Modifier
                                    .size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_community_invitation_accept_button"),
                                style = TextStyle(
                                    fontSize = 15.sp,
                                    lineHeight = 20.sp,
                                    fontWeight = FontWeight(600),
                                    color = amityColorWhite,
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}