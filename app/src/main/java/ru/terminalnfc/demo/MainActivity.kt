package ru.terminalnfc.demo

import android.graphics.Bitmap
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import kotlinx.coroutines.delay

private val Navy = Color(0xFF061B31)
private val Panel = Color(0xFF0D2B49)
private val PanelLight = Color(0xFF123D63)
private val Sky = Color(0xFF63BDFF)
private val Green = Color(0xFF35D28A)
private val Gold = Color(0xFFFFD166)
private val Muted = Color(0xFF9CB3C9)

class MainActivity : ComponentActivity() {
    private var tones: ToneGenerator? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tones = ToneGenerator(AudioManager.STREAM_MUSIC, 55)
        setContent { TerminalScreen(
            sound = { tone -> tones?.startTone(tone, 180) }
        ) }
    }
    override fun onDestroy() {
        tones?.release()
        tones = null
        super.onDestroy()
    }
}

@Composable
fun TerminalScreen(sound: (Int) -> Unit) {
    var page by remember { mutableStateOf("splash") }
    var amount by remember { mutableStateOf("") }
    var receiptStep by remember { mutableIntStateOf(0) }
    var settingsOpen by remember { mutableStateOf(false) }
    var adminPassword by remember { mutableStateOf("") }
    var terminalName by remember { mutableStateOf("TERMINAL NFC") }

    LaunchedEffect(Unit) {
        sound(ToneGenerator.TONE_PROP_BEEP2)
        delay(2600)
        page = "amount"
    }
    LaunchedEffect(page) {
        if (page == "receipt") {
            receiptStep = 0
            sound(ToneGenerator.TONE_PROP_ACK)
            delay(350)
            receiptStep = 1
            repeat(5) {
                sound(ToneGenerator.TONE_PROP_BEEP)
                delay(240)
            }
            receiptStep = 2
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Sky, secondary = Green, background = Navy, surface = Panel
    )) {
        Box(
            Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0B3154), Navy, Color(0xFF041426)))).padding(horizontal = 20.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            when (page) {
                "splash" -> SplashScreen(terminalName)
                "amount" -> AmountScreen(
                    name = terminalName,
                    amount = amount,
                    onAmount = { amount = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(9) },
                    onContinue = { page = "payment"; sound(ToneGenerator.TONE_PROP_ACK) },
                    onSettings = { settingsOpen = true }
                )
                "payment" -> PaymentScreen(
                    name = terminalName,
                    amount = amount,
                    onBack = { page = "amount" },
                    onManual = { page = "receipt" },
                    onNfc = { sound(ToneGenerator.TONE_PROP_NACK) }
                )
                "receipt" -> ReceiptScreen(
                    amount = amount,
                    step = receiptStep,
                    onNew = { amount = ""; page = "amount" }
                )
            }

            if (settingsOpen) {
                AlertDialog(
                    onDismissRequest = { settingsOpen = false; adminPassword = "" },
                    title = { Text("Настройки терминала") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Введите пароль администратора")
                            OutlinedTextField(
                                value = adminPassword,
                                onValueChange = { adminPassword = it },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                label = { Text("Пароль") }
                            )
                            if (adminPassword == "0981") {
                                OutlinedTextField(value = terminalName, onValueChange = { terminalName = it.take(24) }, label = { Text("Название терминала") })
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            if (adminPassword == "0981") settingsOpen = false
                        }) { Text("Сохранить") }
                    },
                    dismissButton = { TextButton(onClick = { settingsOpen = false; adminPassword = "" }) { Text("Закрыть") }
                    }
                )
            }
        }
    }
}

