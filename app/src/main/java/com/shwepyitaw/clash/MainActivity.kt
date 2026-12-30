package com.shwepyitaw.clash

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import kotlin.math.sin
import kotlin.random.Random

object VoicePlayer {
    private var mp: MediaPlayer? = null
    var enabled: Boolean = true

    fun play(ctx: Context, tid: String) {
        stop()
        if (!enabled) return
        try {
            val afd = ctx.assets.openFd("voices/$tid.mp3")
            mp = MediaPlayer().apply {
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                setOnCompletionListener { stop() }
                prepare()
                start()
            }
        } catch (_: Exception) {}
    }

    fun stop() {
        mp?.let {
            try { if (it.isPlaying) it.stop() } catch (_: Exception) {}
            try { it.release() } catch (_: Exception) {}
        }
        mp = null
    }
}

class VillageView(ctx: Context, private val sprites: Map<String, Bitmap>) : View(ctx) {
    data class Building(val name: String, val rx: Float, val ry: Float, val size: Float, val color: Int, val roof: Int, var ready: Boolean = false)
    data class Unit(val spriteKey: String, var rx: Float, var ry: Float, val isEnemy: Boolean = false)

    var battleMode = false
    var selectedUnitKey = "dha_warrior.png"
    var onCollect: ((String, Int) -> Unit)? = null
    var onUnitPlaced: ((Int) -> Unit)? = null

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val buildings = mutableListOf(
        Building("နန်းတော်", 0.50f, 0.44f, 1.35f, Color.parseColor("#D9B882"), Color.parseColor("#C62828")),
        Building("ရွှေတိုက်", 0.31f, 0.40f, 0.95f, Color.parseColor("#FFD54F"), Color.parseColor("#8D5A00"), true),
        Building("ဆေးတိုက်", 0.69f, 0.42f, 0.95f, Color.parseColor("#E040FB"), Color.parseColor("#6A1B9A"), true),
        Building("တပ်တန်းလျား", 0.33f, 0.64f, 1.0f, Color.parseColor("#A1887F"), Color.parseColor("#6D4C41")),
        Building("စစ်စခန်း", 0.67f, 0.64f, 1.0f, Color.parseColor("#8D6E63"), Color.parseColor("#EF6C00")),
        Building("လေးသည်မျှော်စင်", 0.43f, 0.25f, 0.85f, Color.parseColor("#BCAAA4"), Color.parseColor("#2E7D32")),
        Building("ပညာရှိခန်းမ", 0.58f, 0.25f, 0.85f, Color.parseColor("#90CAF9"), Color.parseColor("#1565C0")),
    )
    private val units = mutableListOf(
        Unit("dha_warrior.png", 0.40f, 0.56f),
        Unit("royal_archer.png", 0.58f, 0.55f),
    )
    private var t = 0f
    private val anim = object : Runnable {
        override fun run() {
            t += 0.08f
            invalidate()
            postDelayed(this, 45)
        }
    }

    init { post(anim) }

    override fun onDetachedFromWindow() {
        removeCallbacks(anim)
        super.onDetachedFromWindow()
    }

    fun spawnDemoEnemy() {
        units.clear()
        units.add(Unit("bilu_giant.png", 0.62f, 0.44f, true))
        units.add(Unit("golden_naga_dragon.png", 0.48f, 0.30f, true))
        invalidate()
    }

