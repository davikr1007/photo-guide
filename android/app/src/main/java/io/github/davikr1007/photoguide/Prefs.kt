package io.github.davikr1007.photoguide

import android.content.Context

/* 마지막으로 고른 값 기억하기 (휴대폰 안에만 저장) */
class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("guide", Context.MODE_PRIVATE)

    var mode: String
        get() = sp.getString("mode", "portrait")!!.takeIf { it in Guides.MODES } ?: "portrait"
        set(v) = sp.edit().putString("mode", v).apply()

    fun index(mode: String): Int =
        sp.getInt("idx.$mode", 0).coerceIn(0, Guides.CARDS.getValue(mode).size - 1)

    fun setIndex(mode: String, i: Int) = sp.edit().putInt("idx.$mode", i).apply()

    /* 가이드 진하기 0.2~0.8 (안드로이드는 0.8을 넘는 겹침 창 아래로 터치를 넘기지 않아요) */
    var alpha: Float
        get() = sp.getFloat("alpha", 0.7f).coerceIn(MIN_ALPHA, MAX_ALPHA)
        set(v) = sp.edit().putFloat("alpha", v.coerceIn(MIN_ALPHA, MAX_ALPHA)).apply()

    var grid: String
        get() = sp.getString("grid", "auto")!!.takeIf { it in Guides.GRIDS } ?: "auto"
        set(v) = sp.edit().putString("grid", v).apply()

    var aspect: Int
        get() = sp.getInt("aspect", 0).coerceIn(0, Guides.ASPECTS.size - 1)
        set(v) = sp.edit().putInt("aspect", v).apply()

    /* 사진 프레임 위쪽 위치: 화면 너비에 대한 비율 (갤럭시 기본 카메라 3:4 기준 약 0.17) */
    var top: Float
        get() = sp.getFloat("top", DEFAULT_TOP)
        set(v) = sp.edit().putFloat("top", v).apply()

    var tipOn: Boolean
        get() = sp.getBoolean("tipOn", true)
        set(v) = sp.edit().putBoolean("tipOn", v).apply()

    var bubbleX: Int
        get() = sp.getInt("bx", -1)
        set(v) = sp.edit().putInt("bx", v).apply()

    var bubbleY: Int
        get() = sp.getInt("by", -1)
        set(v) = sp.edit().putInt("by", v).apply()

    companion object {
        const val MIN_ALPHA = 0.2f
        const val MAX_ALPHA = 0.8f
        const val DEFAULT_TOP = 0.17f
    }
}
