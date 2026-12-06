package com.dileekey.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.FileOutputStream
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
    var keyOpacity by remember { mutableStateOf(KeyboardPrefs.getKeyOpacityPercent(context).toFloat()) }
    var themeIdx by remember { mutableStateOf(KeyboardPrefs.getThemeIndex(context)) }
    var fontColorHex by remember { mutableStateOf(KeyboardPrefs.getFontColorHex(context)) }
    var hasBgPhoto by remember { mutableStateOf(KeyboardPrefs.getBgImageFile(context).exists()) }
    var showNumRow by remember { mutableStateOf(KeyboardPrefs.getShowNumberRow(context)) }
    var vibrate by remember { mutableStateOf(KeyboardPrefs.getVibrate(context)) }
    var sound by remember { mutableStateOf(KeyboardPrefs.getSound(context)) }
    var autoCorrect by remember { mutableStateOf(KeyboardPrefs.getAutoCorrect(context)) }
    var showSuggestions by remember { mutableStateOf(KeyboardPrefs.getShowSuggestions(context)) }

    var showSettings by remember { mutableStateOf(false) }
    var pendingCropBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (raw != null) {
                    val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size)
                    if (bmp != null) {
                        pendingCropBitmap = bmp
                    }
                }
            }.onFailure {
                Toast.makeText(context, "Could not load photo", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showSettings) {
                    IconButton(
                        onClick = { showSettings = false },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1E293B))
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = AccentCyan)
                    }
                    Spacer(Modifier.width(10.dp))
                }
                Column {
                    Text(
                        text = if (showSettings) "KEYBOARD SETTINGS" else "DILEE KEY",
                        color = AccentCyan,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "සිංග්ලිශ් (Singlish) → සිංහල & English Keyboard",
                        color = TextSub,
                        fontSize = 12.sp
                    )
                }
            }

            if (!showSettings) {
                IconButton(
                    onClick = { showSettings = true },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1E293B))
                        .border(1.5.dp, AccentCyan, CircleShape)
                ) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings", tint = AccentCyan)
                }
            }
        }

        if (!showSettings) {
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

            OutlinedTextField(
                value = testText,
                onValueChange = { testText = it },
                label = { Text("මෙතන tap කරලා test කරන්න...", color = AccentCyan, fontSize = 12.sp) },
                modifier = Modifier.fillMaxWidth().height(110.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AccentCyan,
                    unfocusedBorderColor = Color(0xFF334155),
                    focusedTextColor = TextMain,
                    unfocusedTextColor = TextMain
                ),
                shape = RoundedCornerShape(12.dp)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CardDark)
                    .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("SINGLISH QUICK GUIDE", color = AccentCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("• kohomadha → කොහොමද  |  indhiyaa → ඉන්දියා", color = TextMain, fontSize = 12.sp)
                Text("• machang → මචං  |  karunaa → කරුනා", color = TextMain, fontSize = 12.sp)
                Text("• Shift+a (A) → ඇ / ැ  |  nndh → ඳ  |  nng → ඟ", color = TextMain, fontSize = 12.sp)
                Text("• Shift+T, D, N, L → ඨ, ඪ, ණ, ළ", color = TextSub, fontSize = 12.sp)
            }

            Button(
                onClick = { showSettings = true },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = AccentCyan),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Customize Keyboard (Theme, Photo, Size)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CardDark)
                    .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("KEYBOARD CUSTOMIZATION (LIVE)", color = AccentCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)

                Text("Keyboard Size (Key Height): ${keyHeight.roundToInt()} dp", color = TextMain, fontSize = 13.sp)
                Slider(
                    value = keyHeight,
                    onValueChange = {
                        keyHeight = it
                        KeyboardPrefs.setKeyHeightDp(context, it.roundToInt())
                    },
                    valueRange = 44f..68f
                )

                Text("Letter Size: ${fontSize.roundToInt()} sp", color = TextMain, fontSize = 13.sp)
                Slider(
                    value = fontSize,
                    onValueChange = {
                        fontSize = it
                        KeyboardPrefs.setFontSizeSp(context, it)
                    },
                    valueRange = 14f..22f
                )

                Text("Key Transparency / Brightness (Photo BG): ${keyOpacity.roundToInt()}%", color = TextMain, fontSize = 13.sp)
                Slider(
                    value = keyOpacity,
                    onValueChange = {
                        keyOpacity = it
                        KeyboardPrefs.setKeyOpacityPercent(context, it.roundToInt())
                    },
                    valueRange = 0f..100f
                )

                Text("Background Photo (Gallery):", color = TextMain, fontSize = 13.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { photoPicker.launch("image/*") },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = AccentCyan),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick & Crop Photo", fontSize = 13.sp)
                    }
                    if (hasBgPhoto) {
                        OutlinedButton(
                            onClick = {
                                KeyboardPrefs.clearBgImage(context)
                                hasBgPhoto = false
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Remove", color = Color(0xFFF87171), fontSize = 13.sp)
                        }
                    }
                }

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

                Text("Font Color (Letters):", color = TextMain, fontSize = 13.sp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KeyboardPrefs.fontColorOptions.forEach { (name, hex) ->
                        FilterChip(
                            selected = fontColorHex == hex,
                            onClick = {
                                fontColorHex = hex
                                KeyboardPrefs.setFontColorHex(context, hex)
                            },
                            leadingIcon = if (hex.isNotEmpty()) {
                                {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(Color(android.graphics.Color.parseColor(hex)))
                                            .border(1.dp, Color.Gray, CircleShape)
                                    )
                                }
                            } else null,
                            label = { Text(name, fontSize = 12.sp) }
                        )
                    }
                }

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
                SettingToggle("Word Suggestions (නිතර වචන)", showSuggestions) {
                    showSuggestions = it
                    KeyboardPrefs.setShowSuggestions(context, it)
                }
                SettingToggle("Sinhala Auto-Correct on Space", autoCorrect) {
                    autoCorrect = it
                    KeyboardPrefs.setAutoCorrect(context, it)
                }
                OutlinedButton(
                    onClick = {
                        WordPredictor.clearLearned(context)
                        Toast.makeText(context, "Saved word history cleared", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Clear Learned Words", color = TextSub, fontSize = 12.sp)
                }
            }

            OutlinedTextField(
                value = testText,
                onValueChange = { testText = it },
                label = { Text("මෙතන tap කරලා live test කරන්න...") },
                modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp),
                maxLines = 4
            )
        }

        }

    val cropBmp = pendingCropBitmap
    if (cropBmp != null) {
        CropPhotoDialog(
            bitmap = cropBmp,
            onDismiss = { pendingCropBitmap = null },
            onConfirm = { cropped ->
                runCatching {
                    val maxW = 1080
                    val finalBmp = if (cropped.width > maxW) {
                        val ratio = maxW.toFloat() / cropped.width
                        Bitmap.createScaledBitmap(cropped, maxW, (cropped.height * ratio).toInt().coerceAtLeast(1), true)
                    } else cropped
                    FileOutputStream(KeyboardPrefs.getBgImageFile(context)).use { out ->
                        finalBmp.compress(Bitmap.CompressFormat.JPEG, 88, out)
                    }
                    KeyboardPrefs.notifyBgImageChanged(context)
                    hasBgPhoto = true
                    Toast.makeText(context, "Photo cropped & applied!", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, "Failed to save crop", Toast.LENGTH_SHORT).show()
                }
                pendingCropBitmap = null
            }
        )
    }
}

