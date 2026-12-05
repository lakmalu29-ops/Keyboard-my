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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
                    SetupScreen()
                }
            }
        }
    }
}

@Composable
fun SetupScreen() {
    val context = LocalContext.current
    var testText by remember { mutableStateOf("") }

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
            text = "DILEE KEY",
            color = AccentCyan,
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Text(
            text = "සිංග්ලිශ් (Singlish) → සිංහල & English Keyboard",
            color = TextSub,
            fontSize = 13.sp
        )

        // Step 1
        Button(
            onClick = {
                context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = BgDark),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Settings, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("1. Enable Dilee Key in Settings", fontWeight = FontWeight.Bold)
        }

        // Step 2
        Button(
            onClick = {
                val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showInputMethodPicker()
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = BgDark),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Keyboard, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("2. Select Dilee Key Keyboard", fontWeight = FontWeight.Bold)
        }

        // Test box
        OutlinedTextField(
            value = testText,
            onValueChange = { testText = it },
            label = { Text("3. මෙතන type කරලා test කරන්න...") },
            modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
            maxLines = 5
        )

        // Quick Guide
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(CardDark)
                .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("Singlish Guide (උදාහරණ):", color = AccentCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text("• kohomada → කොහොමද", color = TextMain, fontSize = 13.sp)
            Text("• aayubowan → ආයුබෝවන්", color = TextMain, fontSize = 13.sp)
            Text("• machang → මචං", color = TextMain, fontSize = 13.sp)
            Text("• lassanayi → ලස්සනයි", color = TextMain, fontSize = 13.sp)
            Text("• thuthi → තුති  |  shrii → ශ්‍රී", color = TextMain, fontSize = 13.sp)
            Text("• Shift ඔබලා T, D, N, L වලින් මූර්ධජ (ට, ඩ, ණ, ළ) ගන්න", color = TextSub, fontSize = 12.sp)
        }
    }
}
