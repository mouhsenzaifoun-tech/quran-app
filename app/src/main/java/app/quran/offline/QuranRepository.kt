package app.quran.offline

import android.content.Context
import org.json.JSONObject

data class Word(val position: Int, val text: String)
data class Verse(
    val key: String, val surah: Int, val ayah: Int, val text: String,
    val page: Int, val juz: Int, val hizb: Int, val words: List<Word>,
)

/** Loads the verified QUL Warsh JSON (downloaded/imported file, else bundled asset). Never generates text. */
object QuranRepository {
    private const val ASSET = "quran_warsh_wbw.json"

    fun load(ctx: Context): List<Verse> {
        val f = DataManager.jsonFile(ctx)
        val raw = if (f.exists()) f.readText(Charsets.UTF_8)
                  else ctx.assets.open(ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() }
        val root = JSONObject(raw)
        val out = ArrayList<Verse>(6300)
        for (k in root.keys()) {
            val o = root.getJSONObject(k)
            val (s, a) = k.split(":").map { it.toInt() }
            val ws = o.optJSONArray("words")
            val words = if (ws == null) emptyList() else List(ws.length()) {
                val w = ws.getJSONObject(it); Word(w.getInt("position"), w.getString("text"))
            }
            out += Verse(k, s, a, o.getString("text"),
                o.optInt("page_number"), o.optInt("juz_number"), o.optInt("hizb_number"), words)
        }
        return out.sortedWith(compareBy({ it.surah }, { it.ayah }))
    }
}
