package app.quran.offline

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One-time setup screen. After success the app works fully offline. Nothing is uploaded. */
@Composable
fun SetupScreen(reason: String?, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var log by remember { mutableStateOf(listOf<String>()) }
    var busy by remember { mutableStateOf(false) }
    var needsLogin by remember { mutableStateOf(false) }

    fun run(label: String, block: () -> String) = scope.launch {
        busy = true; log = log + "… $label"
        val msg = try { withContext(Dispatchers.IO) { block() } }
        catch (e: NeedsLoginException) { needsLogin = true; "QUL needs a free account for this file. Sign in at qul.tarteel.ai in your browser, download the JSON, then use “Import JSON file”." }
        catch (e: Exception) { "✗ ${e.message}" }
        log = log + msg; busy = false
        if (DataManager.jsonFile(ctx).exists() && msg.startsWith("Quran text saved")) onDone()
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) run("Verifying imported file") { DataManager.importJson(ctx, uri) }
    }

    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("الإعداد الأولي — One-time setup", color = Color(0xFFD4AF37), style = MaterialTheme.typography.titleLarge)
        Text("Internet is used only here, to fetch the Quran text and font from QUL. " +
            "After that the app works fully offline. Nothing is uploaded.", color = Color.White)
        if (reason != null) Text(reason, color = Color(0xFFFFB4AB))
        Button({ run("Downloading font") { DataManager.downloadFont(ctx) } }, enabled = !busy) { Text("1. Download Warsh font") }
        Button({ run("Downloading Quran text") { DataManager.downloadJson(ctx) } }, enabled = !busy) { Text("2. Download Quran text (Warsh)") }
        OutlinedButton({ picker.launch(arrayOf("*/*")) }, enabled = !busy) {
            Text(if (needsLogin) "Import JSON file (needed)" else "Or import JSON file you downloaded")
        }
        log.forEach { Text(it, color = Color.White) }
    }
}
