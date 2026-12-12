package io.github.davikr1007.photoguide

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.View
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/* 카메라 위에 그려지는 안내선. 터치는 받지 않아요(창에 FLAG_NOT_TOUCHABLE). */
class GuideView(ctx: Context) : View(ctx) {

    var card: Card = Guides.CARDS.getValue("portrait")[0]
        set(v) { field = v; invalidate() }
    var grid: String = "auto"
        set(v) { field = v; invalidate() }
    var aspectIndex: Int = 0
        set(v) { field = v; invalidate() }
    var topRatio: Float = Prefs.DEFAULT_TOP
        set(v) { field = v; invalidate() }
    var tipOn: Boolean = true
        set(v) { field = v; invalidate() }
    /* 위치 맞추기 중이면 프레임 테두리를 보여줘요 */
    var showFrame: Boolean = false
        set(v) { field = v; invalidate() }
    /* 폰 기울기(0 = 세워서, 90 = 바닥과 평행). 모르면 null */
    var angle: Float? = null
        set(v) {
            val old = field
            field = v
            if (old == null || v == null || abs(old - v) >= 0.5f) invalidate()
        }

    private val d = resources.displayMetrics.density
    private val sp = resources.displayMetrics.scaledDensity
    private val yellow = Color.parseColor("#FFD43B")
    private val green = Color.parseColor("#69DB7C")

