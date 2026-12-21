package com.pocket.tune.extract

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import kotlin.coroutines.resume

/**
 * 抖音「真浏览器」兜底解析 v2（2026-10-16 加固）。
 *
 * 背景：HTTP 直连抓分享页能不能拿到 SSR 数据，取决于平台对"爬虫式请求"的放行程度；
 * 开了代理/加速器、或运营商做风控清洗的网络下，直连常常只拿到空壳页。这里改用手机
 * 自带的 WebView（真实 Chromium 内核）把分享页完整跑起来：真实 TLS 指纹、真实 Cookie、
 * 真实 JS 执行。v1 只读 SSR 数据，2026-10-16 用户手机实测三层 HTTP + v1 全部落空，
 * 所以 v2 升级为**四路取数**：
 *
 *   ① window._ROUTER_DATA（SSR 内联状态，复用 HTTP 路线同一套解析）；
 *   ② 在页面脚本开跑之前装 hook，拦下它自己的 fetch/XHR 接口响应（www 版详情接口
 *      `/aweme/v1/web/aweme/detail/` 的真实响应里就有 play_addr）；
 *   ③ <video> 元素的 currentSrc/src 直链（分享页常直接给一条无水印 mp4）；
 *   ④ og:image / og:title / performance 资源里的直链 / shouldInterceptRequest 嗅探。
 *
 * 失败时把探针诊断写进 [lastDiagnostics]（"无SSR·接口捕获3条·视频元素blob·标题「…」"），
 * LinkImporter 会把它附进错误文案 —— 用户截图报错即可精确定位卡在哪一步。
 *
 * 严格执行 4 秒强制硬超时，超时后立即退出，绝不卡顿界面。
 * 只在 HTTP 直连失败时作为兜底调用；成功路径不变。
 */
internal object DouyinWebViewResolver {

    private const val POLL_INTERVAL_MS = 200L
    private const val TOTAL_HARD_TIMEOUT_MS = 7_000L
    private const val EVALUATE_TIMEOUT_MS = 1_500L
    private const val FIELD_CAP = 360_000

    /** 最近一次兜底解析的紧凑诊断（"无SSR·接口捕获×2·视频元素blob·标题「…」"），供错误文案使用。 */
    @Volatile
    var lastDiagnostics: String? = null
        private set

    /** 最近一次兜底解析是否确认是图集作品（前端应显示"图集暂不支持"而不是风控文案）。 */
    @Volatile
    var lastNoteOnly: Boolean = false
        private set

    /**
     * 抓包钩子：在页面自己的脚本跑起来之前装上（onPageStarted 注入 + 每轮探针幂等补装）。
     * 拦截 fetch 与 XMLHttpRequest，把带作品数据的响应体存进 window.__ptCaps。
     * 只用老式 ES5 语法，避免个别老 WebView 内核的解析问题。
     *
     * 2026-11-06 加固：详情页会同时请求作者作品流（aweme/post）、推荐流（aweme/related）、
     * 相关图集（image/related）、话题流等"别的作品"的接口，它们同样含 play_addr/item_list
     * 等标记 —— 之前全被抓进 __ptCaps，取第一条就会把别人的作品当成目标下载（用户实测
     * 图文作品解析出完全不相干的图片和音频）。这里先按 URL 排除 feed 类接口再入库。
     */
    private val HOOK_JS = """
        (function () {
          if (window.__ptHooked) return;
          window.__ptHooked = true;
          window.__ptCaps = [];
          function badUrl(u) {
            try {
              if (!u) return true;
              var bad = ['/aweme/post/', '/aweme/related/', 'image/related', '/web/api/v2/challenge/',
                         '/web/api/v2/music/list/', '/web/api/v2/comment/', '/web/api/v2/sticker/',
                         '/web/api/v2/hotsearch', '/web/api/playlet', '/webcast/', '/web/api/v2/aweme/like/',
                         '/web/api/v2/user/info', '/service/2/abtest_config'];
              for (var i = 0; i < bad.length; i++) { if (u.indexOf(bad[i]) >= 0) return true; }
              return false;
            } catch (e) { return true; }
          }
          function sniff(u, body) {
            try {
              if (badUrl(u)) return;
              if (!body || typeof body !== 'string') return;
              if (body.indexOf('play_addr') < 0 && body.indexOf('playApi') < 0 &&
                  body.indexOf('aweme_detail') < 0 && body.indexOf('item_list') < 0 &&
                  body.indexOf('noteInfoRes') < 0 && body.indexOf('images') < 0 &&
                  body.indexOf('music') < 0) return;
              if (window.__ptCaps.length < 40) window.__ptCaps.push(body.substring(0, $FIELD_CAP));
            } catch (e) {}
          }
          try {
            var of = window.fetch;
            if (of) {
              window.fetch = function () {
                var u = '';
                try {
                  var t = arguments[0];
                  u = (typeof t === 'string') ? t : (t && t.url ? String(t.url) : '');
                } catch (e) {}
                var p = of.apply(this, arguments);
                try {
                  if (u && p && p.then) {
                    p.then(function (r) {
                      try { r.clone().text().then(function (b) { sniff(u, b); })['catch'](function () {}); } catch (e) {}
                      return r;
                    })['catch'](function () {});
                  }
                } catch (e) {}
                return p;
              };
            }
          } catch (e) {}
          try {
            var oo = XMLHttpRequest.prototype.open;
            XMLHttpRequest.prototype.open = function (m, u) {
              try { this.__ptReqUrl = u; } catch (e) {}
              return oo.apply(this, arguments);
            };
            var os = XMLHttpRequest.prototype.send;
            XMLHttpRequest.prototype.send = function () {
              try {
                var self = this;
                self.addEventListener('load', function () {
                  try {
                    var t = self.responseType;
                    if (t === '' || t === 'text') sniff(self.__ptReqUrl, self.responseText);
                    else if (t === 'json') sniff(self.__ptReqUrl, JSON.stringify(self.response));
                  } catch (e) {}
                });
              } catch (e) {}
              return os.apply(this, arguments);
            };
          } catch (e) {}
        })();
    """.trimIndent()

