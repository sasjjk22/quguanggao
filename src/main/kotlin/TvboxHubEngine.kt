import com.jason.network.request.UrlRequest
import com.jason.searcher.base.BaseJarSource
import com.jason.searcher.entities.*
import com.jason.searcher.entities.home.HomeRecommendsEntity
import com.jason.searcher.preference.BasePreference
import com.jason.searcher.preference.TextEditPreference
import com.jason.searcher.utils.JarSourceContext
import com.jason.searcher.utils.toMd5String
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

class TvboxHubEngine(context: JarSourceContext) : BaseJarSource(context) {

    companion object {
        // 可在这里填入你的默认 Worker 地址和 Token（也可留空后在资源猫插件设置里填写）
        private const val DEFAULT_WORKER_URL = "https://tv.metvb.de5.net"
        private const val DEFAULT_ACCESS_TOKEN = ""

        private const val PREF_WORKER_URL = "tvbox_hub_worker_url"
        private const val PREF_ACCESS_TOKEN = "tvbox_hub_access_token"
        private const val PREF_CLASS_MODE = "tvbox_hub_class_mode"
        private const val PREF_AD_MODE = "tvbox_hub_ad_mode"
        private const val PREF_CUSTOM_REGEX = "tvbox_hub_custom_regex"
        private const val PREF_DEBUG_LOG = "tvbox_hub_debug_log"

        private const val DEFAULT_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/136.0.0.0 Safari/537.36"
    }

    private data class HubVodItem(
        val vodId: String,
        val vodName: String,
        val vodPic: String,
        val vodRemarks: String,
        val typeName: String,
        val vodYear: String,
        val vodArea: String,
        val vodActor: String,
        val vodDirector: String,
        val vodContent: String,
        val vodScore: String,
        val playFrom: String,
        val playUrl: String
    )

    private val ioExecutor = Executors.newCachedThreadPool()

    private val mainHandlerObj: Any? by lazy {
        runCatching {
            val looperCls = Class.forName("android.os.Looper")
            val mainLooper = looperCls.getMethod("getMainLooper").invoke(null)
            val handlerCls = Class.forName("android.os.Handler")
            handlerCls.getConstructor(looperCls).newInstance(mainLooper)
        }.getOrNull()
    }

    private fun runOnMainThread(action: () -> Unit) {
        val handler = mainHandlerObj
        if (handler != null) {
            val ok = runCatching {
                handler.javaClass.getMethod("post", Runnable::class.java)
                    .invoke(handler, Runnable { action() })
                true
            }.getOrDefault(false)
            if (ok) return
        }
        action()
    }

    private val workerUrlPref = object : TextEditPreference(
        title = "TVBox Hub 服务端地址（必填）",
        summary = "填入你的 Cloudflare Worker 根域名（如 https://tvbox-hub.xxx.workers.dev）",
        hint = "https://你的域名"
    ) {
        override fun getText(): String = context.getString(PREF_WORKER_URL, DEFAULT_WORKER_URL)

        override fun onTextChanged(text: String) {
            context.putString(PREF_WORKER_URL, text.trim().trimEnd('/'))
            context.showToast("服务端地址已保存")
            refreshUserViews()
        }
    }

    private val accessTokenPref = object : TextEditPreference(
        title = "访问密钥 ACCESS_TOKEN（可选）",
        summary = "如果 Worker 设置了 ACCESS_TOKEN 请填入，未设置请留空",
        hint = "留空或输入 ACCESS_TOKEN"
    ) {
        override fun getText(): String = context.getString(PREF_ACCESS_TOKEN, DEFAULT_ACCESS_TOKEN)

        override fun onTextChanged(text: String) {
            context.putString(PREF_ACCESS_TOKEN, text.trim())
            context.showToast("访问密钥已保存")
            refreshUserViews()
        }
    }

    private val classModePref = object : TextEditPreference(
        title = "浏览分类模式（1=完整分类 / 0=精简9大类）",
        summary = "1：显示电影地区/题材、剧集地区、动漫等完整分类；0：仅显示9个大类",
        hint = "1"
    ) {
        override fun getText(): String = context.getString(PREF_CLASS_MODE, "1")

        override fun onTextChanged(text: String) {
            val mode = if (text.trim() == "0") "0" else "1"
            context.putString(PREF_CLASS_MODE, mode)
            context.showToast(if (mode == "1") "已切换为完整细分分类" else "已切换为精简分类")
            refreshUserViews()
        }
    }

