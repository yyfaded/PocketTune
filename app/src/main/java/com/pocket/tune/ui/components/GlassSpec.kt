package com.pocket.tune.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * PocketTune 液态玻璃设计系统 —— 所有玻璃材质的**唯一参数入口**。
 *
 * 为什么要有这一层：液态玻璃的观感完全由 6 个光学参数决定，一旦散落在各个组件里写死，
 * 就会出现"首页卡片好看、播放页发塑料"这种不一致。集中在这里之后，
 * 调一处 = 全 app 同步改变观感。
 *
 * ## 参数之间的硬约束（来自官方 backdrop 源码，别随意破坏）
 *
 * 1. **`blur` 必须明显小于 `refractionHeight`**。库里的 lens 是把折射后的清晰位移叠加在模糊之上；
 *    模糊一旦超过折射壳层，位移被抹平 → 只剩一团糊 → 立刻变塑料。
 *    本文件用 `blurRatio ≤ 0.65 × refractionHeightRatio` 把这个关系固化下来。
 * 2. **`tint.alpha ≤ 0.12`**。白色覆盖太强会盖掉折射和色散。
 * 3. **效果顺序只能是 `vibrancy → blur → lens`**（后写的包在外层）。见 LiquidGlass.kt。
 * 4. **API < 31 全部静默失效**（`updateEffects()` 被 `SDK_INT >= S` 包住），
 *    调用方必须走 [GlassSpec.supported] 分支降级，否则会得到一个"透明窟窿"。
 */
object GlassSpec {

    /** 库的效果是否可用。API < 31 时 backdrop 的所有效果都是 no-op。 */
    val supported: Boolean
        get() = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S

    /** 折射（真折射 + 色散）是否可用。`lens()` 内部要求 API ≥ 33。 */
    val refractionSupported: Boolean
        get() = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU

    /**
     * 相对最短边的比例参数。用比例而不是绝对值，小元件和大卡片才能自动等比——
     * 否则同一套 dp 值在 56dp 的圆钮上是"厚玻璃"，在 300dp 的卡片上几乎看不出折射。
     */
    data class Recipe(
        /** 折射壳层厚度比例。太小看不出折射，太大整面都在弯 → 果冻感。 */
        val refractionHeightRatio: Float,
        /** 折射位移比例，经验值约 1.2~1.9 × refractionHeight。 */
        val refractionAmountRatio: Float,
        /** 模糊半径比例，会被钉在 refractHeight 的 0.65 倍以内。 */
        val blurRatio: Float,
        /** 表面体积色。 */
        val tint: Color,
        /** 边缘高光强度。 */
        val highlightAlpha: Float,
        /** 内阴影强度（玻璃厚度感）。 */
        val innerShadowAlpha: Float,
        val innerShadowRadius: Dp,
        /** 是否需要浮起投影。 */
        val dropShadow: Boolean
    ) {
        /**
         * 按元件最短边换算出实际像素参数。
         * @param minDimension 元件 `size.minDimension`（单位 px）
         */
        fun resolve(minDimension: Float, density: Float): Resolved {
            val refractionHeight = (minDimension * refractionHeightRatio).coerceAtLeast(3f * density)
            // 关键约束：模糊不得超过折射壳层的 0.65 倍，否则折射被抹平 → 塑料。
            val blur = (minDimension * blurRatio)
                .coerceAtMost(refractionHeight * 0.65f)
                .coerceAtLeast(0.5f * density)
            return Resolved(
                refractionHeight = refractionHeight,
                refractionAmount = minDimension * refractionAmountRatio,
                blur = blur,
                tint = tint,
                highlightAlpha = highlightAlpha,
                innerShadowAlpha = innerShadowAlpha,
                innerShadowRadius = innerShadowRadius,
                dropShadow = dropShadow
            )
        }
    }

    data class Resolved(
        val refractionHeight: Float,
        val refractionAmount: Float,
        val blur: Float,
        val tint: Color,
        val highlightAlpha: Float,
        val innerShadowAlpha: Float,
        val innerShadowRadius: Dp,
        val dropShadow: Boolean
    )

    /** 冷白带蓝 —— 纯白会像塑料膜，冷色更像玻璃。 */
    private val CoolWhite = Color(0xFFBFD2FF)

    /**
     * Regular Glass：标准磨砂玻璃。用于卡片、面板、底部导航。
     * 这是默认材质，绝大多数地方用它。
     */
    val Regular = Recipe(
        refractionHeightRatio = 0.11f,
        refractionAmountRatio = 0.19f,
        blurRatio = 0.05f,
        tint = CoolWhite.copy(alpha = 0.08f),
        highlightAlpha = 0.52f,
        innerShadowAlpha = 0.16f,
        innerShadowRadius = 6.dp,
        dropShadow = false
    )

