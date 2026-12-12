package io.github.davikr1007.photoguide

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/* 코드로 만드는 작은 화면 조각들 */
object Ui {
    const val YELLOW = "#FFD43B"
    const val BG = "#EE1C1F26"
    const val CHIP = "#FF2C313C"

    fun dp(ctx: Context, v: Float) = (v * ctx.resources.displayMetrics.density).toInt()

    fun round(color: String, radiusDp: Float, ctx: Context) = GradientDrawable().apply {
        setColor(Color.parseColor(color)); cornerRadius = radiusDp * ctx.resources.displayMetrics.density
    }

    fun text(ctx: Context, s: String, sizeSp: Float = 14f, color: String = "#FFFFFFFF", bold: Boolean = false) =
        TextView(ctx).apply {
            text = s; textSize = sizeSp; setTextColor(Color.parseColor(color))
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setLineSpacing(0f, 1.15f)
        }

    fun button(ctx: Context, s: String, primary: Boolean = false, onClick: () -> Unit) =
        TextView(ctx).apply {
            text = s; textSize = 14f; gravity = Gravity.CENTER
            minHeight = dp(ctx, 40f)
            setPadding(dp(ctx, 12f), dp(ctx, 8f), dp(ctx, 12f), dp(ctx, 8f))
            setSelectedStyle(this, primary)
            isClickable = true
            setOnClickListener { onClick() }
        }

    fun setSelectedStyle(v: TextView, on: Boolean) {
        val ctx = v.context
        v.background = round(if (on) YELLOW else CHIP, 10f, ctx)
        v.setTextColor(Color.parseColor(if (on) "#FF1C1F26" else "#FFFFFFFF"))
        v.setTypeface(null, if (on) Typeface.BOLD else Typeface.NORMAL)
    }

    fun row(ctx: Context, vararg views: View, weight: Boolean = true) = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        for ((i, v) in views.withIndex()) {
            val lp = if (weight) LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            else LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            if (i > 0) lp.leftMargin = dp(ctx, 6f)
            addView(v, lp)
        }
    }

    fun vgap(ctx: Context, v: View, topDp: Float = 8f): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(ctx, topDp)
        }
}

/* 높이 상한이 있는 스크롤 영역 */
class MaxHeightScrollView(ctx: Context, private val maxPx: () -> Int) : ScrollView(ctx) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(maxPx(), MeasureSpec.AT_MOST))
    }
}
