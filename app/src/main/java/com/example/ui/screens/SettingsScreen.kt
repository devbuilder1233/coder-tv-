package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.UserPrefs
import com.example.data.model.EpgPresets
import com.example.data.model.SyncState
import com.example.data.model.SyncStats
import com.example.ui.components.formatRelativeSync
import com.example.ui.theme.BroadcastAmber
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElevatedSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LiveRed
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    stats: SyncStats,
    prefs: UserPrefs,
    syncState: SyncState,
    epgSyncState: SyncState,
    onSyncChannels: () -> Unit,
    onSyncEpg: (String?) -> Unit,
    onImportM3u: (String) -> Unit,
    onToggleHttpsOnly: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var epgUrlInput by remember(prefs.epgUrl) { mutableStateOf(prefs.epgUrl) }
    var m3uUrlInput by remember(prefs.customM3uUrl) { mutableStateOf(prefs.customM3uUrl) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("settings_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "header") {
                Column {
                    Text(
                        text = "Sync & Broadcast Sources",
                        style = MaterialTheme.typography.displayMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Real-time worldwide channel lineup from iptv-org and XMLTV electronic program guides.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            // Live Statistics Dashboard
            item(key = "stats_grid") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        label = "Channels",
                        value = stats.channelCount.toString(),
                        icon = Icons.Rounded.Tv,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Regions",
                        value = stats.countryCount.toString(),
                        icon = Icons.Rounded.Public,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "EPG Shows",
                        value = stats.epgProgramCount.toString(),
                        icon = Icons.Rounded.CalendarMonth,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Primary Channel Directory Sync Card
            item(key = "channel_sync_card") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CharcoalSurface,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Worldwide Channel Lineup",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Last updated: ${formatRelativeSync(stats.lastChannelSyncMs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                            Button(
                                onClick = onSyncChannels,
                                enabled = syncState !is SyncState.Syncing,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SignalCyan,
                                    contentColor = ObsidianBg
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("settings_sync_channels_button")
                            ) {
                                if (syncState is SyncState.Syncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = ObsidianBg,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Refresh", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        SyncStatusRow(syncState)
                    }
                }
            }

            // XMLTV EPG Feed Card
            item(key = "epg_sync_card") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CharcoalSurface,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Electronic Program Guide (XMLTV)",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "Pick a regional XMLTV schedule preset or paste any .xml / .xml.gz guide URL. Last updated: ${formatRelativeSync(stats.lastEpgSyncMs)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(EpgPresets.items, key = { it.id }) { preset ->
                                val selected = epgUrlInput == preset.url
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        epgUrlInput = preset.url
                                        onSyncEpg(preset.url)
                                    },
                                    label = { Text("${preset.regionTag} · ${preset.label}", style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SignalCyan,
                                        selectedLabelColor = ObsidianBg,
                                        containerColor = ElevatedSurface,
                                        labelColor = TextSecondary
                                    ),
                                    modifier = Modifier.height(48.dp)
                                )
                            }
                        }

                        OutlinedTextField(
                            value = epgUrlInput,
                            onValueChange = { epgUrlInput = it },
                            label = { Text("XMLTV Guide URL") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SignalCyan,
                                unfocusedBorderColor = HairlineBorder,
                                focusedContainerColor = MidnightSurface,
                                unfocusedContainerColor = MidnightSurface,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                focusedLabelColor = SignalCyan,
                                unfocusedLabelColor = TextMuted
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_epg_url_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                onClick = { onSyncEpg(epgUrlInput) },
                                enabled = epgSyncState !is SyncState.Syncing && epgUrlInput.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SignalCyan,
                                    contentColor = ObsidianBg
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("settings_sync_epg_button")
                            ) {
                                if (epgSyncState is SyncState.Syncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = ObsidianBg,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Update EPG", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        SyncStatusRow(epgSyncState)
                    }
                }
            }

            // Custom M3U Importer Card
            item(key = "custom_m3u_card") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CharcoalSurface,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AddLink, contentDescription = null, tint = BroadcastAmber)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Import Custom M3U Playlist",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                        }
                        Text(
                            text = "Add any public M3U or M3U8 live TV playlist URL to merge its channels into your guide.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        OutlinedTextField(
                            value = m3uUrlInput,
                            onValueChange = { m3uUrlInput = it },
                            placeholder = { Text("https://example.com/playlist.m3u", color = TextMuted) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SignalCyan,
                                unfocusedBorderColor = HairlineBorder,
                                focusedContainerColor = MidnightSurface,
                                unfocusedContainerColor = MidnightSurface,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_m3u_url_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            OutlinedButton(
                                onClick = { onImportM3u(m3uUrlInput) },
                                enabled = m3uUrlInput.isNotBlank() && syncState !is SyncState.Syncing,
                                border = BorderStroke(1.dp, SignalCyan),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("settings_import_m3u_button")
                            ) {
                                Text("Import Playlist", color = SignalCyan, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            // Security Preference Card
            item(key = "security_card") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CharcoalSurface,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = SignalEmerald)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "HTTPS Secure Streams Only",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Hide HTTP-only streams. Turn off to browse all worldwide channels (HTTPS streams are still preferred first).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        Switch(
                            checked = prefs.httpsOnly,
                            onCheckedChange = onToggleHttpsOnly,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianBg,
                                checkedTrackColor = SignalCyan
                            ),
                            modifier = Modifier.testTag("settings_https_switch")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = CharcoalSurface,
        border = BorderStroke(1.dp, HairlineBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SignalCyan,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SyncStatusRow(state: SyncState) {
    when (state) {
        is SyncState.Idle -> Unit
        is SyncState.Syncing -> {
            Text(
                text = state.message,
                style = MaterialTheme.typography.bodySmall,
                color = SignalCyan
            )
        }
        is SyncState.Success -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = SignalEmerald,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = SignalEmerald
                )
            }
        }
        is SyncState.Error -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = LiveRed,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = LiveRed
                )
            }
        }
    }
}