@Composable
private fun SplashScreen(name: String) {
    val transition = rememberInfiniteTransition(label = "splash")
    val pulse by transition.animateFloat(
        initialValue = 0.94f, targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(132.dp).scale(pulse).background(Brush.linearGradient(listOf(Sky, Color(0xFF176BA8))), RoundedCornerShape(38.dp)), contentAlignment = Alignment.Center) {
            Text("💳", fontSize = 66.sp)
        }
        Spacer(Modifier.height(30.dp))
        Text(name, color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text("ПЛАТЁЖНЫЙ ТЕРМИНАЛ", color = Sky, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
        Spacer(Modifier.height(36.dp))
        Text("DEMO EDITION", color = Gold, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Spacer(Modifier.height(16.dp))
        CircularProgressIndicator(color = Sky, strokeWidth = 3.dp, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun AmountScreen(
    name: String, amount: String, onAmount: (String) -> Unit,
    onContinue: () -> Unit, onSettings: () -> Unit
) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(name, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Black)
                Text("КАССОВЫЙ РЕЖИМ  •  ДЕМО", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
            IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, contentDescription = "Настройки", tint = Sky) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text("Новый платёж", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
            Text("Введите сумму операции", color = Muted, fontSize = 15.sp)
            Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(24.dp)).border(1.dp, Color(0xFF245477), RoundedCornerShape(24.dp)).padding(20.dp)) {
                Text("СУММА К ОПЛАТЕ", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(
                        value = amount,
                        onValueChange = onAmount,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 42.sp, fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            Box {
                                if (amount.isEmpty()) Text("0", color = Color(0xFF58728B), fontSize = 42.sp, fontWeight = FontWeight.Bold)
                                inner()
                            }
                        }
                    )
                    Text("₽", color = Sky, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("100", "300", "500", "1000").forEach { value ->
                        Surface(
                            onClick = { onAmount(value) },
                            color = PanelLight, shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) { Box(Modifier.padding(vertical = 12.dp), contentAlignment = Alignment.Center) { Text(value, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) } }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("💳", fontSize = 24.sp)
                Column {
                    Text("Оплата картой / QR", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("Только демонстрация интерфейса", color = Muted, fontSize = 12.sp)
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onContinue,
                enabled = amount.replace(',', '.').toDoubleOrNull()?.let { it > 0 } == true,
                modifier = Modifier.fillMaxWidth().height(60.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Green, disabledContainerColor = Color(0xFF31566C))
            ) { Text("ПЕРЕЙТИ К ОПЛАТЕ  →", color = Navy, fontWeight = FontWeight.Black, fontSize = 15.sp) }
            Text("DEMO • ПЛАТЕЖИ НЕ СПИСЫВАЮТСЯ", color = Muted, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun PaymentScreen(name: String, amount: String, onBack: () -> Unit, onManual: () -> Unit, onNfc: () -> Unit) {
    val pulse = rememberInfiniteTransition(label = "card")
    val cardScale by pulse.animateFloat(0.96f, 1.04f, infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "cardPulse")
    val value = amount.replace(',', '.').toDoubleOrNull() ?: 0.0
    val qrPayload = "TERMINAL NFC DEMO ONLY | amount=$value RUB | no payment"
    val qr = remember(qrPayload) { makeQr(qrPayload) }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Назад", tint = Color.White) }
            Column(Modifier.weight(1f)) {
                Text("ОПЛАТА", color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp)
                Text(name, color = Muted, fontSize = 11.sp)
            }
            Surface(color = Color(0xFF563F18), shape = RoundedCornerShape(20.dp)) {
                Text("DEMO", color = Gold, fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("К оплате", color = Muted, fontSize = 14.sp)
            Text(String.format(java.util.Locale.US, "%.2f ₽", value), color = Color.White, fontSize = 39.sp, fontWeight = FontWeight.Black)
            if (qr != null) {
                Box(Modifier.size(218.dp).background(Color.White, RoundedCornerShape(24.dp)).padding(12.dp), contentAlignment = Alignment.Center) {
                    Image(qr.asImageBitmap(), contentDescription = "Демонстрационный QR-код", modifier = Modifier.fillMaxSize())
                }
            }
            Text("ДЕМОНСТРАЦИОННЫЙ QR", color = Sky, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, fontSize = 12.sp)
            Text("Этот код не создаёт перевод и не открывает банк.", color = Gold, fontSize = 12.sp, textAlign = TextAlign.Center)
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(20.dp)).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(84.dp).scale(cardScale).background(Brush.linearGradient(listOf(Color(0xFF277EB5), Color(0xFF102F50))), RoundedCornerShape(14.dp)).padding(10.dp), contentAlignment = Alignment.Center) {
                    Text("💳", fontSize = 38.sp)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("БЕСКОНТАКТНАЯ ОПЛАТА", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("NFC в демо отключён", color = Muted, fontSize = 12.sp)
                    Text("Операция будет отклонена", color = Color(0xFFFF8B8B), fontSize = 11.sp)
                }
                Text("NFC", color = Sky, fontWeight = FontWeight.Black)
            }
            OutlinedButton(onClick = onNfc, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) {
                Text("ИМИТИРОВАТЬ NFC (ОТКЛОНЕНИЕ)", color = Color(0xFFFFA0A0), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Button(onClick = onManual, modifier = Modifier.fillMaxWidth().height(58.dp), shape = RoundedCornerShape(17.dp), colors = ButtonDefaults.buttonColors(containerColor = Green)) {
                Text("КАССИР: ОТМЕТИТЬ ВРУЧНУЮ", color = Navy, fontWeight = FontWeight.Black, fontSize = 13.sp)
            }
            Text("Ручная отметка не является подтверждением банка. Проверяйте поступление отдельно.", color = Muted, fontSize = 10.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun ReceiptScreen(amount: String, step: Int, onNew: () -> Unit) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        AnimatedVisibility(visible = step >= 2, enter = fadeIn(tween(500)) + scaleIn(), exit = fadeOut()) {
            Box(Modifier.size(112.dp).background(Color(0xFF123E3C), CircleShape).border(2.dp, Green, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Check, contentDescription = "Готово", tint = Green, modifier = Modifier.size(66.dp))
            }
        }
        if (step < 2) {
            CircularProgressIndicator(color = Sky, strokeWidth = 4.dp, modifier = Modifier.size(64.dp))
            Spacer(Modifier.height(24.dp))
            Text(if (step == 0) "ГОТОВИМ ЧЕК" else "ПЕЧАТЬ ЧЕКА…", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Демонстрационная анимация", color = Muted, fontSize = 12.sp)
        } else {
            Spacer(Modifier.height(26.dp))
            Text("ОТМЕТКА СОХРАНЕНА", color = Green, fontSize = 22.sp, fontWeight = FontWeight.Black)
            Text("Перевод отмечен кассиром вручную", color = Color.White, fontSize = 15.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            Surface(color = Color.White, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("TERMINAL NFC • DEMO", color = Navy, fontWeight = FontWeight.Black, fontSize = 16.sp)
                    HorizontalDivider(color = Color.LightGray)
                    Text("Сумма: $amount ₽", color = Navy, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text("Статус: ручная отметка", color = Color(0xFF247A53), fontSize = 13.sp)
                    Text("Не является банковским чеком или подтверждением платежа.", color = Color.DarkGray, fontSize = 11.sp)
                    HorizontalDivider(color = Color.LightGray)
                    Text("••••••••••••••••••••••••••••", color = Color.Gray)
                }
            }
            Spacer(Modifier.height(28.dp))
            Button(onClick = onNew, modifier = Modifier.fillMaxWidth().height(58.dp), shape = RoundedCornerShape(17.dp), colors = ButtonDefaults.buttonColors(containerColor = Green)) {
                Text("НОВЫЙ ПЛАТЁЖ", color = Navy, fontWeight = FontWeight.Black)
            }
        }
    }
}

private fun makeQr(value: String): Bitmap? = try {
    val matrix = MultiFormatWriter().encode(value, BarcodeFormat.QR_CODE, 600, 600)
    Bitmap.createBitmap(600, 600, Bitmap.Config.RGB_565).also { bitmap ->
        for (x in 0 until 600) for (y in 0 until 600) {
            bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
        }
    }
} catch (_: Exception) { null }
