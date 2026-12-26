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
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var connection: TextView
    private lateinit var compatibility: TextView
    private lateinit var deviceInfo: TextView
    private lateinit var explanation: TextView
    private lateinit var nextStep: TextView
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
            setPadding(22, 28, 22, 28)
            setBackgroundColor(0xFFF3F7F6.toInt())
        }
        content.addView(makeText(29f, 0xFF176B5B.toInt(), true).apply {
            text = "WiFi Plus"
        }, params())
        content.addView(makeText(17f, 0xFF52615C.toInt(), true).apply {
            text = "استقبال Wi-Fi وإعادة بثه عبر Hotspot"
        }, params())

        connection = makeText(16f, 0xFF202B28.toInt(), false)
        compatibility = makeText(16f, 0xFF176B5B.toInt(), false)
        deviceInfo = makeText(14f, 0xFF52615C.toInt(), false)
        explanation = makeText(14f, 0xFF35423E.toInt(), false)
        nextStep = makeText(15f, 0xFF176B5B.toInt(), false)

        content.addView(connection, cardParams())
        content.addView(compatibility, cardParams())
        content.addView(deviceInfo, cardParams())
        content.addView(explanation, cardParams())

        content.addView(heading("تشغيل Wi-Fi وHotspot معاً"), params())
        content.addView(info(
            "الخطوة 1 — إعدادات الشركة المصنّعة",
            "افتح إعدادات نقطة الاتصال وابحث عن خيار مشاركة Wi-Fi أو Wi-Fi sharing أو مشاركة WLAN أو Wi-Fi repeater. أسماء الخيارات تختلف بين الشركات وإصدارات النظام."
        ), params())
        content.addView(button("فتح إعدادات نقطة الاتصال") {
            openSettings(Intent("android.settings.TETHER_SETTINGS"))
        }, params())

        content.addView(info(
            "الخطوة 2 — التفعيل والاختبار",
            "اتصل أولاً بشبكة Wi-Fi، ثم جرّب تشغيل نقطة الاتصال. إذا بقي اتصال Wi-Fi فعالاً، صِل جهازاً آخر بنقطة الاتصال وافتح موقعاً على الإنترنت. ظهور الشبكتين وحده لا يثبت نجاح تمرير الإنترنت."
        ), params())
        content.addView(button("فتح إعدادات Wi-Fi") {
            openSettings(Intent(Settings.ACTION_WIFI_SETTINGS))
        }, params())

        content.addView(info(
            "الخطوة 3 — إذا أوقف النظام إحدى الشبكتين",
            "قد تمنع الشركة المصنّعة هذا التزامن أو تمنع تمرير الإنترنت. افحص تحديثات النظام الرسمية. لا يستطيع تطبيق عادي تجاوز قيود النظام أو إضافة دعم غير موجود في العتاد."
        ), params())
        content.addView(button("فتح معلومات الهاتف") {
            openSettings(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))
        }, params())

        content.addView(info(
            "خيارات متقدمة",
            "قد يتوفر دعم عبر نظام أو Kernel مخصص لطراز محدد، أو عبر Root في بعض الأجهزة فقط. هذه الحلول غير مضمونة وقد تعرض البيانات أو أمان الهاتف للخطر؛ لن ينفذ التطبيق Root أو تفليشاً تلقائياً."
        ), params())
        content.addView(info(
            "بديل عند عدم التوافق",
            "استخدم راوتراً أو مقوّي إشارة يدعم وضع Repeater أو WISP؛ فهو يستطيع استقبال Wi-Fi وإعادة بث الإنترنت دون الاعتماد على قيود نقطة الاتصال في الهاتف."
        ), params())

        content.addView(heading("إعادة فحص الجهاز"), params())
        content.addView(button("إعادة الفحص الآن") { inspectDevice() }, params())
        content.addView(nextStep, cardParams())

        setContentView(ScrollView(this).apply {
            isFillViewport = true
            addView(content)
        })
    }

    private fun makeText(size: Float, color: Int, centered: Boolean) = TextView(this).apply {
        textSize = size
        gravity = if (centered) Gravity.CENTER else Gravity.START
        textDirection = View.TEXT_DIRECTION_RTL
        setTextColor(color)
        setPadding(14, 14, 14, 14)
    }

    private fun heading(value: String) = makeText(19f, 0xFF176B5B.toInt(), false).apply {
        text = value
        setPadding(4, 22, 4, 10)
    }

    private fun info(title: String, body: String) = makeText(14f, 0xFF35423E.toInt(), false).apply {
        text = "$title\n$body"
        setBackgroundColor(0xFFFFFFFF.toInt())
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        setOnClickListener { action() }
    }

    private fun params() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { bottomMargin = 9 }

    private fun cardParams() = params().apply { topMargin = 4; bottomMargin = 12 }

    private fun inspectDevice() {
        val wifi = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
        val api = Build.VERSION.SDK_INT
        val staApConcurrency = if (api >= Build.VERSION_CODES.R) {
            try { wifi.isStaApConcurrencySupported } catch (_: Exception) { null }
        } else null

        val networks = try { connectivityManager.allNetworks.toList() } catch (_: Exception) { emptyList() }
        var wifiConnected = false
        var cellularConnected = false
        var validatedWifi = false
        var validatedCellular = false

        for (network in networks) {
            val caps = try { connectivityManager.getNetworkCapabilities(network) } catch (_: Exception) { null }
            if (caps != null) {
                val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    wifiConnected = true
                    validatedWifi = validatedWifi || validated
                }
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                    cellularConnected = true
                    validatedCellular = validatedCellular || validated
                }
            }
        }

        compatibility.text = when (staApConcurrency) {
            true -> "مؤشر العتاد/النظام: يعلن دعم تزامن Wi-Fi وHotspot."
            false -> "مؤشر العتاد/النظام: لا يعلن دعم تزامن Wi-Fi وHotspot."
            null -> "مؤشر التزامن: لا توجد واجهة عامة موثوقة لفحصه على هذا الإصدار."
        }

        deviceInfo.text = "الجهاز: ${Build.MANUFACTURER} ${Build.MODEL}\nإصدار Android: ${Build.VERSION.RELEASE} (API $api)\nWi-Fi مفعّل: ${if (wifi.isWifiEnabled) "نعم" else "لا"}"

        connection.text = "الشبكات المكتشفة الآن:\nWi-Fi متصل: ${if (wifiConnected) "نعم" else "لا"} — إنترنت متحقق: ${if (validatedWifi) "نعم" else "لا"}\nبيانات الهاتف متصلة: ${if (cellularConnected) "نعم" else "لا"} — إنترنت متحقق: ${if (validatedCellular) "نعم" else "لا"}"

        explanation.text = "مهم: هذا فحص للشبكات المتاحة ومؤشر التزامن الذي يعلنه النظام. لا يستطيع تطبيق عادي على كل إصدارات Android تشغيل Tethering برمجياً؛ فواجهات التحكم بتمرير الإنترنت محمية بصلاحيات النظام. كما أن دعم STA/AP لا يضمن أن الشركة تسمح بتمرير الإنترنت من Wi-Fi إلى Hotspot."

        nextStep.text = when {
            staApConcurrency == true ->
                "الخطوة التالية: جرّب إعداد الشركة المصنّعة، ثم اختبر الإنترنت من جهاز متصل بالـHotspot."
            staApConcurrency == false ->
                "الخطوة التالية: ابحث عن وضع Wi-Fi sharing الخاص بالشركة. إذا لم يوجد، فغالباً يلزم حل مخصص للطراز أو Repeater خارجي."
            else ->
                "الخطوة التالية: جرّب خيار مشاركة Wi-Fi في إعدادات الشركة ثم اختبر الاتصال من جهاز آخر. هذا الإصدار لا يستطيع حسم التوافق آلياً."
        }
    }

    private fun observeNetworks() {
        callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                runOnUiThread { inspectDevice() }
            }
            override fun onLost(network: Network) {
                runOnUiThread { inspectDevice() }
            }
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                runOnUiThread { inspectDevice() }
            }
        }
        try {
            connectivityManager.registerNetworkCallback(NetworkRequest.Builder().build(), callback!!)
        } catch (_: Exception) {
            callback = null
        }
    }

    private fun openSettings(intent: Intent) {
        try {
            if (intent.resolveActivity(packageManager) != null) startActivity(intent)
            else startActivity(Intent(Settings.ACTION_SETTINGS))
        } catch (_: Exception) {
            try { startActivity(Intent(Settings.ACTION_SETTINGS)) } catch (_: Exception) { }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::connection.isInitialized) inspectDevice()
    }

    override fun onDestroy() {
        callback?.let {
            try { connectivityManager.unregisterNetworkCallback(it) } catch (_: Exception) { }
        }
        super.onDestroy()
    }
}