    private val adModePref = object : TextEditPreference(
        title = "手机本地去广告（1=开启 / 0=关闭）",
        summary = "1：使用手机本地代理清洗 M3U8 贴片广告（推荐）；0：完全直连不清洗",
        hint = "1"
    ) {
        override fun getText(): String = context.getString(PREF_AD_MODE, "1")

        override fun onTextChanged(text: String) {
            val mode = if (text.trim() == "0") "0" else "1"
            context.putString(PREF_AD_MODE, mode)
            context.showToast(if (mode == "1") "已开启本地去广告" else "已关闭去广告")
        }
    }

    private val customRegexPref = object : TextEditPreference(
        title = "自定义广告黑名单正则",
        summary = "多条正则用英文逗号或换行分隔，匹配切片 URL 时自动剔除",
        hint = "例如: ad-cdn\\.example\\.com, /promo/"
    ) {
        override fun getText(): String = context.getString(PREF_CUSTOM_REGEX, "")

        override fun onTextChanged(text: String) {
            context.putString(PREF_CUSTOM_REGEX, text.trim())
            context.showToast("广告过滤规则已保存")
        }
    }

    private val debugLogPref = object : TextEditPreference(
        title = "最近播放诊断日志（可复制）",
        summary = "查看最近一次请求与去广告状态",
        hint = "暂无播放记录"
    ) {
        override fun getText(): String = context.getString(PREF_DEBUG_LOG, "暂无播放记录")
        override fun onTextChanged(text: String) {}
    }

    init {
        id = "tvbox_hub_cloud"
        name = "私人影院(TVBox Hub)"
        versionCode = 2
        versionName = "1.1.0"
        description = "直连自建 Cloudflare TVBox Hub 片库，支持完整电影/剧集/动漫分类、豆瓣TOP250、全网混合搜索与手机本地去广告。"
    }

    override fun getFaviconUrl(): String = "https://hd.kuktxu.com/favicon.ico"

    override fun isSupportClass(): Boolean = true

    override fun isSupportSearch(): Boolean = true

    override fun isSupportHomeRecommends(): Boolean = false

    override fun getPreferences(): List<BasePreference> {
        return listOf(workerUrlPref, accessTokenPref, classModePref, adModePref, customRegexPref, debugLogPref)
    }

    override fun getHomeRecommends(
        requestConfigs: UrlRequest<*>.() -> Unit,
        onError: (Throwable) -> Unit,
        onSuccess: (HomeRecommendsEntity) -> Unit
    ) {
        onError(Exception("Not support"))
    }

    override fun getClassEntities(
        requestConfigs: UrlRequest<*>.() -> Unit,
        onError: (Throwable) -> Unit,
        onSuccess: (List<VideoClassEntity>) -> Unit
    ) {
        // url 编码格式：mainCat|sub|genre|by
        val tabs = if (classModePref.getText() == "0") {
            listOf(
                "🔥 最新推荐" to "__latest__",
                "🏆 豆瓣TOP250" to "豆瓣TOP250|||douban250",
                "🎬 电影·最新" to "电影|||time",
                "🎬 电影·高分" to "电影|||score",
                "📺 电视剧·最新" to "电视剧|||time",
                "📺 电视剧·高分" to "电视剧|||score",
                "🌸 动漫" to "动漫|||time",
                "🎤 综艺" to "综艺|||time",
                "🌍 纪录片" to "纪录片|||time"
            )
        } else {
            listOf(
                "🔥 最新推荐" to "__latest__",
                "🏆 豆瓣TOP250" to "豆瓣TOP250|||douban250",
                "🎬 电影·最新" to "电影|||time",
                "🎬 电影·高分" to "电影|||score",
                "国产电影" to "电影|国产电影||time",
                "港台电影" to "电影|港台电影||time",
                "欧美电影" to "电影|欧美电影||time",
                "日韩电影" to "电影|日韩电影||time",
                "动作片" to "电影||动作|time",
                "喜剧片" to "电影||喜剧|time",
                "科幻片" to "电影||科幻|time",
                "悬疑片" to "电影||悬疑|time",
                "爱情片" to "电影||爱情|time",
                "恐怖片" to "电影||恐怖|time",
                "犯罪片" to "电影||犯罪|time",
                "战争片" to "电影||战争|time",
                "📺 剧集·最新" to "电视剧|||time",
                "📺 剧集·高分" to "电视剧|||score",
                "国产剧" to "电视剧|国产剧||time",
                "港剧" to "电视剧|港剧||time",
                "台剧" to "电视剧|台剧||time",
                "美剧" to "电视剧|美剧||time",
                "英剧" to "电视剧|英剧||time",
                "韩剧" to "电视剧|韩剧||time",
                "日剧" to "电视剧|日剧||time",
                "海外剧" to "电视剧|其他海外剧||time",
                "🌸 动漫·最新" to "动漫|||time",
                "日漫" to "动漫|日漫||time",
                "国产动漫" to "动漫|国产动漫||time",
                "欧美动画" to "动漫|欧美动画||time",
                "动画电影" to "动漫|动画电影||time",
                "🎤 综艺·最新" to "综艺|||time",
                "🌍 纪录片·最新" to "纪录片|||time"
            )
        }

        val entities = tabs.mapIndexed { idx, (label, key) ->
            VideoClassEntity().apply {
                title = safeText(label, 24)
                url = key
                weight = idx
            }
        }
        onSuccess(entities)
    }

