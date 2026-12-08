package com.akli.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private val AkliGreen = Color(0xFF16745B)
private val AkliBackground = Color(0xFFF5F8F6)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AkliApp() }
    }
}

private data class FoodProduct(
    val code: String, val name: String, val brand: String, val quantity: String,
    val ingredients: String, val allergens: String, val additives: String, val grade: String,
    val energy: Double?, val sugars: Double?, val fat: Double?, val saturatedFat: Double?,
    val salt: Double?, val fiber: Double?, val protein: Double?, val completeness: Int
)

private fun FoodProduct.toJson(): JSONObject = JSONObject().apply {
    put("code", code); put("name", name); put("brand", brand); put("quantity", quantity)
    put("ingredients", ingredients); put("allergens", allergens); put("additives", additives)
    put("grade", grade); put("energy", energy ?: JSONObject.NULL); put("sugars", sugars ?: JSONObject.NULL)
    put("fat", fat ?: JSONObject.NULL); put("saturatedFat", saturatedFat ?: JSONObject.NULL)
    put("salt", salt ?: JSONObject.NULL); put("fiber", fiber ?: JSONObject.NULL)
    put("protein", protein ?: JSONObject.NULL); put("completeness", completeness)
}

private fun JSONObject.toFoodProduct(): FoodProduct {
    fun num(key: String): Double? = if (isNull(key) || !has(key)) null else optDouble(key).takeIf { !it.isNaN() }
    return FoodProduct(
        optString("code"), optString("name"), optString("brand"), optString("quantity"),
        optString("ingredients"), optString("allergens"), optString("additives"), optString("grade"),
        num("energy"), num("sugars"), num("fat"), num("saturatedFat"), num("salt"),
        num("fiber"), num("protein"), optInt("completeness")
    )
}

private object ProductStore {
    private const val PREFS = "akli_local_products"
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(context: Context, key: String): List<FoodProduct> {
        val array = try { JSONArray(prefs(context).getString(key, "[]") ?: "[]") }
        catch (_: Exception) { JSONArray() }
        return buildList {
            for (i in 0 until array.length()) {
                try { add(array.getJSONObject(i).toFoodProduct()) } catch (_: Exception) { }
            }
        }
    }

    private fun save(context: Context, key: String, items: List<FoodProduct>) {
        val array = JSONArray()
        items.forEach { array.put(it.toJson()) }
        prefs(context).edit().putString(key, array.toString()).apply()
    }

    fun addHistory(context: Context, product: FoodProduct): List<FoodProduct> {
        val items = (listOf(product) + load(context, "history").filterNot { it.code == product.code && product.code.isNotBlank() || it.name == product.name })
            .take(100)
        save(context, "history", items)
        return items
    }

    fun toggleFavorite(context: Context, product: FoodProduct): List<FoodProduct> {
        val current = load(context, "favorites")
        val exists = current.any { (product.code.isNotBlank() && it.code == product.code) || it.name == product.name }
        val updated = if (exists) current.filterNot { (product.code.isNotBlank() && it.code == product.code) || it.name == product.name }
            else listOf(product) + current
        save(context, "favorites", updated)
        return updated
    }

    fun isFavorite(context: Context, product: FoodProduct): Boolean =
        load(context, "favorites").any { (product.code.isNotBlank() && it.code == product.code) || it.name == product.name }
}

private object FoodApi {
    private val client = OkHttpClient.Builder().connectTimeout(12, TimeUnit.SECONDS).readTimeout(18, TimeUnit.SECONDS).build()
    private const val FIELDS = "code,product_name,brands,quantity,ingredients_text,allergens,additives_n,nutrition_grades,nutrition_grade_fr,nutriscore_grade,nutriments,completeness"

