package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ElectricCyanNeon
import com.example.ui.theme.RoyalAmethyst

/**
 * Displays the branded ApsaRox squircle emblem badge paired with the two-tone wordmark
 * ("Apsa" in crisp white + "Rox" in Electric Cyan #00E5FF) matching the user's SVG brand asset.
 */
@Composable
fun ApsaRoxBrandBadge(
    companyName: String = "ApsaRox",
    iconSize: Dp = 32.dp,
    fontSize: TextUnit = 19.sp,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF12151C),
            border = BorderStroke(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        ElectricCyanNeon.copy(alpha = 0.65f),
                        RoyalAmethyst.copy(alpha = 0.55f)
                    )
                )
            ),
            modifier = Modifier.size(iconSize)
        ) {
            Image(
                painter = painterResource(id = R.drawable.apsarox_icon_fg),
                contentDescription = "ApsaRox Logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(9.dp))
            )
        }

        if (companyName.equals("ApsaRox", ignoreCase = true)) {
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.ExtraBold
                        )
                    ) {
                        append("Apsa")
                    }
                    withStyle(
                        SpanStyle(
                            color = androidx.compose.material3.MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.ExtraBold
                        )
                    ) {
                        append("Rox")
                    }
                },
                fontSize = fontSize,
                letterSpacing = (-0.5).sp
            )
        } else {
            Text(
                text = companyName,
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.ExtraBold,
                fontSize = fontSize,
                letterSpacing = (-0.5).sp
            )
        }
    }
}

@Composable
fun ApsaRoxHeroEmblem(
    size: Dp = 64.dp,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF2A2F3A),
                        Color(0xFF1D2128),
                        Color(0xFF121419)
                    )
                )
            )
    ) {
        Image(
            painter = painterResource(id = R.drawable.apsarox_icon_fg),
            contentDescription = "ApsaRox Brand Emblem",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
                .clip(RoundedCornerShape(14.dp))
        )
    }
}
