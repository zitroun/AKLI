package com.wifiplus.app

import android.app.Activity
import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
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
import java.io.BufferedReader
import java.io.InputStreamReader

class MainActivity : Activity() {
    private lateinit var connection: TextView
    private lateinit var compatibility: TextView
    private lateinit var deviceInfo: TextView
    private lateinit var explanation: TextView
    private lateinit var nextStep: TextView
    private lateinit var rootReport: TextView
    private lateinit var rootButton: Button
    private lateinit var capabilityButton: Button
    private lateinit var capabilityReport: TextView
    private lateinit var capabilityCopyButton: Button
    private lateinit var wifiOnlyButton: Button
    private lateinit var hotspotOnlyButton: Button
    private var wifiOnlySnapshot: String? = null
    private var hotspotOnlySnapshot: String? = null
    private lateinit var connectivityManager: ConnectivityManager
    private var callback: ConnectivityManager.NetworkCallback? = null
    @Volatile private var rootScanRunning = false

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
        rootReport = makeText(13f, 0xFF26332F.toInt(), false)
        capabilityReport = makeText(13f, 0xFF26332F.toInt(), false)
        capabilityButton = button("فحص قدرات شريحة Wi-Fi والتعريف") { runUnprivilegedCapabilityProbe() }
        capabilityCopyButton = button("نسخ تقرير فحص الشريحة والتعريف") { copyCapabilityReport() }
        wifiOnlyButton = button("1) تسجيل حالة Wi-Fi فقط") { captureNetworkMode(true) }
        hotspotOnlyButton = button("2) تسجيل حالة Hotspot فقط") { captureNetworkMode(false) }
        rootButton = button("مقارنة الحالتين") { compareNetworkModes() }

        content.addView(connection, cardParams())
        content.addView(compatibility, cardParams())
        content.addView(deviceInfo, cardParams())
        content.addView(explanation, cardParams())

        content.addView(heading("الوضع العادي — دون Root"), params())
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

        content.addView(heading("فحص قدرات الشريحة والتعريف"), params())
        content.addView(info(
            "فحص قراءة فقط",
            "يفحص خصائص الجهاز وواجهات الشبكة وملفات تعريف Wi-Fi المتاحة للتطبيق، ويحاول قراءة قائمة قدرات iw إن كانت الأداة موجودة. لا يشغّل Hotspot ولا يقطع اتصالك ولا يغيّر إعدادات النظام."
        ), params())
        content.addView(capabilityButton, params())
        content.addView(capabilityCopyButton, params())
        content.addView(capabilityReport, cardParams())

        content.addView(heading("الوضع المتقدم — صلاحيات Root اختيارية"), params())
        content.addView(info(
            "طريقة الفحص الصحيحة",
            "بما أن هاتفك يطفئ أحد الوضعين تلقائياً، سنفحصهما بالتتابع لا معاً: اتصل بشبكة Wi-Fi فقط ثم اضغط (1). بعد حفظ التقرير، أطفئ Wi-Fi وشغّل Hotspot فقط ثم اضغط (2). بعدها اضغط مقارنة الحالتين. الفحص للقراءة فقط."
        ), params())
        content.addView(wifiOnlyButton, params())
        content.addView(hotspotOnlyButton, params())
        content.addView(rootButton, params())
        content.addView(rootReport, cardParams())
        content.addView(button("نسخ التقرير") { copyReportToClipboard() }, params())
        content.addView(info(
            "لماذا لا يبدأ التمرير تلقائياً؟",
            "يجب أولاً التأكد من بقاء اتصال Wi-Fi قائماً أثناء تشغيل Hotspot وتحديد واجهة المصدر وواجهة نقطة الاتصال الفعلية. أسماء الواجهات تختلف بين الأجهزة. بعد الفحص يمكن بناء إعداد خاص بالجهاز مع زر تشغيل وإيقاف واستعادة القواعد السابقة؛ لا يمكن ضمان عمله إذا كان التعريف يمنع STA/AP."
        ), params())

        content.addView(heading("إعادة فحص الجهاز"), params())
        content.addView(button("إعادة الفحص الآن") { inspectDevice() }, params())
        content.addView(info(
            "بديل عند عدم التوافق",
            "استخدم راوتراً أو مقوّي إشارة يدعم وضع Repeater أو WISP؛ فهو يستطيع استقبال Wi-Fi وإعادة بث الإنترنت دون الاعتماد على قيود نقطة الاتصال في الهاتف."
        ), params())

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

        explanation.text = "مهم: هذا فحص للشبكات ومؤشر التزامن. لا يستطيع تطبيق عادي التحكم الكامل في Tethering على كل إصدارات Android؛ بعض واجهات التحكم محمية بصلاحيات النظام. ودعم STA/AP لا يضمن تمرير الإنترنت من Wi-Fi إلى Hotspot."

