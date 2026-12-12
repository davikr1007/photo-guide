package io.github.davikr1007.photoguide

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/* 시작 화면: 권한 켜기, 가이드 켜기, 카메라 열기 */
class MainActivity : Activity() {

    private lateinit var permText: TextView
    private lateinit var permBtn: TextView
    private lateinit var runText: TextView
    private var pendingCamera = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val p = Ui.dp(this, 20f)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(p, p * 2, p, p)
        }
        fun add(v: android.view.View, top: Float = 12f) = box.addView(v, Ui.vgap(this, v, top))

        add(Ui.text(this, "구도 가이드", 26f, bold = true), 0f)
        add(Ui.text(this, "삼성 카메라 위에 구도 안내선과 팁을 띄워요. 인물, 풍경, 음식 카드 15장이 들어 있어요.", 15f, "#FFC9CED8"), 8f)

        permText = Ui.text(this, "", 15f)
        add(permText, 24f)
        permBtn = Ui.button(this, "'다른 앱 위에 표시' 켜러 가기") {
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
        }
        add(permBtn, 8f)

        add(Ui.button(this, "가이드 켜고 삼성 카메라 열기", primary = true) { start(openCamera = true) }, 20f)
        add(Ui.button(this, "가이드만 켜기") { start(openCamera = false) }, 8f)
        add(Ui.button(this, "가이드 끄기") {
            startService(Intent(this, OverlayService::class.java).setAction(OverlayService.ACTION_STOP))
            window.decorView.postDelayed({ refresh() }, 300)
        }, 8f)
        runText = Ui.text(this, "", 13.5f, "#FFFFD43B")
        add(runText, 10f)

        add(Ui.text(this, "쓰는 법", 17f, bold = true), 28f)
        add(
            Ui.text(
                this,
                "• 오른쪽 작은 막대: ‹ › 카드 넘기기, '구도' 패널 열기, '숨김' 가이드 잠깐 끄기\n" +
                    "• '구도' 글자를 끌면 막대를 옮길 수 있어요\n" +
                    "• 패널에서 인물, 풍경, 음식과 카드를 고르고, 삼성 카메라 설정 메모를 볼 수 있어요\n" +
                    "• 패널을 열면 파란 테두리가 보여요. 위로·아래로·비율로 카메라 화면에 맞춰 주세요\n" +
                    "• 음식 90°, 45°, 0° 카드는 폰 기울기를 숫자로 보여줘요\n" +
                    "• 진하기는 80%까지예요. 더 진하면 안드로이드가 아래 카메라 버튼 터치를 막아요\n" +
                    "• 다 찍으면 알림의 '끄기'나 패널의 '가이드 끄기'를 눌러요",
                14f, "#FFC9CED8"
            ), 8f
        )
        add(
            Ui.text(
                this,
                "인터넷을 쓰지 않고, 사진이나 파일에 접근하지 않아요. 고른 카드와 위치만 폰 안에 기억해요.",
                12.5f, "#FF8B93A1"
            ), 20f
        )
        setContentView(ScrollView(this).apply { addView(box) })
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val ok = Settings.canDrawOverlays(this)
        permText.text = if (ok) "✓ '다른 앱 위에 표시' 권한이 켜져 있어요"
        else "먼저 '다른 앱 위에 표시' 권한을 켜 주세요. 목록에서 '구도 가이드'를 찾아 켜고 돌아오면 돼요."
        permBtn.visibility = if (ok) android.view.View.GONE else android.view.View.VISIBLE
        runText.text = if (OverlayService.running) "지금 가이드가 떠 있어요" else ""
    }

    private fun start(openCamera: Boolean) {
        if (!Settings.canDrawOverlays(this)) {
            permBtn.performClick(); return
        }
        // 알림 권한은 '끄기' 버튼이 알림에 보이게 하려는 것뿐이라, 거절해도 가이드는 떠요.
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            !getSharedPreferences("guide", MODE_PRIVATE).getBoolean("askedNoti", false)
        ) {
            getSharedPreferences("guide", MODE_PRIVATE).edit().putBoolean("askedNoti", true).apply()
            pendingCamera = openCamera
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            return
        }
        launch(openCamera)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1) launch(pendingCamera)
    }

    private fun launch(openCamera: Boolean) {
        startForegroundService(Intent(this, OverlayService::class.java))
        if (openCamera) {
            window.decorView.postDelayed({ OverlayService.openCamera(this) }, 250)
        } else {
            refresh()
        }
    }
}
