/*
 * Copyright (C) 2026 The LineageOS Project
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

package co.aospa.xiaomiparts.charging

import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import co.aospa.xiaomiparts.R
import co.aospa.xiaomiparts.compose.*

class ChargingModeActivity : PartsActivity() {
    @Composable
    override fun Content() {
        var revision by remember { mutableIntStateOf(0) }
        OnResume { revision++ }

        val supported = remember(revision) { ChargingModeUtils.isSupported() }
        val enabled =
            remember(revision) { ChargingModeUtils.isEnabled(this@ChargingModeActivity) }
        val profile =
            remember(revision) { ChargingModeUtils.getProfile(this@ChargingModeActivity) }

        val choices =
            listOf(
                ChargingModeUtils.PROFILE_SLOW to stringResource(R.string.charging_profile_slow),
                ChargingModeUtils.PROFILE_MEDIUM to
                    stringResource(R.string.charging_profile_medium),
                ChargingModeUtils.PROFILE_FAST to stringResource(R.string.charging_profile_fast),
            )
        val descriptions =
            mapOf(
                ChargingModeUtils.PROFILE_SLOW to
                    stringResource(R.string.charging_profile_slow_summary),
                ChargingModeUtils.PROFILE_MEDIUM to
                    stringResource(R.string.charging_profile_medium_summary),
                ChargingModeUtils.PROFILE_FAST to
                    stringResource(R.string.charging_profile_fast_summary),
            )

        fun applyResult(ok: Boolean) {
            if (!ok) Toast.makeText(this, R.string.parts_apply_failed, Toast.LENGTH_SHORT).show()
            revision++
        }

        PartsPage(stringResource(R.string.charging_mode_title), { finish() }) {
            PreferenceRow(0, 2) {
                ToggleCard(
                    title = stringResource(R.string.charging_limiter_title),
                    summary =
                        stringResource(
                            if (supported) R.string.charging_limiter_summary
                            else R.string.charging_mode_not_supported
                        ),
                    checked = supported && enabled,
                    enabled = supported,
                    main = true,
                ) {
                    applyResult(ChargingModeUtils.setEnabled(this@ChargingModeActivity, it))
                }
            }
            PreferenceRow(1, 2) {
                ChoiceCard(
                    title = stringResource(R.string.charging_profile_title),
                    value = profile,
                    choices = choices,
                    enabled = supported && enabled,
                    descriptions = descriptions,
                ) {
                    applyResult(ChargingModeUtils.setProfile(this@ChargingModeActivity, it))
                }
            }
        }
    }
}