    fun restoreVillageUnits() {
        units.clear()
        units.add(Unit("dha_warrior.png", 0.40f, 0.56f))
        units.add(Unit("royal_archer.png", 0.58f, 0.55f))
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        // Base grass / battle terrain
        canvas.drawColor(if (battleMode) Color.parseColor("#6D7F38") else Color.parseColor("#76A93B"))

        // Subtle sunlit diamond grid
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2f
        p.color = Color.argb(30, 255, 255, 200)
        val step = 68f
        var x = -h
        while (x < w + h) {
            canvas.drawLine(x, 0f, x + h, h, p)
            canvas.drawLine(x + h, 0f, x, h, p)
            x += step
        }

        // Bagan golden path / courtyard
        p.style = Paint.Style.FILL
        p.color = if (battleMode) Color.parseColor("#9E8C5A") else Color.parseColor("#C2A76E")
        canvas.drawOval(RectF(w * 0.22f, h * 0.18f, w * 0.78f, h * 0.78f), p)
        p.color = if (battleMode) Color.parseColor("#7B8C42") else Color.parseColor("#82B443")
        canvas.drawOval(RectF(w * 0.24f, h * 0.20f, w * 0.76f, h * 0.76f), p)

        // Draw buildings
        for (b in buildings) {
            val bx = w * b.rx
            val by = h * b.ry
            val sz = (minOf(w, h) * 0.11f) * b.size
            // shadow
            p.color = Color.argb(80, 0, 0, 0)
            canvas.drawOval(RectF(bx - sz * 0.55f, by + sz * 0.12f, bx + sz * 0.55f, by + sz * 0.45f), p)
            // base
            p.color = b.color
            canvas.drawRoundRect(RectF(bx - sz * 0.45f, by - sz * 0.25f, bx + sz * 0.45f, by + sz * 0.30f), 14f, 14f, p)
            // tiered Myanmar roof
            p.color = b.roof
            canvas.drawRoundRect(RectF(bx - sz * 0.52f, by - sz * 0.52f, bx + sz * 0.52f, by - sz * 0.12f), 12f, 12f, p)
            p.color = Color.parseColor("#FFD54F")
            canvas.drawCircle(bx, by - sz * 0.60f, sz * 0.12f, p)
            // label
            p.color = Color.WHITE
            p.textSize = 24f
            p.textAlign = Paint.Align.CENTER
            p.setShadowLayer(4f, 1f, 2f, Color.BLACK)
            canvas.drawText(b.name, bx, by + sz * 0.58f, p)
            p.clearShadowLayer()
            // collectible badge
            if (!battleMode && b.ready) {
                val bob = sin(t * 2f) * 6f
                p.color = if (b.name.contains("ရွှေ")) Color.parseColor("#FFD54F") else Color.parseColor("#E040FB")
                canvas.drawCircle(bx, by - sz * 0.85f + bob, 20f, p)
                p.style = Paint.Style.STROKE
                p.strokeWidth = 3f
                p.color = Color.WHITE
                canvas.drawCircle(bx, by - sz * 0.85f + bob, 20f, p)
                p.style = Paint.Style.FILL
            }
        }

        // Draw 3D Myanmar character sprites
        val unitSize = minOf(w, h) * 0.16f
        for ((i, u) in units.withIndex()) {
            val ux = w * u.rx
            val uy = h * u.ry + sin(t + i) * 5f
            p.color = Color.argb(85, 0, 0, 0)
            canvas.drawOval(RectF(ux - unitSize * 0.28f, uy + unitSize * 0.30f, ux + unitSize * 0.28f, uy + unitSize * 0.44f), p)
            sprites[u.spriteKey]?.let { bmp ->
                val r = RectF(ux - unitSize * 0.5f, uy - unitSize * 0.5f, ux + unitSize * 0.5f, uy + unitSize * 0.45f)
                canvas.drawBitmap(bmp, null, r, null)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_DOWN) return true
        val rx = event.x / width.coerceAtLeast(1)
        val ry = event.y / height.coerceAtLeast(1)
        if (battleMode) {
            units.add(Unit(selectedUnitKey, rx, ry, false))
            onUnitPlaced?.invoke(units.count { !it.isEnemy })
            invalidate()
            return true
        }
        // Check building tap to collect gold/elixir
        for (b in buildings) {
            if (b.ready && kotlin.math.abs(rx - b.rx) < 0.08f && kotlin.math.abs(ry - b.ry) < 0.12f) {
                b.ready = false
                val amt = Random.nextInt(150, 400)
                onCollect?.invoke(if (b.name.contains("ရွှေ")) "gold" else "elixir", amt)
                postDelayed({ b.ready = true; invalidate() }, 7000)
                invalidate()
                return true
            }
        }
        return true
    }
}

class MainActivity : Activity() {
    private data class VoiceLine(val tid: String, val text: String)
    private data class HeroInfo(val key: String, val name: String, val role: String)