    suspend fun search(term: String): List<FoodProduct> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(term, "UTF-8")
        val url = "https://world.openfoodfacts.org/cgi/search.pl?search_terms=$encoded&search_simple=1&action=process&json=1&page_size=20&fields=$FIELDS"
        val products = getJson(url).optJSONArray("products") ?: return@withContext emptyList()
        buildList {
            for (i in 0 until products.length()) {
                val item = products.optJSONObject(i) ?: continue
                val product = parse(item)
                if (product.name.isNotBlank()) add(product)
            }
        }
    }

    suspend fun byBarcode(code: String): FoodProduct? = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(code, "UTF-8")
        val json = getJson("https://world.openfoodfacts.org/api/v2/product/$encoded.json?fields=$FIELDS")
        if (json.optInt("status") != 1) null else json.optJSONObject("product")?.let { parse(it) }
    }

    private fun getJson(url: String): JSONObject {
        val request = Request.Builder().url(url).header("User-Agent", "AKLI-Android/1.1 (consumer food information app)").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
            return JSONObject(response.body?.string() ?: "{}")
        }
    }

    private fun parse(item: JSONObject): FoodProduct {
        val n = item.optJSONObject("nutriments") ?: JSONObject()
        fun number(vararg keys: String): Double? {
            for (key in keys) if (n.has(key) && !n.isNull(key)) {
                val v = n.optDouble(key, Double.NaN)
                if (!v.isNaN() && v >= 0.0) return v
            }
            return null
        }
        val grade = (item.optString("nutriscore_grade").takeIf { it.isNotBlank() && it != "null" }
            ?: item.optString("nutrition_grade_fr")).lowercase()
        return FoodProduct(
            item.optString("code"), item.optString("product_name").ifBlank { "منتج دون اسم مسجل" },
            item.optString("brands"), item.optString("quantity"), item.optString("ingredients_text"),
            item.optString("allergens"), item.optInt("additives_n", -1).let { if (it >= 0) it.toString() else "" },
            grade, number("energy-kcal_100g", "energy-kcal"), number("sugars_100g", "sugars"),
            number("fat_100g", "fat"), number("saturated-fat_100g", "saturated-fat"),
            number("salt_100g", "salt"), number("fiber_100g", "fiber"), number("proteins_100g", "proteins"),
            (item.optDouble("completeness", 0.0) * 100).toInt().coerceIn(0, 100)
        )
    }
}

