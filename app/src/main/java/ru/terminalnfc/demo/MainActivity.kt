package ru.terminalnfc.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Navy = Color(0xFF082B4C)
private val Blue = Color(0xFF1266A8)
private val Green = Color(0xFF21A66B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { TerminalScreen() }
    }
}

@Composable
fun TerminalScreen() {
    var amount by remember { mutableStateOf("") }
    var paymentScreen by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("ОЖИДАНИЕ ОПЛАТЫ") }
    Surface(Modifier.fillMaxSize(), color = Navy) {
        Column(
            Modifier.fillMaxSize().padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Spacer(Modifier.height(18.dp))
            Text("💵  🏧  🏦  💳", fontSize = 30.sp)
            Text("TERMINAL NFC", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black)
            Text("ДЕМОНСТРАЦИОННЫЙ РЕЖИМ", color = Color(0xFFFFD166), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            if (!paymentScreen) {
                Text("Введите сумму", color = Color.White, fontSize = 20.sp)
                BasicTextField(
                    value = amount,
                    onValueChange = { value -> amount = value.filter { it.isDigit() || it == '.' }.take(9) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier.fillMaxWidth().background(Color(0xFF123F66), RoundedCornerShape(16.dp)).padding(20.dp)
                )
                Button(
                    onClick = { if (amount.isNotBlank()) { paymentScreen = true; status = "ОЖИДАНИЕ ОПЛАТЫ" } },
                    colors = ButtonDefaults.buttonColors(containerColor = Green),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("ПЕРЕЙТИ К ОПЛАТЕ") }
            } else {
                Text("$amount ₽", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                Box(Modifier.size(190.dp).background(Color.White, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                    Text("DEMO QR\nНЕ ДЛЯ ПЕРЕВОДА", color = Navy, fontWeight = FontWeight.Black, fontSize = 19.sp)
                }
                Text("ПЕРЕВЕДИТЕ ДЕНЬГИ НА КАРТУ", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("•••• •••• •••• 8268", color = Color(0xFF75C4FF), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("ДЕМО: QR не запускает перевод. Поступление денег не проверяется.", color = Color(0xFFFFD166), fontSize = 12.sp)
                Text(status, color = Color.White, fontWeight = FontWeight.Bold)
                Button(
                    onClick = { status = "ДЕМО: отметка кассира не подтверждает оплату" },
                    colors = ButtonDefaults.buttonColors(containerColor = Blue),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("ПЕРЕВОД ПОЛУЧЕН (ДЕМО)") }
                OutlinedButton(onClick = { paymentScreen = false; amount = ""; status = "ОЖИДАНИЕ ОПЛАТЫ" }, modifier = Modifier.fillMaxWidth()) {
                    Text("НАЗАД", color = Color.White)
                }
            }
            Spacer(Modifier.weight(1f))
            Text("DEMO • НЕ ПРИНИМАЕТ И НЕ ПОДТВЕРЖДАЕТ ПЛАТЕЖИ", color = Color.LightGray, fontSize = 10.sp)
        }
    }
}