    /**
     * 页面探针：一次调用把四路数据全部打包成 JSON 字符串。
     * 体积控制：router/render/cap/bodyJson 四个大字段只保留**第一个**含播放数据的
     * （合计远低于跨进程 1MB 限制），其余只留长度/计数供诊断。
     *
     * 2026-11-06 加固：目标作品 id 已知时，抓包响应优先取含 `"aweme_id":"<目标>"` 的那条；
     * 同时回传当前页面地址（location.href），Kotlin 侧用它校验直链兜底的归属。
     */
    private fun probeJs(targetId: String?): String {
        val target = targetId?.filter { it.isDigit() } ?: ""
        return HOOK_JS + ";\n" + """
        (function () {
          try {
            var out = {};
            var TARGET = '$target';
            var hasPlay = function (s) {
              return s.indexOf('"play_addr"') >= 0 || s.indexOf('"playApi"') >= 0 ||
                     s.indexOf('playwm') >= 0 || s.indexOf('douyinvod') >= 0 || s.indexOf('.mp4') >= 0 ||
                     s.indexOf('noteInfoRes') >= 0 || s.indexOf('"images"') >= 0 ||
                     s.indexOf('"music"') >= 0 || s.indexOf('music_url') >= 0;
            };
            var ro = null;
            try { ro = window._ROUTER_DATA || null; } catch (e) {}
            if (ro) {
              try {
                var rj = JSON.stringify(ro);
                out.routerLen = rj.length;
                if (hasPlay(rj)) out.router = rj.substring(0, $FIELD_CAP);
              } catch (e) {}
            }
            try {
              var el = document.getElementById('RENDER_DATA');
              if (el && el.textContent && el.textContent.length > 64) {
                var txt = el.textContent;
                try { txt = decodeURIComponent(txt); } catch (e) {}
                if (!out.router && hasPlay(txt)) out.render = txt.substring(0, $FIELD_CAP);
              }
            } catch (e) {}
            var caps = window.__ptCaps || [];
            out.capCount = caps.length;
            if (!out.router && !out.render) {
              var firstPlayable = null;
              for (var i = 0; i < caps.length; i++) {
                var c = caps[i];
                if (!hasPlay(c)) continue;
                if (TARGET && c.indexOf('"aweme_id":"' + TARGET + '"') >= 0) {
                  out.cap = c.substring(0, $FIELD_CAP); break;
                }
                if (!TARGET && !out.cap) { out.cap = c.substring(0, $FIELD_CAP); break; }
                if (firstPlayable === null) firstPlayable = c;
              }
              // 没有命中目标 id 的抓包时，退而取第一条可播响应；归属校验由 Kotlin 侧按目标 id 复核
              if (!out.cap && firstPlayable !== null) out.cap = firstPlayable.substring(0, $FIELD_CAP);
            }
            if (!out.router && !out.render && !out.cap) {
              try {
                var b = document.body ? String(document.body.textContent || '') : '';
                if (b.length > 64 && hasPlay(b)) out.bodyJson = b.substring(0, $FIELD_CAP);
              } catch (e) {}
            }
            var poster = '';
            try {
              var vList = document.querySelectorAll('video');
              for (var vi = 0; vi < vList.length; vi++) {
                var vs = String(vList[vi].currentSrc || vList[vi].src || '');
                if (vs && vs.indexOf('http') === 0 && !out.videoSrc) { out.videoSrc = vs.substring(0, 2000); }
                var ps = String(vList[vi].poster || '');
                if (ps && (ps.indexOf('http') === 0 || ps.indexOf('//') === 0) && !poster) {
                  poster = (ps.indexOf('//') === 0 ? 'https:' + ps : ps);
                }
              }
            } catch (e) {}
            try {
              var getMeta = function (props) {
                for (var i = 0; i < props.length; i++) {
                  var sel = 'meta[property="' + props[i] + '"], meta[name="' + props[i] + '"], meta[itemprop="' + props[i] + '"]';
                  var n = document.querySelector(sel);
                  if (n) {
                    var val = String(n.getAttribute('content') || n.getAttribute('href') || '');
                    if (val && (val.indexOf('http') === 0 || val.indexOf('//') === 0)) {
                      return val.indexOf('//') === 0 ? 'https:' + val : val;
                    }
                  }
                }
                return '';
              };
              var coverMeta = getMeta(['og:image', 'image', 'twitter:image', 'thumbnail']);
              out.ogImage = (poster || coverMeta).substring(0, 2000);
              if (!out.ogImage) {
                try {
                  var imgs = document.querySelectorAll('img');
                  for (var k = 0; k < imgs.length; k++) {
                    var isrc = String(imgs[k].currentSrc || imgs[k].src || '');
                    if (isrc && (isrc.indexOf('douyinpic') >= 0 || isrc.indexOf('byteimg') >= 0 || isrc.indexOf('p3-') >= 0 || isrc.indexOf('p9-') >= 0 || isrc.indexOf('p26-') >= 0)) {
                      out.ogImage = isrc.substring(0, 2000);
                      break;
                    }
                  }
                } catch (e) {}
              }
            } catch (e) {}
            try {
              var res = performance.getEntriesByType('resource');
              var urls = [];
              for (var j = 0; j < res.length && urls.length < 10; j++) {
                var n2 = String(res[j].name || '');
                if (n2.indexOf('aweme/v1/play') >= 0 || n2.indexOf('playwm') >= 0 ||
                    n2.indexOf('.mp4') >= 0) {
                  urls.push(n2.substring(0, 500));
                }
              }
              out.res = urls;
            } catch (e) {}
            out.title = String(document.title || '').substring(0, 200);
            try { out.href = String(location.href || '').substring(0, 300); } catch (e) {}
            return JSON.stringify(out);
          } catch (e) {
            return JSON.stringify({ err: String(e) });
          }
        })()
    """.trimIndent()
    }

