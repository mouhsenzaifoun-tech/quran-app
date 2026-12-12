package app.quran.offline

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Emerald = Color(0xFF06402B)
private val Gold = Color(0xFFD4AF37)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = AppDb.get(this).dao()
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = darkColorScheme(
                    primary = Gold, background = Emerald, surface = Color(0xFF0B5C3E), onSurface = Color.White)) {
                    App(dao)
                }
            }
        }
    }
}

@Composable
private fun App(dao: QuranDao) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var verses by remember { mutableStateOf<List<Verse>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    val font = remember(reload) { DataManager.loadFont(ctx) }
    var surah by remember { mutableStateOf<Int?>(null) }
    var size by remember { mutableStateOf(30f) }
    val bookmarks by dao.bookmarks().collectAsState(emptyList())
    val marked = bookmarks.map { it.verseKey }.toSet()

    LaunchedEffect(reload) {
        try {
            error = null
            verses = withContext(Dispatchers.IO) { QuranRepository.load(ctx) }
            dao.state()?.let { surah = it.verseKey.substringBefore(":").toInt() }
        } catch (e: Exception) {
            error = "Quran data not set up yet."
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.systemBarsPadding()) {
            when {
                error != null -> SetupScreen(error) { reload++ }
                verses == null -> Text("…", Modifier.padding(24.dp), color = Gold)
                surah == null -> SurahList(verses!!) { surah = it }
                else -> {
                    BackHandler { surah = null }
                    val list = verses!!.filter { it.surah == surah }
                    Row(Modifier.fillMaxWidth().padding(12.dp)) {
                        TextButton({ surah = null }) { Text("السور", color = Gold) }
                        Spacer(Modifier.weight(1f))
                        TextButton({ size = (size - 2).coerceAtLeast(18f) }) { Text("A−", color = Gold) }
                        TextButton({ size = (size + 2).coerceAtMost(56f) }) { Text("A+", color = Gold) }
                    }
                    val state = rememberLazyListState()
                    LaunchedEffect(surah) {
                        androidx.compose.runtime.snapshotFlow { state.firstVisibleItemIndex }.collect {
                            list.getOrNull(it)?.let { v -> dao.saveState(ReadingState(verseKey = v.key)) }
                        }
                    }
                    LazyColumn(state = state, contentPadding = PaddingValues(16.dp)) {
                        items(list, key = { it.key }) { v ->
                            val isMarked = v.key in marked
                            Text(
                                "${v.text} ﴿${v.ayah}﴾",
                                fontFamily = font, fontSize = size.sp, lineHeight = (size * 1.9f).sp,
                                textAlign = TextAlign.Justify,
                                color = if (isMarked) Gold else Color.White,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).clickable {
                                    scope.launch {
                                        if (isMarked) dao.removeBookmark(v.key)
                                        else dao.addBookmark(Bookmark(v.key, System.currentTimeMillis()))
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SurahList(all: List<Verse>, onPick: (Int) -> Unit) {
    val counts = remember(all) { all.groupingBy { it.surah }.eachCount().toSortedMap() }
    LazyColumn(contentPadding = PaddingValues(16.dp)) {
        items(counts.entries.toList()) { (s, n) ->
            Row(Modifier.fillMaxWidth().clickable { onPick(s) }.padding(vertical = 14.dp)) {
                Text("سورة $s", color = Color.White, fontSize = 20.sp)
                Spacer(Modifier.weight(1f))
                Text("$n", color = Gold)
            }
            HorizontalDivider(color = Gold.copy(alpha = 0.3f))
        }
    }
}
