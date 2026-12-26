package com.wifiplus.app

import android.app.Activity
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var details: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        refreshStatus()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 36, 28, 36)
            setBackgroundColor(0xFFF3F7F6.toInt())
        }
        val title = TextView(this).apply {
            text = "WiFi Plus"
            textSize = 30f
            setTextColor(0xFF176B5B.toInt())
            gravity = Gravity.CENTER
        }
        status = TextView(this).apply {
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(0xFF202B28.toInt())
            setPadding(0, 28, 0, 12)
        }
        details = TextView(this).apply {
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(0xFF52615C.toInt())
            setPadding(0, 8, 0, 28)
        }
        val refresh = Button(this).apply {
            text = "فحص الاتصال"
            setOnClickListener { refreshStatus() }
        }
        val hotspot = Button(this).apply {
            text = "فتح إعدادات نقطة الاتصال"
            setOnClickListener { openHotspotSettings() }
        }
        val wifi = Button(this).apply {
            text = "إعدادات Wi‑Fi"
            setOnClickListener { startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
        }
        root.addView(title, match())
        root.addView(status, match())
        root.addView(details, match())
        root.addView(refresh, match())
        root.addView(hotspot, match())
        root.addView(wifi, match())
        setContentView(root)
    }

    private fun match() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = 12 }

    private fun refreshStatus() {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork
        val caps = network?.let { cm.getNetworkCapabilities(it) }
        val onWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val onCell = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val wifiManager = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
        val wifiEnabled = wifiManager.isWifiEnabled
        status.text = when {
            onWifi -> "متصل بالإنترنت عبر Wi‑Fi"
            onCell -> "الاتصال الحالي عبر بيانات الهاتف"
            else -> "لا يوجد اتصال إنترنت نشط"
        }
        details.text = buildString {
            append("Wi‑Fi: ")
            append(if (wifiEnabled) "مفعّل" else "متوقف")
            append("\n\nملاحظة: مشاركة اتصال Wi‑Fi تعتمد على دعم الهاتف والنظام. ")
            append("التطبيق لا يستطيع تجاوز قيود أندرويد أو تفعيل إعادة البث قسراً.")
        }
    }

    private fun openHotspotSettings() {
        val candidates = listOf(
            Intent("android.settings.TETHER_SETTINGS"),
            Intent(Settings.ACTION_WIRELESS_SETTINGS)
        )
        val intent = candidates.firstOrNull { it.resolveActivity(packageManager) != null }
            ?: Intent(Settings.ACTION_SETTINGS)
        startActivity(intent)
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) refreshStatus()
    }
}