    private val gridShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 3f * d; color = Color.argb(110, 0, 0, 0)
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 1.4f * d; color = Color.argb(235, 255, 255, 255)
    }
    private val hintShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 4.5f * d; color = Color.argb(120, 0, 0, 0)
        pathEffect = DashPathEffect(floatArrayOf(10f * d, 7f * d), 0f)
    }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 2.5f * d; color = yellow
        pathEffect = DashPathEffect(floatArrayOf(10f * d, 7f * d), 0f)
    }
    private val markPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 3f * d; color = yellow
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = yellow }
    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 3f * d; color = Color.parseColor("#4DABF7")
    }
    private val labelBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(170, 0, 0, 0) }
    private val labelText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = yellow; textSize = 13f * sp; isFakeBoldText = true
    }
    private val tipText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; textSize = 14.5f * sp
    }
    private val loc = IntArray(2)
    private val frame = RectF()

    /* 지금 보이는 사진 프레임(화면 좌표 → 이 뷰 좌표) */
    fun frameRect(): RectF {
        getLocationOnScreen(loc)
        val w = width.toFloat()
        val ratio = Guides.ASPECTS[aspectIndex]
        if (ratio == 0f) {
            frame.set(0f, 0f, w, height.toFloat())
        } else {
            val h = w * ratio
            val top = topRatio * w - loc[1]
            frame.set(0f, top, w, top + h)
        }
        return frame
    }

    private fun resolvedGrid(): String = if (grid == "auto") (card.grid ?: "thirds") else grid

    override fun onDraw(canvas: Canvas) {
        val f = frameRect()
        if (showFrame) {
            canvas.drawRect(f.left + 1.5f * d, f.top, f.right - 1.5f * d, f.bottom, framePaint)
        }
        drawGrid(canvas, f, resolvedGrid())
        val c = card
        fun px(x: Float) = f.left + x * f.width()
        fun py(y: Float) = f.top + y * f.height()

        for (g in c.diags) line(canvas, px(g.x1), py(g.y1), px(g.x2), py(g.y2), hintShadow, hintPaint)
        for (l in c.lines) {
            line(canvas, f.left, py(l.y), f.right, py(l.y), hintShadow, hintPaint)
            label(canvas, l.t, 0.5f, (l.y - 0.035f).coerceIn(0.04f, 0.95f), f)
        }
        for (l in c.vlines) {
            line(canvas, px(l.x), f.top, px(l.x), f.bottom, hintShadow, hintPaint)
            label(canvas, l.t, l.x, 0.30f, f)
        }
        for (z in c.zones) {
            val r = RectF(px(z.x), py(z.y), px(z.x + z.w), py(z.y + z.h))
            canvas.drawRect(r, hintShadow); canvas.drawRect(r, hintPaint)
            label(canvas, z.t, z.x + z.w / 2, z.y + 0.04f, f)
        }
        for (m in c.marks) {
            val r = 16f * d
            canvas.drawCircle(px(m.x), py(m.y), r, gridShadow)
            canvas.drawCircle(px(m.x), py(m.y), r, markPaint)
            canvas.drawCircle(px(m.x), py(m.y), 3f * d, dotPaint)
            label(canvas, m.t, m.x, m.y + 0.06f, f)
        }
        drawTip(canvas, f)
        if (showFrame) {
            label(canvas, "파란 테두리를 카메라 화면에 맞춰 주세요", 0.5f, 0.5f, f, Color.parseColor("#A5D8FF"))
        }
    }

    private fun line(c: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, s: Paint, p: Paint) {
        c.drawLine(x1, y1, x2, y2, s); c.drawLine(x1, y1, x2, y2, p)
    }

    private fun drawGrid(c: Canvas, f: RectF, g: String) {
        fun v(x: Float) = line(c, f.left + x * f.width(), f.top, f.left + x * f.width(), f.bottom, gridShadow, gridPaint)
        fun h(y: Float) = line(c, f.left, f.top + y * f.height(), f.right, f.top + y * f.height(), gridShadow, gridPaint)
        when (g) {
            "thirds" -> { v(T3); v(T6); h(T3); h(T6) }
            "phi" -> { v(0.382f); v(0.618f); h(0.382f); h(0.618f) }
            "diag" -> {
                line(c, f.left, f.top, f.right, f.bottom, gridShadow, gridPaint)
                line(c, f.right, f.top, f.left, f.bottom, gridShadow, gridPaint)
            }
            "center" -> {
                v(0.5f); h(0.5f)
                val r = min(f.width(), f.height()) * 0.12f
                c.drawCircle(f.centerX(), f.centerY(), r, gridShadow)
                c.drawCircle(f.centerX(), f.centerY(), r, gridPaint)
            }
        }
    }

    private fun label(c: Canvas, t: String, x: Float, y: Float, f: RectF, color: Int = yellow) {
        labelText.color = color
        val cx = f.left + x.coerceIn(0.18f, 0.82f) * f.width()
        val cy = f.top + y * f.height()
        val tw = labelText.measureText(t)
        val padX = 7f * d
        val padY = 4f * d
        val fm = labelText.fontMetrics
        val th = fm.descent - fm.ascent
        val r = RectF(cx - tw / 2 - padX, cy - th / 2 - padY, cx + tw / 2 + padX, cy + th / 2 + padY)
        c.drawRoundRect(r, 8f * d, 8f * d, labelBg)
        c.drawText(t, cx - tw / 2, cy - (fm.ascent + fm.descent) / 2, labelText)
    }

    private fun drawTip(c: Canvas, f: RectF) {
        val card = card
        val sb = StringBuilder()
        sb.append(card.name)
        if (tipOn) sb.append(" · ").append(card.tip)
        val a = angle
        var ok = false
        if (card.ang != null) {
            sb.append("\n")
            if (a == null) sb.append("기울기 읽는 중 · 목표 ${card.ang}°")
            else {
                val cur = a.roundToInt()
                ok = abs(cur - card.ang) <= 5
                sb.append("지금 ${cur}° · 목표 ${card.ang}°").append(if (ok) "  좋아요" else "")
            }
        }
        val margin = 10f * d
        val maxW = (f.width() - margin * 4).toInt().coerceAtLeast(50)
        tipText.color = Color.WHITE
        val layout = StaticLayout.Builder.obtain(sb, 0, sb.length, tipText, maxW)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(2f * d, 1f).build()
        var lw = 0f
        for (i in 0 until layout.lineCount) lw = max(lw, layout.getLineWidth(i))
        val pad = 9f * d
        val left = f.left + margin
        val top = max(f.top + margin, 0f)
        val box = RectF(left, top, left + lw + pad * 2, top + layout.height + pad * 2)
        labelBg.alpha = if (ok) 200 else 170
        c.drawRoundRect(box, 10f * d, 10f * d, labelBg)
        labelBg.alpha = 170
        if (ok) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 2.5f * d; color = green
            }
            c.drawRoundRect(box, 10f * d, 10f * d, p)
        }
        c.save()
        c.translate(left + pad, top + pad)
        layout.draw(c)
        c.restore()
    }
}