@Composable
fun CropPhotoDialog(
    bitmap: Bitmap,
    onDismiss: () -> Unit,
    onConfirm: (Bitmap) -> Unit
) {
    var zoom by remember { mutableStateOf(1f) }
    var offsetX by remember { mutableStateOf(0f) }
    var offsetY by remember { mutableStateOf(0f) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    val imgBmp = remember(bitmap) { bitmap.asImageBitmap() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Crop Keyboard Background", fontSize = 17.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("ඇඟිල්ලෙන් drag කරලා zoom කරලා ඕන කොටස හදාගන්න:", fontSize = 12.sp, color = TextSub)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black)
                        .border(2.dp, AccentCyan, RoundedCornerShape(10.dp))
                        .clipToBounds()
                        .onSizeChanged { boxSize = it }
                        .pointerInput(bitmap) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val bw = boxSize.width.toFloat().coerceAtLeast(1f)
                                val bh = boxSize.height.toFloat().coerceAtLeast(1f)
                                val baseScale = maxOf(bw / bitmap.width, bh / bitmap.height)
                                val totalScale = baseScale * zoom
                                val maxOx = ((bitmap.width * totalScale - bw) / 2f).coerceAtLeast(0f)
                                val maxOy = ((bitmap.height * totalScale - bh) / 2f).coerceAtLeast(0f)
                                offsetX = (offsetX + dragAmount.x).coerceIn(-maxOx, maxOx)
                                offsetY = (offsetY + dragAmount.y).coerceIn(-maxOy, maxOy)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = imgBmp,
                        contentDescription = "Crop preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = zoom,
                                scaleY = zoom,
                                translationX = offsetX,
                                translationY = offsetY
                            )
                    )
                }

                Text("Zoom: ${String.format("%.1f", zoom)}x", fontSize = 12.sp, color = TextMain)
                Slider(
                    value = zoom,
                    onValueChange = { newZoom ->
                        zoom = newZoom
                        val bw = boxSize.width.toFloat().coerceAtLeast(1f)
                        val bh = boxSize.height.toFloat().coerceAtLeast(1f)
                        val baseScale = maxOf(bw / bitmap.width, bh / bitmap.height)
                        val totalScale = baseScale * zoom
                        val maxOx = ((bitmap.width * totalScale - bw) / 2f).coerceAtLeast(0f)
                        val maxOy = ((bitmap.height * totalScale - bh) / 2f).coerceAtLeast(0f)
                        offsetX = offsetX.coerceIn(-maxOx, maxOx)
                        offsetY = offsetY.coerceIn(-maxOy, maxOy)
                    },
                    valueRange = 1f..3f
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val bw = boxSize.width.toFloat().coerceAtLeast(1f)
                val bh = boxSize.height.toFloat().coerceAtLeast(1f)
                val baseScale = maxOf(bw / bitmap.width, bh / bitmap.height)
                val totalScale = baseScale * zoom
                val cropW = (bw / totalScale).roundToInt().coerceIn(1, bitmap.width)
                val cropH = (bh / totalScale).roundToInt().coerceIn(1, bitmap.height)
                val cropX = ((bitmap.width - cropW) / 2f - offsetX / totalScale)
                    .roundToInt().coerceIn(0, bitmap.width - cropW)
                val cropY = ((bitmap.height - cropH) / 2f - offsetY / totalScale)
                    .roundToInt().coerceIn(0, bitmap.height - cropH)
                val cropped = Bitmap.createBitmap(bitmap, cropX, cropY, cropW, cropH)
                onConfirm(cropped)
            }) {
                Text("Save Crop")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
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