    /** 页面探针结果（Kotlin 侧）。 */
    private data class WebProbe(
        val title: String?,
        val router: String?,
        val render: String?,
        val cap: String?,
        val bodyJson: String?,
        val capCount: Int,
        val videoSrc: String?,
        val ogImage: String?,
        val ogTitle: String?,
        val ogVideo: String?,
        val resUrls: List<String>,
        val noteOnly: Boolean,
        val routerLen: Int,
        /** 探针时刻页面地址：用于校验直链兜底数据是否来自目标作品页。 */
        val href: String?
    ) {
        val meaningful: Boolean
            get() = router != null || render != null || cap != null || bodyJson != null ||
                !videoSrc.isNullOrBlank() || capCount > 0 || !title.isNullOrBlank() ||
                !ogImage.isNullOrBlank()
    }

    /**
     * @param rawLink 用户原始分享链接（短链也行，WebView 会自己跟重定向）；
     * @param awemeId 尽力解析出的作品 ID，用于标准分享页 / www 页 / 旧接口候选（可为 null）。
     * @return 解析成功返回媒体信息；超时/风控页等返回 null（诊断写入 [lastDiagnostics]）。
     */
    @SuppressLint("SetJavaScriptEnabled")
    suspend fun resolve(activity: Activity, rawLink: String, awemeId: String?): ResolvedMedia? =
        withContext(Dispatchers.Main.immediate) {
            lastDiagnostics = null
            lastNoteOnly = false
            val web = WebView(activity)
            val host = activity.window?.decorView?.findViewById<ViewGroup>(android.R.id.content)
            var last: WebProbe? = null
            try {
                web.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    // 允许无手势自动播放：把 <video> 的 src 真正挂上去（videoSrc 是兜底一票）。
                    mediaPlaybackRequiresUserGesture = false
                    // 去掉 WebView UA 里的 "; wv" 标记：对站点而言更像正常手机浏览器，
                    // 分享页更容易吐出带完整数据的 SSR 版本。
                    userAgentString = WebSettings.getDefaultUserAgent(activity).replace("; wv", "")
                }
                val interceptedStreamUrl = java.util.concurrent.atomic.AtomicReference<String?>(null)

                web.webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                        // 页面自己的脚本开跑之前先装抓包钩子（幂等，重复注入无副作用）。
                        runCatching { view.evaluateJavascript(HOOK_JS, null) }
                    }