    override fun getVideoClassList(
        clazz: VideoClassEntity,
        page: Int,
        requestConfigs: UrlRequest<*>.() -> Unit,
        onError: (Throwable) -> Unit,
        onSuccess: (BaseClassResultEntity) -> Unit
    ) {
        ioExecutor.execute {
            runCatching {
                val pg = page + 1
                val apiBase = buildT4BaseUrl()
                val queryUrl = if (clazz.url == "__latest__") {
                    apiBase
                } else {
                    val parts = clazz.url.split("|", limit = 4)
                    val mainCat = parts.getOrNull(0) ?: ""
                    val subCat = parts.getOrNull(1) ?: ""
                    val genre = parts.getOrNull(2) ?: ""
                    val sortBy = parts.getOrNull(3)?.ifBlank { "time" } ?: "time"
                    buildString {
                        append(apiBase)
                        append("?t=").append(urlEnc(mainCat))
                        if (subCat.isNotEmpty()) append("&sub=").append(urlEnc(subCat))
                        if (genre.isNotEmpty()) append("&genre=").append(urlEnc(genre))
                        append("&by=").append(urlEnc(sortBy))
                        append("&pg=").append(pg)
                    }
                }

                val raw = httpGet(queryUrl, timeoutMs = 10000)
                    ?: throw IllegalStateException("请求 TVBox Hub 失败，请检查地址与 ACCESS_TOKEN")
                val root = JSONObject(raw)
                if (root.has("error")) {
                    throw IllegalStateException(root.optString("error", "接口返回错误"))
                }

                val list = parseVodList(root.optJSONArray("list"))
                val pageCount = root.optInt("pagecount", pg)
                val hasMore = clazz.url != "__latest__" && (pg < pageCount || list.size >= 20)

                val results = list.map { item ->
                    VideoClassResultEntity().apply {
                        title = safeText(item.vodName, 60)
                        subtitle = safeText(
                            listOf(item.vodRemarks, item.vodYear, item.vodArea)
                                .filter { it.isNotBlank() }
                                .joinToString(" · "),
                            40
                        )
                        cover = item.vodPic
                        duration = safeText(item.vodRemarks.ifBlank { item.vodYear }, 24)
                        detailPageUrl = item.vodId
                        sourceId = this@TvboxHubEngine.id
                        sourceName = this@TvboxHubEngine.name
                    }
                }
                val res = BaseClassResultEntity(hasMore = hasMore, results)
                runOnMainThread { onSuccess(res) }
            }.onFailure { err ->
                runOnMainThread { onError(err) }
            }
        }
    }

