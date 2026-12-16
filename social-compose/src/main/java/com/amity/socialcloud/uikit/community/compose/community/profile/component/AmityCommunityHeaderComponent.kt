package com.amity.socialcloud.uikit.community.compose.community.profile.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rxjava3.subscribeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.amity.socialcloud.sdk.api.core.AmityCoreClient
import com.amity.socialcloud.sdk.helper.core.coroutines.asFlow
import com.amity.socialcloud.sdk.model.social.community.AmityCommunity
import com.amity.socialcloud.uikit.common.common.isNotEmptyOrBlank
import com.amity.socialcloud.uikit.common.ui.base.AmityBaseComponent
import com.amity.socialcloud.uikit.common.ui.elements.AmityExpandableText
import com.amity.socialcloud.uikit.common.ui.scope.AmityComposePageScope
import com.amity.socialcloud.uikit.common.ui.theme.AmityTheme
import com.amity.socialcloud.uikit.common.utils.isSignedIn
import com.amity.socialcloud.uikit.community.compose.community.profile.AmityCommunityProfileViewModel
import com.amity.socialcloud.uikit.community.compose.community.profile.element.AmityCommunityCategoryListElement
import com.amity.socialcloud.uikit.community.compose.community.profile.element.AmityCommunityCoverView
import com.amity.socialcloud.uikit.community.compose.community.profile.element.AmityCommunityInfoView
import com.amity.socialcloud.uikit.community.compose.community.profile.element.AmityCommunityJoinButton
import com.amity.socialcloud.uikit.community.compose.community.profile.element.AmityCommunityPendingPost
import com.amity.socialcloud.uikit.community.compose.community.profile.element.AmityCommunityProfileTitleView
import com.amity.socialcloud.uikit.community.compose.story.target.AmityStoryTabComponent
import com.amity.socialcloud.uikit.community.compose.story.target.AmityStoryTabComponentType
import kotlinx.coroutines.flow.catch

@Composable
fun AmityCommunityHeaderComponent(
	modifier: Modifier = Modifier,
	pageScope: AmityComposePageScope? = null,
	community: AmityCommunity,
	style: AmityCommunityHeaderStyle = AmityCommunityHeaderStyle.EXPANDED,
	// Increase it to reload the story ring and the pending requests, for example on pull-to-refresh.
	refreshKey: Int = 0,
) {
	val viewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current) {
		"No ViewModelStoreOwner was provided via LocalViewModelStoreOwner"
	}
	val viewModel =
		viewModel<AmityCommunityProfileViewModel>(viewModelStoreOwner = viewModelStoreOwner, factory =
			object : ViewModelProvider.Factory {
				override fun <VM : androidx.lifecycle.ViewModel> create(
					modelClass: Class<VM>
				): VM {
					return AmityCommunityProfileViewModel(community.getCommunityId()) as VM
				}
			}
		)


    val state by remember { viewModel.communityProfileState }.collectAsState()

    LaunchedEffect(community.getCommunityId()) {
        viewModel.getInvitation(community = community)
    }

	AmityBaseComponent(
		pageScope = pageScope,
		componentId = "community_header"
	) {
		val categories = community.getCategories().map { it.getName() }.filter { it.isNotEmpty() }
		if (style == AmityCommunityHeaderStyle.EXPANDED) {
			Column(modifier = modifier
                .fillMaxWidth()
                .background(AmityTheme.colors.background)
			) {
				AmityCommunityCoverView(
					pageScope = pageScope,
					componentScope = getComponentScope(),
					community = community,
					style = AmityCommunityHeaderStyle.EXPANDED,
					viewModel = viewModel
				)
				Column(modifier = Modifier.padding(top = 16.dp)) {
					AmityCommunityProfileTitleView(
						pageScope = pageScope,
						componentScope = getComponentScope(),
						community = community,
					)
					if (categories.isNotEmpty()) {
						AmityCommunityCategoryListElement(categories = categories)
					}

                    if (community.getDescription().isNotEmptyOrBlank()) {
						Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
							AmityExpandableText(
								text = community.getDescription(),
								previewLines = 4,
								readMoreUnderlined = false,
								readMoreInline = true,
								modifier = modifier.padding(vertical = 8.dp)
							)
						}
                    }

					AmityCommunityInfoView(
						pageScope = pageScope,
						componentScope = getComponentScope(),
						community = community
					)

                    if (state.invitation != null && !community.isJoined() && !state.isMember) {
                        AmityCommunityInvitationBanner(
                            invitation = state.invitation!!
                        )
                    } else if (!community.isJoined() && !state.isMember) {
                        AmityCommunityJoinButton(
                            pageScope = pageScope,
                            componentScope = getComponentScope(),
                            community = community
                        )
                    }
					Row(
						modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.Start)
					) {
						AmityStoryTabComponent(
							type = AmityStoryTabComponentType.CommunityFeed(
								communityId = community.getCommunityId(),
								refreshKey = refreshKey,
							)
						)
					}
					if (community.isJoined()) {
						AmityCommunityPendingPost(
							pageScope = pageScope,
							componentScope = getComponentScope(),
							community = community,
							refreshKey = refreshKey,
						)
					}
				}
			}
		} else {
			Column(
				modifier = modifier
					.background(AmityTheme.colors.background)
			) {
				AmityCommunityCoverView(
					pageScope = pageScope,
					componentScope = getComponentScope(),
					community = community,
					style = AmityCommunityHeaderStyle.COLLAPSE,
					viewModel = viewModel
				)
				community.let {
					if (!community.isJoined() && !state.isMember) {
						AmityCommunityJoinButton(
							modifier = Modifier.background(AmityTheme.colors.background),
							pageScope = pageScope,
							componentScope = getComponentScope(),
							community = community,
						)
					}
				}
			}
		}
	}
}

enum class AmityCommunityHeaderStyle {
	EXPANDED, COLLAPSE
}