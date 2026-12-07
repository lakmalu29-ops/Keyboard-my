package com.dileekey.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Search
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
    var snowEffect by remember { mutableStateOf(KeyboardPrefs.getSnowEffect(context)) }

    var screenMode by remember { mutableStateOf("HOME") }
    BackHandler(enabled = screenMode != "HOME") { screenMode = "HOME" }
    var remoteTick by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        RemoteConfigManager.fetchAsync(context, force = true) {
            remoteTick++
        }
    }

    val appEnabled = remember(remoteTick) { RemoteConfigManager.isAppEnabled(context) }
    val disabledMsg = remember(remoteTick) { RemoteConfigManager.getDisabledMessage(context) }
    val noticeBanner = remember(remoteTick) { RemoteConfigManager.getNoticeBanner(context) }
    val latestVer = remember(remoteTick) { RemoteConfigManager.getLatestVersionCode(context) }
    val updateUrl = remember(remoteTick) { RemoteConfigManager.getUpdateUrl(context) }
    val updateMsg = remember(remoteTick) { RemoteConfigManager.getUpdateMessage(context) }
    val currentVer = remember {
        runCatching {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pInfo.longVersionCode.toInt() else @Suppress("DEPRECATION") pInfo.versionCode
        }.getOrDefault(1)
    }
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

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val json = WordPredictor.exportBackupJson(context)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "Word list backed up!", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Backup failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: "{}"
                val count = WordPredictor.importBackupJson(context, json)
                Toast.makeText(context, "Restored $count words!", Toast.LENGTH_SHORT).show()
            }.onFailure {
                Toast.makeText(context, "Restore failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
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
                if (screenMode != "HOME") {
                    IconButton(
                        onClick = { screenMode = "HOME" },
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
                        text = if (screenMode != "HOME") "D BOARD SETTINGS" else "D BOARD",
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

            if (!appEnabled) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF2A0F14))
                    .border(1.dp, Color(0xFFF87171), RoundedCornerShape(16.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("D Board Disabled", color = Color(0xFFF87171), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(disabledMsg, color = TextMain, fontSize = 14.sp)
            }
        } else if (screenMode == "HOME") {
            if (noticeBanner.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0F2942))
                        .border(1.dp, AccentCyan, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Text(noticeBanner, color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
            if (latestVer > currentVer && updateUrl.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0F2E22))
                        .border(1.dp, AccentGreen, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(updateMsg, color = TextMain, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(updateUrl)))
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGreen, contentColor = BgDark),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Update", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
                IconButton(
                    onClick = { screenMode = "SETTINGS" },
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

        if (screenMode == "HOME") {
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { screenMode = "WORDS" },
                    modifier = Modifier.weight(1f).height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = AccentCyan),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.List, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Word List", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }

                Button(
                    onClick = { screenMode = "GUIDE" },
                    modifier = Modifier.weight(1f).height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = AccentGreen),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Book, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("අකුරු සුවිය", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            Button(
                onClick = { screenMode = "SETTINGS" },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = TextMain),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Customize Keyboard (Theme, Photo, Size)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        } else if (screenMode == "WORDS") {
            PersonalWordListSection(
                onBackup = { exportBackupLauncher.launch("dileekey_words_backup.json") },
                onRestore = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) }
            )
        } else if (screenMode == "GUIDE") {
            SuwiyaGuideSection()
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
                    valueRange = 40f..62f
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
                    KeyboardPrefs.getAllThemes(context).forEachIndexed { idx, theme ->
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
                SettingToggle("Christmas Snowfall ❄️ (හිමතුහින)", snowEffect) {
                snowEffect = it
                KeyboardPrefs.setSnowEffect(context, it)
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


@Composable
fun PersonalWordListSection(
    onBackup: () -> Unit,
    onRestore: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(0) } // 0 = Sinhala, 1 = English
    var searchQuery by remember { mutableStateOf("") }
    var refreshTick by remember { mutableStateOf(0) }

    val siWords = remember(refreshTick) { WordPredictor.getPersonalWords(context, isSinhala = true) }
    val enWords = remember(refreshTick) { WordPredictor.getPersonalWords(context, isSinhala = false) }
    val activeList = if (selectedTab == 0) siWords else enWords
    val filtered = remember(activeList, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) activeList else activeList.filter { it.first.contains(q, ignoreCase = true) }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardDark)
            .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Backup & Restore Personal Words", color = AccentCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onBackup,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = AccentCyan),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Backup (.json)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onRestore,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B), contentColor = AccentGreen),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Restore", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                modifier = Modifier.weight(1f),
                label = { Text("Sinhala (${siWords.size})", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            )
            FilterChip(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                modifier = Modifier.weight(1f),
                label = { Text("English (${enWords.size})", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            )
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AccentCyan) },
            label = { Text("වචන සොයන්න (Search)...", color = TextSub, fontSize = 12.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AccentCyan,
                unfocusedBorderColor = Color(0xFF334155),
                focusedTextColor = TextMain,
                unfocusedTextColor = TextMain
            ),
            shape = RoundedCornerShape(10.dp)
        )

        if (filtered.isEmpty()) {
            Text(
                text = "තවම save වුණු වචන නැහැ. Keyboard එකෙන් ටයිප් කරද්දී වචන ඉබේම save වෙනවා.",
                color = TextSub,
                fontSize = 12.sp,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                filtered.take(200).forEach { (word, count) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0F172A))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(word, color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            Text("Used: $count", color = TextSub, fontSize = 11.sp)
                        }
                        IconButton(
                            onClick = {
                                WordPredictor.removePersonalWord(context, word)
                                refreshTick++
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFF87171), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SuwiyaGuideSection() {
    val sections = listOf(
        "අ, ආ, ඇ, ඈ, ඉ, ඊ, උ, ඌ, ඍ, ඎ, එ, ඒ, ඓ, ඔ, ඕ, ඖ" to listOf(
            "අ" to "a", "ආ" to "aa", "ඇ" to "A", "ඈ" to "Aa, AA",
            "ඉ" to "i", "ඊ" to "ii", "උ" to "u", "ඌ" to "uu",
            "ඍ" to "R", "ඎ" to "Ru", "එ" to "e", "ඒ" to "ee",
            "ඓ" to "ai", "ඔ" to "o", "ඕ" to "oo", "ඖ" to "au, ou"
        ),
        "ක, ග, ච, ජ, ට, ඩ, ත, ද, න, ණ, ප, බ, ම, ය, ර, ල, ළ, ව, ස, ශ, ෂ, හ, ෆ" to listOf(
            "ක" to "ka", "ග" to "ga", "ච" to "cha", "ජ" to "ja",
            "ට" to "ta", "ඩ" to "da", "ත" to "tha", "ද" to "dha",
            "න" to "na", "ණ" to "Na", "ප" to "pa", "බ" to "ba",
            "ම" to "ma", "ය" to "ya", "ර" to "ra", "ල" to "la",
            "ළ" to "La", "ව" to "wa, va", "ස" to "sa", "ශ" to "sha",
            "ෂ" to "Sa, Sha", "හ" to "ha", "ෆ" to "fa"
        ),
        "ඛ, ඝ, ඡ, ඣ, ඨ, ඪ, ථ, ධ, ඵ, භ" to listOf(
            "ඛ" to "kha", "ඝ" to "gha", "ඡ" to "chha", "ඣ" to "Ja, jha",
            "ඨ" to "Ta", "ඪ" to "Da", "ථ" to "thha, Th", "ධ" to "dhha, Dh",
            "ඵ" to "pha", "භ" to "bha"
        ),
        "ඟ, ඦ, ඬ, ඳ, ඤ, ඥ, ඹ, ළු" to listOf(
            "ඟ" to "zga, nng", "ඦ" to "zja, nnj", "ඬ" to "zda, nnd", "ඳ" to "zdha, nndh",
            "ඤ" to "zka, kn", "ඥ" to "zha, gn", "ඹ" to "Ba, mmb", "ළු" to "Lu"
        ),
        "ක, කා, කැ, කෑ, කි, කී, කු, කූ, කෘ, කෲ, කෙ, කේ, කෛ, කො, කෝ, කෞ, කඃ, කං, ක්‍ය, ක්‍ර" to listOf(
            "ක" to "ka", "කා" to "kaa", "කැ" to "kA", "කෑ" to "kAa, kAA",
            "කි" to "ki", "කී" to "kii", "කු" to "ku", "කූ" to "kuu",
            "කෘ" to "kRu", "කෲ" to "kRuu", "කෙ" to "ke", "කේ" to "kee",
            "කෛ" to "kai", "කො" to "ko", "කෝ" to "koo", "කෞ" to "kau",
            "කඃ" to "kaH", "කං" to "kax, kazn", "කඞ" to "kaX",
            "ක්‍ය" to "kya", "ක්‍ර" to "kra"
        )
    )

    var expandedIdx by remember { mutableStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardDark)
            .border(1.dp, Color(0xFF1E293B), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("ශබ්දානුකූල අකුරු සුවිය", color = AccentCyan, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text("යතුරු කළ යුතු ආකාරය දැනගැනීමට අවශ්‍ය අකුරු පේළිය තෝරන්න.", color = TextSub, fontSize = 12.sp)

        sections.forEachIndexed { idx, (title, rows) ->
            val isOpen = expandedIdx == idx
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0F172A))
                    .border(1.dp, if (isOpen) AccentCyan else Color(0xFF1E293B), RoundedCornerShape(10.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandedIdx = if (isOpen) -1 else idx }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(title, color = TextMain, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text(if (isOpen) "▲" else "▼", color = AccentCyan, fontSize = 12.sp)
                }

                if (isOpen) {
                    Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp)) {
                        rows.forEach { (si, en) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(si, color = AccentCyan, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.4f))
                                Text(en, color = TextMain, fontSize = 14.sp, modifier = Modifier.weight(0.6f))
                            }
                        }
                    }
                }
            }
        }
    }
}
