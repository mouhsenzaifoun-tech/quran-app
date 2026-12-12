package app.quran.offline

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.ui.text.font.FontFamily
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

class NeedsLoginException : Exception("QUL requires a free account to download this file.")

/** One-time setup: fetch/import the QUL Warsh text + font, validate, store privately on the phone. */
object DataManager {
    const val EXPECTED_VERSES = 6214 // Warsh verse count
    const val FONT_URL = "https://static-cdn.tarteel.ai/qul/fonts/quran_fonts/qpc/uthmanic-warsh-v21.ttf"
    const val JSON_URL = "https://qul.tarteel.ai/resources/quran-script/qpc-warsh-script-wbw/download/1357"
    const val PUBLISHED_MD5 = "7af7df5cc6726791a4c8f6069191b2cc" // shown on QUL page; informational

    private fun dir(c: Context) = File(c.filesDir, "quran").apply { mkdirs() }
    fun jsonFile(c: Context) = File(dir(c), "quran_warsh_wbw.json")
    fun fontFile(c: Context) = File(dir(c), "qpc-warsh.ttf")

    private fun http(url: String): ByteArray {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15000; conn.readTimeout = 30000
        conn.setRequestProperty("User-Agent", "QuranOffline/0.2")
        if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
        val bytes = conn.inputStream.use { it.readBytes() }
        require(bytes.size < 50_000_000) { "file too large" }
        return bytes
    }

    private fun saveAtomic(target: File, bytes: ByteArray) {
        val tmp = File(target.path + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) { target.delete(); tmp.renameTo(target) }
    }

    fun md5(bytes: ByteArray) =
        MessageDigest.getInstance("MD5").digest(bytes).joinToString("") { "%02x".format(it) }

    fun downloadFont(c: Context): String {
        val b = http(FONT_URL)
        val magic = b.take(4).map { it.toInt() and 0xFF }
        val ok = magic == listOf(0, 1, 0, 0) || String(b, 0, 4, Charsets.ISO_8859_1) in listOf("OTTO", "true")
        require(b.size > 10_000 && ok) { "Downloaded file is not a valid font" }
        saveAtomic(fontFile(c), b)
        return "Font saved (${b.size / 1024} KB)"
    }

    fun downloadJson(c: Context): String {
        val b = http(JSON_URL)
        if (!String(b, Charsets.UTF_8).trimStart().startsWith("{")) throw NeedsLoginException()
        return validateAndSave(c, b)
    }

    fun importJson(c: Context, uri: Uri): String {
        val b = c.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
        return validateAndSave(c, b)
    }

    private fun validateAndSave(c: Context, bytes: ByteArray): String {
        val problems = validate(String(bytes, Charsets.UTF_8))
        require(problems.isEmpty()) { "Rejected, data failed verification:\n" + problems.take(8).joinToString("\n") }
        saveAtomic(jsonFile(c), bytes)
        val md5 = md5(bytes)
        val note = if (md5 == PUBLISHED_MD5) "matches QUL's published checksum"
                   else "checksum differs from the one I know (QUL may have updated the file); structure verified"
        return "Quran text saved: $EXPECTED_VERSES verses verified; $note"
    }

    /** Same checks as tools/verify_quran.py. Never edits the text. */
    fun validate(text: String): List<String> {
        val errs = ArrayList<String>()
        val root = try { JSONObject(text) } catch (e: Exception) { return listOf("not valid JSON") }
        val per = HashMap<Int, MutableList<Int>>()
        for (k in root.keys()) {
            val m = Regex("(\\d+):(\\d+)").matchEntire(k)
            if (m == null) { errs += "bad key $k"; continue }
            val s = m.groupValues[1].toInt(); val a = m.groupValues[2].toInt()
            per.getOrPut(s) { ArrayList() } += a
            val o = root.getJSONObject(k)
            val t = o.optString("text")
            if (t.isBlank()) errs += "$k: empty text"
            t.firstOrNull { !arabicOk(it) }?.let { errs += "$k: non-Arabic character U+%04X".format(it.code) }
            val ws = o.optJSONArray("words")
            if (ws != null) for (i in 0 until ws.length()) {
                val w = ws.getJSONObject(i)
                if (w.optInt("position") != i + 1) { errs += "$k: word positions not contiguous"; break }
            }
        }
        if (per.keys.sorted() != (1..114).toList()) errs += "surah set is not exactly 1..114"
        for ((s, l) in per) if (l.sorted() != (1..l.size).toList()) errs += "surah $s: verses not contiguous"
        val total = per.values.sumOf { it.size }
        if (total != EXPECTED_VERSES) errs += "verse total $total != $EXPECTED_VERSES"
        return errs
    }

    private fun arabicOk(ch: Char): Boolean {
        val o = ch.code
        return ch == ' ' || o == 0x200C || o == 0x200D || o == 0x200F || o in 0x0600..0x06FF ||
            o in 0x0750..0x077F || o in 0x08A0..0x08FF || o in 0xFB50..0xFDFF || o in 0xFE70..0xFEFF
    }

    fun loadFont(c: Context): FontFamily = try {
        FontFamily(Typeface.createFromFile(fontFile(c)))
    } catch (e: Exception) {
        try { FontFamily(Typeface.createFromAsset(c.assets, "fonts/qpc-warsh.ttf")) }
        catch (e2: Exception) { FontFamily.Serif }
    }
}