        nextStep.text = when {
            staApConcurrency == true ->
                "الخطوة التالية: جرّب إعداد الشركة المصنّعة، ثم اختبر الإنترنت من جهاز متصل بالـHotspot."
            staApConcurrency == false ->
                "الخطوة التالية: افحص خيار مشاركة Wi-Fi الخاص بالشركة. Root لا يستطيع تعويض غياب دعم الراديو أو التعريف."
            else ->
                "الخطوة التالية: جرّب مشاركة Wi-Fi في إعدادات الشركة ثم اختبر الاتصال من جهاز آخر."
        }
    }

    /**
     * Read-only, non-root probe for vendor Wi-Fi properties and driver-advertised
     * interface combinations. This does not enable AP mode or alter networking.
     */
    private fun runUnprivilegedCapabilityProbe() {
        if (rootScanRunning) return
        rootScanRunning = true
        capabilityButton.isEnabled = false
        capabilityReport.text = "جارٍ فحص خصائص الجهاز والتعريف دون Root…"
        Thread {
            val script = """
                echo '=== DEVICE PROPERTIES ==='
                echo "manufacturer=$(getprop ro.product.manufacturer)"
                echo "model=$(getprop ro.product.model)"
                echo "device=$(getprop ro.product.device)"
                echo "hardware=$(getprop ro.hardware)"
                echo "board=$(getprop ro.product.board)"
                echo "wifi_interface=$(getprop wifi.interface)"
                echo "wifi_concurrent_interface=$(getprop wifi.concurrent.interface)"
                getprop 2>/dev/null | grep -i -E 'wifi|wlan|wireless|bluetooth' | head -n 100
                echo '=== NETWORK INTERFACES ==='
                ls -la /sys/class/net 2>&1
                echo '=== WIRELESS PROC ==='
                cat /proc/net/wireless 2>&1
                echo '=== DRIVER CAPABILITIES (IW) ==='
                if command -v iw >/dev/null 2>&1; then
                    iw list 2>&1 | grep -i -A 18 -B 3 -E 'valid interface combinations|#{ *managed|#{ *AP|software interface modes|Supported interface modes'
                elif [ -x /system/bin/iw ]; then
                    /system/bin/iw list 2>&1 | grep -i -A 18 -B 3 -E 'valid interface combinations|#{ *managed|#{ *AP|software interface modes|Supported interface modes'
                else
                    echo 'iw utility is not installed or not executable'
                fi
                echo '=== WIFI SYSFS HINTS ==='
                for f in /sys/class/net/*/phy80211/name /sys/class/net/*/device/uevent /sys/class/net/*/uevent; do
                    if [ -r "${'
                done
            """.trimIndent()
            val result = runShellReadOnly(script)
            runOnUiThread {
                capabilityReport.text = result
                capabilityButton.isEnabled = true
                rootScanRunning = false
            }
        }.start()
    }

    private fun runShellReadOnly(script: String): String {
        return try {
            val process = ProcessBuilder("sh", "-c", script).redirectErrorStream(true).start()
            val output = StringBuilder()
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val started = System.currentTimeMillis()
            while (true) {
                while (reader.ready()) {
                    val line = reader.readLine() ?: break
                    if (output.length < 18000) output.append(line).append('\n')
                }
                try {
                    val exit = process.exitValue()
                    if (exit != 0 && output.isEmpty()) output.append("انتهى الفحص برمز: ").append(exit)
                    break
                } catch (_: IllegalThreadStateException) {
                    if (System.currentTimeMillis() - started > 12000L) {
                        process.destroy()
                        output.append("\nانتهت مهلة الفحص.")
                        break
                    }
                    Thread.sleep(80)
                }
            }
            val text = output.toString().trim()
            if (text.isEmpty()) "لم يُرجع النظام معلومات قابلة للقراءة."
            else "$text\n\nملاحظة: غياب iw أو منع قراءة ملفات التعريف لا يثبت عدم دعم STA+AP؛ قد تكون معلومات التعريف محجوبة من الشركة المصنّعة."
        } catch (e: Exception) {
            "تعذر إجراء الفحص دون Root: ${e.javaClass.simpleName}: ${e.message ?: "خطأ غير معروف"}"
        }
    }

    private fun copyCapabilityReport() {
        val report = capabilityReport.text?.toString()?.trim().orEmpty()
        if (report.isEmpty() || report.startsWith("جارٍ فحص")) {
            android.widget.Toast.makeText(this, "شغّل الفحص أولاً ثم انسخ التقرير.", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("WiFi Plus capability report", report))
        android.widget.Toast.makeText(this, "تم نسخ تقرير قدرات Wi-Fi. الصقه هنا في المحادثة.", android.widget.Toast.LENGTH_LONG).show()
    }

    /** Capture mutually exclusive Wi-Fi and hotspot modes separately. */
    private fun captureNetworkMode(wifiMode: Boolean) {
        if (rootScanRunning) return
        rootScanRunning = true
        wifiOnlyButton.isEnabled = false
        hotspotOnlyButton.isEnabled = false
        rootButton.isEnabled = false
        val label = if (wifiMode) "Wi-Fi فقط" else "Hotspot فقط"
        rootReport.text = "جارٍ تسجيل حالة $label بصلاحيات Root الاختيارية…"
        Thread {
            val script = """
                echo '=== MODE: $label ==='
                id
                getprop ro.product.manufacturer
                getprop ro.product.model
                getprop ro.build.version.release
                echo '=== WIFI SERVICE ==='
                dumpsys wifi 2>&1 | grep -i -E 'wifi is|mWifiInfo|connected|interface|softap|ap state|ssid' | head -n 90
                echo '=== TETHERING SERVICE ==='
                dumpsys connectivity 2>&1 | grep -i -E 'tether|upstream|downstream|wlan|softap|interface|rndis' | head -n 110
                echo '=== LINKS ==='
                ip -o link show 2>&1
                echo '=== ADDRESSES ==='
                ip -o addr show 2>&1
                echo '=== ROUTES ==='
                ip route show table all 2>&1
                echo '=== RULES ==='
                ip rule show 2>&1
                echo '=== IPV4 FORWARD ==='
                cat /proc/sys/net/ipv4/ip_forward 2>&1
                echo '=== IPTABLES NAT ==='
                iptables -t nat -S 2>&1
            """.trimIndent()
            val androidReport = captureAndroidSnapshot(label)
            val rootReportText = runRootReadOnly(script)
            val result = "=== فحص Android دون Root ===\n$androidReport\n\n=== فحص Root الاختياري ===\n$rootReportText"
            runOnUiThread {
                if (wifiMode) wifiOnlySnapshot = result else hotspotOnlySnapshot = result
                rootReport.text = "$label — تم حفظ التقرير.\n\n$result"
                wifiOnlyButton.isEnabled = true
                hotspotOnlyButton.isEnabled = true
                rootButton.isEnabled = true
                rootScanRunning = false
            }
        }.start()
    }

    /** Collect diagnostics available to an ordinary app; no shell or root required. */
    private fun captureAndroidSnapshot(mode: String): String {
        val wifi = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
        val out = StringBuilder()
        out.append("الوضع المسجل: ").append(mode).append('\n')
        out.append("Wi-Fi radio enabled: ").append(wifi.isWifiEnabled).append('\n')
        out.append("Android: ").append(Build.VERSION.RELEASE).append(" / API ").append(Build.VERSION.SDK_INT).append('\n')
        val active = try { connectivityManager.activeNetwork } catch (_: Exception) { null }
        out.append("Active network: ").append(active?.toString() ?: "غير متاح").append('\n')
        val networks = try { connectivityManager.allNetworks } catch (_: Exception) { emptyArray<Network>() }
        out.append("عدد الشبكات المرئية للتطبيق: ").append(networks.size).append('\n')
        for ((index, network) in networks.withIndex()) {
            out.append("\n[Network ").append(index + 1).append("] ").append(network).append('\n')
            val caps = try { connectivityManager.getNetworkCapabilities(network) } catch (_: Exception) { null }
            if (caps == null) {
                out.append("Capabilities: غير متاحة\n")
            } else {
                out.append("Wi-Fi transport: ").append(caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)).append('\n')
                out.append("Cellular transport: ").append(caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)).append('\n')
                out.append("Internet capability: ").append(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)).append('\n')
                out.append("Validated internet: ").append(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)).append('\n')
            }
            val links = try { connectivityManager.getLinkProperties(network) } catch (_: Exception) { null }
            if (links != null) {
                out.append("Interface: ").append(links.interfaceName ?: "غير معلومة").append('\n')
                out.append("Addresses: ").append(links.linkAddresses.joinToString { it.address.hostAddress ?: "?" }).append('\n')
                out.append("Routes: ").append(links.routes.joinToString()).append('\n')
                out.append("DNS: ").append(links.dnsServers.joinToString { it.hostAddress ?: "?" }).append('\n')
            } else {
                out.append("Link properties: غير متاحة\n")
            }
        }
        out.append("\nتنبيه: Android 8.1 لا يتيح للتطبيق العادي قراءة حالة SoftAP ومسارات التمرير كاملة عبر واجهة عامة. لذلك لا يُعد غياب شبكة Wi-Fi من هذه القائمة دليلاً قاطعاً على عجز العتاد عن STA/AP.")
        return out.toString()
    }

    private fun copyReportToClipboard() {
        val reportText = rootReport.text?.toString()?.trim().orEmpty()
        if (reportText.isEmpty()) {
            android.widget.Toast.makeText(this, "لا يوجد تقرير لنسخه. سجّل الحالتين أولاً.", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("WiFi Plus network report", reportText))
        android.widget.Toast.makeText(this, "تم نسخ التقرير. يمكنك لصقه هنا في المحادثة.", android.widget.Toast.LENGTH_LONG).show()
    }

    private fun compareNetworkModes() {
        val wifi = wifiOnlySnapshot
        val hotspot = hotspotOnlySnapshot
        rootReport.text = if (wifi == null || hotspot == null) {
            "يجب تسجيل الحالتين أولاً: Wi-Fi فقط (1)، ثم Hotspot فقط (2)."
        } else {
            "=== تقرير Wi-Fi فقط ===\n$wifi\n\n=== تقرير Hotspot فقط ===\n$hotspot\n\nقارن واجهات الشبكة وعناوين IP والمسارات بين الوضعين. اختفاء واجهة Wi-Fi في وضع Hotspot يعني أن النظام/التعريف لا يسمح بالتزامن حالياً."
        }
    }

    private fun runRootReadOnly(script: String): String {
        return try {
            val process = ProcessBuilder("su", "-c", script).redirectErrorStream(true).start()
            val output = StringBuilder()
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val started = System.currentTimeMillis()
            while (true) {
                while (reader.ready()) {
                    val line = reader.readLine() ?: break
                    if (output.length < 14000) output.append(line).append('\n')
                }
                try {
                    val exit = process.exitValue()
                    if (exit != 0 && output.isEmpty()) output.append("فشل أمر Root برمز: ").append(exit)
                    break
                } catch (_: IllegalThreadStateException) {
                    if (System.currentTimeMillis() - started > 18000L) {
                        process.destroy()
                        output.append("\nانتهت مهلة الفحص.")
                        break
                    }
                    Thread.sleep(100)
                }
            }
            val text = output.toString().trim()
            if (text.contains("uid=0")) {
                "تم الحصول على Root بنجاح. الفحص للقراءة فقط ولا يغيّر إعدادات الشبكة.\n\n$text"
            } else {
                "لم يتم منح Root أو لا يوجد مدير Root مثبت. لم يتم إجراء أي تغيير.\n\n$text"
            }
        } catch (e: Exception) {
            "تعذر تشغيل فحص Root: ${e.javaClass.simpleName}: ${e.message ?: "خطأ غير معروف"}\nلم يتم تغيير إعدادات الشبكة."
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
}f" ]; then echo "--- ${'
                done
            """.trimIndent()
            val result = runShellReadOnly(script)
            runOnUiThread {
                capabilityReport.text = result
                capabilityButton.isEnabled = true
                rootScanRunning = false
            }
        }.start()
    }

    private fun runShellReadOnly(script: String): String {
        return try {
            val process = ProcessBuilder("sh", "-c", script).redirectErrorStream(true).start()
            val output = StringBuilder()
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val started = System.currentTimeMillis()
            while (true) {
                while (reader.ready()) {
                    val line = reader.readLine() ?: break
                    if (output.length < 18000) output.append(line).append('\n')
                }
                try {
                    val exit = process.exitValue()
                    if (exit != 0 && output.isEmpty()) output.append("انتهى الفحص برمز: ").append(exit)
                    break
                } catch (_: IllegalThreadStateException) {
                    if (System.currentTimeMillis() - started > 12000L) {
                        process.destroy()
                        output.append("\nانتهت مهلة الفحص.")
                        break
                    }
                    Thread.sleep(80)
                }
            }
            val text = output.toString().trim()
            if (text.isEmpty()) "لم يُرجع النظام معلومات قابلة للقراءة."
            else "$text\n\nملاحظة: غياب iw أو منع قراءة ملفات التعريف لا يثبت عدم دعم STA+AP؛ قد تكون معلومات التعريف محجوبة من الشركة المصنّعة."
        } catch (e: Exception) {
            "تعذر إجراء الفحص دون Root: ${e.javaClass.simpleName}: ${e.message ?: "خطأ غير معروف"}"
        }
    }

    /** Capture mutually exclusive Wi-Fi and hotspot modes separately. */
    private fun captureNetworkMode(wifiMode: Boolean) {
        if (rootScanRunning) return
        rootScanRunning = true
        wifiOnlyButton.isEnabled = false
        hotspotOnlyButton.isEnabled = false
        rootButton.isEnabled = false
        val label = if (wifiMode) "Wi-Fi فقط" else "Hotspot فقط"
        rootReport.text = "جارٍ تسجيل حالة $label بصلاحيات Root الاختيارية…"
        Thread {
            val script = """
                echo '=== MODE: $label ==='
                id
                getprop ro.product.manufacturer
                getprop ro.product.model
                getprop ro.build.version.release
                echo '=== WIFI SERVICE ==='
                dumpsys wifi 2>&1 | grep -i -E 'wifi is|mWifiInfo|connected|interface|softap|ap state|ssid' | head -n 90
                echo '=== TETHERING SERVICE ==='
                dumpsys connectivity 2>&1 | grep -i -E 'tether|upstream|downstream|wlan|softap|interface|rndis' | head -n 110
                echo '=== LINKS ==='
                ip -o link show 2>&1
                echo '=== ADDRESSES ==='
                ip -o addr show 2>&1
                echo '=== ROUTES ==='
                ip route show table all 2>&1
                echo '=== RULES ==='
                ip rule show 2>&1
                echo '=== IPV4 FORWARD ==='
                cat /proc/sys/net/ipv4/ip_forward 2>&1
                echo '=== IPTABLES NAT ==='
                iptables -t nat -S 2>&1
            """.trimIndent()
            val androidReport = captureAndroidSnapshot(label)
            val rootReportText = runRootReadOnly(script)
            val result = "=== فحص Android دون Root ===\n$androidReport\n\n=== فحص Root الاختياري ===\n$rootReportText"
            runOnUiThread {
                if (wifiMode) wifiOnlySnapshot = result else hotspotOnlySnapshot = result
                rootReport.text = "$label — تم حفظ التقرير.\n\n$result"
                wifiOnlyButton.isEnabled = true
                hotspotOnlyButton.isEnabled = true
                rootButton.isEnabled = true
                rootScanRunning = false
            }
        }.start()
    }

    /** Collect diagnostics available to an ordinary app; no shell or root required. */
    private fun captureAndroidSnapshot(mode: String): String {
        val wifi = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
        val out = StringBuilder()
        out.append("الوضع المسجل: ").append(mode).append('\n')
        out.append("Wi-Fi radio enabled: ").append(wifi.isWifiEnabled).append('\n')
        out.append("Android: ").append(Build.VERSION.RELEASE).append(" / API ").append(Build.VERSION.SDK_INT).append('\n')
        val active = try { connectivityManager.activeNetwork } catch (_: Exception) { null }
        out.append("Active network: ").append(active?.toString() ?: "غير متاح").append('\n')
        val networks = try { connectivityManager.allNetworks } catch (_: Exception) { emptyArray<Network>() }
        out.append("عدد الشبكات المرئية للتطبيق: ").append(networks.size).append('\n')
        for ((index, network) in networks.withIndex()) {
            out.append("\n[Network ").append(index + 1).append("] ").append(network).append('\n')
            val caps = try { connectivityManager.getNetworkCapabilities(network) } catch (_: Exception) { null }
            if (caps == null) {
                out.append("Capabilities: غير متاحة\n")
            } else {
                out.append("Wi-Fi transport: ").append(caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)).append('\n')
                out.append("Cellular transport: ").append(caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)).append('\n')
                out.append("Internet capability: ").append(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)).append('\n')
                out.append("Validated internet: ").append(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)).append('\n')
            }
            val links = try { connectivityManager.getLinkProperties(network) } catch (_: Exception) { null }
            if (links != null) {
                out.append("Interface: ").append(links.interfaceName ?: "غير معلومة").append('\n')
                out.append("Addresses: ").append(links.linkAddresses.joinToString { it.address.hostAddress ?: "?" }).append('\n')
                out.append("Routes: ").append(links.routes.joinToString()).append('\n')
                out.append("DNS: ").append(links.dnsServers.joinToString { it.hostAddress ?: "?" }).append('\n')
            } else {
                out.append("Link properties: غير متاحة\n")
            }
        }
        out.append("\nتنبيه: Android 8.1 لا يتيح للتطبيق العادي قراءة حالة SoftAP ومسارات التمرير كاملة عبر واجهة عامة. لذلك لا يُعد غياب شبكة Wi-Fi من هذه القائمة دليلاً قاطعاً على عجز العتاد عن STA/AP.")
        return out.toString()
    }

    private fun copyReportToClipboard() {
        val reportText = rootReport.text?.toString()?.trim().orEmpty()
        if (reportText.isEmpty()) {
            android.widget.Toast.makeText(this, "لا يوجد تقرير لنسخه. سجّل الحالتين أولاً.", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("WiFi Plus network report", reportText))
        android.widget.Toast.makeText(this, "تم نسخ التقرير. يمكنك لصقه هنا في المحادثة.", android.widget.Toast.LENGTH_LONG).show()
    }

    private fun compareNetworkModes() {
        val wifi = wifiOnlySnapshot
        val hotspot = hotspotOnlySnapshot
        rootReport.text = if (wifi == null || hotspot == null) {
            "يجب تسجيل الحالتين أولاً: Wi-Fi فقط (1)، ثم Hotspot فقط (2)."
        } else {
            "=== تقرير Wi-Fi فقط ===\n$wifi\n\n=== تقرير Hotspot فقط ===\n$hotspot\n\nقارن واجهات الشبكة وعناوين IP والمسارات بين الوضعين. اختفاء واجهة Wi-Fi في وضع Hotspot يعني أن النظام/التعريف لا يسمح بالتزامن حالياً."
        }
    }

    private fun runRootReadOnly(script: String): String {
        return try {
            val process = ProcessBuilder("su", "-c", script).redirectErrorStream(true).start()
            val output = StringBuilder()
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val started = System.currentTimeMillis()
            while (true) {
                while (reader.ready()) {
                    val line = reader.readLine() ?: break
                    if (output.length < 14000) output.append(line).append('\n')
                }
                try {
                    val exit = process.exitValue()
                    if (exit != 0 && output.isEmpty()) output.append("فشل أمر Root برمز: ").append(exit)
                    break
                } catch (_: IllegalThreadStateException) {
                    if (System.currentTimeMillis() - started > 18000L) {
                        process.destroy()
                        output.append("\nانتهت مهلة الفحص.")
                        break
                    }
                    Thread.sleep(100)
                }
            }
            val text = output.toString().trim()
            if (text.contains("uid=0")) {
                "تم الحصول على Root بنجاح. الفحص للقراءة فقط ولا يغيّر إعدادات الشبكة.\n\n$text"
            } else {
                "لم يتم منح Root أو لا يوجد مدير Root مثبت. لم يتم إجراء أي تغيير.\n\n$text"
            }
        } catch (e: Exception) {
            "تعذر تشغيل فحص Root: ${e.javaClass.simpleName}: ${e.message ?: "خطأ غير معروف"}\nلم يتم تغيير إعدادات الشبكة."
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
}f"; head -n 40 "${'
                done
            """.trimIndent()
            val result = runShellReadOnly(script)
            runOnUiThread {
                capabilityReport.text = result
                capabilityButton.isEnabled = true
                rootScanRunning = false
            }
        }.start()
    }

    private fun runShellReadOnly(script: String): String {
        return try {
            val process = ProcessBuilder("sh", "-c", script).redirectErrorStream(true).start()
            val output = StringBuilder()
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val started = System.currentTimeMillis()
            while (true) {
                while (reader.ready()) {
                    val line = reader.readLine() ?: break
                    if (output.length < 18000) output.append(line).append('\n')
                }
                try {
                    val exit = process.exitValue()
                    if (exit != 0 && output.isEmpty()) output.append("انتهى الفحص برمز: ").append(exit)
                    break
                } catch (_: IllegalThreadStateException) {
                    if (System.currentTimeMillis() - started > 12000L) {
                        process.destroy()
                        output.append("\nانتهت مهلة الفحص.")
                        break
                    }
                    Thread.sleep(80)
                }
            }
            val text = output.toString().trim()
            if (text.isEmpty()) "لم يُرجع النظام معلومات قابلة للقراءة."
            else "$text\n\nملاحظة: غياب iw أو منع قراءة ملفات التعريف لا يثبت عدم دعم STA+AP؛ قد تكون معلومات التعريف محجوبة من الشركة المصنّعة."
        } catch (e: Exception) {
            "تعذر إجراء الفحص دون Root: ${e.javaClass.simpleName}: ${e.message ?: "خطأ غير معروف"}"
        }
    }

    /** Capture mutually exclusive Wi-Fi and hotspot modes separately. */
    private fun captureNetworkMode(wifiMode: Boolean) {
        if (rootScanRunning) return
        rootScanRunning = true
        wifiOnlyButton.isEnabled = false
        hotspotOnlyButton.isEnabled = false
        rootButton.isEnabled = false
        val label = if (wifiMode) "Wi-Fi فقط" else "Hotspot فقط"
        rootReport.text = "جارٍ تسجيل حالة $label بصلاحيات Root الاختيارية…"
        Thread {
            val script = """
                echo '=== MODE: $label ==='
                id
                getprop ro.product.manufacturer
                getprop ro.product.model
                getprop ro.build.version.release
                echo '=== WIFI SERVICE ==='
                dumpsys wifi 2>&1 | grep -i -E 'wifi is|mWifiInfo|connected|interface|softap|ap state|ssid' | head -n 90
                echo '=== TETHERING SERVICE ==='
                dumpsys connectivity 2>&1 | grep -i -E 'tether|upstream|downstream|wlan|softap|interface|rndis' | head -n 110
                echo '=== LINKS ==='
                ip -o link show 2>&1
                echo '=== ADDRESSES ==='
                ip -o addr show 2>&1
                echo '=== ROUTES ==='
                ip route show table all 2>&1
                echo '=== RULES ==='
                ip rule show 2>&1
                echo '=== IPV4 FORWARD ==='
                cat /proc/sys/net/ipv4/ip_forward 2>&1
                echo '=== IPTABLES NAT ==='
                iptables -t nat -S 2>&1
            """.trimIndent()
            val androidReport = captureAndroidSnapshot(label)
            val rootReportText = runRootReadOnly(script)
            val result = "=== فحص Android دون Root ===\n$androidReport\n\n=== فحص Root الاختياري ===\n$rootReportText"
            runOnUiThread {
                if (wifiMode) wifiOnlySnapshot = result else hotspotOnlySnapshot = result
                rootReport.text = "$label — تم حفظ التقرير.\n\n$result"
                wifiOnlyButton.isEnabled = true
                hotspotOnlyButton.isEnabled = true
                rootButton.isEnabled = true
                rootScanRunning = false
            }
        }.start()
    }

    /** Collect diagnostics available to an ordinary app; no shell or root required. */
    private fun captureAndroidSnapshot(mode: String): String {
        val wifi = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
        val out = StringBuilder()
        out.append("الوضع المسجل: ").append(mode).append('\n')
        out.append("Wi-Fi radio enabled: ").append(wifi.isWifiEnabled).append('\n')
        out.append("Android: ").append(Build.VERSION.RELEASE).append(" / API ").append(Build.VERSION.SDK_INT).append('\n')
        val active = try { connectivityManager.activeNetwork } catch (_: Exception) { null }
        out.append("Active network: ").append(active?.toString() ?: "غير متاح").append('\n')
        val networks = try { connectivityManager.allNetworks } catch (_: Exception) { emptyArray<Network>() }
        out.append("عدد الشبكات المرئية للتطبيق: ").append(networks.size).append('\n')
        for ((index, network) in networks.withIndex()) {
            out.append("\n[Network ").append(index + 1).append("] ").append(network).append('\n')
            val caps = try { connectivityManager.getNetworkCapabilities(network) } catch (_: Exception) { null }
            if (caps == null) {
                out.append("Capabilities: غير متاحة\n")
            } else {
                out.append("Wi-Fi transport: ").append(caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)).append('\n')
                out.append("Cellular transport: ").append(caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)).append('\n')
                out.append("Internet capability: ").append(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)).append('\n')
                out.append("Validated internet: ").append(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)).append('\n')
            }
            val links = try { connectivityManager.getLinkProperties(network) } catch (_: Exception) { null }
            if (links != null) {
                out.append("Interface: ").append(links.interfaceName ?: "غير معلومة").append('\n')
                out.append("Addresses: ").append(links.linkAddresses.joinToString { it.address.hostAddress ?: "?" }).append('\n')
                out.append("Routes: ").append(links.routes.joinToString()).append('\n')
                out.append("DNS: ").append(links.dnsServers.joinToString { it.hostAddress ?: "?" }).append('\n')
            } else {
                out.append("Link properties: غير متاحة\n")
            }
        }
        out.append("\nتنبيه: Android 8.1 لا يتيح للتطبيق العادي قراءة حالة SoftAP ومسارات التمرير كاملة عبر واجهة عامة. لذلك لا يُعد غياب شبكة Wi-Fi من هذه القائمة دليلاً قاطعاً على عجز العتاد عن STA/AP.")
        return out.toString()
    }

    private fun copyReportToClipboard() {
        val reportText = rootReport.text?.toString()?.trim().orEmpty()
        if (reportText.isEmpty()) {
            android.widget.Toast.makeText(this, "لا يوجد تقرير لنسخه. سجّل الحالتين أولاً.", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("WiFi Plus network report", reportText))
        android.widget.Toast.makeText(this, "تم نسخ التقرير. يمكنك لصقه هنا في المحادثة.", android.widget.Toast.LENGTH_LONG).show()
    }

    private fun compareNetworkModes() {
        val wifi = wifiOnlySnapshot
        val hotspot = hotspotOnlySnapshot
        rootReport.text = if (wifi == null || hotspot == null) {
            "يجب تسجيل الحالتين أولاً: Wi-Fi فقط (1)، ثم Hotspot فقط (2)."
        } else {
            "=== تقرير Wi-Fi فقط ===\n$wifi\n\n=== تقرير Hotspot فقط ===\n$hotspot\n\nقارن واجهات الشبكة وعناوين IP والمسارات بين الوضعين. اختفاء واجهة Wi-Fi في وضع Hotspot يعني أن النظام/التعريف لا يسمح بالتزامن حالياً."
        }
    }

    private fun runRootReadOnly(script: String): String {
        return try {
            val process = ProcessBuilder("su", "-c", script).redirectErrorStream(true).start()
            val output = StringBuilder()
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val started = System.currentTimeMillis()
            while (true) {
                while (reader.ready()) {
                    val line = reader.readLine() ?: break
                    if (output.length < 14000) output.append(line).append('\n')
                }
                try {
                    val exit = process.exitValue()
                    if (exit != 0 && output.isEmpty()) output.append("فشل أمر Root برمز: ").append(exit)
                    break
                } catch (_: IllegalThreadStateException) {
                    if (System.currentTimeMillis() - started > 18000L) {
                        process.destroy()
                        output.append("\nانتهت مهلة الفحص.")
                        break
                    }
                    Thread.sleep(100)
                }
            }
            val text = output.toString().trim()
            if (text.contains("uid=0")) {
                "تم الحصول على Root بنجاح. الفحص للقراءة فقط ولا يغيّر إعدادات الشبكة.\n\n$text"
            } else {
                "لم يتم منح Root أو لا يوجد مدير Root مثبت. لم يتم إجراء أي تغيير.\n\n$text"
            }
        } catch (e: Exception) {
            "تعذر تشغيل فحص Root: ${e.javaClass.simpleName}: ${e.message ?: "خطأ غير معروف"}\nلم يتم تغيير إعدادات الشبكة."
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
}f"; fi
                done
            """.trimIndent()
            val result = runShellReadOnly(script)
            runOnUiThread {
                capabilityReport.text = result
                capabilityButton.isEnabled = true
                rootScanRunning = false
            }
        }.start()
    }

    private fun runShellReadOnly(script: String): String {
        return try {
            val process = ProcessBuilder("sh", "-c", script).redirectErrorStream(true).start()
            val output = StringBuilder()
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val started = System.currentTimeMillis()
            while (true) {
                while (reader.ready()) {
                    val line = reader.readLine() ?: break
                    if (output.length < 18000) output.append(line).append('\n')
                }
                try {
                    val exit = process.exitValue()
                    if (exit != 0 && output.isEmpty()) output.append("انتهى الفحص برمز: ").append(exit)
                    break
                } catch (_: IllegalThreadStateException) {
                    if (System.currentTimeMillis() - started > 12000L) {
                        process.destroy()
                        output.append("\nانتهت مهلة الفحص.")
                        break
                    }
                    Thread.sleep(80)
                }
            }
            val text = output.toString().trim()
            if (text.isEmpty()) "لم يُرجع النظام معلومات قابلة للقراءة."
            else "$text\n\nملاحظة: غياب iw أو منع قراءة ملفات التعريف لا يثبت عدم دعم STA+AP؛ قد تكون معلومات التعريف محجوبة من الشركة المصنّعة."
        } catch (e: Exception) {
            "تعذر إجراء الفحص دون Root: ${e.javaClass.simpleName}: ${e.message ?: "خطأ غير معروف"}"
        }
    }

    /** Capture mutually exclusive Wi-Fi and hotspot modes separately. */
    private fun captureNetworkMode(wifiMode: Boolean) {
        if (rootScanRunning) return
        rootScanRunning = true
        wifiOnlyButton.isEnabled = false
        hotspotOnlyButton.isEnabled = false
        rootButton.isEnabled = false
        val label = if (wifiMode) "Wi-Fi فقط" else "Hotspot فقط"
        rootReport.text = "جارٍ تسجيل حالة $label بصلاحيات Root الاختيارية…"
        Thread {
            val script = """
                echo '=== MODE: $label ==='
                id
                getprop ro.product.manufacturer
                getprop ro.product.model
                getprop ro.build.version.release
                echo '=== WIFI SERVICE ==='
                dumpsys wifi 2>&1 | grep -i -E 'wifi is|mWifiInfo|connected|interface|softap|ap state|ssid' | head -n 90
                echo '=== TETHERING SERVICE ==='
                dumpsys connectivity 2>&1 | grep -i -E 'tether|upstream|downstream|wlan|softap|interface|rndis' | head -n 110
                echo '=== LINKS ==='
                ip -o link show 2>&1
                echo '=== ADDRESSES ==='
                ip -o addr show 2>&1
                echo '=== ROUTES ==='
                ip route show table all 2>&1
                echo '=== RULES ==='
                ip rule show 2>&1
                echo '=== IPV4 FORWARD ==='
                cat /proc/sys/net/ipv4/ip_forward 2>&1
                echo '=== IPTABLES NAT ==='
                iptables -t nat -S 2>&1
            """.trimIndent()
            val androidReport = captureAndroidSnapshot(label)
            val rootReportText = runRootReadOnly(script)
            val result = "=== فحص Android دون Root ===\n$androidReport\n\n=== فحص Root الاختياري ===\n$rootReportText"
            runOnUiThread {
                if (wifiMode) wifiOnlySnapshot = result else hotspotOnlySnapshot = result
                rootReport.text = "$label — تم حفظ التقرير.\n\n$result"
                wifiOnlyButton.isEnabled = true
                hotspotOnlyButton.isEnabled = true
                rootButton.isEnabled = true
                rootScanRunning = false
            }
        }.start()
    }

    /** Collect diagnostics available to an ordinary app; no shell or root required. */
    private fun captureAndroidSnapshot(mode: String): String {
        val wifi = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
        val out = StringBuilder()
        out.append("الوضع المسجل: ").append(mode).append('\n')
        out.append("Wi-Fi radio enabled: ").append(wifi.isWifiEnabled).append('\n')
        out.append("Android: ").append(Build.VERSION.RELEASE).append(" / API ").append(Build.VERSION.SDK_INT).append('\n')
        val active = try { connectivityManager.activeNetwork } catch (_: Exception) { null }
        out.append("Active network: ").append(active?.toString() ?: "غير متاح").append('\n')
        val networks = try { connectivityManager.allNetworks } catch (_: Exception) { emptyArray<Network>() }
        out.append("عدد الشبكات المرئية للتطبيق: ").append(networks.size).append('\n')
        for ((index, network) in networks.withIndex()) {
            out.append("\n[Network ").append(index + 1).append("] ").append(network).append('\n')
            val caps = try { connectivityManager.getNetworkCapabilities(network) } catch (_: Exception) { null }
            if (caps == null) {
                out.append("Capabilities: غير متاحة\n")
            } else {
                out.append("Wi-Fi transport: ").append(caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)).append('\n')
                out.append("Cellular transport: ").append(caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)).append('\n')
                out.append("Internet capability: ").append(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)).append('\n')
                out.append("Validated internet: ").append(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)).append('\n')
            }
            val links = try { connectivityManager.getLinkProperties(network) } catch (_: Exception) { null }
            if (links != null) {
                out.append("Interface: ").append(links.interfaceName ?: "غير معلومة").append('\n')
                out.append("Addresses: ").append(links.linkAddresses.joinToString { it.address.hostAddress ?: "?" }).append('\n')
                out.append("Routes: ").append(links.routes.joinToString()).append('\n')
                out.append("DNS: ").append(links.dnsServers.joinToString { it.hostAddress ?: "?" }).append('\n')
            } else {
                out.append("Link properties: غير متاحة\n")
            }
        }
        out.append("\nتنبيه: Android 8.1 لا يتيح للتطبيق العادي قراءة حالة SoftAP ومسارات التمرير كاملة عبر واجهة عامة. لذلك لا يُعد غياب شبكة Wi-Fi من هذه القائمة دليلاً قاطعاً على عجز العتاد عن STA/AP.")
        return out.toString()
    }

    private fun copyReportToClipboard() {
        val reportText = rootReport.text?.toString()?.trim().orEmpty()
        if (reportText.isEmpty()) {
            android.widget.Toast.makeText(this, "لا يوجد تقرير لنسخه. سجّل الحالتين أولاً.", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("WiFi Plus network report", reportText))
        android.widget.Toast.makeText(this, "تم نسخ التقرير. يمكنك لصقه هنا في المحادثة.", android.widget.Toast.LENGTH_LONG).show()
    }

    private fun compareNetworkModes() {
        val wifi = wifiOnlySnapshot
        val hotspot = hotspotOnlySnapshot
        rootReport.text = if (wifi == null || hotspot == null) {
            "يجب تسجيل الحالتين أولاً: Wi-Fi فقط (1)، ثم Hotspot فقط (2)."
        } else {
            "=== تقرير Wi-Fi فقط ===\n$wifi\n\n=== تقرير Hotspot فقط ===\n$hotspot\n\nقارن واجهات الشبكة وعناوين IP والمسارات بين الوضعين. اختفاء واجهة Wi-Fi في وضع Hotspot يعني أن النظام/التعريف لا يسمح بالتزامن حالياً."
        }
    }

    private fun runRootReadOnly(script: String): String {
        return try {
            val process = ProcessBuilder("su", "-c", script).redirectErrorStream(true).start()
            val output = StringBuilder()
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val started = System.currentTimeMillis()
            while (true) {
                while (reader.ready()) {
                    val line = reader.readLine() ?: break
                    if (output.length < 14000) output.append(line).append('\n')
                }
                try {
                    val exit = process.exitValue()
                    if (exit != 0 && output.isEmpty()) output.append("فشل أمر Root برمز: ").append(exit)
                    break
                } catch (_: IllegalThreadStateException) {
                    if (System.currentTimeMillis() - started > 18000L) {
                        process.destroy()
                        output.append("\nانتهت مهلة الفحص.")
                        break
                    }
                    Thread.sleep(100)
                }
            }
            val text = output.toString().trim()
            if (text.contains("uid=0")) {
                "تم الحصول على Root بنجاح. الفحص للقراءة فقط ولا يغيّر إعدادات الشبكة.\n\n$text"
            } else {
                "لم يتم منح Root أو لا يوجد مدير Root مثبت. لم يتم إجراء أي تغيير.\n\n$text"
            }
        } catch (e: Exception) {
            "تعذر تشغيل فحص Root: ${e.javaClass.simpleName}: ${e.message ?: "خطأ غير معروف"}\nلم يتم تغيير إعدادات الشبكة."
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
