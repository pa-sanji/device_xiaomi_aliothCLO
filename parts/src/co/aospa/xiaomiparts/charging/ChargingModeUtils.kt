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

import android.content.Context
import android.util.Log
import co.aospa.xiaomiparts.utils.FileUtils
import co.aospa.xiaomiparts.utils.PartsPreferences

/**
 * Controls the PM8150B charging current through the qcom-battery restricted
 * charging interface.
 *
 * `restrict_cur` takes the fast charge current (FCC) in uA and only takes effect
 * while `restrict_chg` is 1. Enabling the restriction also votes the parallel
 * charger off, which makes the lower modes slower than normal negotiation.
 */
object ChargingModeUtils {
    private const val TAG = "ChargingModeUtils"

    const val KEY_ENABLED = "charging_limiter"
    const val KEY_PROFILE = "charging_limiter_profile"

    const val PROFILE_SLOW = "slow"
    const val PROFILE_MEDIUM = "medium"
    const val PROFILE_FAST = "fast"

    private const val NODE_CURRENT = "/sys/class/qcom-battery/restrict_cur"
    private const val NODE_ENABLE = "/sys/class/qcom-battery/restrict_chg"

    /* FCC caps in uA, calibrated on a 33 W charger. */
    private const val CURRENT_SLOW_UA = 2000000
    private const val CURRENT_MEDIUM_UA = 4500000

    fun isSupported(): Boolean =
        FileUtils.isFileReadable(NODE_CURRENT) && FileUtils.isFileWritable(NODE_ENABLE)

    fun isEnabled(context: Context): Boolean =
        PartsPreferences.getDefaultSharedPreferences(context).getBoolean(KEY_ENABLED, false)

    fun getProfile(context: Context): String {
        val profile =
            PartsPreferences.getDefaultSharedPreferences(context)
                .getString(KEY_PROFILE, PROFILE_MEDIUM)
                ?: PROFILE_MEDIUM
        return if (isValidProfile(profile)) profile else PROFILE_MEDIUM
    }

    fun setEnabled(context: Context, enabled: Boolean): Boolean {
        PartsPreferences.getDefaultSharedPreferences(context)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
        return apply(context)
    }

    fun setProfile(context: Context, profile: String): Boolean {
        if (!isValidProfile(profile)) return false
        PartsPreferences.getDefaultSharedPreferences(context)
            .edit()
            .putString(KEY_PROFILE, profile)
            .apply()
        return apply(context)
    }

    fun restore(context: Context): Boolean = apply(context)

    fun apply(context: Context): Boolean {
        if (!isSupported()) return false
        val enabled = isEnabled(context)
        val profile = getProfile(context)
        if (!enabled || profile == PROFILE_FAST) {
            return FileUtils.writeLine(NODE_ENABLE, "0")
        }
        val currentUa =
            when (profile) {
                PROFILE_SLOW -> CURRENT_SLOW_UA
                PROFILE_MEDIUM -> CURRENT_MEDIUM_UA
                else -> {
                    Log.w(TAG, "Unknown charging profile: $profile")
                    return false
                }
            }
        return FileUtils.writeLine(NODE_CURRENT, currentUa.toString()) &&
            FileUtils.writeLine(NODE_ENABLE, "1")
    }

    private fun isValidProfile(profile: String): Boolean =
        profile == PROFILE_SLOW || profile == PROFILE_MEDIUM || profile == PROFILE_FAST
}
