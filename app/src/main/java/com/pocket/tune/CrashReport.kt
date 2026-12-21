package com.pocket.tune

import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 闪退现场记录。
 *
 * 这个项目没有接 adb，闪退之后只能靠"再开一次软件"把堆栈拿出来：
 * 崩溃时把堆栈写到 files/last_crash.txt，下次启动弹一张卡片，可以一键复制发给开发者。
 * 只有真的崩过才会出现，平时完全不可见。
 */
private const val CRASH_FILE = "last_crash.txt"

/** 装一个全局未捕获异常处理器：先落盘，再交还给系统（系统照旧杀掉进程）。 */
fun installCrashLogger(context: Context) {
    val app = context.applicationContext
    val previous = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, error ->
        runCatching {
            val trace = StringWriter().also { sw ->
                PrintWriter(sw).use { pw ->
                    pw.println("time: " + SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()))
                    pw.println("thread: " + thread.name)
                    pw.println("device: " + Build.MANUFACTURER + " " + Build.MODEL + " / Android " + Build.VERSION.RELEASE)
                    pw.println()
                    error.printStackTrace(pw)
                }
            }.toString()
            File(app.filesDir, CRASH_FILE).writeText(trace)
        }
        previous?.uncaughtException(thread, error)
    }
}

/** 读出上次崩溃的堆栈；没有就返回 null。 */
fun readLastCrash(context: Context): String? {
    val file = File(context.filesDir, CRASH_FILE)
    if (!file.isFile) return null
    return runCatching { file.readText() }.getOrNull()?.takeIf { it.isNotBlank() }
}

fun clearLastCrash(context: Context) {
    runCatching { File(context.filesDir, CRASH_FILE).delete() }
}

/**
 * 「上次闪退了」卡片：等宽小字 + 复制。
 * 只给用户看第一屏（异常类型 + 前几行），完整堆栈用复制带走。
 */
@Composable
fun CrashReportDialog(text: String, onDismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("上次闪退了", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(
                Modifier
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = text,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    clipboard.setText(AnnotatedString(text))
                    onDismiss()
                }
            ) { Text("复制并关闭") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    )
}
