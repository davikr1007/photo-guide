package io.github.davikr1007.photoguide

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

/*
 * 다른 앱(삼성 카메라) 위에 창 세 개를 띄워요.
 *  1. 가이드: 화면 전체, 터치는 아래 카메라로 그대로 넘어감
 *  2. 작은 버튼 막대: 이전 / 패널 / 다음 / 숨김 (끌어서 옮기기)
 *  3. 패널: 모드·카드 고르기, 진하기, 위치 맞추기, 카메라 열기
 * 나중에 카메라 화면을 따라 자동으로 바꾸는 기능은 selectCard()를 부르면 돼요.
 */
class OverlayService : Service(), SensorEventListener {

    private lateinit var wm: WindowManager
    private lateinit var prefs: Prefs
    private lateinit var guide: GuideView
    private lateinit var guideLp: WindowManager.LayoutParams
    private lateinit var bubble: LinearLayout
    private lateinit var bubbleLp: WindowManager.LayoutParams
    private var panel: View? = null
    private var guideHidden = false
    private var sensors: SensorManager? = null
    private var listening = false
    private var smooth: Float? = null

    private var mode = "portrait"
    private var idx = 0
    private val card get() = Guides.CARDS.getValue(mode)[idx]

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        running = true
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = Prefs(this)
        mode = prefs.mode
        idx = prefs.index(mode)
        startInForeground()
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "'다른 앱 위에 표시' 권한을 먼저 켜 주세요", Toast.LENGTH_LONG).show()
            stopSelf(); return
        }
        addGuide()
        addBubble()
        applyCard()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { stopSelf(); return START_NOT_STICKY }
            ACTION_PANEL -> if (::bubble.isInitialized && panel == null) openPanel()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        stopSensor()
        panel?.let { runCatching { wm.removeView(it) } }
        if (::bubble.isInitialized) runCatching { wm.removeView(bubble) }
        if (::guide.isInitialized) runCatching { wm.removeView(guide) }
        super.onDestroy()
    }

    /* ---------- 알림 (안드로이드가 앱을 끄지 않게) ---------- */
    private fun startInForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "구도 가이드 표시 중", NotificationManager.IMPORTANCE_LOW)
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, OverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val open = PendingIntent.getActivity(
            this, 2, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("구도 가이드가 떠 있어요")
            .setContentText("다 찍었으면 '끄기'를 눌러 주세요")
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "끄기", stop).build())
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTI_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTI_ID, n)
        }
    }

    /* ---------- 창 만들기 ---------- */
    private fun baseLp(w: Int, h: Int, flags: Int) = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        if (Build.VERSION.SDK_INT >= 28) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private fun addGuide() {
        guide = GuideView(this)
        guideLp = baseLp(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        )
        // 안드로이드 12부터는 창 투명도가 0.8 이하여야 아래 앱으로 터치가 넘어가요.
        guideLp.alpha = prefs.alpha
        guide.grid = prefs.grid
        guide.aspectIndex = prefs.aspect
        guide.topRatio = prefs.top
        guide.tipOn = prefs.tipOn
        wm.addView(guide, guideLp)
    }

    private fun screenW(): Int = resources.displayMetrics.widthPixels
    private fun screenH(): Int = resources.displayMetrics.heightPixels
    private fun dp(v: Float) = Ui.dp(this, v)

    @SuppressLint("ClickableViewAccessibility")
    private fun addBubble() {
        bubble = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = Ui.round("#CC1C1F26", 22f, this@OverlayService)
            setPadding(dp(3f), dp(4f), dp(3f), dp(4f))
        }
        fun b(label: String, size: Float = 18f, onClick: () -> Unit) = TextView(this).apply {
            text = label; textSize = size; gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
            setOnClickListener { onClick() }
            bubble.addView(this, LinearLayout.LayoutParams(dp(40f), dp(42f)))
        }
        b("‹") { step(-1) }
        val handle = b("구도", 12f) { togglePanel() }
        handle.setTextColor(0xFFFFD43B.toInt())
        b("›") { step(1) }
        eyeBtn = b("숨김", 11f) { toggleGuide() }

        bubbleLp = baseLp(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        ).apply {
            x = if (prefs.bubbleX >= 0) prefs.bubbleX else screenW() - dp(52f)
            y = if (prefs.bubbleY >= 0) prefs.bubbleY else (screenH() * 0.30f).toInt()
        }

        // 가운데 '구도' 글자를 끌면 막대가 움직여요.
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var moved = false
        handle.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX; downY = e.rawY; startX = bubbleLp.x; startY = bubbleLp.y; moved = false; true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    if (!moved && (abs(dx) > slop || abs(dy) > slop)) moved = true
                    if (moved) {
                        bubbleLp.x = (startX + dx).toInt().coerceIn(0, screenW() - bubble.width)
                        bubbleLp.y = (startY + dy).toInt().coerceIn(0, screenH() - bubble.height)
                        wm.updateViewLayout(bubble, bubbleLp)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) { prefs.bubbleX = bubbleLp.x; prefs.bubbleY = bubbleLp.y } else v.performClick()
                    true
                }
                else -> false
            }
        }
        wm.addView(bubble, bubbleLp)
    }

    private var eyeBtn: TextView? = null

    /* ---------- 카드 바꾸기 ---------- */
    fun selectCard(newMode: String, newIdx: Int) {
        mode = newMode
        idx = newIdx.coerceIn(0, Guides.CARDS.getValue(mode).size - 1)
        prefs.mode = mode
        prefs.setIndex(mode, idx)
        applyCard()
    }

    private fun step(d: Int) {
        val n = Guides.CARDS.getValue(mode).size
        selectCard(mode, (idx + d + n) % n)
        if (guideHidden) toggleGuide()
    }

    private fun applyCard() {
        guide.card = card
        if (card.ang != null && !guideHidden) startSensor() else stopSensor()
        refreshPanel?.invoke()
    }

    private fun toggleGuide() {
        guideHidden = !guideHidden
        guide.visibility = if (guideHidden) View.GONE else View.VISIBLE
        eyeBtn?.text = if (guideHidden) "보임" else "숨김"
        applyCard()
    }

    /* ---------- 기울기 (음식 각도) ---------- */
    private fun startSensor() {
        if (listening) return
        val sm = sensors ?: (getSystemService(SENSOR_SERVICE) as SensorManager).also { sensors = it }
        val acc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        listening = sm.registerListener(this, acc, SensorManager.SENSOR_DELAY_UI)
    }

    private fun stopSensor() {
        if (listening) sensors?.unregisterListener(this)
        listening = false
        smooth = null
        if (::guide.isInitialized) guide.angle = null
    }

    override fun onSensorChanged(e: SensorEvent) {
        val (x, y, z) = Triple(e.values[0], e.values[1], e.values[2])
        // 0° = 폰을 세움(카메라가 앞을 봄), 90° = 바닥과 평행(카메라가 아래를 봄)
        val a = Math.toDegrees(atan2(abs(z).toDouble(), sqrt((x * x + y * y).toDouble()))).toFloat()
        val s = smooth?.let { it + (a - it) * 0.25f } ?: a
        smooth = s
        guide.angle = s
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    /* ---------- 패널 ---------- */
    private var refreshPanel: (() -> Unit)? = null

    private fun togglePanel() = if (panel == null) openPanel() else closePanel()

    private fun closePanel() {
        panel?.let { runCatching { wm.removeView(it) } }
        panel = null
        refreshPanel = null
        guide.showFrame = false
    }

    private fun openPanel() {
        val ctx = this
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = Ui.round(Ui.BG, 16f, ctx)
            setPadding(dp(14f), dp(12f), dp(14f), dp(14f))
        }

        // 1. 모드 + 닫기
        val modeBtns = Guides.MODES.map { m ->
            Ui.button(ctx, Guides.LABELS.getValue(m)) { selectCard(m, prefs.index(m)) }
        }
        val close = Ui.button(ctx, "닫기") { closePanel() }
        box.addView(Ui.row(ctx, *modeBtns.toTypedArray(), close))

        // 2. 카드 칩
        val chipRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val chipScroll = HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            addView(chipRow)
        }
        box.addView(chipScroll, Ui.vgap(ctx, chipScroll, 10f))

        // 3. 설명
        val title = Ui.text(ctx, "", 16f, bold = true)
        val samsung = Ui.text(ctx, "", 13.5f, "#FFFFD43B")
        val tips = Ui.text(ctx, "", 13f, "#FFC9CED8")
        val info = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        info.addView(title)
        info.addView(samsung, Ui.vgap(ctx, samsung, 6f))
        info.addView(tips, Ui.vgap(ctx, tips, 6f))
        val infoScroll = MaxHeightScrollView(ctx) { (screenH() * 0.22f).toInt() }.apply { addView(info) }
        box.addView(infoScroll, Ui.vgap(ctx, infoScroll, 10f))

        // 4. 이전/다음/안내선
        val gridBtn = Ui.button(ctx, "") {
            val g = Guides.GRIDS
            prefs.grid = g[(g.indexOf(prefs.grid) + 1) % g.size]
            guide.grid = prefs.grid
            refreshPanel?.invoke()
        }
        box.addView(
            Ui.row(ctx, Ui.button(ctx, "‹ 이전") { step(-1) }, Ui.button(ctx, "다음 ›") { step(1) }),
            Ui.vgap(ctx, box, 10f)
        )
        box.addView(gridBtn, Ui.vgap(ctx, gridBtn, 6f))

        // 5. 진하기
        val alphaLabel = Ui.text(ctx, "", 13f, "#FFC9CED8")
        val seek = SeekBar(ctx).apply {
            max = 60
            progress = ((prefs.alpha - Prefs.MIN_ALPHA) * 100).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    val a = Prefs.MIN_ALPHA + p / 100f
                    prefs.alpha = a
                    guideLp.alpha = prefs.alpha
                    wm.updateViewLayout(guide, guideLp)
                    alphaLabel.text = "가이드 진하기 ${(prefs.alpha * 100).toInt()}% (최대 80%)"
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        alphaLabel.text = "가이드 진하기 ${(prefs.alpha * 100).toInt()}% (최대 80%)"
        box.addView(alphaLabel, Ui.vgap(ctx, alphaLabel, 12f))
        box.addView(seek, Ui.vgap(ctx, seek, 2f))

        // 6. 팁 글씨, 숨기기
        val tipBtn = Ui.button(ctx, "") {
            prefs.tipOn = !prefs.tipOn; guide.tipOn = prefs.tipOn; refreshPanel?.invoke()
        }
        val hideBtn = Ui.button(ctx, "") { toggleGuide() }
        box.addView(Ui.row(ctx, tipBtn, hideBtn), Ui.vgap(ctx, box, 8f))

        // 7. 위치 맞추기
        val posLabel = Ui.text(ctx, "위치 맞추기: 파란 테두리를 카메라 화면에 맞춰요", 13f, "#FFA5D8FF")
        box.addView(posLabel, Ui.vgap(ctx, posLabel, 12f))
        fun nudge(d: Float) {
            prefs.top = (prefs.top + d).coerceIn(-0.5f, 1.5f); guide.topRatio = prefs.top
        }
        val aspectBtn = Ui.button(ctx, "") {
            prefs.aspect = (prefs.aspect + 1) % Guides.ASPECTS.size
            guide.aspectIndex = prefs.aspect
            refreshPanel?.invoke()
        }
        box.addView(
            Ui.row(
                ctx,
                Ui.button(ctx, "위로") { nudge(-0.01f) },
                Ui.button(ctx, "아래로") { nudge(0.01f) },
                aspectBtn,
                Ui.button(ctx, "처음대로") {
                    prefs.top = Prefs.DEFAULT_TOP; prefs.aspect = 0
                    guide.topRatio = prefs.top; guide.aspectIndex = 0; refreshPanel?.invoke()
                }
            ),
            Ui.vgap(ctx, box, 6f)
        )

        // 8. 카메라 열기, 끄기
        box.addView(
            Ui.row(
                ctx,
                Ui.button(ctx, "삼성 카메라 열기", primary = true) { closePanel(); openCamera(this) },
                Ui.button(ctx, "가이드 끄기") { stopSelf() }
            ),
            Ui.vgap(ctx, box, 12f)
        )

        refreshPanel = {
            for ((i, m) in Guides.MODES.withIndex()) Ui.setSelectedStyle(modeBtns[i], m == mode)
            chipRow.removeAllViews()
            for ((i, c) in Guides.CARDS.getValue(mode).withIndex()) {
                val chip = Ui.button(ctx, c.name) { selectCard(mode, i) }
                Ui.setSelectedStyle(chip, i == idx)
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
                )
                if (i > 0) lp.leftMargin = dp(6f)
                chipRow.addView(chip, lp)
            }
            val c = card
            title.text = "${c.name} · ${c.tip}"
            samsung.text = "삼성 카메라: ${c.samsung}"
            tips.text = c.tips.joinToString("\n") { "• $it" }
            gridBtn.text = "안내선: ${Guides.GRID_LABELS.getValue(prefs.grid)}"
            tipBtn.text = if (prefs.tipOn) "화면 팁 글씨 끄기" else "화면 팁 글씨 켜기"
            hideBtn.text = if (guideHidden) "가이드 보이기" else "가이드 숨기기"
            aspectBtn.text = "비율 ${Guides.ASPECT_LABELS[prefs.aspect]}"
        }
        refreshPanel?.invoke()

        val lp = baseLp(
            screenW() - dp(20f), WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        ).apply {
            x = dp(10f)
            y = dp(40f)
        }
        panel = box
        wm.addView(box, lp)
        guide.showFrame = true
        if (guideHidden) toggleGuide()
    }

    companion object {
        const val ACTION_STOP = "stop"
        const val ACTION_PANEL = "panel"
        private const val CHANNEL = "overlay"
        private const val NOTI_ID = 7
        @Volatile var running = false

        /* 삼성 카메라를 먼저, 없으면 기본 카메라를 열어요 */
        fun openCamera(ctx: Context): Boolean {
            val base = Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val tries = listOf(
                Intent(base).setPackage("com.sec.android.app.camera"),
                ctx.packageManager.getLaunchIntentForPackage("com.sec.android.app.camera")
                    ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                base
            )
            for (i in tries) {
                if (i == null) continue
                try { ctx.startActivity(i); return true } catch (_: Exception) {}
            }
            Toast.makeText(ctx, "카메라 앱을 열지 못했어요. 직접 열어 주세요.", Toast.LENGTH_LONG).show()
            return false
        }
    }
}