@Composable
private fun AkliApp() {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) }
    var results by remember { mutableStateOf<List<FoodProduct>>(emptyList()) }
    var selectedProduct by remember { mutableStateOf<FoodProduct?>(null) }
    var history by remember { mutableStateOf(ProductStore.load(context, "history")) }
    var favorites by remember { mutableStateOf(ProductStore.load(context, "favorites")) }
    var loading by remember { mutableStateOf(false) }
    var cameraOpen by remember { mutableStateOf(false) }
    var cameraDenied by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        cameraOpen = granted
        cameraDenied = !granted
    }

    fun selectProduct(product: FoodProduct) {
        selectedProduct = product
        history = ProductStore.addHistory(context, product)
    }

    fun runSearch(termValue: String = query) {
        val term = termValue.trim()
        if (term.isEmpty()) { error = "اكتب اسم المنتج أو امسح الباركود أولاً."; return }
        query = term
        cameraOpen = false
        loading = true; error = null; selectedProduct = null; results = emptyList()
        scope.launch {
            try {
                val found = if (term.all { it.isDigit() } && term.length in 8..14)
                    FoodApi.byBarcode(term)?.let { listOf(it) } ?: emptyList()
                else FoodApi.search(term)
                results = found
                if (found.isEmpty()) error = "لم نعثر على منتج مطابق. جرّب الاسم بالفرنسية أو تحقق من رقم الباركود."
                else if (found.size == 1) selectProduct(found.first())
            } catch (_: Exception) {
                error = "تعذر الاتصال بقاعدة المنتجات. تحقق من الإنترنت ثم أعد المحاولة."
            } finally { loading = false }
        }
    }

    MaterialTheme(colorScheme = lightColorScheme(primary = AkliGreen, secondary = Color(0xFF75A995), background = AkliBackground, surface = Color.White)) {
        Scaffold(
            containerColor = AkliBackground,
            bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    NavigationBarItem(selectedTab == 0, { selectedTab = 0; cameraOpen = false }, icon = { Text("⌕", fontSize = 22.sp) }, label = { Text("اكتشف") })
                    NavigationBarItem(selectedTab == 1, { selectedTab = 1; cameraOpen = false; history = ProductStore.load(context, "history") }, icon = { Text("▤", fontSize = 20.sp) }, label = { Text("سجلي") })
                    NavigationBarItem(selectedTab == 2, { selectedTab = 2; cameraOpen = false; favorites = ProductStore.load(context, "favorites") }, icon = { Text("♡", fontSize = 20.sp) }, label = { Text("المفضلة") })
                }
            }
        ) { padding ->
            if (selectedTab == 1 || selectedTab == 2) {
                ProductCollectionPage(
                    title = if (selectedTab == 1) "سجل التحليلات" else "منتجاتك المفضلة",
                    products = if (selectedTab == 1) history else favorites,
                    onSelect = { selectProduct(it); selectedTab = 0 },
                    onRemove = { p -> favorites = ProductStore.toggleFavorite(context, p) }
                , modifier = Modifier.fillMaxSize().padding(padding))
            } else {
                Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("رفيقك لاختيار غذاء أفضل", color = Color(0xFF64736D), fontSize = 13.sp)
                            Text("أكلي", color = AkliGreen, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                        }
                        Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFFE3F1EA)) { Text("🥑", Modifier.padding(12.dp), fontSize = 28.sp) }
                    }
                    Text("ابحث عن منتج غذائي واعرف ما تحتويه العبوة.", color = Color(0xFF40534B), fontSize = 16.sp)
                    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                            Text("تحليل منتج", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text("اسم المنتج أو رقم الباركود") }, leadingIcon = { Icon(Icons.Default.Search, contentDescription = "بحث") }, singleLine = true, shape = RoundedCornerShape(14.dp))
                            Button(onClick = { runSearch() }, Modifier.fillMaxWidth(), enabled = !loading, shape = RoundedCornerShape(14.dp)) {
                                if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White) else Text("ابحث وحلّل")
                            }
                            OutlinedButton(
                                onClick = {
                                    cameraDenied = false
                                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) cameraOpen = true
                                    else permissionLauncher.launch(Manifest.permission.CAMERA)
                                },
                                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)
                            ) { Text("▣  مسح الباركود بالكاميرا") }
                            Text("قاعدة البيانات: Open Food Facts · البحث يتطلب الإنترنت", color = Color(0xFF718078), fontSize = 11.sp)
                        }
                    }
                    if (cameraDenied) Text("لم يُسمح بالوصول إلى الكاميرا. يمكنك إدخال رقم الباركود يدوياً.", color = Color(0xFF9B4D20), fontSize = 12.sp)
                    if (cameraOpen) {
                        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth().height(390.dp)) {
                            BarcodeCamera(onBarcode = { runSearch(it) }, onClose = { cameraOpen = false }, modifier = Modifier.fillMaxSize().padding(12.dp))
                        }
                    }
                    if (error != null) Surface(color = Color(0xFFFFF1E8), shape = RoundedCornerShape(14.dp)) {
                        Text(error!!, Modifier.padding(13.dp), color = Color(0xFF8A451E), fontSize = 13.sp)
                    }
                    selectedProduct?.let { p ->
                        ProductDetails(
                            p, isFavorite = favorites.any { (p.code.isNotBlank() && it.code == p.code) || it.name == p.name },
                            onToggleFavorite = { favorites = ProductStore.toggleFavorite(context, p) }
                        )
                        TextButton(onClick = { selectedProduct = null }) { Text("العودة إلى النتائج") }
                    }
                    if (selectedProduct == null && results.size > 1) {
                        Text("نتائج البحث (${results.size})", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        results.forEach { p -> ProductResultCard(p) { selectProduct(p) } }
                    }
                    Text("ما الذي يقدمه أكلي؟", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    FeatureCard("🥦", "فهم المكونات", "عرض قائمة المكونات ومسببات الحساسية والإضافات المسجلة.")
                    FeatureCard("📊", "قراءة القيم الغذائية", "السكر والدهون المشبعة والملح والألياف والبروتين لكل 100 غرام.")
                    FeatureCard("📶", "بياناتك محفوظة محلياً", "السجل والمفضلة يبقيان على هذا الهاتف حتى دون اتصال.")
                    Surface(color = Color(0xFFEAF3EE), shape = RoundedCornerShape(16.dp)) {
                        Text("تنبيه: بيانات المنتجات يضيفها المجتمع وقد تكون ناقصة أو غير محدثة. لا تعتمد على التطبيق وحده لاتخاذ قرارات طبية أو للحساسية.", Modifier.padding(13.dp), color = Color(0xFF36594A), fontSize = 12.sp, textAlign = TextAlign.Start)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductCollectionPage(
    title: String, products: List<FoodProduct>, onSelect: (FoodProduct) -> Unit,
    onRemove: (FoodProduct) -> Unit, modifier: Modifier = Modifier
) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, color = AkliGreen, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        if (products.isEmpty()) {
            Text(if (title.contains("سجل")) "ستظهر هنا المنتجات التي تحللها." else "أضف المنتجات إلى المفضلة من صفحة التحليل.", color = Color(0xFF68766F))
        } else products.forEach { p ->
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                ProductResultCard(p) { onSelect(p) }
                if (title.contains("المفضلة")) TextButton(onClick = { onRemove(p) }) { Text("إزالة من المفضلة") }
            }
        }
    }
}

