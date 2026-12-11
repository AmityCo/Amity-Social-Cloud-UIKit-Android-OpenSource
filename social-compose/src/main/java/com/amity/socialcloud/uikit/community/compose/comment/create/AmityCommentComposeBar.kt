package com.amity.socialcloud.uikit.community.compose.comment.create

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.amity.socialcloud.sdk.api.core.AmityCoreClient
import com.amity.socialcloud.sdk.helper.core.mention.AmityMentionMetadata
import com.amity.socialcloud.sdk.model.core.error.AmityError
import com.amity.socialcloud.sdk.model.core.user.AmityUser
import com.amity.socialcloud.sdk.model.social.comment.AmityComment
import com.amity.socialcloud.sdk.model.social.comment.AmityCommentReferenceType
import com.amity.socialcloud.uikit.common.eventbus.AmityUIKitSnackbar
import com.amity.socialcloud.uikit.common.ui.elements.AmityUserAvatarView
import com.amity.socialcloud.uikit.common.ui.scope.AmityComposeComponentScope
import com.amity.socialcloud.uikit.common.ui.theme.AmityTheme
import com.amity.socialcloud.uikit.common.utils.clickableWithoutRipple
import com.amity.socialcloud.uikit.community.compose.R
import com.amity.socialcloud.uikit.community.compose.localization.DefaultAmitySocialStringProvider
import com.amity.socialcloud.uikit.community.compose.comment.AmityCommentTrayComponentViewModel
import com.amity.socialcloud.uikit.community.compose.ui.components.mentions.AmityMentionSuggestionView
import com.amity.socialcloud.uikit.community.compose.ui.components.mentions.AmityMentionTextField
import kotlinx.coroutines.delay
import com.amity.socialcloud.uikit.common.utils.keyboardTapOutsideSkip