    override fun search(
        keywords: String,
        page: Int,
        requestConfigs: UrlRequest<*>.() -> Unit,
        onError: (Throwable) -> Unit,
        onSuccess: (BaseSearchResultEntity) -> Unit
    ) {
        ioExecutor.execute {
            runCatching {
                val kw = keywords.trim()
                if (kw.isEmpty()) {
                    runOnMainThread { onSuccess(BaseSearchResultEntity(hasMore = false, value = emptyList())) }
                    return@runCatching
                }
                val pg = if (page <= 0) 1 else page
                val apiUrl = "${buildT4BaseUrl()}?wd=${urlEnc(kw)}&pg=$pg"
                val raw = httpGet(apiUrl, timeoutMs = 12000)
                    ?: throw IllegalStateException("搜索请求失败，请检查服务端连接")
                val root = JSONObject(raw)
                if (root.has("error")) {
                    throw IllegalStateException(root.optString("error", "搜索出错"))
                }

                val list = parseVodList(root.optJSONArray("list"))
                val pageCount = root.optInt("pagecount", pg)
                val hasMore = pg < pageCount && list.isNotEmpty()

                val results = list.map { item ->
                    VideoSearchResultEntity().apply {
                        cover = item.vodPic
                        title = safeText(item.vodName, 60)
                        duration = safeText(item.vodRemarks, 24)
                        subtitle = safeText(
                            listOf(item.typeName, item.vodYear, item.vodArea, item.vodRemarks)
                                .filter { it.isNotBlank() }
                                .joinToString(" / "),
                            48
                        )
                        detailPageUrl = item.vodId
                        sourceId = this@TvboxHubEngine.id
                        sourceName = this@TvboxHubEngine.name
                    }
                }
                val res = BaseSearchResultEntity(hasMore = hasMore, value = results)
                runOnMainThread { onSuccess(res) }
            }.onFailure { err ->
                runOnMainThread { onError(err) }
            }
        }
    }

    override fun getDetail(
        result: VideoSearchResultEntity,
        requestConfigs: UrlRequest<*>.() -> Unit,
        onError: (Throwable) -> Unit,
        onSuccess: (VideoDetailEntity) -> Unit
    ) {
        doGetDetail(result.detailPageUrl, onError, onSuccess)
    }

    override fun getDetail(
        detailPageUrl: String,
        requestConfigs: UrlRequest<*>.() -> Unit,
        onError: (Throwable) -> Unit,
        onSuccess: (VideoDetailEntity) -> Unit
    ) {
        doGetDetail(detailPageUrl, onError, onSuccess)
    }

