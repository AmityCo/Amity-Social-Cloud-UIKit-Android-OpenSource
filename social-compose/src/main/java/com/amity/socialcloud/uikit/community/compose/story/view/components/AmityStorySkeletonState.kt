package com.amity.socialcloud.uikit.community.compose.story.view.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.amity.socialcloud.uikit.common.ui.base.AmityBaseElement
import com.amity.socialcloud.uikit.common.ui.scope.AmityComposePageScope
import com.amity.socialcloud.uikit.common.ui.theme.amityColorBaseShade1
import com.amity.socialcloud.uikit.common.ui.theme.amityColorBaseShade3
import com.amity.socialcloud.uikit.common.ui.theme.amityColorBlack
import com.amity.socialcloud.uikit.common.ui.theme.amityColorWhite
import com.amity.socialcloud.uikit.common.utils.asDrawableRes
import com.amity.socialcloud.uikit.common.utils.clickableWithoutRipple
import com.amity.socialcloud.uikit.common.utils.getValue
import com.amity.socialcloud.uikit.common.R as CommonR

/**
 * Skeleton story page, shown when the story list loads empty (PDT-8055).
 * This happens when the user opens a story that was deleted or expired after the ring was loaded.
 * Figma: [UIKit] Stories, "Skeleton story" (node 10373:35352). Only the close button is active.
 */
@Composable
fun AmityStorySkeletonState(
    modifier: Modifier = Modifier,
    pageScope: AmityComposePageScope? = null,
    onCloseClicked: () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            // Figma: Base/Shade 1 under a black 40% overlay.
            .background(amityColorBaseShade1)
            .background(amityColorBlack.copy(alpha = 0.4f))
            // Figma: black 40% fading out at the top third, and black 80% fading in at the bottom.
            .background(
                Brush.verticalGradient(
                    0f to amityColorBlack.copy(alpha = 0.4f),
                    0.335f to Color.Transparent,
                    0.55f to Color.Transparent,
                    0.965f to amityColorBlack.copy(alpha = 0.8f),
                )
            )
            .testTag("story_skeleton_state")
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(amityColorBaseShade1, CircleShape)
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(start = 8.dp, top = 8.dp),
            ) {
                SkeletonBar(width = 213)
                SkeletonBar(width = 164)
            }
            Spacer(modifier = Modifier.weight(1f))
            AmityBaseElement(
                pageScope = pageScope,
                elementId = "close_button"
            ) {
                Icon(
                    painter = painterResource(
                        id = getConfig().getValue("close_icon").asDrawableRes()
                    ),
                    contentDescription = "Close",
                    tint = amityColorWhite,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .size(24.dp)
                        .padding(4.dp)
                        .clickableWithoutRipple { onCloseClicked() }
                        .testTag(getAccessibilityId()),
                )
            }
        }

        Icon(
            painter = painterResource(id = CommonR.drawable.amity_v4_reload_clip),
            contentDescription = null,
            tint = amityColorBaseShade3,
            modifier = Modifier
                .size(28.dp)
                .align(Alignment.Center),
        )
    }
}

@Composable
private fun SkeletonBar(width: Int) {
    Box(
        modifier = Modifier
            .width(width.dp)
            .height(8.dp)
            .background(amityColorBaseShade1, RoundedCornerShape(12.dp))
    )
}