@Composable
fun AmityCommentComposerBar(
    modifier: Modifier = Modifier,
    componentScope: AmityComposeComponentScope? = null,
    referenceId: String,
    referenceType: AmityCommentReferenceType,
    currentUser: AmityUser?,
    replyComment: AmityComment? = null,
    replyCommentId: String? = null,
    shouldFocusKeyboard: Boolean = false,
    // Increase it to focus the input and open the keyboard again, for example when the user
    // taps Comment on the post detail page (PDT-7985).
    focusRequestKey: Int = 0,
    onError: () -> Unit = {},
    onClose: () -> Unit,
) {
    val viewModelStoreOwner = checkNotNull(LocalViewModelStoreOwner.current) {
        "No ViewModelStoreOwner was provided via LocalViewModelStoreOwner"
    }
    val viewModel =
        viewModel<AmityCommentTrayComponentViewModel>(viewModelStoreOwner = viewModelStoreOwner)

    // Define character limit constant for comments
    val COMMENT_MAX_CHAR_LIMIT = 50000

    var shouldShowSuggestion by remember { mutableStateOf(false) }
    var queryToken by remember { mutableStateOf("") }

    var selectedUserToMention by remember { mutableStateOf<AmityUser?>(null) }
    var mentionedUsers by remember { mutableStateOf<List<AmityMentionMetadata.USER>>(emptyList()) }

    var commentText by remember { mutableStateOf("") }
    val shouldAllowToPost by remember { derivedStateOf { commentText.isNotEmpty() } }
    var shouldClearText by remember { mutableStateOf(false) }
    var isReplyingToComment by remember { mutableStateOf(false) }
    val keyboardController = LocalSoftwareKeyboardController.current

    var lastReplyCommentId by remember { mutableStateOf<String?>(null) }
    var replyAutoFocus by remember { mutableStateOf(shouldFocusKeyboard) }

    // The input can already have focus with the keyboard closed. requestFocus() then does not
    // open the keyboard, so open it here.
    LaunchedEffect(focusRequestKey) {
        if (focusRequestKey > 0) {
            delay(150)
            keyboardController?.show()
        }
    }

    LaunchedEffect(replyComment) {
        val isNewReply = replyComment != null
        isReplyingToComment = isNewReply

        if (isNewReply) {
            val replyCommentIdNow = replyComment.getCommentId()
            if (replyCommentIdNow != lastReplyCommentId) {
                lastReplyCommentId = replyCommentIdNow
                // Pre-fill @mention for L1/L2 replies
                if (replyComment.getParentId() != null && replyComment.getCreatorId() != AmityCoreClient.getUserId()) {
                    val authorName = replyComment.getCreator()?.getDisplayName() ?: ""
                    if (authorName.isNotEmpty()) {
                        shouldClearText = true
                        delay(100)
                        commentText = "@$authorName "
                        mentionedUsers = listOf(
                            AmityMentionMetadata.USER(
                                replyComment.getCreatorId(),
                                0,
                                authorName.length
                            )
                        )
                        shouldClearText = false
                    }
                }
                // Trigger auto-focus so keyboard opens
                replyAutoFocus = true
                keyboardController?.show()
            }
        } else {
            lastReplyCommentId = null
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .keyboardTapOutsideSkip()
            .background(AmityTheme.colors.background)
    ) {
        if (replyComment != null && isReplyingToComment) {
            AmityCommentComposeReplyLabel(
                displayName = replyComment.getCreator()?.getDisplayName() ?: "",
            ) {
                isReplyingToComment = false
                onClose()
            }
        }

        if (shouldShowSuggestion) {
            AmityMentionSuggestionView(
                modifier = Modifier,
                community = viewModel.community,
                keyword = queryToken,
                heightIn = 220.dp,
                shape = RoundedCornerShape(8.dp),
                rowTestTag = "comment_mention_list/user_row",
            ) {
                selectedUserToMention = it
                shouldShowSuggestion = false
            }
        }

        HorizontalDivider(
            color = AmityTheme.colors.divider
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(AmityTheme.colors.background)
                .padding(12.dp)
        ) {
            AmityUserAvatarView(
                user = currentUser,
                modifier = Modifier
                    .align(Alignment.Bottom)
                    .padding(bottom = 6.dp)
                    .testTag("comment_tray_component/comment_composer_avatar")
            )

            AmityMentionTextField(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(color = AmityTheme.colors.baseShade4)
                    .testTag("comment_tray_component/comment_composer_text_field"),
                value = commentText,
                hintText = DefaultAmitySocialStringProvider.getInstance()
                    .getString("amity_social_placeholder_comment_text_field_placeholder"),
                mentionedUser = selectedUserToMention,
                mentionMetadata = mentionedUsers,
                mentionees = listOf(),
                horizontalPadding = 12.dp,
                verticalPadding = 12.dp,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                backgroundColor = Color.Transparent,
                shouldClearText = shouldClearText,
                autoFocus = replyAutoFocus || shouldFocusKeyboard || focusRequestKey > 0,
                focusTrigger = lastReplyCommentId to focusRequestKey,
                enableUrlHighlighting = true,
                urlColor = AmityTheme.colors.primary,
                onValueChange = {
                    commentText = it
                },
                maxLines = 6,
                onMentionAdded = {
                    selectedUserToMention = null
                },
                onQueryToken = {
                    queryToken = it ?: ""
                    shouldShowSuggestion = (it != null)
                },
                onUserMentions = {
                    mentionedUsers = it
                }
            )

            val commentExceedErrorStr = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_error_add_comment_exceed_error_message", COMMENT_MAX_CHAR_LIMIT)
            val blockedWordsErrorStr = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_add_blocked_words_comment_error_message")
            val blockedLinksErrorStr = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_add_blocked_links_comment_error_message")
            val noInternetErrorStr = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_label_no_internet_connection")
            val replyNoLongerAvailableStr = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_error_reply_no_longer_available_error_message")
            val replyParentDeletedStr = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_error_add_reply_parent_deleted_error_message")
            val addCommentErrorStr = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_error_add_comment_error_message")
            Text(
                text = DefaultAmitySocialStringProvider.getInstance().getString("amity_social_button_social_home_create_post_button"),
                style = AmityTheme.typography.bodyLegacy.copy(
                    color = AmityTheme.colors.primary.copy(
                        alpha = if (shouldAllowToPost) 1f else 0.3f
                    )
                ),
                modifier = Modifier
                    .align(Alignment.Bottom)
                    .padding(start = 4.dp, bottom = 12.dp)
                    .testTag("comment_tray_component/comment_composer_post_button")
                    .clickableWithoutRipple(enabled = shouldAllowToPost) {
                        // Check character limit before proceeding
                        if (commentText.length > COMMENT_MAX_CHAR_LIMIT) {
                            AmityUIKitSnackbar.publishSnackbarErrorMessage(
                                commentExceedErrorStr
                            )
                            return@clickableWithoutRipple
                        }

                        keyboardController?.hide()
                        shouldClearText = true
                        shouldShowSuggestion = false

                        viewModel.addComment(
                            referenceId = referenceId,
                            referenceType = referenceType,
                            replyCommentId = if (isReplyingToComment) {
                                replyCommentId ?: replyComment?.getCommentId()
                            } else null,
                            commentText = commentText,
                            mentionedUsers = mentionedUsers,
                            onSuccess = {
                                selectedUserToMention = null
                                isReplyingToComment = false
                                shouldClearText = false
                                onClose()
                                keyboardController?.hide()
                            },
                            onError = {
                                val errorMessage =
                                    if (AmityError.from(it) == AmityError.BAN_WORD_FOUND) {
                                        blockedWordsErrorStr
                                    } else if(AmityError.from(it) == AmityError.LINK_NOT_ALLOWED) {
                                        blockedLinksErrorStr
                                    } else if (AmityError.from(it) == AmityError.CONNECTION_ERROR) {
                                        noInternetErrorStr
                                    } else {
                                        if (AmityError.from(it) == AmityError.ITEM_NOT_FOUND) {
                                            if (isReplyingToComment) {
                                                replyNoLongerAvailableStr
                                            } else {
                                                replyParentDeletedStr
                                            }
                                        } else {
                                            addCommentErrorStr
                                        }
                                    }
                                AmityUIKitSnackbar.publishSnackbarErrorMessage(
                                    errorMessage,
                                    offsetFromBottom = 70
                                )

                                commentText = ""
                                selectedUserToMention = null
                                isReplyingToComment = false
                                shouldClearText = false
                                onClose()
                            }
                        )
                    }
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun AmityCommentComposerBarPreview() {
    AmityCommentComposerBar(
        referenceId = "",
        referenceType = AmityCommentReferenceType.STORY,
        currentUser = null,
    ) {}
}