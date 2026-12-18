package com.cinema.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinema.R
import com.cinema.ui.components.CinemaBackdrop
import com.cinema.ui.components.GlassLevel
import com.cinema.ui.components.GlassPanel
import com.cinema.ui.components.Text
import com.cinema.ui.theme.CinemaDimens
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaPrimary
import com.cinema.ui.theme.CinemaPrimaryLight
import com.cinema.ui.theme.CinemaShapes
import com.cinema.ui.theme.CinemaText

/**
 * Entry screen: the person chooses one world.
 * Internal = own catalogue and library. Global = TMDB catalogue, torrents and the public players.
 * Two cards side by side on wide screens (tablet / landscape), stacked on phones.
 */
@Composable
fun ServerSelectionScreen(
    onInternalClick: () -> Unit,
    onGlobalClick: () -> Unit
) {
    CinemaBackdrop(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding()) {
            val wide = maxWidth >= 600.dp

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = CinemaDimens.contentMaxWidth)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(R.drawable.app_logo),
                    contentDescription = "Cinema",
                    modifier = Modifier.size(if (wide) 120.dp else 96.dp)
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    "CINEMA",
                    color = CinemaText,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 4.sp
                    )
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "یکی از دو محیط را انتخاب کنید",
                    color = CinemaMuted,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(28.dp))

                val internalCard: @Composable (Modifier) -> Unit = { m ->
                    ServerCard(
                        title = "Internal Server",
                        subtitle = "محیط شخصی",
                        description = "کاتالوگ و کتابخانه‌ی داخلی خودتان، جدا از کاتالوگ عمومی.",
                        icon = Icons.Rounded.Cloud,
                        primary = true,
                        onClick = onInternalClick,
                        modifier = m
                    )
                }
                val globalCard: @Composable (Modifier) -> Unit = { m ->
                    ServerCard(
                        title = "Global Server",
                        subtitle = "کاتالوگ عمومی",
                        description = "فیلم و سریال از TMDB، تورنت با انتخاب کیفیت، زیرنویس و دانلود.",
                        icon = Icons.Rounded.Public,
                        primary = false,
                        onClick = onGlobalClick,
                        modifier = m
                    )
                }

                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        internalCard(Modifier.weight(1f))
                        globalCard(Modifier.weight(1f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        internalCard(Modifier)
                        globalCard(Modifier)
                    }
                }

                Spacer(Modifier.height(26.dp))
                Text(
                    "پیشرفت پخش هر محیط جداگانه ذخیره می‌شود.",
                    color = CinemaMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun ServerCard(
    title: String,
    subtitle: String,
    description: String,
    icon: ImageVector,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassPanel(
        modifier = modifier.fillMaxWidth(),
        level = if (primary) GlassLevel.Normal else GlassLevel.Subtle,
        selected = primary,
        shape = CinemaShapes.xlarge,
        contentPadding = PaddingValues(20.dp),
        onClick = onClick
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .background(CinemaPrimary.copy(alpha = 0.18f), CinemaShapes.medium),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = CinemaPrimaryLight, modifier = Modifier.size(28.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    color = CinemaText,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    subtitle,
                    color = CinemaPrimaryLight,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            description,
            color = CinemaMuted,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