    /**
     * Clear Glass：更通透、几乎不着色。用于需要"看穿"的浮层（悬浮控制条、选中器）。
     * 折射和色散更明显，代价是背后内容必须足够丰富，否则显得空。
     */
    val Clear = Recipe(
        refractionHeightRatio = 0.13f,
        refractionAmountRatio = 0.24f,
        blurRatio = 0.045f,
        tint = CoolWhite.copy(alpha = 0.04f),
        highlightAlpha = 0.62f,
        innerShadowAlpha = 0.12f,
        innerShadowRadius = 5.dp,
        dropShadow = true
    )

    /**
     * Thin Glass：薄玻璃，模糊很轻，背景细节保留得多。
     * 用于细长条（底部导航胶囊、进度条容器）——细长条按最短边算折射壳层本来就小，
     * 再把模糊压低一点，才看得出"玻璃在弯折背景"而不是"磨砂塑料"。
     */
    val Thin = Recipe(
        refractionHeightRatio = 0.16f,
        refractionAmountRatio = 0.28f,
        blurRatio = 0.04f,
        tint = CoolWhite.copy(alpha = 0.06f),
        highlightAlpha = 0.58f,
        innerShadowAlpha = 0.14f,
        innerShadowRadius = 5.dp,
        dropShadow = true
    )

    /**
     * Dark Glass：深色玻璃，用于沉浸式播放页压在暗色封面上。
     * tint 用中性黑而不是纯黑，避免把背景压死。
     */
    val Dark = Recipe(
        refractionHeightRatio = 0.12f,
        refractionAmountRatio = 0.20f,
        blurRatio = 0.05f,
        tint = Color(0xFF101014).copy(alpha = 0.22f),
        highlightAlpha = 0.34f,
        innerShadowAlpha = 0.24f,
        innerShadowRadius = 7.dp,
        dropShadow = true
    )

    /**
     * Frosted Glass：**偏毛玻璃**的一种。用于底部导航栏。
     *
     * 和 [Thin] 的区别就是"雾感"：模糊明显更大（`blurRatio` 0.04 → 0.15），
     * 折射壳层也同步放大（因为 [Recipe.resolve] 硬性要求 `blur ≤ 0.65 × refractionHeight`，
     * 光调大 blur 会被那条约束压回去，必须两个一起动）。
     * tint 也稍重一点，让底栏读起来是"一块磨砂玻璃"而不是"一层几乎看不见的膜"。
     *
     * 注意这是**刻意的取舍**：模糊越大，背后的内容越糊、折射的"液态感"越弱。
     * 所以底栏用这个，而选中器反过来要**完全不要模糊**（要通透的液态玻璃 + 折射）。
     */
    val Frosted = Recipe(
        refractionHeightRatio = 0.26f,
        refractionAmountRatio = 0.18f,
        blurRatio = 0.15f,
        tint = CoolWhite.copy(alpha = 0.11f),
        highlightAlpha = 0.50f,
        innerShadowAlpha = 0.18f,
        innerShadowRadius = 6.dp,
        dropShadow = true
    )

    /**
     * Frosted Matte：**纯哑光毛玻璃**（用户 2026-10-05 要求，首页左上角卡片专用）。
     *
     * 和 [Frosted] 的区别：**边缘高光、内阴影、浮起投影全部关掉**
     * （highlightAlpha / innerShadowAlpha = 0、dropShadow = false），
     * 只剩 Frosted 同款的大模糊 + 轻底色 —— 观感是"一块干净的磨砂玻璃"。
     * 用户明确不要液态玻璃的高光边和四角黑阴影，只要模糊毛玻璃。
     *
     * 2026-10-05 加强（用户反馈"更偏向透明，没有毛玻璃的模糊感"）：
     * refractionHeightRatio 0.26→0.34、blurRatio 0.15→0.22（blur ≈ 元件宽 × 0.22，
     * 仍卡在 blur ≤ 0.65 × refractionHeight 约束内）、tint 0.11→0.16，雾感更足。
     */
    val FrostedMatte = Recipe(
        refractionHeightRatio = 0.34f,
        refractionAmountRatio = 0.18f,
        blurRatio = 0.22f,
        tint = CoolWhite.copy(alpha = 0.16f),
        highlightAlpha = 0f,
        innerShadowAlpha = 0f,
        innerShadowRadius = 6.dp,
        dropShadow = false
    )

    /** 低版本降级：没有 true blur/refraction 时用它做半透明底，保证观感一致而不是"透明窟窿"。 */
    val FallbackTint = CoolWhite.copy(alpha = 0.10f)
}
