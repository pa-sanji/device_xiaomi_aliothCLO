/*
 * Copyright (C) 2024-2026 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package co.aospa.xiaomiparts.vpp

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import co.aospa.xiaomiparts.R
import co.aospa.xiaomiparts.compose.*

class VppSettingsActivity : PartsActivity() {
    @Composable
    override fun Content() {
        var revision by remember { mutableIntStateOf(0) }
        OnResume { revision++ }

        val s2hEnabled = remember(revision) { VppUtils.isS2hEnabled(this@VppSettingsActivity) }
        val memcEnabled = remember(revision) { VppUtils.isMemcEnabled(this@VppSettingsActivity) }
        val selectedApps = remember(revision) { VppUtils.getVideoApps(this@VppSettingsActivity) }
        val anyEnabled = s2hEnabled || memcEnabled

        AppListPage(
            title = stringResource(R.string.vpp_title),
            back = { finish() },
            header = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    PreferenceRow(0, 2) {
                        ToggleCard(
                            title = stringResource(R.string.vpp_s2h_title),
                            summary = stringResource(R.string.vpp_s2h_summary),
                            checked = s2hEnabled,
                        ) {
                            VppUtils.setS2hEnabled(this@VppSettingsActivity, it)
                            revision++
                        }
                    }
                    PreferenceRow(1, 2) {
                        ToggleCard(
                            title = stringResource(R.string.vpp_memc_title),
                            summary = stringResource(R.string.vpp_memc_summary),
                            checked = memcEnabled,
                        ) {
                            VppUtils.setMemcEnabled(this@VppSettingsActivity, it)
                            revision++
                        }
                    }
                    SectionTitle(stringResource(R.string.vpp_video_apps_title))
                }
            },
        ) { app ->
            val checked = selectedApps.contains(app.packageName)
            val haptics = rememberPartsHaptics()
            Card(
                Modifier.fillMaxWidth(),
                shape = LocalPreferenceShape.current,
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceBright
                    ),
            ) {
                Row(
                    Modifier.fillMaxWidth()
                        .toggleable(
                            value = checked,
                            enabled = anyEnabled,
                            role = Role.Switch,
                            onValueChange = {
                                haptics.selection()
                                VppUtils.setVideoAppEnabled(
                                    this@VppSettingsActivity,
                                    app.packageName,
                                    it,
                                )
                                revision++
                            },
                        )
                        .heightIn(min = 72.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(app)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            app.label,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.alpha(if (anyEnabled) 1f else 0.5f),
                        )
                        Text(
                            app.packageName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.alpha(if (anyEnabled) 1f else 0.5f),
                        )
                    }
                    Switch(
                        checked = checked,
                        onCheckedChange = null,
                        enabled = anyEnabled,
                        thumbContent = {
                            Icon(
                                if (checked) PartsIcons.Check else PartsIcons.Close,
                                null,
                                Modifier.size(16.dp),
                            )
                        },
                    )
                }
            }
        }
    }
}
