package com.pocket.tune

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * 底部导航栏图标：Font Awesome Free 7.3.1 实心款，SVG 路径原样转成代码版矢量图。
 * 外观与下载的 SVG 完全一致；颜色用 tint 控制、特效用 Modifier/graphicsLayer 控制。
 */

// 耳机（放左边，替代原"搜索"位）
val HeadphonesIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Headphones",
        defaultWidth = 640.dp,
        defaultHeight = 640.dp,
        viewportWidth = 640f,
        viewportHeight = 640f
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(
                "M160 288C160 199.6 231.6 128 320 128C408.4 128 480 199.6 480 288L480 325.5C470 322 459.2 320 448 320L432 320C405.5 320 384 341.5 384 368L384 496C384 522.5 405.5 544 432 544L448 544C501 544 544 501 544 448L544 288C544 164.3 443.7 64 320 64C196.3 64 96 164.3 96 288L96 448C96 501 139 544 192 544L208 544C234.5 544 256 522.5 256 496L256 368C256 341.5 234.5 320 208 320L192 320C180.8 320 170 321.9 160 325.5L160 288z"
            ).toNodes(),
            fill = SolidColor(Color.Black)
        )
    }.build()
}

// 人形（放右边，替代原"加号"位）
val UserIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "User",
        defaultWidth = 640.dp,
        defaultHeight = 640.dp,
        viewportWidth = 640f,
        viewportHeight = 640f
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(
                "M320 312C386.3 312 440 258.3 440 192C440 125.7 386.3 72 320 72C253.7 72 200 125.7 200 192C200 258.3 253.7 312 320 312zM290.3 368C191.8 368 112 447.8 112 546.3C112 562.7 125.3 576 141.7 576L498.3 576C514.7 576 528 562.7 528 546.3C528 447.8 448.2 368 349.7 368L290.3 368z"
            ).toNodes(),
            fill = SolidColor(Color.Black)
        )
    }.build()
}

// 音符（圆形封面占位用，Material 风格路径）
val MusicNoteIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "MusicNote",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(
                "M12 3v10.55c-.59-.34-1.27-.55-2-.55-2.21 0-4 1.79-4 4s1.79 4 4 4 4-1.79 4-4V7h4V3h-6z"
            ).toNodes(),
            fill = SolidColor(Color.Black)
        )
    }.build()
}

// 切换图标（「我的」页切换图标分组标题）：两块叠放的圆角应用图标，
// 后一块描边、前一块实心 —— 黑/白两档桌面图标来回切换的意象。
// 用户 2026-10-30：原来借用的 Material Palette 调色板与「主题色」的 ColorLens 几乎重合，重新设计。
val AppIconSwitchIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "AppIconSwitch",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // 后面那块：描边圆角方（x 3..15, y 3..15, 圆角 3.5）
        addPath(
            pathData = PathParser().parsePathString(
                "M6.5 3H11.5A3.5 3.5 0 0 1 15 6.5V11.5A3.5 3.5 0 0 1 11.5 15H6.5A3.5 3.5 0 0 1 3 11.5V6.5A3.5 3.5 0 0 1 6.5 3Z"
            ).toNodes(),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        )
        // 前面那块：实心圆角方（x 9..21, y 9..21, 圆角 3.5），压在后块右下沿上。
        addPath(
            pathData = PathParser().parsePathString(
                "M12.5 9H17.5A3.5 3.5 0 0 1 21 12.5V17.5A3.5 3.5 0 0 1 17.5 21H12.5A3.5 3.5 0 0 1 9 17.5V12.5A3.5 3.5 0 0 1 12.5 9Z"
            ).toNodes(),
            fill = SolidColor(Color.Black)
        )
    }.build()
}

// 交换（⇄，歌单切换用，卡片"选择歌单"右侧）：Font Awesome Free 7.3.1 right-left 实心款
val RightLeftIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "RightLeft",
        defaultWidth = 640.dp,
        defaultHeight = 640.dp,
        viewportWidth = 640f,
        viewportHeight = 640f
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(
                "M566.6 214.6L470.6 310.6C461.4 319.8 447.7 322.5 435.7 317.5C423.7 312.5 416 300.9 416 288L416 224L96 224C78.3 224 64 209.7 64 192C64 174.3 78.3 160 96 160L416 160L416 96C416 83.1 423.8 71.4 435.8 66.4C447.8 61.4 461.5 64.2 470.7 73.3L566.7 169.3C579.2 181.8 579.2 202.1 566.7 214.6zM169.3 566.6L73.3 470.6C60.8 458.1 60.8 437.8 73.3 425.3L169.3 329.3C178.5 320.1 192.2 317.4 204.2 322.4C216.2 327.4 224 339.1 224 352L224 416L544 416C561.7 416 576 430.3 576 448C576 465.7 561.7 480 544 480L224 480L224 544C224 556.9 216.2 568.6 204.2 573.6C192.2 578.6 178.5 575.8 169.3 566.7z"
            ).toNodes(),
            fill = SolidColor(Color.Black)
        )
    }.build()
}

