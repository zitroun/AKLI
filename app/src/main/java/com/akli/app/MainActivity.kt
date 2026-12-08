package com.akli.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val AkliGreen = Color(0xFF16745B)
private val AkliBackground = Color(0xFFF5F8F6)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AkliApp() }
    }
}

@Composable
private fun AkliApp() {
    var query by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = AkliGreen,
            secondary = Color(0xFF75A995),
            background = AkliBackground,
            surface = Color.White
        )
    ) {
        Scaffold(
            containerColor = AkliBackground,
            bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Text("⌕", fontSize = 22.sp) },
                        label = { Text("اكتشف") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Text("▤", fontSize = 20.sp) },
                        label = { Text("سجلي") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { Text("♡", fontSize = 20.sp) },
                        label = { Text("المفضلة") }
                    )
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("أهلاً بك في", color = Color(0xFF64736D), fontSize = 14.sp)
                        Text("أكلي", color = AkliGreen, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                    }
                    Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFFE3F1EA)) {
                        Text("🥑", modifier = Modifier.padding(12.dp), fontSize = 28.sp)
                    }
                }

                Text(
                    "اعرف ماذا تأكل، واختر الأفضل لصحتك.",
                    color = Color(0xFF40534B),
                    fontSize = 17.sp
                )

                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("ابحث عن منتج غذائي", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("اسم المنتج أو رقمه") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "بحث") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                        Button(
                            onClick = { },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("تحليل المنتج")
                        }
                        OutlinedButton(
                            onClick = { },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("▣  مسح الباركود")
                        }
                        Text(
                            "يمكنك أيضاً تصوير قائمة المكونات لتحليلها.",
                            color = Color(0xFF718078),
                            fontSize = 12.sp
                        )
                    }
                }

                Text("كيف يساعدك أكلي؟", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                FeatureCard("🎯", "تقييم واضح", "درجة صحية وألوان سهلة الفهم مع شرح أسباب التقييم.")
                FeatureCard("🥦", "فهم المكونات", "اكتشف السكر والملح والدهون والألياف والإضافات والحساسيات.")
                FeatureCard("📶", "معك دون إنترنت", "احتفظ بنتائجك ومنتجاتك المهمة لتراجعها في أي وقت.")

                Surface(
                    color = Color(0xFFEAF3EE),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        "تنبيه: التقييم الغذائي إرشادي، ولا يعوّض نصيحة الطبيب أو اختصاصي التغذية.",
                        modifier = Modifier.padding(14.dp),
                        color = Color(0xFF36594A),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Start
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureCard(emoji: String, title: String, description: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(emoji, fontSize = 27.sp)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, fontWeight = FontWeight.Bold, color = Color(0xFF263D33))
                Text(description, color = Color(0xFF68766F), fontSize = 13.sp)
            }
        }
    }
}
