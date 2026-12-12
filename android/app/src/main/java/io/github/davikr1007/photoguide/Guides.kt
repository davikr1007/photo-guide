package io.github.davikr1007.photoguide

/* 웹앱(사진 구도 가이드)과 같은 내용. 좌표는 사진 프레임 안의 비율(0~1). */

const val T3 = 1f / 3f
const val T6 = 2f / 3f

data class HLine(val y: Float, val t: String)
data class VLine(val x: Float, val t: String)
data class Zone(val x: Float, val y: Float, val w: Float, val h: Float, val t: String)
data class Mark(val x: Float, val y: Float, val t: String)
data class Diag(val x1: Float, val y1: Float, val x2: Float, val y2: Float)

data class Card(
    val name: String,
    val tip: String,
    val samsung: String,
    val tips: List<String>,
    val grid: String? = null,
    val lines: List<HLine> = emptyList(),
    val vlines: List<VLine> = emptyList(),
    val zones: List<Zone> = emptyList(),
    val marks: List<Mark> = emptyList(),
    val diags: List<Diag> = emptyList(),
    val ang: Int? = null,
)

object Guides {
    val MODES = listOf("portrait", "landscape", "food")
    val LABELS = mapOf("portrait" to "인물", "landscape" to "풍경", "food" to "음식")

    /* 안내선 종류: 직접 고르지 않으면 카드에 맞는 것 */
    val GRIDS = listOf("auto", "thirds", "phi", "diag", "center", "none")
    val GRID_LABELS = mapOf(
        "auto" to "카드에 맞게", "thirds" to "삼분할", "phi" to "황금비",
        "diag" to "대각선", "center" to "가운데", "none" to "끔",
    )

    /* 사진 비율 (세로 기준, 높이/너비). 0 = 화면 전체 */
    val ASPECTS = listOf(4f / 3f, 16f / 9f, 1f, 0f)
    val ASPECT_LABELS = listOf("3:4", "9:16", "1:1", "전체")