// 粘贴（消息输入框展开后的中间圆形用）：Font Awesome Free 7.3.1 paste 实心款
val PasteIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Paste",
        defaultWidth = 640.dp,
        defaultHeight = 640.dp,
        viewportWidth = 640f,
        viewportHeight = 640f
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(
                "M128 64C92.7 64 64 92.7 64 128L64 448C64 483.3 92.7 512 128 512L240 512L240 288C240 226.1 290.1 176 352 176L416 176L416 128C416 92.7 387.3 64 352 64L128 64zM312 176L168 176C154.7 176 144 165.3 144 152C144 138.7 154.7 128 168 128L312 128C325.3 128 336 138.7 336 152C336 165.3 325.3 176 312 176zM352 224C316.7 224 288 252.7 288 288L288 512C288 547.3 316.7 576 352 576L512 576C547.3 576 576 547.3 576 512L576 346.5C576 329.5 569.3 313.2 557.3 301.2L498.8 242.7C486.8 230.7 470.5 224 453.5 224L352 224z"
            ).toNodes(),
            fill = SolidColor(Color.Black)
        )
    }.build()
}

// 加号（首页"我的歌单×下载按钮垂线"交叉点按钮用）：Font Awesome Free 7.3.1 plus 实心款，
// 用户自备 ➕.svg 原样转成代码版矢量图。
val PlusIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Plus",
        defaultWidth = 640.dp,
        defaultHeight = 640.dp,
        viewportWidth = 640f,
        viewportHeight = 640f
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(
                "M352 128C352 110.3 337.7 96 320 96C302.3 96 288 110.3 288 128L288 288L128 288C110.3 288 96 302.3 96 320C96 337.7 110.3 352 128 352L288 352L288 512C288 529.7 302.3 544 320 544C337.7 544 352 529.7 352 512L352 352L512 352C529.7 352 544 337.7 544 320C544 302.3 529.7 288 512 288L352 288L352 128z"
            ).toNodes(),
            fill = SolidColor(Color.Black)
        )
    }.build()
}

// 随机播放（播放页模式切换用）：Font Awesome Free 7.3.1 shuffle 实心款，用户自备 随机.svg。
val ShuffleIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Shuffle",
        defaultWidth = 640.dp,
        defaultHeight = 640.dp,
        viewportWidth = 640f,
        viewportHeight = 640f
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(
                "M467.8 98.4C479.8 93.4 493.5 96.2 502.7 105.3L566.7 169.3C572.7 175.3 576.1 183.4 576.1 191.9C576.1 200.4 572.7 208.5 566.7 214.5L502.7 278.5C493.5 287.7 479.8 290.4 467.8 285.4C455.8 280.4 448 268.9 448 256L448 224L416 224C405.9 224 396.4 228.7 390.4 236.8L358 280L318 226.7L339.2 198.4C357.3 174.2 385.8 160 416 160L448 160L448 128C448 115.1 455.8 103.4 467.8 98.4zM218 360L258 413.3L236.8 441.6C218.7 465.8 190.2 480 160 480L96 480C78.3 480 64 465.7 64 448C64 430.3 78.3 416 96 416L160 416C170.1 416 179.6 411.3 185.6 403.2L218 360zM502.6 534.6C493.4 543.8 479.7 546.5 467.7 541.5C455.7 536.5 448 524.9 448 512L448 480L416 480C385.8 480 357.3 465.8 339.2 441.6L185.6 236.8C179.6 228.7 170.1 224 160 224L96 224C78.3 224 64 209.7 64 192C64 174.3 78.3 160 96 160L160 160C190.2 160 218.7 174.2 236.8 198.4L390.4 403.2C396.4 411.3 405.9 416 416 416L448 416L448 384C448 371.1 455.8 359.4 467.8 354.4C479.8 349.4 493.5 352.2 502.7 361.3L566.7 425.3C572.7 431.3 576.1 439.4 576.1 447.9C576.1 456.4 572.7 464.5 566.7 470.5L502.7 534.5z"
            ).toNodes(),
            fill = SolidColor(Color.Black)
        )
    }.build()
}

