package com.dileekey.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private val BgDark = Color(0xFF0B1120)
private val CardDark = Color(0xFF151F32)
private val AccentCyan = Color(0xFF38BDF8)
private val AccentGreen = Color(0xFF10B981)
private val TextMain = Color(0xFFF8FAFC)
private val TextSub = Color(0xFF94A3B8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = AccentCyan,
                    secondary = AccentGreen,
                    background = BgDark,
                    surface = CardDark,
                    onBackground = TextMain,
                    onSurface = TextMain
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = BgDark) {
                    SetupAndSettingsScreen()
                }
            }
        }
    }
}

@Composable
fun SetupAndSettingsScreen() {
    val context = LocalContext.current
    var testText by remember { mutableStateOf("") }

    var keyHeight by remember { mutableStateOf(KeyboardPrefs.getKeyHeightDp(context).toFloat()) }
    var fontSize by remember { mutableStateOf(KeyboardPrefs.getFontSizeSp(context)) }
    var themeIdx by remember { mutableStateOf(KeyboardPrefs.getThemeIndex(context)) }
    var showNumRow by remember { mutableStateOf(KeyboardPrefs.getShowNumberRow(context)) }
    var vibrate by remember { mutableStateOf(KeyboardPrefs.getVibrate(context)) }
    var sound by remember { mutableStateOf(KeyboardPrefs.getSound(context)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "DILEE KEY SETTINGS",
            color = AccentCyan,
            fontSize = 23.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = "සිංග්ලිශ් (Singlish) → සිංහල & English Keyboard",
            color = TextSub,
            fontSize = 13.sp
        )

        // Setup Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) },
                modifier = Modifier.weight(1f).height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgDark),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("1. Enable", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }

            Button(
                onClick = {
                    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                    imm.showInputMethodPicker()
                },
                modifier = Modifier.weight(1f).height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = BgDark),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Keyboard, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("2. Select", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }

        // Customization Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(CardDark)
                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("KEYBOARD CUSTOMIZATION", color = AccentCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)

            // Key Height Slider
            Text("Keyboard Size (Key Height): ${keyHeight.roundToInt()} dp", color = TextMain, fontSize = 13.sp)
            Slider(
                value = keyHeight,
                onValueChange = {
                    keyHeight = it
                    KeyboardPrefs.setKeyHeightDp(context, it.roundToInt())
                },
                valueRange = 44f..68f
            )

            // Font Size Slider
            Text("Letter Size: ${fontSize.roundToInt()} sp", color = TextMain, fontSize = 13.sp)
            Slider(
                value = fontSize,
                onValueChange = {
                    fontSize = it
                    KeyboardPrefs.setFontSizeSp(context, it)
                },
                valueRange = 14f..22f
            )

            // Theme Picker
            Text("Keyboard Theme:", color = TextMain, fontSize = 13.sp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KeyboardPrefs.themes.forEachIndexed { idx, theme ->
                    FilterChip(
                        selected = themeIdx == idx,
                        onClick = {
                            themeIdx = idx
                            KeyboardPrefs.setThemeIndex(context, idx)
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(Color(android.graphics.Color.parseColor(theme.accentHex)))
                            )
                        },
                        label = { Text(theme.name, fontSize = 12.sp) }
                    )
                }
            }

            // Toggles
            SettingToggle("Show Number Row (1–0)", showNumRow) {
                showNumRow = it
                KeyboardPrefs.setShowNumberRow(context, it)
            }
            SettingToggle("Vibration on Key Press", vibrate) {
                vibrate = it
                KeyboardPrefs.setVibrate(context, it)
            }
            SettingToggle("Key Click Sound", sound) {
                sound = it
                KeyboardPrefs.setSound(context, it)
            }
        }

        // Test box
        OutlinedTextField(
            value = testText,
            onValueChange = { testText = it },
            label = { Text("මෙතන type කරලා test කරන්න (Tap here)...") },
            modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp),
            maxLines = 4
        )
    }
}

@Composable
fun SettingToggle(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = TextMain, fontSize = 13.sp)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