    private fun doGetDetail(
        detailPageUrl: String,
        onError: (Throwable) -> Unit,
        onSuccess: (VideoDetailEntity) -> Unit
    ) {
        ioExecutor.execute {
            runCatching {
                val vodId = detailPageUrl.trim()
                val apiUrl = "${buildT4BaseUrl()}?ids=${urlEnc(vodId)}"
                val raw = httpGet(apiUrl, timeoutMs = 10000)
                    ?: throw IllegalStateException("获取详情失败")
                val root = JSONObject(raw)
                val item = parseVodList(root.optJSONArray("list")).firstOrNull()
                    ?: throw IllegalStateException("未获取到影片详情")

                val froms = item.playFrom.split("$$$")
                val urls = item.playUrl.split("$$$")
                val cleanRemarks = if (item.vodScore.isNotBlank()) {
                    item.vodRemarks.removePrefix("★${item.vodScore} · ").removePrefix("★${item.vodScore}").trim()
                } else {
                    item.vodRemarks
                }

                val detail = VideoDetailEntity().apply {
                    id = "hub_${item.vodId}".toMd5String()
                    title = safeText(item.vodName, 80)
                    subtitle = safeText(
                        listOf(
                            item.typeName,
                            item.vodYear,
                            item.vodArea,
                            if (item.vodScore.isNotBlank()) "豆瓣★${item.vodScore}" else "",
                            cleanRemarks
                        ).filter { it.isNotBlank() }.joinToString(" / "),
                        64
                    )
                    cover = item.vodPic
                    description = buildString {
                        if (item.vodDirector.isNotBlank()) append("导演：${safeText(item.vodDirector, 80)}\n")
                        if (item.vodActor.isNotBlank()) append("主演：${safeText(item.vodActor, 120)}\n")
                        append(safeText(item.vodContent, 600))
                    }
                    browserUrl = apiUrl
                    url = apiUrl
                    sourceId = this@TvboxHubEngine.id
                    sourceName = this@TvboxHubEngine.name

                    urls.forEachIndexed { lineIdx, rawList ->
                        val trimmedList = rawList.trim()
                        if (trimmedList.isEmpty()) return@forEachIndexed
                        val flagName = safeText(froms.getOrNull(lineIdx)?.ifBlank { "线路${lineIdx + 1}" } ?: "线路${lineIdx + 1}", 24)
                        val episodes = trimmedList.split("#").map { it.trim() }.filter { it.isNotEmpty() }
                        if (episodes.isEmpty()) return@forEachIndexed

                        channels.add(VideoDetailChannelEntity().apply {
                            id = "hub_${item.vodId}_${lineIdx}_$flagName".toMd5String()
                            title = flagName
                            weight = lineIdx
                            videoDataList.addAll(episodes.mapIndexedNotNull { epIdx, epStr ->
                                val epParts = epStr.split("$", limit = 2)
                                val rawEpName = if (epParts.size >= 2) epParts[0].trim() else "第${epIdx + 1}集"
                                val epUrl = (if (epParts.size >= 2) epParts[1] else epParts[0]).trim()
                                if (epUrl.isEmpty() || !epUrl.startsWith("http", ignoreCase = true)) {
                                    return@mapIndexedNotNull null
                                }
                                val cleanEpName = if (rawEpName.startsWith("http", true) || rawEpName.length > 60) {
                                    "第${epIdx + 1}集"
                                } else {
                                    safeText(rawEpName, 24).ifBlank { "第${epIdx + 1}集" }
                                }
                                VideoDetailDataEntity().apply {
                                    id = "hub_${item.vodId}_${lineIdx}_$epIdx".toMd5String()
                                    title = cleanEpName
                                    videoUrl = epUrl
                                    videoType = VideoType.Decode
                                    canDownload = true
                                }
                            })
                        })
                    }
                }
                runOnMainThread { onSuccess(detail) }
            }.onFailure { err ->
                runOnMainThread { onError(err) }
            }
        }
    }

    override fun getPlayUrl(
        dataItem: VideoDetailDataEntity,
        requestConfigs: UrlRequest<*>.() -> Unit,
        onError: (Throwable) -> Unit,
        onSuccess: (PlayUrlEntity) -> Unit
    ) {
        ioExecutor.execute {
            val actualUrl = dataItem.videoUrl.trim()
            val playHeaders = hashMapOf<String, String>()
            playHeaders["User-Agent"] = DEFAULT_UA
            runCatching {
                val parsed = URL(actualUrl)
                playHeaders["Referer"] = "${parsed.protocol}://${parsed.authority}/"
            }

            val rule = buildCurrentAdRule()
            val shouldClean = rule.enabled &&
                actualUrl.contains(".m3u8", ignoreCase = true) &&
                !actualUrl.contains("/proxy/m3u8", ignoreCase = true)

            val finalPlayUrl = if (shouldClean) {
                val (report, status) = M3u8AdCleaner.fetchAndCleanWithReport(actualUrl, playHeaders, rule)
                val logText = buildString {
                    appendLine("原始地址: $actualUrl")
                    appendLine("状态: $status")
                    if (report != null) {
                        appendLine("最终M3U8: ${report.finalUrl}")
                        appendLine(report.sampleAround600s.ifBlank { "(无)" })
                    }
                }
                context.putString(PREF_DEBUG_LOG, logText)
                runOnMainThread { context.showToast("去广告: $status") }

                if (report != null) {
                    LocalM3u8Proxy.register(report.cleanedContent)
                } else {
                    actualUrl
                }
            } else {
                context.putString(
                    PREF_DEBUG_LOG,
                    "直连播放(mode=${adModePref.getText()}, url=$actualUrl)"
                )
                actualUrl
            }

            val entity = PlayUrlEntity(url = finalPlayUrl, headers = playHeaders)
            runOnMainThread { onSuccess(entity) }
        }
    }

    override fun getDownloadUrl(
        dataItem: VideoDetailDataEntity,
        requestConfigs: UrlRequest<*>.() -> Unit,
        onError: (Throwable) -> Unit,
        onSuccess: (DownloadUrlEntity) -> Unit
    ) {
        getPlayUrl(dataItem, requestConfigs, onError, onSuccess = {
            onSuccess(DownloadUrlEntity(url = it.url))
        })
    }

