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

import android.app.ActivityTaskManager
import android.content.Context
import android.content.Intent
import android.os.SystemProperties
import android.os.UserHandle
import android.util.Log
import co.aospa.xiaomiparts.utils.PartsPreferences

object VppUtils {
    private const val TAG = "VppUtils"

    const val PREF_S2H_ENABLE = "screen_enhance_engine_s2h_enable"
    const val PREF_MEMC_ENABLE = "screen_enhance_engine_memc_enable"
    const val PREF_VIDEO_APPS = "vpp_video_apps"

    const val PROP_VIDEO_VPP = "debug.media.video.vpp"
    const val PROP_VIDEO_FRC = "debug.media.video.frc"
    const val PROP_VPP_ENABLE = "debug.media.vpp.enable"

    private var lastS2h: Boolean? = null
    private var lastMemc: Boolean? = null

    fun isS2hEnabled(context: Context): Boolean =
        PartsPreferences.getDefaultSharedPreferences(context).getBoolean(PREF_S2H_ENABLE, false)

    fun setS2hEnabled(context: Context, enabled: Boolean) {
        PartsPreferences.getDefaultSharedPreferences(context)
            .edit()
            .putBoolean(PREF_S2H_ENABLE, enabled)
            .apply()
        updateState(context)
    }

    fun isMemcEnabled(context: Context): Boolean =
        PartsPreferences.getDefaultSharedPreferences(context).getBoolean(PREF_MEMC_ENABLE, false)

    fun setMemcEnabled(context: Context, enabled: Boolean) {
        PartsPreferences.getDefaultSharedPreferences(context)
            .edit()
            .putBoolean(PREF_MEMC_ENABLE, enabled)
            .apply()
        updateState(context)
    }

    fun getVideoApps(context: Context): Set<String> =
        PartsPreferences.getDefaultSharedPreferences(context)
            .getStringSet(PREF_VIDEO_APPS, emptySet())
            ?: emptySet()

    fun setVideoAppEnabled(context: Context, packageName: String, enabled: Boolean) {
        val updated = getVideoApps(context).toMutableSet()
        if (enabled) updated.add(packageName) else updated.remove(packageName)
        PartsPreferences.getDefaultSharedPreferences(context)
            .edit()
            .putStringSet(PREF_VIDEO_APPS, updated)
            .apply()
        updateState(context)
    }

    fun startService(context: Context) {
        try {
            context.startServiceAsUser(Intent(context, VppService::class.java), UserHandle.CURRENT)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start VppService", e)
        }
    }

    fun stopService(context: Context) {
        try {
            context.stopServiceAsUser(Intent(context, VppService::class.java), UserHandle.CURRENT)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to stop VppService", e)
        }
    }

    fun applyVppProps(enableS2h: Boolean, enableMemc: Boolean) {
        if (lastS2h == enableS2h && lastMemc == enableMemc) return
        try {
            SystemProperties.set(PROP_VIDEO_VPP, if (enableS2h) "true" else "false")
            SystemProperties.set(PROP_VIDEO_FRC, if (enableMemc) "true" else "false")
            SystemProperties.set(PROP_VPP_ENABLE, if (enableS2h || enableMemc) "true" else "false")
            lastS2h = enableS2h
            lastMemc = enableMemc
        } catch (e: Exception) {
            Log.e(TAG, "Failed to set VPP properties", e)
        }
    }

    fun handleForegroundAppChange(context: Context, packageName: String?) {
        if (packageName.isNullOrEmpty()) return
        val s2hEnabled = isS2hEnabled(context)
        val memcEnabled = isMemcEnabled(context)
        if (!s2hEnabled && !memcEnabled) {
            applyVppProps(false, false)
            return
        }
        val isVideoApp = getVideoApps(context).contains(packageName)
        applyVppProps(s2hEnabled && isVideoApp, memcEnabled && isVideoApp)
    }

    fun applyCurrentState(context: Context) {
        val s2hEnabled = isS2hEnabled(context)
        val memcEnabled = isMemcEnabled(context)
        if (!s2hEnabled && !memcEnabled) {
            applyVppProps(false, false)
            stopService(context)
            return
        }
        val fgPkg =
            try {
                ActivityTaskManager.getService()?.focusedRootTaskInfo?.topActivity?.packageName
            } catch (_: Exception) {
                null
            }
        if (fgPkg != null) {
            handleForegroundAppChange(context, fgPkg)
        } else {
            applyVppProps(false, false)
        }
    }

    fun updateState(context: Context) {
        val s2hEnabled = isS2hEnabled(context)
        val memcEnabled = isMemcEnabled(context)
        if (!s2hEnabled && !memcEnabled) {
            applyVppProps(false, false)
            stopService(context)
            return
        }
        startService(context)
        applyCurrentState(context)
    }
}
