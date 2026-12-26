package com.wifiplus.app

import android.app.Activity
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var connection: TextView
    private lateinit var compatibility: TextView
    private lateinit var explanation: TextView
    private lateinit var connectivityManager: ConnectivityManager
    private var callback: ConnectivityManager.NetworkCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        connectivityManager = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        render()
        inspectDevice()
        observeNetworks()
    }

    private fun render() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(24, 32, 24, 32)
            setBackgroundColor(0xFFF3F7F6.toInt())
        }
        val title = TextView(this).apply {
            text = "WiFi Plus"
            textSize = 30f
            gravity = Gravity.CENTER
            setTextColor(0xFF176B5B.toInt())
        }
        val subtitle = TextView(this).apply {
            text = "مشاركة اتصال Wi‑Fi"
            textSize = 17f
            gravity = Gravity.CENTER
            setTextColor(0xFF52615C.toInt())
        }
        connection = makeText(19f, 0xFF202B28.toInt())
        compatibility = makeText(16f, 0xFF176B5B.toInt())
        explanation = makeText(14f, 0xFF52615C.toInt())
        val inspect = Button(this).apply {
            text = "إعادة فحص توافق الهاتف"
            setOnClickListener { inspectDevice() }
        }
        val hotspot = Button(this).apply {
            text = "فتح إعدادات نقطة الاتصال"
            setOnClickListener { openSettings(Intent("android.settings.TETHER_SETTINGS")) }
        }
        val wifi = Button(this).apply {
            text = "فتح إعدادات Wi‑Fi"
            setOnClickListener { openSettings(Intent(Settings.ACTION_WIFI_SETTINGS)) }
        }
        content.addView(title, params())
        content.addView(subtitle, params())
        content.addView(connection, params())
        content.addView(compatibility, params())
        content.addView(explanation, params())
        content.addView(inspect, params())
        content.addView(hotspot, params())
        content.addView(wifi, params())
        setContentView(ScrollView(this).apply { addView(content) })
    }

    private fun makeText(size: Float, color: Int) = TextView(this).apply {
        textSize = size
        gravity = Gravity.CENTER
        setTextColor(color)
        setPadding(0, 18, 0, 18)
    }

    private fun params() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = 10 }

    private fun inspectDevice() {
        val wifi = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
        val api = Build.VERSION.SDK_INT
        val simultaneous = if (api >= Build.VERSION_CODES.R) {
            try { wifi.isStaApConcurrencySupported } catch (_: Exception) { null }
        } else null

        compatibility.text = when (simultaneous) {
            true -> "دعم تقني معلن: استقبال Wi‑Fi ونقطة اتصال بالتزامن"
            false -> "لم يعلن النظام دعم استقبال Wi‑Fi ونقطة اتصال بالتزامن"
            null -> "تعذر حسم دعم التزامن من واجهة أندرويد على هذا الإصدار"
        }
        explanation.text = buildString {
            append("إصدار أندرويد: ")
            append(api)
            append("\n")
            append("Wi‑Fi مفعّل: ")
            append(if (wifi.isWifiEnabled) "نعم" else "لا")
            append("\n\nهذا الفحص لا يثبت أن الإنترنت سيمر عبر نقطة الاتصال. ")
            append("قد تتطلب المشاركة دعماً من الشركة المصنّعة أو النظام، ")
            append("ولا يمكن للتطبيق العادي تجاوز قيود النظام أو تشغيل Tethering بصلاحيات غير ممنوحة.")
        }
        refreshConnection()
    }

    private fun refreshConnection() {
        val network = connectivityManager.activeNetwork
        val caps = network?.let { connectivityManager.getNetworkCapabilities(it) }
        val transport = when {
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "Wi‑Fi"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "بيانات الهاتف"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "Ethernet"
            else -> "لا يوجد اتصال معروف"
        }
        val validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        connection.text = "الاتصال الحالي: $transport\nالإنترنت متحقق منه: ${if (validated) "نعم" else "لا / غير معروف"}"
    }

    private fun observeNetworks() {
        callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { runOnUiThread { refreshConnection() } }
            override fun onLost(network: Network) { runOnUiThread { refreshConnection() } }
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                runOnUiThread { refreshConnection() }
            }
        }
        try {
            connectivityManager.registerNetworkCallback(NetworkRequest.Builder().build(), callback!!)
        } catch (_: Exception) { callback = null }
    }

    private fun openSettings(intent: Intent) {
        try {
            if (intent.resolveActivity(packageManager) != null) startActivity(intent)
            else startActivity(Intent(Settings.ACTION_SETTINGS))
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    override fun onResume() {
        super.onResume()
        if (::connection.isInitialized) {
            inspectDevice()
        }
    }

    override fun onDestroy() {
        callback?.let {
            try { connectivityManager.unregisterNetworkCallback(it) } catch (_: Exception) { }
        }
        super.onDestroy()
    }
}
