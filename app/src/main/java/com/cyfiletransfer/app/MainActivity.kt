
package com.cyfiletransfer.app

import androidx.compose.ui.res.painterResource
import android.os.Bundle
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.delay
import android.content.Intent
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private val Blue = Color(0xFF2563EB)

private val LightColors = lightColorScheme(
    primary = Blue,
    onPrimary = Color.White,
    background = Color(0xFFF3F5F9),
    surface = Color.White,
    surfaceVariant = Color(0xFFE8EDF5),
    onBackground = Color(0xFF172033),
    onSurface = Color(0xFF172033),
    onSurfaceVariant = Color(0xFF64748B)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF081426),
    background = Color(0xFF0B1120),
    surface = Color(0xFF151F30),
    surfaceVariant = Color(0xFF202C40),
    onBackground = Color(0xFFE8EDF5),
    onSurface = Color(0xFFE8EDF5),
    onSurfaceVariant = Color(0xFF9AAAC0)
)



class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            CyFileTransferTheme {
                CyFileTransferApp()
            }
        }

        lifecycleScope.launch {
            val success = withContext(Dispatchers.IO) {
                FileStorage.ensureFolder(this@MainActivity)
            }

            if (!success) {
                Toast.makeText(
                    this@MainActivity,
                    "Не удалось создать папку PhoneTransfer",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}


@Composable
fun CyFileTransferTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()

    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        content = content
    )
}

private enum class AppScreen {
    HOME, FILES
}

@Composable
fun CyFileTransferApp() {
    var currentScreen by remember { mutableStateOf(AppScreen.HOME) }

    BackHandler(enabled = currentScreen != AppScreen.HOME) {
        currentScreen = AppScreen.HOME
    }

    when (currentScreen) {
        AppScreen.HOME -> HomeScreen(
            onOpenFiles = { currentScreen = AppScreen.FILES },
        )

        AppScreen.FILES -> FilesScreen(
            onBack = { currentScreen = AppScreen.HOME }
        )
}
}

@Composable
fun HomeScreen(onOpenFiles: () -> Unit) {
    val firstFileFocusRequester = remember { FocusRequester() }
    val colors = MaterialTheme.colorScheme
    val context = androidx.compose.ui.platform.LocalContext.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        val isTV = maxWidth >= 700.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = if (isTV) 48.dp else 20.dp,
                    vertical = if (isTV) 32.dp else 24.dp
                ),
            verticalArrangement = Arrangement.spacedBy(
                if (isTV) 26.dp else 20.dp
            )
        ) {
            // MAIN CARDS

            if (isTV) {
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    ServerCard(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        isTV = true,
                        rightFocusRequester = firstFileFocusRequester
                    )

                    FilesCard(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        isTV = true,
                        onClick = onOpenFiles,
                        firstFileFocusRequester = firstFileFocusRequester
                    )
                }
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ServerCard(isTV = false)

                    FilesCard(
                        isTV = false,
                        onClick = onOpenFiles
                    )
                }
            }
            Text(
                "Папка: PhoneTransfer",
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.End,
                color = colors.onSurfaceVariant,
                fontSize = 10.sp
            )
}
    }
}

