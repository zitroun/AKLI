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
        val title = makeText(29f, 0xFF176B5B.toInt(), true).apply { text = "WiFi Plus" }
        val subtitle = makeText(17f, 0xFF52615C.toInt(), true).apply {
            text = "مشاركة اتصال Wi‑Fi مع جهاز آخر"
        }
        connection = makeText(17f, 0xFF202B28.toInt(), true)
        compatibility = makeText(16f, 0xFF176B5B.toInt(), true)
        explanation = makeText(14f, 0xFF52615C.toInt(), false)
        nextStep = makeText(15f, 0xFF176B5B.toInt(), false)

        content.addView(title, params())
        content.addView(subtitle, params())
        content.addView(connection, cardParams())
        content.addView(compatibility, cardParams())
        content.addView(explanation, cardParams())

        content.addView(heading("خطوات محاولة تفعيل المشاركة"), params())
        content.addView(info(
            "1. جرّب دعم الشركة المصنّعة",
            "افتح إعدادات نقطة الاتصال وابحث عن خيار مثل مشاركة Wi‑Fi أو Wi‑Fi sharing أو مشاركة اتصال WLAN. فعّله إن كان موجوداً، ثم اتصل بالشبكة اللاسلكية من الهاتف الآخر واختبر الإنترنت."
        ), params())
        val hotspot = button("فتح إعدادات نقطة الاتصال") {
            openSettings(Intent("android.settings.TETHER_SETTINGS"))
        }
        content.addView(hotspot, params())

        content.addView(info(
            "2. افحص تحديثات النظام",
            "قد تضيف الشركة المصنّعة دعماً لهذه الميزة في تحديث رسمي. افحص تحديث النظام من إعدادات الهاتف، وثبّت التحديثات الرسمية المناسبة لطرازك فقط."
        ), params())
        content.addView(button("فتح معلومات الهاتف والتحديثات") {
            openSettings(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS))
        }, params())

        content.addView(info(
            "3. نظام مخصص أو Kernel متوافق",
            "إذا لم يوفر النظام الميزة، فقد يوجد نظام مخصص أو Kernel لطراز هاتفك يتيحها. هذا خيار متقدم ومخصص لكل طراز، وقد يؤدي التفليش الخاطئ إلى تعطّل الهاتف أو فقدان البيانات. لا تتابع قبل التأكد من دعم الطراز ووجود نسخة احتياطية وطريقة استعادة موثوقة."
        ), params())

        content.addView(info(
            "4. صلاحيات Root",
            "قد تسمح صلاحيات Root لبعض الأجهزة بتجربة حلول على مستوى النظام، لكنها لا تضيف قدرة عتادية غير موجودة ولا تضمن نجاح تمرير الإنترنت. قد تؤثر في الأمان والتحديثات والضمان؛ لذلك لا ينفذ WiFi Plus عملية Root أو تغييرات خطرة تلقائياً."
        ), params())

        content.addView(info(
            "5. الحل البديل المضمون عملياً",
            "إذا كان الهاتف لا يدعم الاستقبال والإرسال بالتزامن، استخدم جهاز Wi‑Fi repeater أو راوتر يدعم وضع Repeater / WISP لالتقاط الشبكة وإعادة بثها."
        ), params())

        content.addView(heading("إعدادات الاتصال"), params())
        content.addView(button("فتح إعدادات Wi‑Fi") {
            openSettings(Intent(Settings.ACTION_WIFI_SETTINGS))
        }, params())
        content.addView(button("إعادة فحص توافق الهاتف") {
            inspectDevice()
        }, params())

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
        val simultaneous = if (api >= Build.VERSION_CODES.R) {
            try { wifi.isStaApConcurrencySupported } catch (_: Exception) { null }
        } else null

        compatibility.text = when (simultaneous) {
            true -> "دعم معلن من النظام: تزامن Wi‑Fi ونقطة الاتصال"
            false -> "النظام لا يعلن دعم تزامن Wi‑Fi ونقطة الاتصال"
            null -> "لا تتوفر واجهة فحص هذا الدعم في إصدار أندرويد الحالي"
        }
        explanation.text = buildString {
            append("إصدار أندرويد: ")
            append(api)
            append("\nWi‑Fi مفعّل: ")
            append(if (wifi.isWifiEnabled) "نعم" else "لا")
            append("\n\nتنبيه: نتيجة الفحص مؤشر تقني فقط، ولا تثبت أن الإنترنت سيُمرّر إلى الجهاز الآخر. يجب اختبار الاتصال فعلياً بعد تفعيل أي خيار من إعدادات الشركة المصنّعة.")
        }
        nextStep.text = when {
            simultaneous == true ->
                "الخطوة المقترحة: افتح إعدادات نقطة الاتصال وابحث عن مشاركة Wi‑Fi، ثم اختبر الإنترنت من جهاز آخر."
            simultaneous == false ->
                "الخطوة المقترحة: افحص خيار الشركة المصنّعة أولاً. إذا لم يوجد، راجع تحديثات النظام أو استخدم Repeater خارجي متوافق."
            else ->
                "الخطوة المقترحة: على Android 8.1 لا يستطيع التطبيق حسم دعم التزامن برمجياً. جرّب إعدادات الشركة المصنّعة واختبر النتيجة يدوياً."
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
            override fun onAvailable(network: Network) {
                runOnUiThread { refreshConnection() }
            }
            override fun onLost(network: Network) {
                runOnUiThread { refreshConnection() }
            }
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                runOnUiThread { refreshConnection() }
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
            startActivity(Intent(Settings.ACTION_SETTINGS))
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
