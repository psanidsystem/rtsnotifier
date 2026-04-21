package com.psacebu.rtsnotify.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.psacebu.rtsnotify.R
import com.psacebu.rtsnotify.ui.theme.BorderSoft

@Composable
fun AgencyBrandPanel(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentPadding: PaddingValues = if (compact) {
        PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    } else {
        PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    },
) {
    val logoSlotSize: Dp = if (compact) 58.dp else 68.dp
    val psaLogoSize: Dp = if (compact) 42.dp else 50.dp
    val workflowLogoSize: Dp = if (compact) 50.dp else 58.dp

    Row(
        modifier = modifier.padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AgencyLogoBadge(
            badgeSize = logoSlotSize,
            logoSize = psaLogoSize,
            badgeColor = containerColor,
            contentDescription = "Philippine Statistics Authority logo",
            drawableRes = R.drawable.psa_logo,
        )
        AgencyLogoBadge(
            badgeSize = logoSlotSize,
            logoSize = workflowLogoSize,
            badgeColor = containerColor,
            contentDescription = "National ID workflow logo",
            drawableRes = R.drawable.workflow_logo,
        )
    }
}

@Composable
private fun AgencyLogoBadge(
    badgeSize: Dp,
    logoSize: Dp,
    badgeColor: Color,
    contentDescription: String,
    drawableRes: Int,
) {
    Surface(
        color = badgeColor,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, BorderSoft.copy(alpha = 0.72f)),
        tonalElevation = 1.dp,
    ) {
        Box(
            modifier = Modifier.size(badgeSize),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = contentDescription,
                modifier = Modifier.size(logoSize),
                contentScale = ContentScale.Fit,
            )
        }
    }
}