                    override fun shouldInterceptRequest(
                        view: WebView,
                        request: WebResourceRequest
                    ): WebResourceResponse? {
                        val reqUrl = request.url.toString()
                        val isVideo = reqUrl.contains("douyinvod.com") ||
                            reqUrl.contains("aweme/v1/play") ||
                            reqUrl.contains(".mp4") ||
                            reqUrl.contains(".mp3") ||
                            reqUrl.contains("video_mp4")
                        if (interceptedStreamUrl.get() == null && isVideo) {
                            interceptedStreamUrl.compareAndSet(null, reqUrl)
                        }
                        return super.shouldInterceptRequest(view, request)
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView,
                        request: WebResourceRequest
                    ): Boolean {
                        val scheme = request.url.scheme?.lowercase() ?: return false
                        if (scheme != "http" && scheme != "https") {
                            // 关键！拦截并阻止 snssdk1128:// 等唤起抖音 APP 的协议跳转，避免 ERR_UNKNOWN_URL_SCHEME
                            return true
                        }
                        return false
                    }

                    override fun onReceivedError(
                        view: WebView,
                        request: WebResourceRequest,
                        error: WebResourceError
                    ) {
                        if (request.isForMainFrame) {
                            lastDiagnostics = "网络加载异常: ${error.description}"
                        }
                    }
                }
                runCatching {
                    val cookieManager = CookieManager.getInstance()
                    cookieManager.removeAllCookies(null)
                    cookieManager.flush()
                    web.clearCache(true)
                    cookieManager.setAcceptCookie(true)
                    cookieManager.setAcceptThirdPartyCookies(web, true)
                }

                // 垫在界面最底层（index 0）、尺寸给满、alpha=0.01f（不可见但激活硬件合成管线，不被内核节流）
                web.alpha = 0.01f
                web.isClickable = false
                web.isFocusable = false
                host?.addView(
                    web, 0,
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )

                // 优先加载用户给的原生链接（短链由系统内核完整跟随，保留真实 Cookie 与会话令牌）
                val candidates = mutableListOf<String>()
                if (rawLink.isNotBlank()) candidates.add(rawLink)
                if (!awemeId.isNullOrBlank()) {
                    if (rawLink.contains("/note/")) {
                        val fallbackNote = "https://www.douyin.com/note/$awemeId"
                        if (!candidates.contains(fallbackNote)) candidates.add(fallbackNote)
                        val fallbackVideo = "https://www.douyin.com/video/$awemeId"
                        if (!candidates.contains(fallbackVideo)) candidates.add(fallbackVideo)
                    } else {
                        val fallbackVideo = "https://www.douyin.com/video/$awemeId"
                        if (!candidates.contains(fallbackVideo)) candidates.add(fallbackVideo)
                        val fallbackNote = "https://www.douyin.com/note/$awemeId"
                        if (!candidates.contains(fallbackNote)) candidates.add(fallbackNote)
                    }
                }

                val totalDeadline = SystemClock.elapsedRealtime() + TOTAL_HARD_TIMEOUT_MS
                val probeScript = probeJs(awemeId)
                var lastHref: String? = null
                for ((index, u) in candidates.withIndex()) {
                    if (SystemClock.elapsedRealtime() >= totalDeadline) break
                    // 换候选页时清掉上一页嗅探到的流，防止把别的页面的 mp4 记到本页头上
                    interceptedStreamUrl.set(null)
                    web.loadUrl(u)
                    // 给首个真实链接充足的时间加载（5秒），避免多链接频繁切换打断网络与JS引擎
                    val budgetForThis = if (candidates.size > 1 && index == 0) 5_000L else 7_000L
                    val urlDeadline = minOf(totalDeadline, SystemClock.elapsedRealtime() + budgetForThis)
                    while (SystemClock.elapsedRealtime() < urlDeadline) {
                        delay(POLL_INTERVAL_MS)
                        // 1. 优先尝试页面 JS 探针抓取（SSR / 真实详情接口响应 / 作品精准数据）
                        val raw = withTimeoutOrNull(EVALUATE_TIMEOUT_MS) {
                            evaluate(web, probeScript)
                        }
                        if (raw != null) {
                            val probe = parseProbe(raw)
                            if (probe != null) {
                                if (probe.meaningful) last = probe
                                probe.href?.let { lastHref = it }
                                mediaFromProbe(probe, awemeId)?.let { return@withContext it }
                            }
                        }
                        // 2. 兜底：拦截到的 mp4 只接受「已确认落在目标视频页（URL 含 /video/<id>）」。
                        //    图文页/壳页上第一条 mp4 是推荐视频的预加载（用户实测会下成完全不相干的
                        //    作品），绝不接受 —— 宁可解析失败报错，也不下载错误内容。
                        val elapsed = budgetForThis - (urlDeadline - SystemClock.elapsedRealtime())
                        val stream = interceptedStreamUrl.get()
                        val onVerifiedVideoPage = awemeId != null && lastHref?.contains("/video/$awemeId") == true
                        if (stream != null && elapsed > 3_500L &&
                            (onVerifiedVideoPage || (awemeId == null && !rawLink.contains("/note/")))
                        ) {
                            if (last?.ogImage.isNullOrBlank()) {
                                withTimeoutOrNull(800L) {
                                    evaluate(web, probeScript)?.let { parseProbe(it)?.let { p -> last = p } }
                                }
                            }
                            val direct = stream.replace("playwm", "play").replace("watermark=1", "watermark=0")
                            val title = cleanTitle(last?.ogTitle) ?: cleanTitle(last?.title) ?: cleanTitle(web.title) ?: "抖音作品"
                            val cover = last?.ogImage?.let { if (it.startsWith("//")) "https:$it" else it }
                            return@withContext ResolvedMedia(
                                title = title,
                                author = null,
                                coverUrl = cover,
                                mediaUrl = direct,
                                referer = "https://www.douyin.com/",
                                audioOnly = false,
                                ext = "mp4"
                            )
                        }
                    }
                }
                lastDiagnostics = probeDiagnostic(last)
                lastNoteOnly = last?.noteOnly == true
                null
            } finally {
                runCatching { (web.parent as? ViewGroup)?.removeView(web) }
                runCatching { web.stopLoading() }
                runCatching { web.destroy() }
            }
        }

    /** 探针 JSON → WebProbe。 */
    private fun parseProbe(raw: String?): WebProbe? {
        if (raw.isNullOrBlank() || !raw.trimStart().startsWith("{")) return null
        return runCatching {
            val o = JSONObject(raw)
            val res = mutableListOf<String>()
            o.optJSONArray("res")?.let { arr ->
                for (i in 0 until arr.length()) {
                    arr.optString(i).takeIf { it.startsWith("http") }?.let(res::add)
                }
            }
            WebProbe(
                title = o.optString("title").takeIf { it.isNotBlank() },
                router = o.optString("router").takeIf { it.length > 64 },
                render = o.optString("render").takeIf { it.length > 64 },
                cap = o.optString("cap").takeIf { it.length > 64 },
                bodyJson = o.optString("bodyJson").takeIf { it.length > 64 },
                capCount = o.optInt("capCount"),
                videoSrc = o.optString("videoSrc").takeIf { it.isNotBlank() },
                ogImage = o.optString("ogImage").takeIf { it.isNotBlank() },
                ogTitle = o.optString("ogTitle").takeIf { it.isNotBlank() },
                ogVideo = o.optString("ogVideo").takeIf { it.isNotBlank() },
                resUrls = res,
                noteOnly = o.optInt("note") == 1,
                routerLen = o.optInt("routerLen"),
                href = o.optString("href").takeIf { it.startsWith("http") }
            )
        }.getOrNull()
    }

    /**
     * 探针 → 媒体。四路取数按可靠性排序：SSR → 接口响应 → 视频元素直链 → 资源直链。
     *
     * 目标 id 已知时，SSR / 接口响应由 Extractors 侧按 aweme_id 校验归属；直链兜底
     * （视频元素 src / og:video / 资源嗅探）无法校验归属，只接受「当前页面 URL 确认是
     * 目标视频页（/video/<id>）」的情况 —— 图文页上这些直链属于推荐视频，一概放弃。
     */
    private fun mediaFromProbe(p: WebProbe, targetId: String?): ResolvedMedia? {
        p.router?.let { DouyinExtractor.mediaFromRouterData(it, targetId)?.let { m -> return m } }
        for (text in listOfNotNull(p.render, p.cap, p.bodyJson)) {
            DouyinExtractor.mediaFromRawJsonText(text, targetId)?.let { return it }
        }
        val href = p.href ?: ""
        val verifiedPage = if (targetId == null) {
            true // 连 id 都解析不出来时维持旧行为（原本就无校验手段）
        } else {
            href.contains("/video/$targetId")
        }
        if (!verifiedPage) return null
        val direct = sequenceOf(p.videoSrc, p.ogVideo)
            .filterNotNull()
            .map { it.trim() }
            .plus(p.resUrls.asSequence().filter { it.contains("aweme/v1/play") || it.contains("douyinvod") || it.contains(".mp4") })
            .firstOrNull { it.startsWith("http") }
        if (direct != null) {
            val title = cleanTitle(p.ogTitle)
                ?: cleanTitle(p.title)
                ?: "抖音视频"
            return ResolvedMedia(
                title = title,
                author = null,
                coverUrl = p.ogImage,
                mediaUrl = direct.replace("playwm", "play").replace("watermark=1", "watermark=0"),
                referer = "https://www.douyin.com/",
                audioOnly = false,
                ext = "mp4"
            )
        }
        return null
    }

    /** 页面标题/og 标题清洗：去掉" - 抖音"后缀、跳过"打开抖音APP"这类占位标题。 */
    private fun cleanTitle(t: String?): String? {
        if (t.isNullOrBlank()) return null
        val cleaned = t.replace(" - 抖音", "").replace(" - 抖音短视频", "").trim()
        if (cleaned.isBlank()) return null
        if (cleaned.contains("打开抖音")) return null
        if (cleaned == "抖音" || cleaned == "抖音短视频") return null
        return cleaned.take(60)
    }

    /** 紧凑诊断串：一眼看出卡在哪一路（胶囊最多 3 行，尽量短）。 */
    private fun probeDiagnostic(p: WebProbe?): String {
        if (p == null) return "页面未能加载"
        val bits = mutableListOf<String>()
        bits.add(
            when {
                p.router != null -> "有SSR数据"
                p.cap != null -> "抓到接口数据"
                p.bodyJson != null -> "抓到接口文本"
                p.noteOnly -> "是图集页"
                else -> "无作品数据(状态${p.routerLen}字)"
            }
        )
        bits.add(if (p.capCount > 0) "接口捕获${p.capCount}条" else "无接口捕获")
        bits.add(
            when {
                p.videoSrc.isNullOrBlank() -> "无视频元素"
                p.videoSrc.startsWith("blob") -> "视频元素blob"
                p.videoSrc.startsWith("http") -> "视频元素有直链"
                else -> "视频元素未知"
            }
        )
        p.title?.let { bits.add("标题「${it.take(18)}」") }
        return bits.joinToString("·")
    }

    private suspend fun evaluate(web: WebView, js: String): String? =
        suspendCancellableCoroutine { cont ->
            runCatching {
                web.evaluateJavascript(js) { raw ->
                    if (cont.isActive) cont.resume(decodeJsResult(raw))
                }
            }.onFailure {
                if (cont.isActive) cont.resume(null)
            }
        }

    /** evaluateJavascript 的回调值是"结果的 JSON 编码"：字符串带引号转义，null 是字面量。 */
    private fun decodeJsResult(raw: String?): String? {
        if (raw == null || raw == "null") return null
        return runCatching { org.json.JSONArray("[$raw]").optString(0, "") }
            .getOrNull()
            ?.takeIf { it.isNotBlank() && it != "null" }
    }
}
