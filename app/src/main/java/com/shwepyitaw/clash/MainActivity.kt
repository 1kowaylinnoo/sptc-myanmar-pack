package com.shwepyitaw.clash

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.MediaPlayer
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONObject

object BurmeseVoicePlayer {
    private var player: MediaPlayer? = null

    fun playTid(context: Context, tid: String) {
        stop()
        try {
            val afd = context.assets.openFd("voices/$tid.mp3")
            player = MediaPlayer().apply {
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                setOnCompletionListener { stop() }
                prepare()
                start()
            }
        } catch (_: Exception) {
        }
    }

    fun stop() {
        player?.let {
            try {
                if (it.isPlaying) it.stop()
            } catch (_: Exception) {}
            try {
                it.release()
            } catch (_: Exception) {}
        }
        player = null
    }
}

class MainActivity : Activity() {
    private data class VoiceLine(val tid: String, val text: String, val character: String)
    private data class HeroSprite(val file: String, val nameMy: String, val role: String)

    private val lines = mutableListOf<VoiceLine>()
    private var lineIdx = 0
    private lateinit var bubbleText: TextView
    private lateinit var portraitView: ImageView
    private lateinit var heroPreview: ImageView
    private lateinit var heroTitle: TextView

    private val heroes = listOf(
        HeroSprite("sprites/dha_warrior.png", "ဓားကိုင်စစ်သည်", "ရှေ့တန်းစစ်သည်"),
        HeroSprite("sprites/royal_archer.png", "လေးသည်တော်", "အဝေးပစ်လေးသည်"),
        HeroSprite("sprites/bilu_giant.png", "ဘီလူးကြီး", "ခံတပ်ဖျက်စစ်သည်"),
        HeroSprite("sprites/golden_naga_dragon.png", "ရွှေနဂါး", "ဝေဟင်နဂါး"),
        HeroSprite("sprites/dha_king_hero.png", "ဓားမင်းကြီး", "သူရဲကောင်းဘုရင်"),
        HeroSprite("sprites/weikza_wizard.png", "မှော်ပညာရှင်", "မီးမှော်ဆရာ"),
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadManifest()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#1D2E1A"))
            setPadding(24, 20, 24, 16)
        }

        val header = TextView(this).apply {
            text = "ရွှေပြည်တော် Clash — မြန်မာစတိုင် ဇာတ်ကောင်နဲ့ အသံအစုံ"
            textSize = 20f
            setTextColor(Color.parseColor("#FFD54F"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 12)
        }
        root.addView(header)

        // Center showcase row: Hero preview + Dialogue box
        val midRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
        }

        val leftCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
        }
        heroPreview = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
        }
        heroTitle = TextView(this).apply {
            textSize = 18f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 4, 0, 4)
        }
        leftCard.addView(heroPreview)
        leftCard.addView(heroTitle)
        midRow.addView(leftCard)

        val rightCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.25f)
            setPadding(16, 8, 8, 8)
        }

        val bubbleBg = GradientDrawable().apply {
            setColor(Color.parseColor("#FFF8E7"))
            cornerRadius = 24f
            setStroke(4, Color.parseColor("#C6932C"))
        }
        val dialogRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = bubbleBg
            setPadding(18, 16, 18, 16)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        portraitView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(150, 150)
        }
        loadBitmap("portrait/burmese_villager_guide.png")?.let { portraitView.setImageBitmap(it) }
        bubbleText = TextView(this).apply {
            textSize = 16f
            setTextColor(Color.parseColor("#2B1B0E"))
            setPadding(16, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        dialogRow.addView(portraitView)
        dialogRow.addView(bubbleText)
        dialogRow.setOnClickListener { nextLine() }
        rightCard.addView(dialogRow)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 14, 0, 0)
        }
        val playBtn = Button(this).apply {
            text = "ပြန်နားထောင်"
            setOnClickListener { showCurrentLine(true) }
        }
        val skipBtn = Button(this).apply {
            text = "ရပ် / ကျော်"
            setOnClickListener {
                BurmeseVoicePlayer.stop()
                nextLine()
            }
        }
        btnRow.addView(playBtn)
        btnRow.addView(skipBtn)
        rightCard.addView(btnRow)
        midRow.addView(rightCard)
        root.addView(midRow)

        // Bottom hero selector bar
        val scroll = HorizontalScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 0)
        }
        heroes.forEach { h ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(10, 6, 10, 6)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#2E4629"))
                    cornerRadius = 16f
                    setStroke(2, Color.parseColor("#D4AF37"))
                }
                val lp = LinearLayout.LayoutParams(160, 140)
                lp.setMargins(6, 0, 6, 0)
                layoutParams = lp
                setOnClickListener { selectHero(h) }
            }
            val iv = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(90, 90)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            loadBitmap(h.file)?.let { iv.setImageBitmap(it) }
            val tv = TextView(this).apply {
                text = h.nameMy
                textSize = 11f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
            }
            card.addView(iv)
            card.addView(tv)
            bar.addView(card)
        }
        scroll.addView(bar)
        root.addView(scroll)

        setContentView(root)
        selectHero(heroes.first())
        showCurrentLine(false)
    }

    private fun selectHero(h: HeroSprite) {
        loadBitmap(h.file)?.let { heroPreview.setImageBitmap(it) }
        heroTitle.text = "${h.nameMy} (${h.role})"
    }

    private fun nextLine() {
        BurmeseVoicePlayer.stop()
        if (lines.isEmpty()) return
        lineIdx = (lineIdx + 1) % lines.size
        showCurrentLine(true)
    }

    private fun showCurrentLine(playAudio: Boolean) {
        if (lines.isEmpty()) return
        val cur = lines[lineIdx]
        bubbleText.text = "[${lineIdx + 1}/${lines.size}] ${cur.text}"
        if (playAudio) BurmeseVoicePlayer.playTid(this, cur.tid)
    }

    private fun loadManifest() {
        try {
            val txt = assets.open("voice_manifest.json").bufferedReader().use { it.readText() }
            val arr = JSONObject(txt).getJSONArray("clips")
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                lines.add(
                    VoiceLine(
                        tid = obj.getString("tid"),
                        text = obj.optString("text_my", obj.optString("burmese_text", obj.getString("tid"))),
                        character = obj.optString("character", "villager_female")
                    )
                )
            }
        } catch (_: Exception) {}
    }

    private fun loadBitmap(assetPath: String): Bitmap? = try {
        assets.open(assetPath).use { BitmapFactory.decodeStream(it) }
    } catch (_: Exception) {
        null
    }

    override fun onPause() {
        super.onPause()
        BurmeseVoicePlayer.stop()
    }

    override fun onDestroy() {
        BurmeseVoicePlayer.stop()
        super.onDestroy()
    }
}
