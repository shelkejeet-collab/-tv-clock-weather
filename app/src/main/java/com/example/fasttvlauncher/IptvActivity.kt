package com.example.fasttvlauncher

import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import java.util.concurrent.Executors

class IptvActivity : AppCompatActivity() {

    private val categories = listOf("Favorites", "All", "Marathi", "Hindi", "News", "Entertainment", "Sports", "Movies")
    private var selectedCategory = "Marathi"
    private var allChannels: List<ChannelItem> = emptyList()
    private var visibleChannels: List<ChannelItem> = emptyList()
    private var currentChannelIdx = -1

    private val ioPool = Executors.newSingleThreadExecutor()
    private var player: ExoPlayer? = null

    private lateinit var listLayout: LinearLayout
    private lateinit var playerContainer: FrameLayout
    private lateinit var playerView: PlayerView
    private lateinit var tvStatus: TextView
    private lateinit var tvPlayingTitle: TextView
    private lateinit var btnScaleMode: TextView
    private lateinit var btnPlayerFav: TextView
    private val catButtons = mutableMapOf<String, TextView>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildUi())
        loadPlaylist()
    }

    override fun onResume() {
        super.onResume()
        // On the channel list keep overlay hidden; inside full-screen player show corner clock!
        OverlayWidgetService.setLauncherVisible(this, playerContainer.visibility != View.VISIBLE)
    }

    override fun onPause() {
        player?.pause()
        OverlayWidgetService.setLauncherVisible(this, false)
        super.onPause()
    }

    override fun onDestroy() {
        player?.release()
        player = null
        ioPool.shutdownNow()
        super.onDestroy()
    }

    @OptIn(UnstableApi::class)
    private fun buildUi(): View {
        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#0A1320"))
        }

        // === CHANNEL BROWSER VIEW ===
        val browser = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(18), dp(24), dp(14))
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(10))
        }
        topRow.addView(makePill("← Home") { finish() })
        val title = TextView(this).apply {
            text = "Live TV (IPTV / M3U)"
            setTextColor(Color.WHITE)
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(12), 0, 0, 0)
        }
        topRow.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        topRow.addView(makePill("↻ Reload") { loadPlaylist() })
        browser.addView(topRow)

        // Category Tabs (Favorites | All | Marathi | Hindi | News | Entertainment | Sports | Movies)
        val catScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val catRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(4), 0, dp(10))
        }
        categories.forEach { cat ->
            val label = if (cat == "Favorites") "★ Favorites" else cat
            val btn = makePill(label) {
                selectedCategory = cat
                updateCategoryUi()
                renderChannels()
            }
            catButtons[cat] = btn
            catRow.addView(btn)
        }
        catScroll.addView(catRow)
        browser.addView(catScroll)

        tvStatus = TextView(this).apply {
            text = "चॅनेल्स लोड होत आहेत…"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 13f
            setPadding(0, 0, 0, dp(8))
        }
        browser.addView(tvStatus)

        val scroll = ScrollView(this)
        listLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(listLayout)
        browser.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        root.addView(browser, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        // === FULL-SCREEN EXOPLAYER VIEW ===
        playerContainer = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            visibility = View.GONE
        }

        playerView = PlayerView(this).apply {
            useController = false
            // Default to FILL so SD / 4:3 channels stretch to full 16:9 screen without cropping bottom news tickers!
            resizeMode = toExoResizeMode(Prefs.getVideoResizeMode(this@IptvActivity))
            setOnClickListener { toggleOverlayControls() }
        }
        playerContainer.addView(
            playerView,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        )

        // Bottom Floating Bar inside Player
        val controls = LinearLayout(this).apply {
            id = View.generateViewId()
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.argb(180, 10, 19, 32))
            setPadding(dp(18), dp(10), dp(18), dp(10))
        }
        tvPlayingTitle = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        btnScaleMode = makePill(scaleModeLabel(Prefs.getVideoResizeMode(this))) { cycleScaleMode() }
        btnPlayerFav = makePill("☆ Favorite") { toggleCurrentFavorite() }
        val btnPrev = makePill("⏮ Prev") { stepChannel(-1) }
        val btnNext = makePill("Next ⏭") { stepChannel(1) }
        val btnBackList = makePill("← List") { closePlayer() }

        controls.addView(tvPlayingTitle, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        controls.addView(btnScaleMode)
        controls.addView(btnPlayerFav)
        controls.addView(btnPrev)
        controls.addView(btnNext)
        controls.addView(btnBackList)

        val ctlLp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM
        )
        playerContainer.addView(controls, ctlLp)
        playerContainer.tag = controls

        root.addView(playerContainer, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        updateCategoryUi()
        return root
    }

    private fun loadPlaylist() {
        tvStatus.text = "चॅनेल्स लोड होत आहेत…"
        ioPool.execute {
            try {
                val localUri = Prefs.getM3uLocalUri(this)
                val text = if (localUri.isNotEmpty()) {
                    contentResolver.openInputStream(Uri.parse(localUri))
                        ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                } else {
                    WeatherNewsHelper.httpGet(Prefs.getM3uUrl(this), 15_000)
                }
                val parsed = M3uParser.parse(text)
                runOnUiThread {
                    allChannels = parsed
                    if (selectedCategory == "Marathi" && parsed.none { it.tags.contains("Marathi") }) {
                        selectedCategory = "All"
                        updateCategoryUi()
                    }
                    renderChannels()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    tvStatus.text = "प्लेलिस्ट लोड झाली नाही (${e.message}). Settings मध्ये M3U लिंक तपासा."
                }
            }
        }
    }

    private fun updateCategoryUi() {
        catButtons.forEach { (cat, btn) -> btn.isSelected = (cat == selectedCategory) }
    }

    private fun renderChannels() {
        listLayout.removeAllViews()
        val favs = Prefs.getFavoriteUrls(this)
        visibleChannels = when (selectedCategory) {
            "Favorites" -> allChannels.filter { favs.contains(it.url) }
            "All" -> allChannels
            else -> allChannels.filter { it.tags.contains(selectedCategory) }
        }
        tvStatus.text = "${selectedCategory}: ${visibleChannels.size} चॅनेल्स  •  ★ वर क्लिक किंवा Long-Press OK ने Favorite जोडा"

        if (visibleChannels.isEmpty()) {
            val empty = TextView(this).apply {
                text = if (selectedCategory == "Favorites") {
                    "अजून एकही Favorite चॅनेल नाही. Marathi किंवा Hindi मध्ये ★ बटण दाबून जोडा."
                } else {
                    "या कॅटेगरीमध्ये चॅनेल्स सापडले नाहीत."
                }
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 14f
                setPadding(dp(8), dp(20), dp(8), dp(20))
            }
            listLayout.addView(empty)
            return
        }

        visibleChannels.forEachIndexed { idx, ch ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_channel_row)
                setPadding(dp(14), dp(10), dp(10), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
            }

            val playArea = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                isFocusable = true
                isClickable = true
                setOnClickListener { openPlayer(idx) }
                setOnLongClickListener {
                    val added = Prefs.toggleFavorite(this@IptvActivity, ch.url)
                    Toast.makeText(
                        this@IptvActivity,
                        if (added) "★ ${ch.name} Favorites मध्ये जोडले" else "${ch.name} Favorites मधून काढले",
                        Toast.LENGTH_SHORT
                    ).show()
                    renderChannels()
                    true
                }
            }
            val tvName = TextView(this).apply {
                text = ch.name
                setTextColor(Color.WHITE)
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                isSingleLine = true
                ellipsize = TextUtils.TruncateAt.END
            }
            val tvGroup = TextView(this).apply {
                text = ch.group
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 11f
            }
            playArea.addView(tvName)
            playArea.addView(tvGroup)

            val isFav = favs.contains(ch.url)
            val favBtn = TextView(this).apply {
                text = if (isFav) "★ Fav" else "☆ Fav"
                setTextColor(if (isFav) Color.parseColor("#FACC15") else Color.WHITE)
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setBackgroundResource(R.drawable.bg_pill_focus)
                setPadding(dp(12), dp(6), dp(12), dp(6))
                isFocusable = true
                isClickable = true
                setOnClickListener {
                    val added = Prefs.toggleFavorite(this@IptvActivity, ch.url)
                    text = if (added) "★ Fav" else "☆ Fav"
                    setTextColor(if (added) Color.parseColor("#FACC15") else Color.WHITE)
                    if (selectedCategory == "Favorites") renderChannels()
                }
            }

            row.addView(playArea, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(favBtn)
            listLayout.addView(row)
        }
    }

    @OptIn(UnstableApi::class)
    private fun openPlayer(idx: Int) {
        if (idx !in visibleChannels.indices) return
        currentChannelIdx = idx
        val ch = visibleChannels[idx]

        if (player == null) {
            player = ExoPlayer.Builder(this).build()
            playerView.player = player
        }
        playerView.resizeMode = toExoResizeMode(Prefs.getVideoResizeMode(this))
        btnScaleMode.text = scaleModeLabel(Prefs.getVideoResizeMode(this))
        tvPlayingTitle.text = ch.name
        updatePlayerFavButton(ch.url)

        player?.setMediaItem(MediaItem.fromUri(ch.url))
        player?.prepare()
        player?.playWhenReady = true

        playerContainer.visibility = View.VISIBLE
        // Show floating transparent corner clock over full-screen Live TV!
        OverlayWidgetService.setLauncherVisible(this, false)
        btnScaleMode.requestFocus()
    }

    private fun closePlayer() {
        player?.stop()
        playerContainer.visibility = View.GONE
        OverlayWidgetService.setLauncherVisible(this, true)
    }

    private fun stepChannel(delta: Int) {
        if (visibleChannels.isEmpty()) return
        val next = (currentChannelIdx + delta + visibleChannels.size) % visibleChannels.size
        openPlayer(next)
    }

    private fun toggleCurrentFavorite() {
        val ch = visibleChannels.getOrNull(currentChannelIdx) ?: return
        Prefs.toggleFavorite(this, ch.url)
        updatePlayerFavButton(ch.url)
        renderChannels()
    }

    private fun updatePlayerFavButton(url: String) {
        val fav = Prefs.getFavoriteUrls(this).contains(url)
        btnPlayerFav.text = if (fav) "★ Favorite" else "☆ Favorite"
        btnPlayerFav.setTextColor(if (fav) Color.parseColor("#FACC15") else Color.WHITE)
    }

    @OptIn(UnstableApi::class)
    private fun cycleScaleMode() {
        val next = (Prefs.getVideoResizeMode(this) + 1) % 3
        Prefs.setVideoResizeMode(this, next)
        playerView.resizeMode = toExoResizeMode(next)
        btnScaleMode.text = scaleModeLabel(next)
    }

    private fun toggleOverlayControls() {
        val ctl = playerContainer.tag as? View ?: return
        ctl.visibility = if (ctl.visibility == View.VISIBLE) View.GONE else View.VISIBLE
    }

    @OptIn(UnstableApi::class)
    private fun toExoResizeMode(mode: Int): Int = when (mode) {
        Prefs.MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        Prefs.MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        else -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    }

    private fun scaleModeLabel(mode: Int): String = when (mode) {
        Prefs.MODE_FIT -> "↔ Fit"
        Prefs.MODE_ZOOM -> "↔ Zoom"
        else -> "↔ Fill (Full)"
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (playerContainer.visibility == View.VISIBLE) {
            when (keyCode) {
                KeyEvent.KEYCODE_BACK -> {
                    closePlayer()
                    return true
                }
                KeyEvent.KEYCODE_CHANNEL_UP -> {
                    stepChannel(1)
                    return true
                }
                KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                    stepChannel(-1)
                    return true
                }
                KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_INFO -> {
                    cycleScaleMode()
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun makePill(text: String, onClick: () -> Unit): TextView = TextView(this).apply {
        this.text = text
        setTextColor(Color.WHITE)
        textSize = 12f
        setBackgroundResource(R.drawable.bg_pill_focus)
        setPadding(dp(12), dp(6), dp(12), dp(6))
        isFocusable = true
        isClickable = true
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginEnd = dp(6) }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
