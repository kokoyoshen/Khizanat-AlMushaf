package com.khizanat.almushaf

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.*
import org.json.JSONObject

class MainActivity : Activity() {
    private val deep = Color.rgb(7, 59, 50)
    private val green = Color.rgb(13, 78, 66)
    private val gold = Color.rgb(210, 178, 112)
    private val paper = Color.rgb(249, 245, 232)
    private val ink = Color.rgb(45, 43, 35)
    private data class Ayah(val number: Int, val text: String)
    private data class Surah(val number: Int, val name: String, val english: String, val ayahs: List<Ayah>)
    private val surahs = mutableListOf<Surah>()
    private var current = 0
    private var searchResults: List<Pair<Int, Ayah>> = emptyList()
    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout
    private lateinit var title: TextView
    private lateinit var prefs: android.content.SharedPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = deep
        window.navigationBarColor = deep
        prefs = getSharedPreferences("mushaf", MODE_PRIVATE)
        loadQuran()
        current = (prefs.getInt("last_surah", 1) - 1).coerceIn(0, (surahs.size - 1).coerceAtLeast(0))
        buildHome()
    }

    private fun loadQuran() {
        try {
            val raw = assets.open("quran.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val data = JSONObject(raw).getJSONObject("data").getJSONArray("surahs")
            for (i in 0 until data.length()) {
                val s = data.getJSONObject(i)
                val aa = s.getJSONArray("ayahs")
                val verses = mutableListOf<Ayah>()
                for (j in 0 until aa.length()) {
                    val a = aa.getJSONObject(j)
                    verses.add(Ayah(a.getInt("numberInSurah"), a.getString("text")))
                }
                surahs.add(Surah(s.getInt("number"), s.getString("name"), s.optString("englishName"), verses))
            }
        } catch (_: Exception) { }
    }

    private fun buildHome() {
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(deep) }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(20, 22, 20, 18); setBackgroundColor(deep)
        }
        title = TextView(this).apply {
            text = "خَزَانَةُ الْمُصْحَف"; textSize = 27f; setTextColor(gold)
            typeface = Typeface.create("serif", Typeface.BOLD); gravity = Gravity.CENTER
        }
        header.addView(title)
        header.addView(TextView(this).apply {
            text = "مصحفك بين يديك — قراءة بلا إنترنت"; textSize = 14f
            setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(0, 6, 0, 0)
        })
        root.addView(header)

        val search = EditText(this).apply {
            hint = "ابحث في آيات القرآن"; textSize = 16f; singleLine = true
            setTextColor(Color.WHITE); setHintTextColor(0xFFB9C9C4.toInt())
            setPadding(16, 10, 16, 10); setBackgroundColor(green)
        }
        val searchWrap = LinearLayout(this).apply { setPadding(16, 0, 16, 12); addView(search, LinearLayout.LayoutParams(-1, -2)) }
        root.addView(searchWrap)
        search.setOnEditorActionListener { _, _, _ -> doSearch(search.text.toString()); true }

        val quick = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(16, 0, 16, 12) }
        val continueBtn = makeButton("متابعة القراءة") { showSurah(current, true) }
        val surahBtn = makeButton("قائمة السور") { showSurahList() }
        quick.addView(continueBtn, LinearLayout.LayoutParams(0, 48, 1f).apply { marginEnd = 6 })
        quick.addView(surahBtn, LinearLayout.LayoutParams(0, 48, 1f).apply { marginStart = 6 })
        root.addView(quick)

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(16, 16, 16, 24); setBackgroundColor(paper)
        }
        val scroll = ScrollView(this).apply { addView(content) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        if (surahs.isEmpty()) {
            addText(content, "لم يتم تضمين ملف القرآن في هذه النسخة. أعد تشغيل بناء GitHub Actions بعد رفع المشروع.", 17f, ink, true)
        } else showDashboard()
    }

    private fun showDashboard() {
        content.removeAllViews()
        addText(content, "أهلاً بك في خزانة المصحف", 21f, deep, true)
        addText(content, "اختر السورة التي تريد قراءتها، وسيُحفظ موضعك تلقائيًا.", 15f, ink, false)
        addText(content, "آخر موضع قراءة", 17f, deep, true)
        val last = surahs[current]
        val lastCard = card("${last.name}\nالسورة ${last.number} • ${last.ayahs.size} آية") { showSurah(current, true) }
        content.addView(lastCard)
        addText(content, "ابدأ القراءة", 17f, deep, true)
        content.addView(card("الفاتحة") { showSurah(0, false) })
        content.addView(card("البقرة") { if (surahs.size > 1) showSurah(1, false) })
        content.addView(card("كل السور الـ 114") { showSurahList() })
        addText(content, "يعمل نص القرآن والبحث وحفظ موضع القراءة دون اتصال بالإنترنت.", 13f, Color.DKGRAY, false)
    }

    private fun showSurahList() {
        content.removeAllViews()
        addText(content, "فهرس السور", 23f, deep, true)
        surahs.forEachIndexed { index, s ->
            content.addView(card("${s.number}. ${s.name}   •   ${s.ayahs.size} آية\n${s.english}") { showSurah(index, false) })
        }
    }

    private fun showSurah(index: Int, restore: Boolean) {
        if (surahs.isEmpty()) return
        current = index.coerceIn(0, surahs.lastIndex)
        prefs.edit().putInt("last_surah", current + 1).apply()
        val s = surahs[current]
        content.animate().rotationY(82f).setDuration(110).setInterpolator(AccelerateDecelerateInterpolator()).withEndAction {
            content.rotationY = -82f
            content.removeAllViews()
            addText(content, s.name, 25f, deep, true)
            addText(content, "السورة ${s.number}  •  ${s.ayahs.size} آية", 14f, Color.DKGRAY, false)
            val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            nav.addView(makeButton("السابق") { showSurah((current - 1).coerceAtLeast(0), false) }, LinearLayout.LayoutParams(0, 46, 1f).apply { marginEnd = 5 })
            nav.addView(makeButton("الفهرس") { showSurahList() }, LinearLayout.LayoutParams(0, 46, 1f).apply { marginStart = 5; marginEnd = 5 })
            nav.addView(makeButton("التالي") { showSurah((current + 1).coerceAtMost(surahs.lastIndex), false) }, LinearLayout.LayoutParams(0, 46, 1f).apply { marginStart = 5 })
            content.addView(nav)
            val page = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(18, 22, 18, 22)
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(Color.rgb(255, 252, 242)); setStroke(2, gold); cornerRadius = 12f
                }
            }
            if (s.number != 1 && s.number != 9) addText(page, "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", 22f, ink, true)
            val verseText = TextView(this).apply {
                text = s.ayahs.joinToString("   ") { "${it.text} ۝${it.number}" }
                textSize = 24f; setTextColor(ink); gravity = Gravity.CENTER
                typeface = Typeface.create("serif", Typeface.NORMAL); setLineSpacing(17f, 1.15f)
                setPadding(4, 14, 4, 14)
            }
            page.addView(verseText)
            content.addView(page, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 14; bottomMargin = 14 })
            addText(content, "مصدر النص: مشروع تنزيل Tanzil — رواية حفص\nالترخيص والإشعار الكامل داخل التطبيق", 12f, Color.DKGRAY, false)
            addText(content, "يمكنك الرجوع إلى آخر سورة قرأتها من زر متابعة القراءة.", 13f, Color.DKGRAY, false)
            content.rotationY = 0f
            content.animate().rotationY(0f).setDuration(130).start()
        }.start()
    }

    private fun doSearch(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        content.removeAllViews()
        addText(content, "نتائج البحث", 23f, deep, true)
        val matches = mutableListOf<Pair<Int, Ayah>>()
        surahs.forEachIndexed { i, s -> s.ayahs.forEach { a -> if (a.text.contains(q, ignoreCase = false)) matches.add(i to a) } }
        if (matches.isEmpty()) addText(content, "لا توجد نتائج مطابقة.", 16f, ink, false)
        else {
            addText(content, "عدد النتائج: ${matches.size}", 14f, Color.DKGRAY, false)
            matches.take(150).forEach { (si, a) ->
                content.addView(card("${surahs[si].name} • آية ${a.number}\n${a.text}") { showSurah(si, false) })
            }
        }
    }

    private fun makeButton(label: String, action: () -> Unit): Button = Button(this).apply {
        text = label; textSize = 14f; setTextColor(Color.WHITE); setBackgroundColor(green)
        setOnClickListener { action() }
    }

    private fun card(label: String, action: () -> Unit): TextView = TextView(this).apply {
        text = label; textSize = 17f; setTextColor(ink); gravity = Gravity.CENTER_VERTICAL
        setPadding(16, 15, 16, 15)
        background = android.graphics.drawable.GradientDrawable().apply {
            setColor(Color.WHITE); setStroke(1, 0xFFD8CBAA.toInt()); cornerRadius = 12f
        }
        val p = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 10 }
        layoutParams = p
        setOnClickListener { action() }
    }

    private fun addText(parent: LinearLayout, value: String, size: Float, color: Int, bold: Boolean) {
        val t = TextView(this).apply {
            text = value; textSize = size; setTextColor(color); gravity = Gravity.CENTER
            setPadding(4, 10, 4, 10)
            if (bold) typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        parent.addView(t, LinearLayout.LayoutParams(-1, -2))
    }
}
