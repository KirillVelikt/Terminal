package ru.terminalnfc.app

import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix

private val Navy = Color(0xFF071B35)
private val Blue = Color(0xFF123F70)
private val Green = Color(0xFF24C875)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { TerminalApp() }
    }
}

@Composable
fun TerminalApp() {
    var unlocked by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Ожидает оплаты") }
    var showReceipt by remember { mutableStateOf(false) }

    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF65B9FF), background = Navy, surface = Blue)) {
        Box(Modifier.fillMaxSize().background(Navy).padding(20.dp), contentAlignment = Alignment.Center) {
            if (!unlocked) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Text("💵  🏧  🏦  💳", fontSize = 34.sp)
                    Text("TERMINAL NFC", fontSize = 30.sp, fontWeight = FontWeight.Black, color = Color.White)
                    Text("Платёжный интерфейс", color = Color.LightGray)
                    OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Пароль администратора") }, visualTransformation = PasswordVisualTransformation())
                    Button(onClick = { unlocked = password == "0981"; password = "" }, enabled = password.isNotEmpty()) { Text("Войти") }
                    Text("Демонстрационная сборка", color = Color.LightGray, fontSize = 12.sp)
                }
            } else if (showReceipt) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("✓", color = Green, fontSize = 76.sp, fontWeight = FontWeight.Bold)
                    Text("Перевод отмечен кассиром", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text("Это ручная отметка, а не банковское подтверждение.", color = Color.Yellow)
                    Text("Сумма: $amount ₽", color = Color.White)
                    Button(onClick = { showReceipt = false; amount = ""; status = "Ожидает оплаты" }) { Text("Новый платёж") }
                }
            } else {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("💵 TERMINAL NFC", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    Text("Введите сумму платежа", color = Color.LightGray)
                    OutlinedTextField(value = amount, onValueChange = { amount = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(10) }, label = { Text("Сумма в ₽") }, modifier = Modifier.fillMaxWidth())
                    amount.toDoubleOrNull()?.takeIf { it > 0 }?.let { value ->
                        val qrText = "ДЕМО. Сумма: $value RUB. Получатель и платёжная ссылка должны быть подтверждены платёжным провайдером."
                        val bitmap = remember(qrText) { makeQr(qrText) }
                        if (bitmap != null) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Image(bitmap.asImageBitmap(), contentDescription = "Демонстрационный QR-код", modifier = Modifier.size(210.dp).background(Color.White, RoundedCornerShape(12.dp)).padding(8.dp))
                            }
                        }
                        Text("QR демонстрационный: он не создаёт банковский перевод.", color = Color.Yellow)
                    }
                    Text("NFC 💳", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Button(onClick = { status = "Операция отклонена (демо)" }, modifier = Modifier.fillMaxWidth()) { Text("Имитировать оплату картой NFC") }
                    Text(status, color = if (status.contains("отклонена")) Color(0xFFFF8A80) else Green)
                    Button(onClick = { showReceipt = true }, enabled = amount.toDoubleOrNull()?.let { it > 0 } == true, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Green)) { Text("Кассир: отметить перевод полученным", color = Navy) }
                    Text("Ручная отметка не подтверждает поступление денег. Проверяйте перевод в приложении банка.", color = Color.LightGray, fontSize = 12.sp)
                }
            }
        }
    }
}

private fun makeQr(value: String): Bitmap? = try {
    val matrix: BitMatrix = MultiFormatWriter().encode(value, BarcodeFormat.QR_CODE, 600, 600)
    Bitmap.createBitmap(600, 600, Bitmap.Config.RGB_565).also { bitmap ->
        for (x in 0 until 600) for (y in 0 until 600) bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
    }
} catch (_: Exception) { null }
