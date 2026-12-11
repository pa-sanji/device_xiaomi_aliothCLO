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
import android.app.IActivityTaskManager
import android.app.Service
import android.app.TaskStackListener
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.IBinder
import android.util.Log

class VppService : Service() {

    private var activityTaskManager: IActivityTaskManager? = null
    private var previousApp = ""

    private val intentReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        VppUtils.applyVppProps(false, false)
                        previousApp = ""
                    }
                    Intent.ACTION_SCREEN_ON -> VppUtils.applyCurrentState(context)
                }
            }
        }

    private val taskListener =
        object : TaskStackListener() {
            override fun onTaskStackChanged() {
                try {
                    val pkg =
                        activityTaskManager?.focusedRootTaskInfo?.topActivity?.packageName
                            ?: return
                    if (pkg == previousApp) return
                    previousApp = pkg
                    VppUtils.handleForegroundAppChange(this@VppService, pkg)
                } catch (_: Exception) {
                }
            }
        }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        try {
            activityTaskManager =
                ActivityTaskManager.getService()?.also { it.registerTaskStackListener(taskListener) }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register TaskStackListener", e)
        }
        val filter =
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            }
        registerReceiver(intentReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        VppUtils.applyCurrentState(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        VppUtils.applyCurrentState(this)
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            activityTaskManager?.unregisterTaskStackListener(taskListener)
        } catch (_: Exception) {
        }
        try {
            unregisterReceiver(intentReceiver)
        } catch (_: Exception) {
        }
        VppUtils.applyVppProps(false, false)
    }

    companion object {
        private const val TAG = "VppService"
    }
}
