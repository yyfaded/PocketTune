package com.pocket.tune.ui.components

import androidx.compose.ui.Modifier

/**
 * 已停用：用户明确要求移除封面斜向扫描光线特效，直接透传原 Modifier。
 */
fun Modifier.diagonalReveal(progress: () -> Float): Modifier = this