// 顺序播放（播放页模式切换用）：Font Awesome Free 7.3.1 交换箭头实心款，用户自备 顺序.svg。
val SequentialIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Sequential",
        defaultWidth = 640.dp,
        defaultHeight = 640.dp,
        viewportWidth = 640f,
        viewportHeight = 640f
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(
                "M534.6 182.6C547.1 170.1 547.1 149.8 534.6 137.3L470.6 73.3C461.4 64.1 447.7 61.4 435.7 66.4C423.7 71.4 416 83.1 416 96L416 128L256 128C150 128 64 214 64 320C64 337.7 78.3 352 96 352C113.7 352 128 337.7 128 320C128 249.3 185.3 192 256 192L416 192L416 224C416 236.9 423.8 248.6 435.8 253.6C447.8 258.6 461.5 255.8 470.7 246.7L534.7 182.7zM105.4 457.4C92.9 469.9 92.9 490.2 105.4 502.7L169.4 566.7C178.6 575.9 192.3 578.6 204.3 573.6C216.3 568.6 224 556.9 224 544L224 512L384 512C490 512 576 426 576 320C576 302.3 561.7 288 544 288C526.3 288 512 302.3 512 320C512 390.7 454.7 448 384 448L224 448L224 416C224 403.1 216.2 391.4 204.2 386.4C192.2 381.4 178.5 384.2 169.3 393.3L105.3 457.3z"
            ).toNodes(),
            fill = SolidColor(Color.Black)
        )
    }.build()
}

// 单曲循环（播放页模式切换用）：按用户截图重绘 —— 标准"顺时针循环"双弧形箭头
// （顶部箭头尖端朝右、底部箭头尖端朝左，两条弧线首尾相接成环）+ 中心实心小圆点。
val RepeatOneIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "RepeatOne",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(
                "M21 12a9 9 0 0 0-9-9 9.75 9.75 0 0 0-6.74 2.74L3 8 " +
                    "M3 3v5h5 " +
                    "M3 12a9 9 0 0 0 9 9 9.75 9.75 0 0 0 6.74-2.74L21 16 " +
                    "M21 21v-5h-5"
            ).toNodes(),
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        )
        addPath(
            pathData = PathParser().parsePathString(
                "M10.2 12a1.8 1.8 0 1 1 3.6 0 1.8 1.8 0 1 1-3.6 0z"
            ).toNodes(),
            fill = SolidColor(Color.Black)
        )
    }.build()
}

// 下载（首页右上角用）：Font Awesome Free 7.3.1 download 实心款
val DownloadIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Download",
        defaultWidth = 640.dp,
        defaultHeight = 640.dp,
        viewportWidth = 640f,
        viewportHeight = 640f
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(
                "M352 96C352 78.3 337.7 64 320 64C302.3 64 288 78.3 288 96L288 306.7L246.6 265.3C234.1 252.8 213.8 252.8 201.3 265.3C188.8 277.8 188.8 298.1 201.3 310.6L297.3 406.6C309.8 419.1 330.1 419.1 342.6 406.6L438.6 310.6C451.1 298.1 451.1 277.8 438.6 265.3C426.1 252.8 405.8 252.8 393.3 265.3L352 306.7L352 96zM160 384C124.7 384 96 412.7 96 448L96 480C96 515.3 124.7 544 160 544L480 544C515.3 544 544 515.3 544 480L544 448C544 412.7 515.3 384 480 384L433.1 384L376.5 440.6C345.3 471.8 294.6 471.8 263.4 440.6L206.9 384L160 384zM464 440C477.3 440 488 450.7 488 464C488 477.3 477.3 488 464 488C450.7 488 440 477.3 440 464C440 450.7 450.7 440 464 440z"
            ).toNodes(),
            fill = SolidColor(Color.Black)
        )
    }.build()
}

// 圆润播放三角形（将原先尖锐直角的播放三角形三个角打磨圆润，饱满柔和）
val RoundedPlayArrow: ImageVector by lazy {
    ImageVector.Builder(
        name = "RoundedPlayArrow",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        addPath(
            pathData = PathParser().parsePathString(
                "M8.5 7.0c0-1.3 1.3-2.0 2.5-1.4l5.5 3.4c1.3.8 3.0 1.8 3.0 3.0s-1.7 2.2-3.0 3.0l-5.5 3.4c-1.2.6-2.5-.1-2.5-1.4V7.0z"
            ).toNodes(),
            fill = SolidColor(Color.Black)
        )
    }.build()
}
