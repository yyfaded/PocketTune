package com.pocket.tune

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.random.Random

/**
 * 文案允许出现的时段。
 *
 * 用户 2026-10-29 定稿：全天不设限；白天 06:00–18:00；夜间 20:00–04:00（跨零点不断开）。
 * 边界按「左闭右开」处理 —— 18:00 整已算下班、不再出白天那两句；04:00 整退出夜间。
 */
private enum class QuoteWindow {
    ALL_DAY,
    DAYTIME,
    NIGHT;

    fun matches(hour: Int): Boolean = when (this) {
        ALL_DAY -> true
        DAYTIME -> hour in 6..17
        NIGHT -> hour >= 20 || hour < 4
    }
}

private data class TuningQuote(val window: QuoteWindow, val text: String)

/** 两句之间隔多久换一次（用户 2026-10-29：一分钟一次）。 */
private const val QuoteHoldMs = 60_000L

/** 淡出 + 淡入的时长，两句交叉过渡。 */
private const val QuoteFadeMs = 700

/**
 * 洗牌牌堆：一轮之内不重复，摸完才重新打乱。
 *
 * 用户 2026-10-29：文案不能纯 `random()` —— 那样同一句会连着出现。
 * 要「随机完一轮，重新打乱，再随机一轮」；并且新一轮的第一句不能和上一轮的
 * 最后一句撞（否则跨轮那一下看起来像卡住了）。
 */
private class QuoteDeck {
    private val random = Random.Default
    private var bag = mutableListOf<TuningQuote>()
    private var source: List<TuningQuote> = emptyList()
    private var last: TuningQuote? = null

    fun next(usable: List<TuningQuote>): TuningQuote? {
        if (usable.isEmpty()) return null
        // 时段跨过边界后可选池会变，牌堆必须跟着重洗，否则会摸到已过期的句子。
        if (usable != source || bag.isEmpty()) {
            source = usable
            bag = usable.shuffled(random).toMutableList()
            val head = bag.first()
            if (bag.size > 1 && head == last) {
                val swapAt = 1 + random.nextInt(bag.size - 1)
                bag[0] = bag[swapAt]
                bag[swapAt] = head
            }
        }
        val picked = bag.removeAt(0)
        last = picked
        return picked
    }
}

/**
 * 首页副标：进页面先显示 [R.string.home_tagline]，停 [QuoteHoldMs]（一分钟）后开始轮播。
 *
 * 用户 2026-10-29 最终定稿：
 * - **不要走马灯**，改成淡出淡入 —— 旧句淡淡消失、新句淡淡出现（交叉过渡）；
 * - 一分钟换一次，不再是 3 秒；
 * - 文字左边缘必须和原来那句副标**完全重合**（早先为了走马灯在左侧留了淡化带留白，
 *   把字整体往右推了 14dp，这次去掉了）。
 *
 * 因为不再横向滚动，这里不需要固定容器宽度、也不需要两端渐变遮罩：
 * 直接交给 [AnimatedContent] 做淡入淡出，[Text] 按内容宽度自然排布、左对齐到父级起点，
 * 位置与原来的静态副标一模一样。
 *
 * 句子的取舍按时段过滤 + 洗牌，见 [QuoteDeck]。
 */
@Composable
internal fun TuningTagline(
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val initialText = remember(context) { context.getString(R.string.home_tagline) }

    val pool = remember(context) {
        listOf(
            TuningQuote(QuoteWindow.ALL_DAY, context.getString(R.string.home_quote_01)),
            TuningQuote(QuoteWindow.ALL_DAY, context.getString(R.string.home_quote_02)),
            TuningQuote(QuoteWindow.ALL_DAY, context.getString(R.string.home_quote_03)),
            TuningQuote(QuoteWindow.ALL_DAY, context.getString(R.string.home_quote_04)),
            TuningQuote(QuoteWindow.ALL_DAY, context.getString(R.string.home_quote_05)),
            TuningQuote(QuoteWindow.ALL_DAY, context.getString(R.string.home_quote_06)),
            TuningQuote(QuoteWindow.ALL_DAY, context.getString(R.string.home_quote_07)),
            TuningQuote(QuoteWindow.ALL_DAY, context.getString(R.string.home_quote_08)),
            TuningQuote(QuoteWindow.ALL_DAY, context.getString(R.string.home_quote_09)),
            TuningQuote(QuoteWindow.ALL_DAY, context.getString(R.string.home_quote_10)),
            TuningQuote(QuoteWindow.DAYTIME, context.getString(R.string.home_quote_11)),
            TuningQuote(QuoteWindow.DAYTIME, context.getString(R.string.home_quote_12)),
            TuningQuote(QuoteWindow.NIGHT, context.getString(R.string.home_quote_13)),
            TuningQuote(QuoteWindow.NIGHT, context.getString(R.string.home_quote_14)),
            TuningQuote(QuoteWindow.NIGHT, context.getString(R.string.home_quote_15)),
            TuningQuote(QuoteWindow.NIGHT, context.getString(R.string.home_quote_16))
        )
    }

    // 这套句子只在有译文的语言下轮播（中/英）；其余语言维持原来那句副标，
    // 免得中文短句串到俄日韩法西的界面上。
    val language = remember(configuration) {
        val list = configuration.locales
        if (list.size() > 0) list.get(0).language else "zh"
    }
    val rotationEnabled = language == "zh" || language == "en"

    if (!rotationEnabled) {
        Text(
            text = initialText,
            modifier = modifier,
            style = style,
            color = color,
            maxLines = 1,
            softWrap = false
        )
        return
    }

    val deck = remember { QuoteDeck() }
    var currentText by remember { mutableStateOf(initialText) }

    LaunchedEffect(deck, pool) {
        while (true) {
            delay(QuoteHoldMs)
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val picked = deck.next(pool.filter { it.window.matches(hour) }) ?: continue
            if (picked.text == currentText) continue
            currentText = picked.text
        }
    }

    AnimatedContent(
        targetState = currentText,
        modifier = modifier,
        transitionSpec = {
            // 交叉淡入淡出：旧句一边淡、新句一边起，中间不留空白帧。
            (fadeIn(tween(QuoteFadeMs, easing = FastOutSlowInEasing)) togetherWith
                fadeOut(tween(QuoteFadeMs, easing = FastOutSlowInEasing)))
                // 新句比旧句宽时不能让容器裁掉它 —— 关掉裁剪，宽度照常过渡。
                .using(SizeTransform(clip = false))
        },
        // 左对齐：容器宽度随文案变化时，文字的**左边缘原地不动**，只有右边缘跟着伸缩。
        contentAlignment = Alignment.CenterStart,
        label = "tuningTagline"
    ) { text ->
        Text(
            text = text,
            style = style,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
    }
}