    private var gold = 1500
    private var elixir = 1200
    private var gems = 500
    private var trophies = 120
    private val sprites = mutableMapOf<String, Bitmap>()
    private val lines = mutableListOf<VoiceLine>()
    private var lineIdx = 0

    private lateinit var rootFrame: FrameLayout
    private lateinit var villageView: VillageView
    private lateinit var goldTxt: TextView
    private lateinit var elixirTxt: TextView
    private lateinit var gemTxt: TextView
    private lateinit var trophyTxt: TextView
    private lateinit var bubbleCard: LinearLayout
    private lateinit var bubbleText: TextView
    private lateinit var battleBar: HorizontalScrollView
    private lateinit var attackBtnText: TextView

    private val heroes = listOf(
        HeroInfo("dha_warrior.png", "ဓားကိုင်စစ်သည်", "ရှေ့တန်းဓားသမား"),
        HeroInfo("royal_archer.png", "လေးသည်တော်", "အဝေးပစ်လေးသည်"),
        HeroInfo("bilu_giant.png", "ဘီလူးကြီး", "ခံတပ်ဖျက်"),
        HeroInfo("golden_naga_dragon.png", "ရွှေနဂါး", "ဝေဟင်နဂါး"),
        HeroInfo("dha_king_hero.png", "ဓားမင်းကြီး", "သူရဲကောင်းဘုရင်"),
        HeroInfo("weikza_wizard.png", "မှော်ပညာရှင်", "မီးမှော်ဆရာ"),
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("sptc_prefs", Context.MODE_PRIVATE)
        VoicePlayer.enabled = prefs.getBoolean("voice_enabled", true)

        heroes.forEach { h -> loadBmp("sprites/${h.key}")?.let { sprites[h.key] = it } }
        loadManifest()

        rootFrame = FrameLayout(this)
        showSplash()
        setContentView(rootFrame)
    }

    private fun showSplash() {
        rootFrame.removeAllViews()
        val splash = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#3E1A00"), Color.parseColor("#1D2E1A"))
            )
            setPadding(48, 32, 48, 32)
        }
        val icon = ImageView(this).apply {
            setImageResource(R.mipmap.ic_launcher)
            layoutParams = LinearLayout.LayoutParams(220, 220)
        }
        val title = TextView(this).apply {
            text = "ရွှေပြည်တော် CLASH"
            textSize = 28f
            setTextColor(Color.parseColor("#FFD54F"))
            gravity = Gravity.CENTER
            setPadding(0, 16, 0, 6)
        }
        val sub = TextView(this).apply {
            text = "ပုဂံစတိုင် အော့ဖ်လိုင်း မဟာဗျူဟာဂိမ်း"
            textSize = 15f
            setTextColor(Color.parseColor("#FFE082"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 18)
        }
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            layoutParams = LinearLayout.LayoutParams(520, 28)
        }
        val startBtn = Button(this).apply {
            text = "စတင်မည်"
            textSize = 18f
            setTextColor(Color.parseColor("#2B1B0E"))
            background = rounded(Color.parseColor("#FFD54F"), Color.parseColor("#8D5A00"), 18f)
            visibility = View.INVISIBLE
            setPadding(48, 12, 48, 12)
            setOnClickListener { showGame() }
        }
        splash.addView(icon)
        splash.addView(title)
        splash.addView(sub)
        splash.addView(bar)
        val sp = View(this).apply { layoutParams = LinearLayout.LayoutParams(1, 20) }
        splash.addView(sp)
        splash.addView(startBtn)
        rootFrame.addView(splash)