@Composable
private fun ProductResultCard(p: FoodProduct, onClick: () -> Unit) {
    Card(onClick = onClick, shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(p.name, fontWeight = FontWeight.Bold, color = Color(0xFF263D33))
                if (p.brand.isNotBlank()) Text(p.brand, color = Color(0xFF68766F), fontSize = 12.sp)
            }
            GradePill(p.grade)
        }
    }
}

@Composable
private fun ProductDetails(p: FoodProduct, isFavorite: Boolean, onToggleFavorite: () -> Unit) {
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("نتيجة التحليل", color = AkliGreen, fontWeight = FontWeight.Bold)
                TextButton(onClick = onToggleFavorite) { Text(if (isFavorite) "♥ محفوظ" else "♡ أضف للمفضلة") }
            }
            Text(p.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (p.brand.isNotBlank()) Text("العلامة: ${p.brand}", color = Color(0xFF64736D), fontSize = 13.sp)
            if (p.quantity.isNotBlank()) Text("الكمية: ${p.quantity}", fontSize = 12.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GradePill(p.grade)
                Text("درجة Nutri-Score المنشورة في قاعدة البيانات", fontSize = 11.sp, color = Color(0xFF64736D))
            }
            Text("القيم الغذائية لكل 100 غرام", fontWeight = FontWeight.Bold)
            NutrientLine("الطاقة", p.energy, "كيلوكالوري")
            NutrientLine("السكريات", p.sugars, "غ")
            NutrientLine("الدهون", p.fat, "غ")
            NutrientLine("الدهون المشبعة", p.saturatedFat, "غ")
            NutrientLine("الملح", p.salt, "غ")
            NutrientLine("الألياف", p.fiber, "غ")
            NutrientLine("البروتين", p.protein, "غ")
            HorizontalDivider()
            DetailText("المكونات", p.ingredients)
            DetailText("مسببات الحساسية", p.allergens)
            DetailText("عدد الإضافات المسجل", p.additives)
            Text("اكتمال بيانات المنتج: ${p.completeness}%", fontSize = 11.sp, color = Color(0xFF64736D))
            Text("المصدر: Open Food Facts · البيانات قد تكون غير مكتملة أو غير مؤكدة.", fontSize = 10.sp, color = Color(0xFF64736D))
        }
    }
}

@Composable
private fun NutrientLine(label: String, value: Double?, unit: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 13.sp, color = Color(0xFF40534B))
        Text(value?.let { String.format(java.util.Locale.US, "%.1f %s", it, unit) } ?: "غير متوفر", fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun DetailText(title: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text(value.ifBlank { "لم تُسجّل بيانات." }, color = Color(0xFF596A62), fontSize = 12.sp)
    }
}

@Composable
private fun GradePill(grade: String) {
    val g = grade.lowercase().trim()
    val color = when (g) {
        "a" -> Color(0xFF16834A); "b" -> Color(0xFF79A83B); "c" -> Color(0xFFE5B82F)
        "d" -> Color(0xFFE58A32); "e" -> Color(0xFFD94B43); else -> Color(0xFF7B8580)
    }
    Surface(color = color, shape = RoundedCornerShape(12.dp)) {
        Text(if (g in listOf("a", "b", "c", "d", "e")) "Nutri-Score ${g.uppercase()}" else "غير متاح",
            Modifier.padding(horizontal = 11.dp, vertical = 7.dp), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}

@Composable
private fun FeatureCard(emoji: String, title: String, description: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(15.dp), horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 26.sp)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, fontWeight = FontWeight.Bold, color = Color(0xFF263D33))
                Text(description, color = Color(0xFF68766F), fontSize = 12.sp)
            }
        }
    }
}
