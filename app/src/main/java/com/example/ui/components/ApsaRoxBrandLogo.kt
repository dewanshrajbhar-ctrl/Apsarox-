package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

/**
 * Displays the branded ApsaRox monochrome squircle "A" emblem badge paired with the two-tone wordmark.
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
            color = Color(0xFF0A0A0A),
            border = BorderStroke(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.85f)
            ),
            modifier = Modifier.size(iconSize)
        ) {
            Image(
                painter = painterResource(id = R.drawable.apsarox_icon_fg),
                contentDescription = "ApsaRox Logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
                    .clip(RoundedCornerShape(7.dp))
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
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0A0A0A),
        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.9f)),
        modifier = modifier.size(size)
    ) {
        Image(
            painter = painterResource(id = R.drawable.apsarox_icon_fg),
            contentDescription = "ApsaRox Brand Emblem",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
                .clip(RoundedCornerShape(12.dp))
        )
    }
}
