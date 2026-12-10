/*
 * Copyright (C) 2021 crDroid Android Project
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

package co.aospa.xiaomiparts

import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Icon
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.view.Display
import android.widget.Toast
import co.aospa.xiaomiparts.refreshrate.RefreshUtils
import java.util.Locale
import kotlin.math.roundToInt

class RefreshRateTileService : TileService() {

    private val availableRates = mutableListOf<Int>()
    private val iconCache = mutableMapOf<String, Icon>()
    private var activeRateMin = -1
    private var activeRateMax = -1
    private var observing = false

    private val settingsObserver =
        object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                syncFromSettings()
                updateTileView()
            }
        }

    override fun onCreate() {
        super.onCreate()
        loadRates()
        syncFromSettings()
    }

    private fun loadRates() {
        availableRates.clear()
        val display =
            getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
                ?: return
        val current = display.mode
        display.supportedModes
            .filter {
                it.physicalWidth == current.physicalWidth &&
                    it.physicalHeight == current.physicalHeight
            }
            .map { it.refreshRate.roundToInt() }
            .distinct()
            .sorted()
            .forEach { availableRates.add(it) }
    }

    private fun getSettingIndex(key: String, fallbackRate: Int, fallbackIndex: Int): Int {
        if (availableRates.isEmpty()) return -1
        val rate = Settings.System.getFloat(contentResolver, key, fallbackRate.toFloat())
        val idx = availableRates.indexOf(rate.roundToInt())
        return if (idx >= 0) idx else fallbackIndex
    }

    private fun syncFromSettings() {
        if (availableRates.isEmpty()) {
            activeRateMin = -1
            activeRateMax = -1
            return
        }
        val maxIdx = availableRates.size - 1
        activeRateMin = getSettingIndex(KEY_MIN_REFRESH_RATE, availableRates.first(), 0)
        activeRateMax = getSettingIndex(KEY_PEAK_REFRESH_RATE, availableRates[maxIdx], maxIdx)
        if (activeRateMin > activeRateMax) {
            activeRateMin = activeRateMax
        }
    }

    private fun cycleRefreshRate() {
        if (availableRates.isEmpty()) return
        val maxIdx = availableRates.size - 1
        if (activeRateMin < 0 || activeRateMax < 0 || activeRateMin > activeRateMax) {
            activeRateMin = maxIdx
            activeRateMax = maxIdx
        } else if (activeRateMax == maxIdx) {
            if (activeRateMin == activeRateMax) {
                activeRateMin = 0
            } else {
                activeRateMin++
            }
            activeRateMax = activeRateMin
        } else {
            activeRateMax++
        }

        val minRate = availableRates[activeRateMin].toFloat()
        val maxRate = availableRates[activeRateMax].toFloat()
        val okMin = Settings.System.putFloat(contentResolver, KEY_MIN_REFRESH_RATE, minRate)
        val okPeak = Settings.System.putFloat(contentResolver, KEY_PEAK_REFRESH_RATE, maxRate)
        val okPref =
            Settings.System.putFloat(
                contentResolver,
                KEY_PREFERRED_REFRESH_RATE,
                if (minRate == maxRate) maxRate else 0f,
            )
        if (okMin && okPeak && okPref) {
            RefreshUtils.updateUserBaseline(this, minRate, maxRate)
        } else {
            Toast.makeText(this, R.string.parts_apply_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun getOrCreateRateIcon(text: String): Icon {
        iconCache[text]?.let { return it }

        val size = ICON_SIZE_PX
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val strokeWidth = size * 0.075f
        val inset = strokeWidth / 2f + size * 0.04f
        val arcBounds = RectF(inset, inset, size - inset, size - inset)

        val ringPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth
                strokeCap = Paint.Cap.ROUND
            }
        canvas.drawArc(arcBounds, 90f, 270f, false, ringPaint)

        val textPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            }

        val textSize =
            when {
                text.length <= 2 -> size * 0.36f
                text.length == 3 -> size * 0.30f
                else -> size * 0.25f
            }
        textPaint.textSize = textSize

        val innerDiameter = size - 2f * (inset + strokeWidth / 2f)
        val maxTextWidth = innerDiameter * 0.84f
        val measuredWidth = textPaint.measureText(text)
        if (measuredWidth > maxTextWidth && measuredWidth > 0f) {
            textPaint.textSize = textSize * (maxTextWidth / measuredWidth)
        }

        val fm = textPaint.fontMetrics
        val centerX = size / 2f
        val baselineY = size / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(text, centerX, baselineY, textPaint)

        return Icon.createWithBitmap(bitmap).also { iconCache[text] = it }
    }

    private fun updateTileView() {
        val tile = qsTile ?: return
        if (availableRates.isEmpty() || activeRateMin < 0 || activeRateMax < 0) {
            tile.state = Tile.STATE_UNAVAILABLE
            tile.updateTile()
            return
        }
        val min = availableRates[activeRateMin]
        val max = availableRates[activeRateMax]

        val displayText =
            if (min == max) String.format(Locale.US, "%d Hz", min)
            else String.format(Locale.US, "%d Hz - %d Hz", min, max)
        val iconText = if (min == max) max.toString() else "Auto"

        tile.icon = getOrCreateRateIcon(iconText)
        tile.contentDescription = displayText
        tile.subtitle = displayText
        tile.state = Tile.STATE_ACTIVE
        tile.updateTile()
    }

    override fun onStartListening() {
        super.onStartListening()
        if (availableRates.isEmpty()) loadRates()
        if (!observing) {
            contentResolver.registerContentObserver(
                Settings.System.getUriFor(KEY_MIN_REFRESH_RATE),
                false,
                settingsObserver,
            )
            contentResolver.registerContentObserver(
                Settings.System.getUriFor(KEY_PEAK_REFRESH_RATE),
                false,
                settingsObserver,
            )
            observing = true
        }
        syncFromSettings()
        updateTileView()
    }

    override fun onStopListening() {
        super.onStopListening()
        if (observing) {
            contentResolver.unregisterContentObserver(settingsObserver)
            observing = false
        }
    }

    override fun onClick() {
        super.onClick()
        if (availableRates.isEmpty()) loadRates()
        cycleRefreshRate()
        syncFromSettings()
        updateTileView()
    }

    companion object {
        private const val KEY_MIN_REFRESH_RATE = Settings.System.MIN_REFRESH_RATE
        private const val KEY_PREFERRED_REFRESH_RATE = "preferred_refresh_rate"
        private const val KEY_PEAK_REFRESH_RATE = Settings.System.PEAK_REFRESH_RATE
        private const val ICON_SIZE_PX = 96
    }
}