        val h = Handler(Looper.getMainLooper())
        var prog = 0
        val step = object : Runnable {
            override fun run() {
                prog += 20
                bar.progress = prog.coerceAtMost(100)
                if (prog < 100) h.postDelayed(this, 160) else startBtn.visibility = View.VISIBLE
            }
        }
        h.postDelayed(step, 160)
    }

    private fun showGame() {
        rootFrame.removeAllViews()
        villageView = VillageView(this, sprites).apply {
            onCollect = { kind, amt ->
                if (kind == "gold") gold += amt else elixir += amt
                updateHud()
                Toast.makeText(this@MainActivity, if (kind == "gold") "+$amt ရွှေ" else "+$amt ဆေးရည်", Toast.LENGTH_SHORT).show()
            }
            onUnitPlaced = { cnt ->
                if (cnt == 1) VoicePlayer.play(this@MainActivity, "TID_TUTORIAL_ATTACK_NPC_2")
            }
        }
        rootFrame.addView(villageView)

        // TOP HUD
        val topHud = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(18, 14, 18, 8)
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP)
        }
        val leftGroup = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val trophyPill = makePill(R.drawable.ic_trophy, "$trophies") { trophyTxt = it }
        val shieldPill = makePill(R.drawable.ic_shield, "မရှိ") { }
        leftGroup.addView(trophyPill)
        leftGroup.addView(shieldPill)
        topHud.addView(leftGroup)

        topHud.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })

        val resGroup = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        resGroup.addView(makePill(R.drawable.ic_gold, "$gold") { goldTxt = it })
        resGroup.addView(makePill(R.drawable.ic_elixir, "$elixir") { elixirTxt = it })
        resGroup.addView(makePill(R.drawable.ic_gem, "$gems") { gemTxt = it })
        topHud.addView(resGroup)
        rootFrame.addView(topHud)

        // DIALOGUE BUBBLE (Burmese Villager Guide + 1-to-1 Voice)
        bubbleCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(Color.parseColor("#FFF8E7"), Color.parseColor("#C6932C"), 22f)
            setPadding(14, 10, 18, 10)
            val lp = FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.START)
            lp.setMargins(18, 0, 18, 118)
            layoutParams = lp
            setOnClickListener { nextLine() }
        }
        val pv = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(96, 96)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        loadBmp("portrait/burmese_villager_guide.png")?.let { pv.setImageBitmap(it) }
        bubbleText = TextView(this).apply {
            textSize = 13f
            maxWidth = 460
            setTextColor(Color.parseColor("#2B1B0E"))
            setPadding(12, 0, 8, 0)
        }
        bubbleCard.addView(pv)
        bubbleCard.addView(bubbleText)
        rootFrame.addView(bubbleCard)

        // BATTLE TROOP BAR (visible in Attack mode)
        battleBar = HorizontalScrollView(this).apply {
            visibility = View.GONE
            val lp = FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
            lp.setMargins(10, 0, 10, 18)
            layoutParams = lp
        }
        val troopRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        heroes.forEach { h ->
            val btn = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = rounded(Color.parseColor("#2B3D24"), Color.parseColor("#FFD54F"), 14f)
                setPadding(10, 6, 10, 6)
                val lp = LinearLayout.LayoutParams(126, 110)
                lp.setMargins(4, 0, 4, 0)
                layoutParams = lp
                setOnClickListener {
                    villageView.selectedUnitKey = h.key
                    Toast.makeText(this@MainActivity, "${h.name} ရွေးပြီးပါပြီ", Toast.LENGTH_SHORT).show()
                }
            }
            val iv = ImageView(this).apply { layoutParams = LinearLayout.LayoutParams(68, 68); scaleType = ImageView.ScaleType.FIT_CENTER }
            sprites[h.key]?.let { iv.setImageBitmap(it) }
            val tv = TextView(this).apply { text = h.name; textSize = 10f; setTextColor(Color.WHITE); gravity = Gravity.CENTER }
            btn.addView(iv); btn.addView(tv); troopRow.addView(btn)
        }
        battleBar.addView(troopRow)
        rootFrame.addView(battleBar)

        // BOTTOM CoC-STYLE BUTTONS
        val botLeft = makeIconBtn(R.drawable.ic_attack, "တိုက်ခိုက်!", Color.parseColor("#E65100")) { toggleBattle() }
        attackBtnText = botLeft.findViewWithTag("label")
        rootFrame.addView(botLeft.apply {
            val lp = FrameLayout.LayoutParams(132, 92, Gravity.BOTTOM or Gravity.START)
            lp.setMargins(18, 0, 0, 16)
            layoutParams = lp
        })

        val botRight = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            val lp = FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END)
            lp.setMargins(0, 0, 18, 16)
            layoutParams = lp
        }
        botRight.addView(makeIconBtn(R.drawable.ic_army, "စစ်တပ်", Color.parseColor("#1565C0")) { showArmyDialog() }.apply {
            layoutParams = LinearLayout.LayoutParams(112, 92).apply { setMargins(0, 0, 10, 0) }
        })
        botRight.addView(makeIconBtn(R.drawable.ic_shop, "ဆိုင်", Color.parseColor("#2E7D32")) { showShopDialog() }.apply {
            layoutParams = LinearLayout.LayoutParams(112, 92).apply { setMargins(0, 0, 10, 0) }
        })
        botRight.addView(makeIconBtn(R.drawable.ic_settings, "ဆက်တင်", Color.parseColor("#455A64")) { showSettingsDialog() }.apply {
            layoutParams = LinearLayout.LayoutParams(112, 92)
        })
        rootFrame.addView(botRight)

        showLine(0, true)
    }

    private fun toggleBattle() {
        villageView.battleMode = !villageView.battleMode
        if (villageView.battleMode) {
            villageView.spawnDemoEnemy()
            battleBar.visibility = View.VISIBLE
            bubbleCard.visibility = View.GONE
            attackBtnText.text = "ရွာပြန်"
            VoicePlayer.play(this, "TID_PLACEMENT_HINT_TUTORIAL1")
            Toast.makeText(this, "တပ်သားချရန် လွတ်နေသောနေရာကို နှိပ်ပါ!", Toast.LENGTH_SHORT).show()
        } else {
            villageView.restoreVillageUnits()
            battleBar.visibility = View.GONE
            bubbleCard.visibility = View.VISIBLE
            attackBtnText.text = "တိုက်ခိုက်!"
            VoicePlayer.stop()
        }
    }

    private fun showArmyDialog() {
        val names = heroes.map { "${it.name} — ${it.role}" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("မြန်မာစစ်တပ် ဇာတ်ကောင်များ")
            .setItems(names) { _, which ->
                villageView.selectedUnitKey = heroes[which].key
                Toast.makeText(this, "${heroes[which].name} ရွေးချယ်ပြီးပါပြီ", Toast.LENGTH_SHORT).show()
            }
            .setPositiveButton("ပိတ်မည်", null)
            .show()
    }

    private fun showShopDialog() {
        val items = arrayOf("ရွှေ 500 ဝယ်မည် (20 ကျောက်မျက်)", "ဆေးရည် 500 ဝယ်မည် (20 ကျောက်မျက်)")
        AlertDialog.Builder(this)
            .setTitle("ရွှေပြည်တော် ဆိုင်")
            .setItems(items) { _, i ->
                if (gems < 20) {
                    Toast.makeText(this, "ကျောက်မျက် မလုံလောက်ပါ", Toast.LENGTH_SHORT).show()
                } else {
                    gems -= 20
                    if (i == 0) gold += 500 else elixir += 500
                    updateHud()
                }
            }
            .setPositiveButton("ပိတ်မည်", null)
            .show()
    }

    private fun showSettingsDialog() {
        val prefs = getSharedPreferences("sptc_prefs", Context.MODE_PRIVATE)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(44, 24, 44, 10) }
        val voiceSw = Switch(this).apply {
            text = "မြန်မာနောက်ခံစကားပြောအသံ"
            isChecked = VoicePlayer.enabled
            setOnCheckedChangeListener { _, checked ->
                VoicePlayer.enabled = checked
                prefs.edit().putBoolean("voice_enabled", checked).apply()
                if (!checked) VoicePlayer.stop()
            }
        }
        val nextBtn = Button(this).apply {
            text = "စကားပြောအသံ ပြန်ဖွင့် / နောက်တစ်ကြောင်း"
            setOnClickListener { nextLine() }
        }
        box.addView(voiceSw)
        box.addView(nextBtn)
        AlertDialog.Builder(this)
            .setTitle("ဆက်တင် (Settings)")
            .setView(box)
            .setPositiveButton("ပြီးပြီ", null)
            .show()
    }

    private fun nextLine() {
        VoicePlayer.stop()
        if (lines.isEmpty()) return
        lineIdx = (lineIdx + 1) % lines.size
        showLine(lineIdx, true)
    }

    private fun showLine(idx: Int, playAudio: Boolean) {
        if (lines.isEmpty()) return
        val cur = lines[idx]
        bubbleText.text = "${cur.text}\n(နှိပ်ပြီး ကျော်ရန် ${idx + 1}/${lines.size})"
        if (playAudio) VoicePlayer.play(this, cur.tid)
    }

    private fun updateHud() {
        goldTxt.text = "$gold"
        elixirTxt.text = "$elixir"
        gemTxt.text = "$gems"
        trophyTxt.text = "$trophies"
    }

    private fun makePill(iconRes: Int, initial: String, bind: (TextView) -> Unit): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(Color.argb(185, 25, 25, 25), Color.parseColor("#D4AF37"), 14f)
            setPadding(10, 6, 14, 6)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { setMargins(6, 0, 6, 0) }
        }
        val iv = ImageView(this).apply { setImageResource(iconRes); layoutParams = LinearLayout.LayoutParams(34, 34) }
        val tv = TextView(this).apply { text = initial; textSize = 14f; setTextColor(Color.WHITE); setPadding(8, 0, 0, 0) }
        bind(tv)
        row.addView(iv); row.addView(tv)
        return row
    }

    private fun makeIconBtn(iconRes: Int, label: String, color: Int, onClick: () -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = rounded(color, Color.parseColor("#FFE082"), 18f)
            setPadding(8, 6, 8, 6)
            setOnClickListener { onClick() }
            addView(ImageView(this@MainActivity).apply { setImageResource(iconRes); layoutParams = LinearLayout.LayoutParams(42, 42) })
            addView(TextView(this@MainActivity).apply {
                tag = "label"
                text = label
                textSize = 12f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
            })
        }
    }

    private fun rounded(fill: Int, stroke: Int, radius: Float) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = radius
        setStroke(3, stroke)
    }

    private fun loadManifest() {
        try {
            val txt = assets.open("voice_manifest.json").bufferedReader().use { it.readText() }
            val arr = JSONObject(txt).getJSONArray("clips")
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                lines.add(VoiceLine(obj.getString("tid"), obj.optString("text_my", obj.getString("tid"))))
            }
        } catch (_: Exception) {}
    }

    private fun loadBmp(path: String): Bitmap? = try {
        assets.open(path).use { BitmapFactory.decodeStream(it) }
    } catch (_: Exception) { null }

    override fun onPause() { super.onPause(); VoicePlayer.stop() }
    override fun onDestroy() { VoicePlayer.stop(); super.onDestroy() }
}