    val CARDS: Map<String, List<Card>> = mapOf(
        "portrait" to listOf(
            Card("전신", "폰을 허리 아래로 낮추고 발끝을 노란 선에", "사진 모드 1배. 0.6배는 다리 끝이 늘어나 보여요.",
                listOf("폰을 허리~무릎 높이로 낮추고 화면을 살짝 위로 기울여요.", "발끝을 화면 맨 아래에 붙이면 다리가 길어 보여요.", "머리 위 여백은 손가락 한 마디 정도만 남겨요.", "1배 렌즈로 찍어요. 광각(0.5~0.6배)은 가장자리 사람을 늘려 보이게 해요."),
                lines = listOf(HLine(.05f, "머리 위 여백"), HLine(.97f, "발끝은 여기"))),
            Card("상반신", "눈을 위 1/3 선에, 2배 줌으로 조금 떨어져서", "인물 사진 모드, 배경 흐림은 중간쯤. 줌은 2배 이상.",
                listOf("눈을 위쪽 1/3 선에 맞춰요.", "목, 허리, 무릎 같은 관절에서 자르지 않아요. 가슴이나 허벅지 중간에서 잘라요.", "2배 이상 줌으로 조금 떨어져 찍으면 얼굴 비율이 자연스러워요.", "배경을 흐리게 하고 싶으면 인물 사진 모드를 써요."),
                lines = listOf(HLine(T3, "눈 높이"), HLine(.93f, "가슴 중간에서 자르기"))),
            Card("풍경 속", "사람은 옆 1/3 선에, 보는 쪽에 여백", "사진 모드 1배나 0.6배. 수평 안내선을 켜 두면 좋아요.",
                listOf("사람을 왼쪽이나 오른쪽 1/3 선에 세워요.", "얼굴이 향한 쪽으로 공간을 남겨요.", "수평선이 목이나 머리를 가로지르지 않게 높이를 바꿔요.", "사람은 작게, 장소는 크게 담아도 괜찮아요."),
                vlines = listOf(VLine(T6, "사람"))),
            Card("자연스럽게", "걷기·뒤돌아보기, 셔터를 여러 번", "사진 모드. 셔터를 아래로 끌면 연속 촬영돼요(설정에서 바꿀 수 있어요).",
                listOf("걷기, 뒤돌아보기, 머리 넘기기처럼 움직임을 주고 여러 장 찍어요.", "\"카메라 말고 저기 봐\"처럼 시선을 다른 곳에 두게 해요.", "커피, 꽃, 모자 같은 소품을 들면 손이 편해져요.", "몸을 카메라에 비스듬히, 한 발을 살짝 앞으로 내면 날씬해 보여요."),
                marks = listOf(Mark(.382f, .382f, "얼굴"))),
            Card("역광", "해는 뒤쪽 비스듬히, 얼굴을 탭해서 밝기 맞추기", "얼굴을 탭한 뒤 옆의 밝기 막대를 조금 올려요. 플래시는 끄기.",
                listOf("해를 아내 뒤쪽 비스듬히 두면 머리카락에 빛 테두리가 생겨요.", "얼굴을 탭해서 초점과 밝기를 맞춰요. 얼굴이 어두우면 밝기 막대를 올려요.", "해 지기 전 한 시간이 빛이 가장 부드러워요.", "정오의 머리 위 햇빛은 눈 밑 그림자를 만들어서 그늘로 옮겨요."),
                marks = listOf(Mark(T6, T3, "해")))
        ),
        "landscape" to listOf(
            Card("수평선", "하늘이 멋지면 수평선을 아래 1/3에", "사진 모드. 설정의 수직/수평 안내선을 켜면 기울기를 맞추기 쉬워요.",
                listOf("하늘이 멋지면 수평선을 아래 1/3, 땅이나 물이 멋지면 위 1/3에 둬요.", "수평선을 화면 가운데에 두면 밋밋해져요. 반영 사진만 예외예요.", "수평 안내선을 켜고 기울지 않게 맞춰요."),
                lines = listOf(HLine(T6, "수평선"))),
            Card("전경", "아래쪽에 가까운 꽃·돌을 넣기", "0.6배 광각으로 바꾸고 폰을 낮게. 가까운 물체를 탭해서 초점.",
                listOf("아래쪽에 가까운 꽃, 돌, 난간을 넣으면 멀고 가까운 느낌이 살아요.", "광각(0.5~0.6배)으로 바꾸고 폰을 낮춰서 앞의 물체에 다가가요.", "앞의 물체를 탭해 초점을 맞추면 배경이 살짝 흐려져요."),
                zones = listOf(Zone(0f, .68f, .42f, .32f, "가까운 꽃·돌"))),
            Card("길·강", "선이 아래 모서리에서 교차점으로", "1배나 0.6배. 선이 끝나는 곳을 교차점에 둬요.",
                listOf("길이나 강이 아래 모서리에서 시작해 안쪽으로 들어가게 잡아요.", "선이 끝나는 곳을 1/3 교차점 가까이에 둬요.", "끝에 사람이나 건물이 있으면 더 좋아요."),
                diags = listOf(Diag(.22f, 1f, T6, T3)), marks = listOf(Mark(T6, T3, "끝점"))),
            Card("프레임", "창문·나무·터널로 테두리 만들기", "바깥 풍경을 탭해서 밝기를 맞춰요. 테두리는 어두워도 괜찮아요.",
                listOf("창틀, 아치, 나뭇가지로 장면을 한 번 더 감싸요.", "테두리는 어두워도 괜찮아요. 바깥 장면에 밝기를 맞춰요.", "테두리를 화면 가장자리에 고르게 둘러요."),
                grid = "center", zones = listOf(Zone(.12f, .12f, .76f, .76f, "바깥은 테두리"))),
            Card("반영", "반영은 수평선을 가운데에", "사진 모드 1배. 폰을 물 가까이 낮춰요.",
                listOf("반영 사진은 수평선을 가운데에 둬서 위아래를 똑같이 나눠요.", "바람 없는 이른 아침이나 저녁에 물이 잔잔해요.", "폰을 물 가까이 낮추면 반영이 더 크게 잡혀요."),
                grid = "center", lines = listOf(HLine(.5f, "수평선")))
        ),
        "food" to listOf(
            Card("위에서 90°", "폰을 바닥과 평행하게, 각도 90°에 맞추기", "음식 모드(더보기 안에 있을 수 있어요) 1배. 그릇이 찌그러지지 않게 각도를 맞춰요.",
                listOf("피자, 비빔밥, 한 상 차림처럼 납작한 음식에 잘 맞아요.", "폰을 바닥과 평행하게 들어요. 기울면 그릇이 찌그러져 보여요.", "그릇 일부가 화면 밖으로 잘려도 괜찮아요. 꽉 차 보여요.", "수저, 컵 같은 소품으로 빈 곳을 채워요."),
                grid = "center", ang = 90),
            Card("45°", "앉은 눈높이 그대로, 각도 45° 근처", "음식 모드에서 흐림 원을 주인공 음식에 맞춰요.",
                listOf("자리에 앉은 눈높이 그대로 찍으면 대략 45도예요.", "김이나 윤기가 보이게 빛이 뒤에서 오는 방향으로 돌아 앉아요.", "주인공 음식은 앞에, 반찬은 뒤에 살짝 흐리게 둬요."),
                ang = 45, marks = listOf(Mark(.5f, T6, "주인공"))),
            Card("정면 0°", "음식 높이까지 낮춰서 층이 보이게", "사진 모드 2배. 음식 높이까지 폰을 낮춰요.",
                listOf("폰을 음식 높이까지 낮춰 정면에서 찍어요.", "층, 단면, 음료 색이 한눈에 보이는 쪽을 앞으로 돌려요.", "뒤 배경이 지저분하면 벽 쪽으로 자리를 옮겨요."),
                ang = 0, lines = listOf(HLine(T6, "테이블 선"))),
            Card("가까이", "2배 줌, 제일 맛있는 부분을 교차점에", "음식 모드 2배. 제일 맛있는 부분을 탭해서 초점.",
                listOf("2배 줌으로 한 걸음 물러나 찍으면 모양이 자연스러워요.", "노른자, 치즈, 토핑처럼 제일 맛있는 부분을 1/3 교차점에 둬요.", "그 부분을 탭해서 초점을 맞추고, 지원 기종이면 음식 모드로 색을 살려요."),
                marks = listOf(Mark(T6, T3, "제일 맛있는 곳"))),
            Card("빛 방향", "창문 빛이 옆에서 오게, 플래시는 끄기", "플래시 끄기. 어두우면 사진 모드에서 밝기 막대를 살짝 올려요.",
                listOf("창가 자리에서 빛이 옆이나 살짝 뒤에서 오게 앉아요.", "플래시는 꺼요. 음식이 번들거리고 납작해 보여요.", "그림자가 진하면 흰 냅킨이나 메뉴판을 반대편에 세워 빛을 받쳐요.", "천장 조명 바로 아래에서는 폰 그림자가 생기지 않게 비켜 서요."),
                grid = "center")
        )
    )
}
