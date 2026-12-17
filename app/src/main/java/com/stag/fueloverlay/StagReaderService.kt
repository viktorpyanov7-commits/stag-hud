package com.stag.fueloverlay

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import java.util.Locale

class StagReaderService : AccessibilityService(), LocationListener {

    private var windowManager: WindowManager? = null
    private var tvPill: TextView? = null
    private var locationManager: LocationManager? = null
    private var currentSpeedKmh: Float = 0f

    @SuppressLint("MissingPermission")
    override fun onServiceConnected() {
        super.onServiceConnected()
        if (Settings.canDrawOverlays(this)) setupOverlay()
        try {
            locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
            locationManager?.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 1f, this)
        } catch (e: Exception) { e.printStackTrace() }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupOverlay() {
        if (tvPill != null) return
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val bg = GradientDrawable().apply {
            setColor(Color.parseColor("#E6111111"))
            cornerRadius = 50f
            setStroke(2, Color.parseColor("#FFA000"))
        }

        tvPill = TextView(this).apply {
            text = "⛽ --- л/100км (0.0 л/год)"
            setTextColor(Color.WHITE)
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            background = bg
            setPadding(36, 20, 36, 20)
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 100; y = 300 }

        var initX = 0; var initY = 0; var touchX = 0f; var touchY = 0f
        tvPill?.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { initX = params.x; initY = params.y; touchX = event.rawX; touchY = event.rawY; true }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initX + (event.rawX - touchX).toInt()
                    params.y = initY + (event.rawY - touchY).toInt()
                    windowManager?.updateViewLayout(tvPill, params)
                    true
                }
                else -> false
            }
        }
        windowManager?.addView(tvPill, params)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val root = rootInActiveWindow ?: return
        val texts = mutableListOf<String>()
        collectText(root, texts)

        var rpm = 0.0; var gasMs = 0.0; var petrolMs = 0.0
        for (i in texts.indices) {
            val t = texts[i].trim()
            if (t.contains("Обороты", true) && i + 1 < texts.size) rpm = parseNum(texts[i + 1])
            if (t.startsWith("Г1") && i + 1 < texts.size) gasMs = parseNum(texts[i + 1])
            if (t.startsWith("Б1") && i + 1 < texts.size) petrolMs = parseNum(texts[i + 1])
        }
        if (rpm > 0) updateDisplay(rpm, gasMs, petrolMs)
    }

    private fun collectText(node: AccessibilityNodeInfo?, list: MutableList<String>) {
        if (node == null) return
        node.text?.let { if (it.isNotBlank()) list.add(it.toString()) }
        for (i in 0 until node.childCount) collectText(node.getChild(i), list)
    }

    private fun parseNum(s: String): Double =
        s.replace(",", ".").replace(Regex("[^0-9.]"), "").toDoubleOrNull() ?: 0.0

    private fun updateDisplay(rpm: Double, gasMs: Double, petrolMs: Double) {
        val prefs = getSharedPreferences("stag_prefs", Context.MODE_PRIVATE)
        val gasFlow = prefs.getFloat("gas_flow", 245.0f).toDouble()
        val petrolFlow = prefs.getFloat("petrol_flow", 190.0f).toDouble()
        val corr = prefs.getFloat("correction", 1.0f).toDouble()

        val (ms, flow, icon) = when {
            gasMs > 0.1 -> Triple(gasMs, gasFlow, "🔵")
            petrolMs > 0.1 -> Triple(petrolMs, petrolFlow, "⛽")
            else -> Triple(0.0, 0.0, "⛽")
        }

        val lph = (rpm / 2.0) * (ms / 60000.0) * (flow / 1000.0) * 4.0 * 60.0 * corr
        val out = if (currentSpeedKmh > 5.0f) {
            String.format(Locale.US, "%s %.1f л/100км (%.1f л/год)", icon, (lph / currentSpeedKmh) * 100.0, lph)
        } else {
            String.format(Locale.US, "%s --- л/100км (%.1f л/год)", icon, lph)
        }
        tvPill?.post { tvPill?.text = out }
    }

    override fun onLocationChanged(loc: Location) { if (loc.hasSpeed()) currentSpeedKmh = loc.speed * 3.6f }
    @Deprecated("Deprecated") override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
    override fun onProviderEnabled(p: String) {}
    override fun onProviderDisabled(p: String) {}
    override fun onInterrupt() {}
    override fun onDestroy() {
        super.onDestroy()
        if (tvPill != null) { windowManager?.removeView(tvPill); tvPill = null }
        locationManager?.removeUpdates(this)
    }
}
