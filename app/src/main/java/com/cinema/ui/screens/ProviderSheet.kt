package com.cinema.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cinema.data.api.CineProResolvedSource
import com.cinema.data.api.ProviderRouter
import com.cinema.data.api.ProviderStatus
import com.cinema.ui.components.GlassBottomSheet
import com.cinema.ui.components.GlassChip
import com.cinema.ui.components.GlassPanel
import com.cinema.ui.components.Text
import com.cinema.ui.theme.CinemaGreen
import com.cinema.ui.theme.CinemaMuted
import com.cinema.ui.theme.CinemaRed
import com.cinema.ui.theme.CinemaText
import kotlinx.coroutines.launch

/**
 * هر پرووایدر یک ردیف جدا با وضعیت خودش: آماده (با تعداد لینک)، ناموفق (با دلیل)، یا اجرا نشده.
 * با لمس ردیف‌های آماده، لینک‌هایش باز می‌شود. دکمه‌ی «اجرا» هر پرووایدر را جداگانه دوباره امتحان می‌کند.
 */
@Composable
fun ProviderSheet(
    tmdb: String,
    isTv: Boolean,
    season: Int,
    episode: Int,
    onDismiss: () -> Unit,
    onPick: (CineProResolvedSource) -> Unit
) {
    val scope = rememberCoroutineScope()
    val reports by ProviderRouter.reports.collectAsState()
    var expanded by remember { mutableStateOf<String?>(null) }

    GlassBottomSheet(onDismiss = onDismiss, title = "پرووایدرها") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassChip("اجرای همه", false, {
                    scope.launch { ProviderRouter.resolveAll(tmdb, isTv, season, episode) }
                })
                Text(
                    "هر ردیف را جداگانه امتحان کن",
                    color = CinemaMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            ProviderRouter.providerNames.forEach { name ->
                val report = reports[name]
                val status = report?.status ?: ProviderStatus.Idle
                val sources = report?.sources.orEmpty()
                GlassPanel(onClick = {
                    if (status == ProviderStatus.Ok) {
                        expanded = if (expanded == name) null else name
                    }
                }) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, color = CinemaText, style = MaterialTheme.typography.titleSmall)
                                when (status) {
                                    ProviderStatus.Idle -> Text("اجرا نشده", color = CinemaMuted, style = MaterialTheme.typography.labelSmall)
                                    ProviderStatus.Running -> Text("در حال بررسی…", color = CinemaMuted, style = MaterialTheme.typography.labelSmall)
                                    ProviderStatus.Ok -> Text("${sources.size} لینک آماده", color = CinemaGreen, style = MaterialTheme.typography.labelSmall)
                                    ProviderStatus.Failed -> Text(
                                        report?.error ?: "ناموفق",
                                        color = CinemaRed,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            GlassChip(
                                if (status == ProviderStatus.Idle) "اجرا" else "دوباره",
                                false,
                                {
                                    if (status != ProviderStatus.Running) {
                                        scope.launch { ProviderRouter.resolveOne(name, tmdb, isTv, season, episode) }
                                    }
                                }
                            )
                        }

                        if (status == ProviderStatus.Ok && expanded == name) {
                            sources.forEach { resolved ->
                                GlassPanel(onClick = { onPick(resolved) }) {
                                    Text(
                                        "${resolved.quality} · ${resolved.type.uppercase()}",
                                        color = CinemaText,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        resolved.url.take(60),
                                        color = CinemaMuted,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
