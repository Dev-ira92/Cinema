package com.cinema.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinema.ui.components.CinemaBackdrop
import com.cinema.ui.components.GlassButton
import com.cinema.ui.components.GlassButtonStyle
import com.cinema.ui.components.Text
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaText

@Composable
fun ServerSelectionScreen(
    onInternalClick: () -> Unit,
    onGlobalClick: () -> Unit
) {
    CinemaBackdrop(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(com.cinema.R.drawable.app_logo),
                contentDescription = "Cinema",
                modifier = Modifier.size(104.dp)
            )
            Spacer(Modifier.height(18.dp))
            Text(
                "CINEMA",
                color = CinemaText,
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Black, letterSpacing = 3.sp)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "محیط پخش موردنظر خود را انتخاب کنید",
                color = CinemaMuted,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(36.dp))
            GlassButton(
                text = "Internal Server",
                icon = Icons.Rounded.Cloud,
                style = GlassButtonStyle.Primary,
                onClick = onInternalClick,
                modifier = Modifier.fillMaxWidth(),
                height = 62.dp
            )
            Spacer(Modifier.height(14.dp))
            GlassButton(
                text = "Global Server",
                icon = Icons.Rounded.Public,
                style = GlassButtonStyle.Glass,
                onClick = onGlobalClick,
                modifier = Modifier.fillMaxWidth(),
                height = 62.dp
            )
            Spacer(Modifier.height(28.dp))
            Text(
                "هر دو بخش از ظاهر و پخش‌کننده اصلی Cinema استفاده می‌کنند.",
                color = CinemaMuted,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