@Composable
fun ServerCard(
    modifier: Modifier = Modifier,
    isTV: Boolean,
    rightFocusRequester: FocusRequester? = null
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }

    var isRunning by remember { mutableStateOf(LocalHttpServer.isRunning()) }
    var isStarting by remember { mutableStateOf(false) }
    var ipAddress by remember {
        mutableStateOf(if (isRunning) LocalHttpServer.getLocalIpAddress() else null)
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var focused by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(350)
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            val running = withContext(Dispatchers.IO) {
                LocalHttpServer.isRunning()
            }
            isRunning = running
            ipAddress = if (running) LocalHttpServer.getLocalIpAddress() else null
            delay(1000)
        }
    }

    val url = ipAddress?.let { "http://$it:${LocalHttpServer.getPort()}" }

    val toggleServer: () -> Unit = {
        if (!isStarting) {
            isStarting = true
            errorMessage = null

            scope.launch {
                try {
                    if (isRunning) {
                        val stopIntent = Intent(context, FileServerService::class.java).apply {
                            action = FileServerService.ACTION_STOP
                        }
                        context.startService(stopIntent)
                        isRunning = false
                        ipAddress = null
                    } else {
                        val serviceIntent = Intent(context, FileServerService::class.java)
                        ContextCompat.startForegroundService(context, serviceIntent)
                        delay(900)

                        isRunning = LocalHttpServer.isRunning()
                        ipAddress = if (isRunning) {
                            LocalHttpServer.getLocalIpAddress()
                        } else {
                            null
                        }

                        if (!isRunning) {
                            errorMessage = "Не удалось запустить сервер. Проверьте порт 1111."
                        } else if (ipAddress == null) {
                            errorMessage = "Сервер запущен, но IP-адрес не найден."
                        }
                    }
                } catch (e: Exception) {
                    errorMessage = "Ошибка: ${e.message}"
                } finally {
                    isStarting = false
                }
            }
        }
    }

    val qrBitmap = remember(url) {
        if (url == null) {
            null
        } else {
            val size = 400
            val matrix = QRCodeWriter().encode(
                url,
                BarcodeFormat.QR_CODE,
                size,
                size
            )
            Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { bitmap ->
                for (x in 0 until size) {
                    for (y in 0 until size) {
                        bitmap.setPixel(
                            x,
                            y,
                            if (matrix[x, y]) android.graphics.Color.BLACK
                            else android.graphics.Color.WHITE
                        )
                    }
                }
            }
        }
    }

    Card(
        onClick = { toggleServer() },
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (isTV) 250.dp else 190.dp)
            .focusProperties {
                if (rightFocusRequester != null) right = rightFocusRequester
            }
            .focusRequester(focusRequester)
            .onFocusChanged { focused = it.isFocused }
            .then(
                if (focused) Modifier.border(
                    3.dp,
                    colors.primary,
                    RoundedCornerShape(22.dp)
                ) else Modifier
            ),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (isTV) 6.dp else 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isTV) 0.dp else 8.dp)
        ) {
            Image(
                painter = painterResource(
                    id = if (isRunning) R.drawable.power_on else R.drawable.power_off
                ),
                contentDescription = if (isRunning) "Выключить сервер" else "Включить сервер",
                modifier = Modifier.size(if (isTV) 80.dp else 96.dp)
            )

            Text(
                when {
                    isStarting -> "Подождите..."
                    isRunning -> "Сервер включён"
                    else -> "Нажмите OK, чтобы включить"
                },
                color = if (isRunning) colors.primary else colors.onSurface,
                fontSize = if (isTV) 22.sp else 14.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )

            if (isRunning && url != null) {
                Text(
                    "Отсканируйте QR-код камерой телефона",
                    color = colors.onSurfaceVariant,
                    fontSize = if (isTV) 12.sp else 10.sp,
                    textAlign = TextAlign.Center
                )

                if (qrBitmap != null) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "QR-код для подключения",
                            modifier = Modifier
                                .size(if (isTV) 230.dp else 190.dp)
                                .padding(7.dp)
                        )
                    }
                }

                Text(
                    "Или введите этот адрес в браузере телефона",
                    color = colors.onSurfaceVariant,
                    fontSize = if (isTV) 12.sp else 10.sp,
                    textAlign = TextAlign.Center
                )

                Text(
                    url,
                    color = colors.primary,
                    fontSize = if (isTV) 22.sp else 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }

            errorMessage?.let {
                Text(
                    it,
                    color = colors.error,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private data class UploadProgressUi(
    val fileName: String,
    val loaded: Long,
    val total: Long,
    val speed: Double,
    val remaining: Long
) {
    val percent: Int
        get() = if (total > 0) ((loaded * 100) / total).toInt().coerceIn(0, 100) else 0

    val fraction: Float
        get() = if (total > 0) (loaded.toFloat() / total).coerceIn(0f, 1f) else 0f
}

private fun readUploadProgressUi(): UploadProgressUi? {
    return try {
        val data = LocalHttpServer.getUploadProgressSnapshot()

        if (data.optString("status") != "uploading") return null

        val updatedAt = data.optLong("updatedAt", 0L)
        if (updatedAt == 0L || System.currentTimeMillis() - updatedAt > 5000L) {
            return null
        }

        UploadProgressUi(
            fileName = data.optString("fileName", "Загрузка файла"),
            loaded = data.optLong("loaded", 0L).coerceAtLeast(0L),
            total = data.optLong("total", 0L).coerceAtLeast(0L),
            speed = data.optDouble("speed", 0.0).coerceAtLeast(0.0),
            remaining = data.optLong("remaining", 0L).coerceAtLeast(0L)
        )
    } catch (_: Exception) {
        null
    }
}

private fun formatUploadSize(bytes: Long): String {
    return when {
        bytes < 1024 -> "$bytes Б"
        bytes < 1024L * 1024L -> String.format("%.1f КБ", bytes / 1024.0)
        bytes < 1024L * 1024L * 1024L ->
            String.format("%.1f МБ", bytes / (1024.0 * 1024.0))
        else -> String.format("%.2f ГБ", bytes / (1024.0 * 1024.0 * 1024.0))
    }
}

@Composable
private fun UploadProgressRow(
    progress: UploadProgressUi,
    isTV: Boolean
) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                colors.primary.copy(alpha = 0.07f),
                RoundedCornerShape(10.dp)
            )
            .padding(
                horizontal = if (isTV) 10.dp else 7.dp,
                vertical = if (isTV) 12.dp else 8.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .background(
                    colors.primary.copy(alpha = 0.14f),
                    RoundedCornerShape(8.dp)
                )
                .padding(
                    horizontal = if (isTV) 9.dp else 6.dp,
                    vertical = if (isTV) 8.dp else 5.dp
                )
        ) {
            Text(
                "ЗАГР",
                color = colors.primary,
                fontSize = if (isTV) 11.sp else 9.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                progress.fileName,
                fontSize = if (isTV) 17.sp else 12.sp,
                color = colors.onSurface,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )

            LinearProgressIndicator(
                progress = { progress.fraction },
                modifier = Modifier.fillMaxWidth(),
                color = colors.primary,
                trackColor = colors.surfaceVariant
            )

            Text(
                "${progress.percent}%  •  ${formatUploadSize(progress.speed.toLong())}/с  •  осталось ${progress.remaining} с",
                fontSize = if (isTV) 13.sp else 10.sp,
                color = colors.onSurfaceVariant,
                maxLines = 2
            )

            Text(
                "${formatUploadSize(progress.loaded)} из ${formatUploadSize(progress.total)}",
                fontSize = if (isTV) 12.sp else 9.sp,
                color = colors.onSurfaceVariant
            )
        }
    }
}
@Composable
fun FilesCard(
    modifier: Modifier = Modifier,
    isTV: Boolean,
    onClick: () -> Unit,
    firstFileFocusRequester: FocusRequester? = null
) {
    val colors = MaterialTheme.colorScheme
    val context = androidx.compose.ui.platform.LocalContext.current
    var uploadProgress by remember { mutableStateOf<UploadProgressUi?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            uploadProgress = withContext(Dispatchers.IO) {
                readUploadProgressUi()
            }
            delay(400)
        }
    }

    var files by remember { mutableStateOf<List<StoredFile>>(emptyList()) }
    var focusedFile by remember { mutableStateOf<String?>(null) }
    var viewAllFocused by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            files = withContext(Dispatchers.IO) {
                FileStorage.getFiles(context)
            }.sortedByDescending { it.lastModified }
            delay(1500)
        }
    }

    val recentFiles = files.take(5)

    fun formatSize(bytes: Long): String {
        return when {
            bytes < 1024 -> "$bytes Б"
            bytes < 1024 * 1024 -> String.format("%.1f КБ", bytes / 1024.0)
            bytes < 1024L * 1024L * 1024L ->
                String.format("%.1f МБ", bytes / (1024.0 * 1024.0))
            else -> String.format("%.2f ГБ", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }

    fun getFileType(name: String): String {
        return when (name.substringAfterLast(".", "").lowercase()) {
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "svg", "heic" -> "IMG"
            "mp4", "mkv", "avi", "mov", "wmv", "webm", "m4v" -> "VIDEO"
            "mp3", "wav", "flac", "aac", "ogg", "m4a", "wma" -> "AUDIO"
            "pdf" -> "PDF"
            "doc", "docx", "odt", "rtf" -> "DOC"
            "xls", "xlsx", "csv", "ods" -> "XLS"
            "ppt", "pptx", "odp" -> "PPT"
            "zip", "rar", "7z", "tar", "gz" -> "ZIP"
            "txt", "log", "md" -> "TXT"
            "apk", "aab" -> "APK"
            else -> "FILE"
        }
    }

    fun openFile(file: StoredFile) {
        try {
            val targetFile = java.io.File(FileStorage.getFolder(context), file.name)

            if (!targetFile.isFile) {
                Toast.makeText(context, "Файл не найден", Toast.LENGTH_LONG).show()
                return
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                targetFile
            )

            val isApk = file.name.endsWith(".apk", ignoreCase = true)

            if (
                isApk &&
                android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                Toast.makeText(
                    context,
                    "Разреши установку приложений и повторно нажми на APK",
                    Toast.LENGTH_LONG
                ).show()

                val settingsIntent = Intent(
                    android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES
                ).apply {
                    data = android.net.Uri.parse("package:${context.packageName}")
                }

                context.startActivity(settingsIntent)
                return
            }

            val extension = file.name.substringAfterLast(".", "").lowercase()
            val mimeType = if (isApk) {
                "application/vnd.android.package-archive"
            } else {
                MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "*/*"
            }

            val intent = Intent(
                if (isApk) Intent.ACTION_INSTALL_PACKAGE else Intent.ACTION_VIEW
            ).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            context.startActivity(intent)

        } catch (_: android.content.ActivityNotFoundException) {
            Toast.makeText(
                context,
                "Не удалось запустить установщик или приложение для открытия файла",
                Toast.LENGTH_LONG
            ).show()
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Ошибка открытия файла: ${e.message ?: "неизвестная ошибка"}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (isTV) Modifier.fillMaxHeight() else Modifier.heightIn(min = 190.dp)),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = colors.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (isTV) 26.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (isTV) 8.dp else 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Последние файлы",
                    modifier = Modifier.weight(1f),
                    fontSize = if (isTV) 22.sp else 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface
                )
                Box(
                    modifier = Modifier
                        .onFocusChanged { viewAllFocused = it.isFocused }
                        .background(
                            if (viewAllFocused) colors.primary.copy(alpha = 0.14f)
                            else colors.surfaceVariant,
                            RoundedCornerShape(8.dp)
                        )
                        .border(
                            width = if (viewAllFocused) 2.dp else 0.dp,
                            color = if (viewAllFocused) colors.primary
                            else Color.Transparent,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable(onClick = onClick)
                        .padding(
                            horizontal = if (isTV) 12.dp else 9.dp,
                            vertical = if (isTV) 7.dp else 5.dp
                        )
                ) {
                    Text(
                        "Весь список",
                        color = colors.onSurface,
                        fontWeight = FontWeight.Medium,
                        fontSize = if (isTV) 13.sp else 10.sp
                    )
                }
            }

            uploadProgress?.let {
                UploadProgressRow(progress = it, isTV = isTV)
            }

            if (recentFiles.isEmpty() && uploadProgress == null) {
                Text(
                    "Файлов пока нет",
                    modifier = Modifier.padding(vertical = 14.dp),
                    fontSize = if (isTV) 18.sp else 12.sp,
                    color = colors.onSurfaceVariant
                )
            } else {
                recentFiles.forEachIndexed { index, file ->
                    var rowFocused by remember(file.name) {
                        mutableStateOf(false)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (index == 0 && firstFileFocusRequester != null)
                                    Modifier.focusRequester(firstFileFocusRequester)
                                else Modifier
                            )
                            .onFocusChanged { rowFocused = it.isFocused }
                            .background(
                                if (rowFocused) colors.primary.copy(alpha = 0.14f)
                                else Color.Transparent,
                                RoundedCornerShape(10.dp)
                            )
                            .border(
                                width = if (rowFocused) 2.dp else 0.dp,
                                color = if (rowFocused) colors.primary
                                else Color.Transparent,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { openFile(file) }
                            .padding(
                                horizontal = if (isTV) 10.dp else 7.dp,
                                vertical = if (isTV) 13.dp else 5.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .background(
                                    colors.primary.copy(alpha = 0.14f),
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(
                                    horizontal = if (isTV) 9.dp else 6.dp,
                                    vertical = if (isTV) 8.dp else 5.dp
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                getFileType(file.name),
                                color = colors.primary,
                                fontSize = if (isTV) 12.sp else 9.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                file.name,
                                fontSize = if (isTV) 18.sp else 12.sp,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )

                            Text(
                                "${formatSize(file.size)}  •  ${
                                    android.text.format.DateFormat.format(
                                        "dd.MM HH:mm",
                                        file.lastModified
                                    )
                                }",
                                fontSize = if (isTV) 14.sp else 10.sp,
                                color = colors.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }


        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FilesScreen(onBack: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()

    var files by remember { mutableStateOf<List<StoredFile>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var refreshKey by remember { mutableStateOf(0) }
    var selectedFile by remember { mutableStateOf<StoredFile?>(null) }
    var ignoreNextMenuClick by remember { mutableStateOf(false) }
    var fileToDelete by remember { mutableStateOf<StoredFile?>(null) }
    val firstFileFocusRequester = remember { FocusRequester() }
    var uploadProgress by remember { mutableStateOf<UploadProgressUi?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            uploadProgress = withContext(Dispatchers.IO) {
                readUploadProgressUi()
            }

            files = withContext(Dispatchers.IO) {
                FileStorage.getFiles(context)
            }

            delay(700)
        }
    }

    LaunchedEffect(isLoading, files) {
        if (!isLoading && files.isNotEmpty()) {
            delay(100L)
            firstFileFocusRequester.requestFocus()
        }
    }
    LaunchedEffect(refreshKey) {
        isLoading = true
        files = withContext(Dispatchers.IO) {
            FileStorage.getFiles(context)
        }
        isLoading = false
    }

    fun openFile(file: StoredFile) {
        try {
            val targetFile = java.io.File(FileStorage.getFolder(context), file.name)

            if (!targetFile.isFile) {
                Toast.makeText(context, "Файл не найден", Toast.LENGTH_LONG).show()
                return
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                targetFile
            )

            val isApk = file.name.endsWith(".apk", ignoreCase = true)

            if (
                isApk &&
                android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
                !context.packageManager.canRequestPackageInstalls()
            ) {
                Toast.makeText(
                    context,
                    "Разреши установку приложений и повторно нажми на APK",
                    Toast.LENGTH_LONG
                ).show()

                val settingsIntent = Intent(
                    android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES
                ).apply {
                    data = android.net.Uri.parse("package:${context.packageName}")
                }

                context.startActivity(settingsIntent)
                return
            }

            val extension = file.name.substringAfterLast(".", "").lowercase()
            val mimeType = if (isApk) {
                "application/vnd.android.package-archive"
            } else {
                MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "*/*"
            }

            val intent = Intent(
                if (isApk) Intent.ACTION_INSTALL_PACKAGE else Intent.ACTION_VIEW
            ).apply {
                setDataAndType(uri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            context.startActivity(intent)

        } catch (_: android.content.ActivityNotFoundException) {
            Toast.makeText(
                context,
                "Не удалось запустить установщик или приложение для открытия файла",
                Toast.LENGTH_LONG
            ).show()
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Ошибка открытия файла: ${e.message ?: "неизвестная ошибка"}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        val isTV = maxWidth >= 700.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = if (isTV) 48.dp else 20.dp,
                    vertical = if (isTV) 32.dp else 24.dp
                )
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onBack,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("←  Назад")
                }

                Spacer(Modifier.width(20.dp))

                Text(
                    "Мои файлы",
                    modifier = Modifier.weight(1f),
                    fontSize = if (isTV) 29.sp else 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onBackground
                )

                TextButton(onClick = { refreshKey++ }) {
                    Text("Обновить")
                }
            }

            Spacer(Modifier.height(20.dp))

            Text(
                "Хранилище приложения / PhoneTransfer",
                fontSize = if (isTV) 16.sp else 13.sp,
                color = colors.onSurfaceVariant
            )

            Spacer(Modifier.height(12.dp))

            Text(
                "Файлов: ${files.size}",
                fontSize = 13.sp,
                color = colors.onSurfaceVariant
            )

            Spacer(Modifier.height(16.dp))

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (files.isEmpty() && uploadProgress == null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = colors.surface
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(if (isTV) 8.dp else 12.dp)
                    ) {
                        Text(
                            "Пока нет файлов",
                            fontSize = if (isTV) 22.sp else 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )

                        Text(
                            "Переданные файлы будут отображаться здесь.\n" +
                                "Сервер запускать для просмотра не требуется.",
                            fontSize = if (isTV) 15.sp else 13.sp,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            lineHeight = 22.sp
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(if (isTV) 8.dp else 12.dp)
                ) {
                    uploadProgress?.let {
                        UploadProgressRow(progress = it, isTV = isTV)
                    }

                    files.forEachIndexed { index, file ->
                        var focused by remember(file.name) {
                            mutableStateOf(false)
                        }
                        var okPressedAt by remember(file.name) {
                            mutableStateOf(0L)
                        }
                        var longPressTriggered by remember(file.name) {
                            mutableStateOf(false)
                        }

                        LaunchedEffect(okPressedAt) {
                            if (okPressedAt != 0L) {
                                val pressStartedAt = okPressedAt
                                delay(200L)

                                if (okPressedAt == pressStartedAt) {
                                    longPressTriggered = true
                                    ignoreNextMenuClick = true
                                    selectedFile = file
                                }
                            }
                        }

                        Box {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged {
                                        focused = it.isFocused
                                    }
                                    .onPreviewKeyEvent { event ->
                                        val keyCode = event.nativeKeyEvent.keyCode
                                        val isOkKey =
                                            keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER ||
                                            keyCode == android.view.KeyEvent.KEYCODE_ENTER

                                        if (!isOkKey) {
                                            false
                                        } else {
                                            when (event.nativeKeyEvent.action) {
                                                android.view.KeyEvent.ACTION_DOWN -> {
                                                    if (okPressedAt == 0L) {
                                                        longPressTriggered = false
                                                        okPressedAt = android.os.SystemClock.uptimeMillis()
                                                    }
                                                    true
                                                }

                                                android.view.KeyEvent.ACTION_UP -> {
                                                    if (okPressedAt > 0L) {
                                                        val wasLongPress = longPressTriggered
                                                        okPressedAt = 0L

                                                        if (!wasLongPress) {
                                                            openFile(file)
                                                        }
                                                    }
                                                    true
                                                }

                                                else -> true
                                            }
                                        }
                                    }
                                    .then(if (index == 0) Modifier.focusRequester(firstFileFocusRequester) else Modifier).focusable().then(
                                        if (focused) {
                                            Modifier.border(
                                                2.dp,
                                                colors.primary,
                                                RoundedCornerShape(10.dp)
                                            )
                                        } else {
                                            Modifier
                                        }
                                    ),
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (focused) {
                                        colors.primary.copy(alpha = 0.14f)
                                    } else {
                                        colors.surface
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            horizontal = if (isTV) 10.dp else 7.dp,
                                            vertical = if (isTV) 13.dp else 5.dp
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                                ) {
                                    Text(
                                        "▤",
                                        color = colors.primary,
                                        fontSize = if (isTV) 27.sp else 18.sp
                                    )

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            file.name,
                                            fontSize = if (isTV) 18.sp else 12.sp,
                                            color = colors.onSurface,
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )

                                        Text(
                                            "${formatFileSize(file.size)}  •  ${
                                                android.text.format.DateFormat.format(
                                                    "dd.MM HH:mm",
                                                    file.lastModified
                                                )
                                            }",
                                            fontSize = if (isTV) 14.sp else 10.sp,
                                            color = colors.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            DropdownMenu(
                                expanded = selectedFile?.name == file.name,
                                onDismissRequest = {
                                    selectedFile = null
                                }
                            ) {
                                DropdownMenuItem(
                                    modifier = Modifier.onPreviewKeyEvent { event ->
                                        val keyCode = event.nativeKeyEvent.keyCode
                                        val isOkKey =
                                            keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER ||
                                            keyCode == android.view.KeyEvent.KEYCODE_ENTER

                                        if (ignoreNextMenuClick && isOkKey) {
                                            if (event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_UP) {
                                                ignoreNextMenuClick = false
                                            }
                                            true
                                        } else {
                                            false
                                        }
                                    },
                                    text = { Text("Открыть") },
                                    onClick = {
                                        if (ignoreNextMenuClick) {
                                            ignoreNextMenuClick = false
                                        } else {
                                            selectedFile = null
                                            openFile(file)
                                        }
                                    }
                                )

                                DropdownMenuItem(
                                    modifier = Modifier.onPreviewKeyEvent { event ->
                                        val keyCode = event.nativeKeyEvent.keyCode
                                        val isOkKey =
                                            keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER ||
                                            keyCode == android.view.KeyEvent.KEYCODE_ENTER

                                        if (ignoreNextMenuClick && isOkKey) {
                                            if (event.nativeKeyEvent.action == android.view.KeyEvent.ACTION_UP) {
                                                ignoreNextMenuClick = false
                                            }
                                            true
                                        } else {
                                            false
                                        }
                                    },
                                    text = {
                                        Text(
                                            "Удалить",
                                            color = colors.error
                                        )
                                    },
                                    onClick = {
                                        if (ignoreNextMenuClick) {
                                            ignoreNextMenuClick = false
                                        } else {
                                            selectedFile = null
                                            fileToDelete = file
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fileToDelete?.let { file ->
        AlertDialog(
            onDismissRequest = {
                fileToDelete = null
            },
            title = {
                Text("Удалить файл?")
            },
            text = {
                Text(
                    "Файл «${file.name}» будет удалён без возможности восстановления."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        fileToDelete = null

                        scope.launch {
                            val deleted = withContext(Dispatchers.IO) {
                                FileStorage.deleteFile(context, file.name)
                            }

                            if (deleted) {
                                Toast.makeText(
                                    context,
                                    "Файл удалён",
                                    Toast.LENGTH_SHORT
                                ).show()
                                refreshKey++
                            } else {
                                Toast.makeText(
                                    context,
                                    "Не удалось удалить файл",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.error
                    )
                ) {
                    Text("Удалить")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { fileToDelete = null }
                ) {
                    Text("Отмена")
                }
            }
        )
    }
}

private fun formatFileSize(size: Long): String {
    return when {
        size < 1024 -> "$size Б"
        size < 1024 * 1024 ->
            String.format("%.1f КБ", size / 1024.0)
        size < 1024L * 1024 * 1024 ->
            String.format("%.1f МБ", size / (1024.0 * 1024))
        else ->
            String.format("%.2f ГБ", size / (1024.0 * 1024 * 1024))
    }
}

private fun formatFileDate(timestamp: Long): String {
    if (timestamp <= 0L) return "неизвестно"

    return java.text.SimpleDateFormat(
        "dd.MM.yyyy HH:mm",
        java.util.Locale.getDefault()
    ).format(java.util.Date(timestamp))
}

