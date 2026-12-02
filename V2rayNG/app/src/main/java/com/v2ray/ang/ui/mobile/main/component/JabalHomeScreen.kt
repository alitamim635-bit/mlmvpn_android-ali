package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.vm.MainViewModel

@Composable
fun JabalHomeScreen(
    viewModel: MainViewModel,
    onAction: (MainAction) -> Unit,
    onNavigate: (MainDestination) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val running = state.isRunning
    val status = when {
        running -> "اتصال برقرار است"
        state.groups.isEmpty() -> "هنوز سروری در دسترس نیست"
        else -> "آماده اتصال"
    }
    val background = Brush.verticalGradient(
        listOf(Color(0xFF071526), Color(0xFF102B43), Color(0xFF071526))
    )

    MaterialTheme {
        Box(
            modifier = Modifier.fillMaxSize().background(background).padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("MLM VPN", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Black)
                Text("JABAL", color = Color(0xFF42D6C5), fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 6.sp)
                Spacer(Modifier.height(12.dp))
                Text("اتصال ساده و هوشمند", color = Color(0xFFB9CAD8), fontSize = 14.sp)
                Spacer(Modifier.height(52.dp))

                Box(
                    modifier = Modifier.size(206.dp).background(
                        if (running) Color(0xFF123F49) else Color(0xFF12324A),
                        CircleShape
                    ).padding(12.dp).background(
                        if (running) Color(0xFF1C9C8E) else Color(0xFF176B91),
                        CircleShape
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Button(
                        onClick = { onAction(MainAction.ToggleService) },
                        modifier = Modifier.size(164.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (running) Color(0xFF0A756D) else Color(0xFF0D4568)
                        )
                    ) {
                        Text(if (running) "قطع اتصال" else "اتصال", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(28.dp))
                Text(status, color = if (running) Color(0xFF64E6C8) else Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(18.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color(0x44243E54),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("وضعیت سرویس", color = Color(0xFFB9CAD8))
                            Text(if (running) "فعال" else "خاموش", color = if (running) Color(0xFF64E6C8) else Color.White, fontWeight = FontWeight.Bold)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("پروفایل‌های موجود", color = Color(0xFFB9CAD8))
                            Text(state.groups.size.toString(), color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "برای اتصال، یک سرور معتبر باید در برنامه موجود باشد.",
                            color = Color(0xFF91A9BA),
                            fontSize = 12.sp
                        )
                    }
                }
                Spacer(Modifier.height(22.dp))
                Button(onClick = { onNavigate(MainDestination.Subscriptions) }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF17445C)), shape = RoundedCornerShape(14.dp)) {\n                    Text("مدیریت منابع سرور", color = Color.White)\n                }\n                Spacer(Modifier.height(12.dp))\n                Text("نسخه آزمایشی • رایگان", color = Color(0xFF7893A7), fontSize = 12.sp)
            }
        }
    }
}