    private fun buildT4BaseUrl(): String {
        val rawBase = workerUrlPref.getText().trim().trimEnd('/')
        if (rawBase.isEmpty() || !rawBase.startsWith("http", ignoreCase = true)) {
            throw IllegalStateException("请先在插件设置中填写 TVBox Hub 服务端地址")
        }
        if (rawBase.endsWith("/api/t4")) return rawBase
        val token = accessTokenPref.getText().trim()
        val prefix = if (token.isNotEmpty()) "/t/${urlEnc(token)}" else ""
        return "$rawBase$prefix/api/t4"
    }

    private fun buildCurrentAdRule(): AdBlockRule {
        val enabled = adModePref.getText() != "0"
        val defaultRegex = listOf(
            Regex("""(?i)/(ad|ads|guanggao|promo|advert)/"""),
            Regex("""(?i)(^|/)(ad|ads|guanggao|zzad)[_-]?\d*\.(ts|jpg|png)""")
        )
        val extraRegex = customRegexPref.getText()
            .split(",", "\n", ";")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { pattern -> runCatching { Regex(pattern) }.getOrNull() }

        return AdBlockRule(
            enabled = enabled,
            urlBlacklistRegex = defaultRegex + extraRegex,
            enableDiscontinuityFilter = true,
            maxAdGroupDurationSec = 45.0,
            aggressiveDiscontinuityDrop = false
        )
    }

    private fun parseVodList(arr: JSONArray?): List<HubVodItem> {
        if (arr == null) return emptyList()
        val out = mutableListOf<HubVodItem>()
        for (i in 0 until arr.length()) {
            val v = arr.optJSONObject(i) ?: continue
            val vodId = v.optString("vod_id").trim()
            val vodName = v.optString("vod_name").trim()
            if (vodId.isEmpty() || vodName.isEmpty()) continue
            out.add(
                HubVodItem(
                    vodId = vodId,
                    vodName = vodName,
                    vodPic = v.optString("vod_pic").trim(),
                    vodRemarks = v.optString("vod_remarks").trim(),
                    typeName = v.optString("type_name").trim(),
                    vodYear = v.optString("vod_year").trim(),
                    vodArea = v.optString("vod_area").trim(),
                    vodActor = v.optString("vod_actor").trim(),
                    vodDirector = v.optString("vod_director").trim(),
                    vodContent = v.optString("vod_content").trim(),
                    vodScore = v.optString("vod_score").trim(),
                    playFrom = v.optString("vod_play_from").trim(),
                    playUrl = v.optString("vod_play_url").trim()
                )
            )
        }
        return out
    }

    private fun safeText(raw: String?, maxLen: Int): String {
        if (raw.isNullOrBlank()) return ""
        val cleaned = raw
            .replace(Regex("[\\r\\n\\t]+"), " ")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
        return if (cleaned.length > maxLen) cleaned.substring(0, maxLen) + "…" else cleaned
    }

    private fun urlEnc(s: String): String = URLEncoder.encode(s, "UTF-8")

    private fun httpGet(urlStr: String, timeoutMs: Int = 8000): String? {
        var currentUrl = urlStr
        for (hop in 0..4) {
            var conn: HttpURLConnection? = null
            try {
                val parsed = URL(currentUrl)
                val connection = (parsed.openConnection() as HttpURLConnection).apply {
                    connectTimeout = minOf(timeoutMs, 5000)
                    readTimeout = timeoutMs
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", DEFAULT_UA)
                    setRequestProperty("Accept", "application/json, text/plain, */*")
                    setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9")
                }
                conn = connection
                val code = connection.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = connection.getHeaderField("Location") ?: return null
                    currentUrl = URI(currentUrl).resolve(loc).toString()
                    continue
                }
                val stream = if (code in 200..299) connection.inputStream else (connection.errorStream ?: return null)
                val body = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
                if (code !in 200..299 && !body.trimStart().startsWith("{")) return null
                return body
            } catch (_: Exception) {
                return null
            } finally {
                conn?.disconnect()
            }
        }
        return null
    }
}
