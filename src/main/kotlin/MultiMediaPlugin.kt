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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 自建 Emby/Jellyfin + 多 CMS 资源站（按题材合并分类）+ M3U8 去切片广告
 */
class MultiMediaPlugin(context: JarSourceContext) : BaseJarSource(context) {

    companion object {
        private const val DEFAULT_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/136.0.0.0 Safari/537.36"
    }

    private val defaultIcon =
        "data:image/webp;base64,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"

    private val ioExecutor = Executors.newCachedThreadPool()

    private val mainHandlerObj: Any? by lazy {
        runCatching {
            val looperCls = Class.forName("android.os.Looper")
            val mainLooper = looperCls.getMethod("getMainLooper").invoke(null)
            Class.forName("android.os.Handler").getConstructor(looperCls).newInstance(mainLooper)
        }.getOrNull()
    }

    private fun runOnMainThread(action: () -> Unit) {
        val handler = mainHandlerObj
        if (handler != null) {
            val ok = runCatching {
                handler.javaClass.getMethod("post", Runnable::class.java).invoke(handler, Runnable { action() })
                true
            }.getOrDefault(false)
            if (ok) return
        }
        action()
    }

    // 标准合并分类定义（按显示顺序排列，exactNames 优先级从高到低）
    private data class BucketDef(
        val key: String,
        val title: String,
        val exactNames: List<String>
    )

    private val bucketDefs = listOf(
        BucketDef("movie", "电影", listOf("电影片", "电影")),
        BucketDef("tv", "电视剧", listOf("连续剧", "电视剧", "剧集")),
        BucketDef("anime", "动漫", listOf("动漫片", "动漫", "动画片", "番剧", "国产动漫", "日本动漫", "日韩动漫", "欧美动漫")),
        BucketDef("variety", "综艺", listOf("综艺片", "综艺", "大陆综艺", "日韩综艺", "港台综艺", "欧美综艺")),
        BucketDef("short", "短剧", listOf("短剧", "微短剧", "爽文短剧", "热门短剧", "反转爽剧")),
        BucketDef("action", "动作片", listOf("动作片", "动作")),
        BucketDef("comedy", "喜剧片", listOf("喜剧片", "喜剧")),
        BucketDef("romance", "爱情片", listOf("爱情片", "爱情")),
        BucketDef("scifi", "科幻片", listOf("科幻片", "科幻")),
        BucketDef("horror", "恐怖片", listOf("恐怖片", "恐怖", "惊悚片", "惊悚")),
        BucketDef("drama", "剧情片", listOf("剧情片", "剧情")),
        BucketDef("doc", "纪录片", listOf("纪录片", "记录片", "纪录")),
        BucketDef("cn_tv", "国产剧", listOf("国产剧", "大陆剧", "内地剧")),
        BucketDef("us_tv", "欧美剧", listOf("欧美剧", "美剧")),
        BucketDef("kr_tv", "韩剧", listOf("韩剧", "韩国剧", "日韩剧")),
        BucketDef("jp_tv", "日剧", listOf("日剧", "日本剧", "日韩剧"))
    )

    // ==================== 偏好设置 ====================

    private val embyServerPref = object : TextEditPreference(
        title = "Emby / Jellyfin 地址",
        summary = "输入自建地址（如 https://nas.example.com:8096），留空则仅用 CMS 源",
        hint = "https://..."
    ) {
        override fun getText(): String = context.getString("emby_server", "")
        override fun onTextChanged(text: String) {
            context.putString("emby_server", text.trim().trimEnd('/'))
            refreshUserViews()
            context.showToast("Emby 地址已保存")
        }
    }

    private val embyApiKeyPref = object : TextEditPreference(
        title = "Emby / Jellyfin API Key",
        summary = "服务端后台生成的 API 密钥",
        hint = "输入 API Key..."
    ) {
        override fun getText(): String = context.getString("emby_api_key", "")
        override fun onTextChanged(text: String) {
            context.putString("emby_api_key", text.trim())
            context.showToast("API Key 已保存")
        }
    }

    private val embyUserIdPref = object : TextEditPreference(
        title = "Emby / Jellyfin User ID（可选）",
        summary = "可留空自动获取；部分 Jellyfin 12+ 环境建议手动填写",
        hint = "32位 User ID..."
    ) {
        override fun getText(): String = context.getString("emby_user_id", "")
        override fun onTextChanged(text: String) {
            context.putString("emby_user_id", text.trim())
        }
    }

    private val embyHeadersPref = object : TextEditPreference(
        title = "Emby 自定义反代请求头（可选）",
        summary = "每行一个，格式为 Header-Name: Value",
        hint = "如 X-Proxy-Auth: my_secret"
    ) {
        override fun getText(): String = context.getString("emby_headers", "")
        override fun onTextChanged(text: String) {
            context.putString("emby_headers", text.trim())
        }
    }

    private val cmsSourcesPref = object : TextEditPreference(
        title = "CMS 资源站列表（MacCMS v10）",
        summary = "每行一个：名称|接口地址（#开头为注释禁用）",
        hint = "量子|https://lzizy2.com/api.php/provide/vod/"
    ) {
        override fun getText(): String = context.getString("cms_sources", "")
        override fun onTextChanged(text: String) {
            context.putString("cms_sources", text.trim())
            context.showToast("资源站列表已保存")
        }
    }

    private val adBlockPref = object : TextEditPreference(
        title = "手机本地 M3U8 去广告（1=开启 / 0=关闭）",
        summary = "1：自动剔除≤45秒插播广告；0：原地址直出；也可直接填最大秒数如 60",
        hint = "1"
    ) {
        override fun getText(): String = context.getString("ad_block_mode", "1")
        override fun onTextChanged(text: String) {
            context.putString("ad_block_mode", text.trim())
            context.showToast(if (text.trim() == "0") "已关闭去广告" else "已开启本地去广告")
        }
    }

    private val customRegexPref = object : TextEditPreference(
        title = "自定义广告黑名单正则",
        summary = "多条正则用英文逗号或换行分隔，匹配切片 URL 时自动剔除",
        hint = "例如: ad-cdn\\.example\\.com, /promo/"
    ) {
        override fun getText(): String = context.getString("ad_custom_regex", "")
        override fun onTextChanged(text: String) {
            context.putString("ad_custom_regex", text.trim())
            context.showToast("规则已保存")
        }
    }

    private val debugLogPref = object : TextEditPreference(
        title = "最近诊断日志",
        summary = "查看最近一次接口请求或去广告状态",
        hint = "暂无记录"
    ) {
        override fun getText(): String = context.getString("last_debug_log", "暂无记录")
        override fun onTextChanged(text: String) {}
    }

    init {
        id = "quguanggao_multi_media"
        name = "聚合媒体库 (Emby + 多CMS去广告)"
        versionCode = 3
        versionName = "1.0.2"
        description = "支持自建 Emby/Jellyfin 及多 CMS 资源站按题材自动合并分类，内置 M3U8 去切片广告"
    }

    // ==================== 数据模型与配置解析 ====================

    private data class CmsSource(
        val index: Int,
        val name: String,
        val apiUrl: String
    )

    private data class ParsedChannel(
        val groupName: String,
        val isDirectStream: Boolean,
        val episodes: List<ParsedEpisode>
    )

    private data class ParsedEpisode(
        val title: String,
        val url: String
    )

    private fun getCmsSources(): List<CmsSource> {
        return cmsSourcesPref.getText().lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains("|") }
            .mapIndexedNotNull { idx, line ->
                val parts = line.split("|", limit = 2)
                val sName = parts[0].trim()
                val sUrl = parts[1].trim().trimEnd('?')
                if (sName.isNotEmpty() && sUrl.startsWith("http")) {
                    CmsSource(index = idx, name = sName, apiUrl = sUrl)
                } else null
            }
    }

    private fun buildEmbyHeaders(): HashMap<String, String> {
        val headers = hashMapOf("User-Agent" to DEFAULT_UA)
        val key = embyApiKeyPref.getText()
        if (key.isNotEmpty()) {
            headers["Authorization"] = """MediaBrowser Token="$key""""
            headers["X-Emby-Token"] = key
        }
        embyHeadersPref.getText().lines().forEach { line ->
            val idx = line.indexOf(':')
            if (idx > 0) {
                val k = line.substring(0, idx).trim()
                val v = line.substring(idx + 1).trim()
                if (k.isNotEmpty()) headers[k] = v
            }
        }
        return headers
    }

    private fun buildAdBlockRule(): AdBlockRule {
        val cfg = adBlockPref.getText().trim().lowercase()
        if (cfg == "0" || cfg == "false" || cfg == "off") {
            return AdBlockRule(enabled = false)
        }
        val customSec = cfg.toDoubleOrNull()
        val maxSec = if (customSec != null && customSec > 1.0) customSec else 45.0
        val defaultRegex = listOf(
            Regex("""(?i)/(ad|ads|guanggao|promo|advert)/"""),
            Regex("""(?i)(^|/)(ad|ads|guanggao|zzad)[_-]?\d*\.(ts|jpg|png)""")
        )
        val extraRegex = customRegexPref.getText()
            .split(",", "\n", ";")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { runCatching { Regex(it) }.getOrNull() }
        return AdBlockRule(
            enabled = true,
            urlBlacklistRegex = defaultRegex + extraRegex,
            enableDiscontinuityFilter = true,
            maxAdGroupDurationSec = maxSec,
            aggressiveDiscontinuityDrop = false
        )
    }

    // ==================== 基础能力 ====================

    override fun isSupportClass(): Boolean = true
    override fun isSupportSearch(): Boolean = true
    override fun isSupportHomeRecommends(): Boolean = false

    override fun getFaviconUrl(): String {
        val server = embyServerPref.getText()
        return if (server.isNotEmpty()) "$server/web/favicon.png" else defaultIcon
    }

    override fun getPreferences(): List<BasePreference> = listOf(
        embyServerPref,
        embyApiKeyPref,
        embyUserIdPref,
        embyHeadersPref,
        cmsSourcesPref,
        adBlockPref,
        customRegexPref,
        debugLogPref
    )

    override fun getHomeRecommends(
        requestConfigs: UrlRequest<*>.() -> Unit,
        onError: (Throwable) -> Unit,
        onSuccess: (HomeRecommendsEntity) -> Unit
    ) {
        onError(Exception("Not support"))
    }

    // ==================== 1. 分类获取（按题材合并，精简标签） ====================

    override fun getClassEntities(
        requestConfigs: UrlRequest<*>.() -> Unit,
        onError: (Throwable) -> Unit,
        onSuccess: (List<VideoClassEntity>) -> Unit
    ) {
        ioExecutor.execute {
            val cmsList = getCmsSources()
            val hasEmby = embyServerPref.getText().isNotEmpty() && embyApiKeyPref.getText().isNotEmpty()
            val total = (if (hasEmby) 1 else 0) + cmsList.size

            if (total == 0) {
                runOnMainThread { onError(IllegalStateException("请先在插件设置中配置 Emby 或 CMS 资源站")) }
                return@execute
            }

            val embyClasses = mutableListOf<VideoClassEntity>()
            // 记录每个 CMS 源的分类名 -> type_id 映射
            val cmsCatMaps = mutableMapOf<Int, Map<String, String>>()
            val activeCmsIndices = mutableListOf<Int>()
            val logs = mutableListOf<String>()
            val latch = CountDownLatch(total)
            val lock = Any()

            if (hasEmby) {
                ioExecutor.execute {
                    try {
                        val uid = resolveEmbyUserIdSync()
                        val server = embyServerPref.getText()
                        val (raw, status) = httpGetWithStatus("$server/Users/$uid/Views", buildEmbyHeaders())
                        if (raw != null) {
                            val items = JSONObject(raw).optJSONArray("Items")
                            synchronized(lock) {
                                if (items != null) {
                                    for (i in 0 until items.length()) {
                                        val obj = items.getJSONObject(i)
                                        embyClasses.add(VideoClassEntity().apply {
                                            title = "[Emby] ${obj.optString("Name")}"
                                            url = "emby://lib/${obj.optString("Id")}"
                                            weight = i
                                        })
                                    }
                                }
                                logs.add("[Emby] 分类成功(${items?.length() ?: 0})")
                            }
                        } else {
                            synchronized(lock) { logs.add("[Emby] 分类失败: $status") }
                        }
                    } catch (e: Exception) {
                        synchronized(lock) { logs.add("[Emby] 异常: ${e.message}") }
                    } finally {
                        latch.countDown()
                    }
                }
            }

            cmsList.forEach { cms ->
                ioExecutor.execute {
                    try {
                        val reqUrl = appendQuery(cms.apiUrl, "ac=list")
                        val (raw, status) = httpGetWithStatus(reqUrl)
                        if (raw != null) {
                            val classes = JSONObject(raw).optJSONArray("class")
                            val nameToId = linkedMapOf<String, String>()
                            if (classes != null) {
                                for (i in 0 until classes.length()) {
                                    val obj = classes.getJSONObject(i)
                                    val tid = obj.optString("type_id").trim()
                                    val tname = obj.optString("type_name").trim()
                                    if (tid.isNotEmpty() && tname.isNotEmpty()) {
                                        nameToId[tname] = tid
                                    }
                                }
                            }
                            synchronized(lock) {
                                activeCmsIndices.add(cms.index)
                                cmsCatMaps[cms.index] = nameToId
                                logs.add("[${cms.name}] 分类成功(${nameToId.size})")
                            }
                        } else {
                            synchronized(lock) { logs.add("[${cms.name}] 分类失败: $status") }
                        }
                    } catch (e: Exception) {
                        synchronized(lock) { logs.add("[${cms.name}] 解析异常: ${e.message}") }
                    } finally {
                        latch.countDown()
                    }
                }
            }

            latch.await(10, TimeUnit.SECONDS)
            context.putString("last_debug_log", "分类诊断:\n" + logs.joinToString("\n"))

            val finalClasses = mutableListOf<VideoClassEntity>()
            var weightCursor = 0

            // 1) Emby 分类放最前面
            embyClasses.forEach {
                it.weight = weightCursor++
                finalClasses.add(it)
            }

            // 2) CMS 合并分类：先放“最新”，再按标准题材顺序归并
            val orderedActiveIndices = activeCmsIndices.sorted()
            if (orderedActiveIndices.isNotEmpty()) {
                val allTargets = orderedActiveIndices.joinToString(",") { "$it:all" }
                finalClasses.add(VideoClassEntity().apply {
                    title = "最新"
                    url = "agg://all|$allTargets"
                    weight = weightCursor++
                })

                bucketDefs.forEach { bucket ->
                    val matchedTargets = mutableListOf<String>()
                    orderedActiveIndices.forEach { srcIdx ->
                        val catMap = cmsCatMaps[srcIdx] ?: return@forEach
                        val matchedId = bucket.exactNames.firstNotNullOfOrNull { candidate ->
                            catMap[candidate]
                        }
                        if (matchedId != null) {
                            matchedTargets.add("$srcIdx:$matchedId")
                        }
                    }
                    if (matchedTargets.isNotEmpty()) {
                        finalClasses.add(VideoClassEntity().apply {
                            title = bucket.title
                            url = "agg://${bucket.key}|${matchedTargets.joinToString(",")}"
                            weight = weightCursor++
                        })
                    }
                }
            }

            if (finalClasses.isEmpty()) {
                val errMsg = logs.joinToString(" | ").ifBlank { "所有源均无响应" }
                runOnMainThread { onError(IllegalStateException(errMsg)) }
            } else {
                runOnMainThread { onSuccess(finalClasses) }
            }
        }
    }

    // ==================== 2. 分类列表（多站并发拉取 + 穿插合并，page 从 0 开始） ====================

    override fun getVideoClassList(
        clazz: VideoClassEntity,
        page: Int,
        requestConfigs: UrlRequest<*>.() -> Unit,
        onError: (Throwable) -> Unit,
        onSuccess: (BaseClassResultEntity) -> Unit
    ) {
        ioExecutor.execute {
            runCatching {
                val route = clazz.url
                when {
                    route.startsWith("emby://lib/") -> {
                        val parentId = route.removePrefix("emby://lib/")
                        val uid = resolveEmbyUserIdSync()
                        val server = embyServerPref.getText()
                        val limit = 24
                        val startIndex = page.coerceAtLeast(0) * limit
                        val apiUrl = "$server/Items?UserId=$uid&ParentId=$parentId" +
                            "&Recursive=true&IncludeItemTypes=Movie,Series" +
                            "&StartIndex=$startIndex&Limit=$limit" +
                            "&SortBy=DateCreated&SortOrder=Descending&Fields=Overview,RunTimeTicks"
                        val (raw, status) = httpGetWithStatus(apiUrl, buildEmbyHeaders())
                        if (raw == null) throw IllegalStateException("Emby 列表请求失败: $status")

                        val resp = JSONObject(raw)
                        val totalCount = resp.optInt("TotalRecordCount", 0)
                        val items = resp.optJSONArray("Items") ?: JSONArray()
                        val results = (0 until items.length()).mapNotNull { i ->
                            val item = items.optJSONObject(i) ?: return@mapNotNull null
                            val itemId = item.optString("Id")
                            VideoClassResultEntity().apply {
                                title = item.optString("Name")
                                subtitle = buildEmbySubtitle(item)
                                cover = "$server/Items/$itemId/Images/Primary"
                                duration = formatRuntimeTicks(item.optLong("RunTimeTicks", 0L))
                                detailPageUrl = "emby://item/$itemId"
                                sourceId = this@MultiMediaPlugin.id
                                sourceName = this@MultiMediaPlugin.name
                            }
                        }
                        val hasMore = (startIndex + items.length()) < totalCount && results.isNotEmpty()
                        runOnMainThread { onSuccess(BaseClassResultEntity(hasMore = hasMore, results)) }
                    }

                    route.startsWith("agg://") -> {
                        // 格式：agg://action|0:6,1:6,2:7
                        val targetSpec = route.substringAfter("|", "")
                        val cmsMap = getCmsSources().associateBy { it.index }
                        val targets = targetSpec.split(",").mapNotNull { pair ->
                            val p = pair.split(":", limit = 2)
                            val idx = p.getOrNull(0)?.toIntOrNull()
                            val tid = p.getOrNull(1)
                            val cms = if (idx != null) cmsMap[idx] else null
                            if (cms != null && !tid.isNullOrBlank()) cms to tid else null
                        }
                        if (targets.isEmpty()) {
                            throw IllegalStateException("该分类下暂无可用数据源")
                        }

                        val cmsPage = page.coerceAtLeast(0) + 1
                        val perSourceBuckets = Array<List<VideoClassResultEntity>>(targets.size) { emptyList() }
                        val logs = mutableListOf<String>()
                        val anyHasMore = AtomicBoolean(false)
                        val latch = CountDownLatch(targets.size)
                        val lock = Any()

                        targets.forEachIndexed { pos, (cms, typeId) ->
                            ioExecutor.execute {
                                try {
                                    val query = if (typeId == "all") {
                                        "ac=videolist&pg=$cmsPage"
                                    } else {
                                        "ac=videolist&t=$typeId&pg=$cmsPage"
                                    }
                                    val reqUrl = appendQuery(cms.apiUrl, query)
                                    val (raw, status) = httpGetWithStatus(reqUrl)
                                    if (raw != null) {
                                        val resp = JSONObject(raw)
                                        val pageCount = resp.optInt("pagecount", cmsPage)
                                        val arr = resp.optJSONArray("list") ?: JSONArray()
                                        if (cmsPage < pageCount && arr.length() > 0) anyHasMore.set(true)

                                        val items = (0 until arr.length()).mapNotNull { i ->
                                            val vod = arr.optJSONObject(i) ?: return@mapNotNull null
                                            val vodId = vod.optString("vod_id")
                                            VideoClassResultEntity().apply {
                                                title = vod.optString("vod_name")
                                                subtitle = listOf(
                                                    cms.name,
                                                    vod.optString("vod_remarks"),
                                                    vod.optString("type_name")
                                                ).filter { it.isNotBlank() }.joinToString(" · ")
                                                cover = vod.optString("vod_pic")
                                                duration = vod.optString("vod_remarks")
                                                detailPageUrl = "cms://${cms.index}/item/$vodId"
                                                sourceId = this@MultiMediaPlugin.id
                                                sourceName = this@MultiMediaPlugin.name
                                            }
                                        }
                                        perSourceBuckets[pos] = items
                                        synchronized(lock) { logs.add("[${cms.name}] ${items.size}条") }
                                    } else {
                                        synchronized(lock) { logs.add("[${cms.name}] 失败:$status") }
                                    }
                                } catch (e: Exception) {
                                    synchronized(lock) { logs.add("[${cms.name}] 异常:${e.message}") }
                                } finally {
                                    latch.countDown()
                                }
                            }
                        }

                        latch.await(10, TimeUnit.SECONDS)
                        context.putString("last_debug_log", "分类[${clazz.title}]第${cmsPage}页:\n" + logs.joinToString("\n"))

                        // 按站点轮流穿插合并，保证多个站点都靠前展示
                        val interleaved = mutableListOf<VideoClassResultEntity>()
                        val maxLen = perSourceBuckets.maxOfOrNull { it.size } ?: 0
                        for (i in 0 until maxLen) {
                            for (bucket in perSourceBuckets) {
                                if (i < bucket.size) {
                                    interleaved.add(bucket[i])
                                }
                            }
                        }

                        if (interleaved.isEmpty() && page == 0) {
                            throw IllegalStateException("该分类暂无数据: " + logs.joinToString(" | "))
                        }
                        runOnMainThread {
                            onSuccess(BaseClassResultEntity(hasMore = anyHasMore.get(), interleaved))
                        }
                    }

                    else -> throw IllegalArgumentException("未知分类路由: $route")
                }
            }.onFailure { err ->
                context.putString("last_debug_log", "列表报错: ${err.message}")
                runOnMainThread { onError(err) }
            }
        }
    }

    // ==================== 3. 多源聚合搜索（page 从 1 开始） ====================

    override fun search(
        keywords: String,
        page: Int,
        requestConfigs: UrlRequest<*>.() -> Unit,
        onError: (Throwable) -> Unit,
        onSuccess: (BaseSearchResultEntity) -> Unit
    ) {
        ioExecutor.execute {
            val cmsList = getCmsSources()
            val hasEmby = embyServerPref.getText().isNotEmpty() && embyApiKeyPref.getText().isNotEmpty()
            val total = (if (hasEmby) 1 else 0) + cmsList.size

            if (total == 0) {
                runOnMainThread { onError(IllegalStateException("请先在插件设置中配置数据源")) }
                return@execute
            }

            val pg = if (page <= 0) 1 else page
            val encoded = URLEncoder.encode(keywords, "UTF-8")
            val collected = mutableListOf<VideoSearchResultEntity>()
            val logs = mutableListOf<String>()
            val anyHasMore = AtomicBoolean(false)
            val latch = CountDownLatch(total)
            val lock = Any()

            if (hasEmby) {
                ioExecutor.execute {
                    try {
                        val uid = resolveEmbyUserIdSync()
                        val server = embyServerPref.getText()
                        val limit = 20
                        val startIndex = (pg - 1) * limit
                        val apiUrl = "$server/Items?UserId=$uid&SearchTerm=$encoded" +
                            "&Recursive=true&IncludeItemTypes=Movie,Series" +
                            "&StartIndex=$startIndex&Limit=$limit&Fields=Overview,RunTimeTicks"
                        val (raw, status) = httpGetWithStatus(apiUrl, buildEmbyHeaders())
                        if (raw != null) {
                            val resp = JSONObject(raw)
                            val totalCount = resp.optInt("TotalRecordCount", 0)
                            val items = resp.optJSONArray("Items") ?: JSONArray()
                            if (startIndex + items.length() < totalCount) anyHasMore.set(true)
                            synchronized(lock) {
                                for (i in 0 until items.length()) {
                                    val item = items.optJSONObject(i) ?: continue
                                    val itemId = item.optString("Id")
                                    collected.add(VideoSearchResultEntity().apply {
                                        title = "[Emby] ${item.optString("Name")}"
                                        subtitle = buildEmbySubtitle(item)
                                        cover = "$server/Items/$itemId/Images/Primary"
                                        duration = formatRuntimeTicks(item.optLong("RunTimeTicks", 0L))
                                        detailPageUrl = "emby://item/$itemId"
                                        sourceId = this@MultiMediaPlugin.id
                                        sourceName = this@MultiMediaPlugin.name
                                    })
                                }
                                logs.add("[Emby] 命中${items.length()}条")
                            }
                        } else {
                            synchronized(lock) { logs.add("[Emby] 失败: $status") }
                        }
                    } catch (e: Exception) {
                        synchronized(lock) { logs.add("[Emby] 异常: ${e.message}") }
                    } finally {
                        latch.countDown()
                    }
                }
            }

            cmsList.forEach { cms ->
                ioExecutor.execute {
                    try {
                        val reqUrl = appendQuery(cms.apiUrl, "ac=videolist&wd=$encoded&pg=$pg")
                        val (raw, status) = httpGetWithStatus(reqUrl)
                        if (raw != null) {
                            val resp = JSONObject(raw)
                            val pageCount = resp.optInt("pagecount", pg)
                            val arr = resp.optJSONArray("list") ?: JSONArray()
                            if (pg < pageCount && arr.length() > 0) anyHasMore.set(true)
                            synchronized(lock) {
                                for (i in 0 until arr.length()) {
                                    val vod = arr.optJSONObject(i) ?: continue
                                    val vodId = vod.optString("vod_id")
                                    collected.add(VideoSearchResultEntity().apply {
                                        title = "[${cms.name}] ${vod.optString("vod_name")}"
                                        subtitle = listOf(
                                            vod.optString("type_name"),
                                            vod.optString("vod_remarks"),
                                            vod.optString("vod_year")
                                        ).filter { it.isNotBlank() }.joinToString(" / ")
                                        cover = vod.optString("vod_pic")
                                        duration = vod.optString("vod_remarks")
                                        detailPageUrl = "cms://${cms.index}/item/$vodId"
                                        sourceId = this@MultiMediaPlugin.id
                                        sourceName = this@MultiMediaPlugin.name
                                    })
                                }
                                logs.add("[${cms.name}] 命中${arr.length()}条")
                            }
                        } else {
                            synchronized(lock) { logs.add("[${cms.name}] 失败: $status") }
                        }
                    } catch (e: Exception) {
                        synchronized(lock) { logs.add("[${cms.name}] 异常: ${e.message}") }
                    } finally {
                        latch.countDown()
                    }
                }
            }

            latch.await(10, TimeUnit.SECONDS)
            context.putString("last_debug_log", "搜索[$keywords]诊断:\n" + logs.joinToString("\n"))
            runOnMainThread {
                onSuccess(BaseSearchResultEntity(hasMore = anyHasMore.get(), value = collected))
            }
        }
    }

    // ==================== 4. 详情页与分集 ====================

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
                when {
                    detailPageUrl.startsWith("emby://item/") -> {
                        val itemId = detailPageUrl.removePrefix("emby://item/")
                        val uid = resolveEmbyUserIdSync()
                        val server = embyServerPref.getText()
                        val headers = buildEmbyHeaders()
                        val (raw, status) = httpGetWithStatus(
                            "$server/Users/$uid/Items/$itemId?Fields=Overview,Genres,RunTimeTicks",
                            headers
                        )
                        if (raw == null) throw IllegalStateException("获取 Emby 详情失败: $status")
                        val item = JSONObject(raw)
                        val type = item.optString("Type")

                        val detail = VideoDetailEntity().apply {
                            id = "emby_$itemId"
                            title = item.optString("Name")
                            subtitle = buildEmbySubtitle(item)
                            cover = "$server/Items/$itemId/Images/Primary"
                            description = item.optString("Overview")
                            browserUrl = "$server/web/index.html#!/item?id=$itemId"
                            url = detailPageUrl
                            sourceId = this@MultiMediaPlugin.id
                            sourceName = this@MultiMediaPlugin.name
                        }

                        if (type == "Series") {
                            val (epRaw, epStatus) = httpGetWithStatus(
                                "$server/Shows/$itemId/Episodes?UserId=$uid&Fields=Overview",
                                headers
                            )
                            if (epRaw == null) throw IllegalStateException("获取剧集失败: $epStatus")
                            val eps = JSONObject(epRaw).optJSONArray("Items") ?: JSONArray()
                            val seasonMap = linkedMapOf<Int, MutableList<JSONObject>>()
                            for (i in 0 until eps.length()) {
                                val ep = eps.optJSONObject(i) ?: continue
                                val seasonNum = ep.optInt("ParentIndexNumber", 1)
                                seasonMap.getOrPut(seasonNum) { mutableListOf() }.add(ep)
                            }
                            seasonMap.entries.sortedBy { it.key }.forEachIndexed { idx, (season, epList) ->
                                detail.channels.add(VideoDetailChannelEntity().apply {
                                    id = "emby_s_${itemId}_$season"
                                    title = "第 $season 季"
                                    weight = idx
                                    videoDataList.addAll(
                                        epList.sortedBy { it.optInt("IndexNumber", 0) }.map { ep ->
                                            val epId = ep.optString("Id")
                                            val epNum = ep.optInt("IndexNumber", 0)
                                            val epName = ep.optString("Name")
                                            VideoDetailDataEntity().apply {
                                                id = "emby_ep_$epId"
                                                cover = "$server/Items/$epId/Images/Primary"
                                                title = if (epNum > 0) "E$epNum $epName" else epName
                                                videoUrl = "emby_play|$epId"
                                                videoType = VideoType.Decode
                                                canDownload = true
                                            }
                                        }
                                    )
                                })
                            }
                        } else {
                            detail.channels.add(VideoDetailChannelEntity().apply {
                                id = "emby_movie_$itemId"
                                title = "Emby 原画直连"
                                weight = 0
                                videoDataList.add(VideoDetailDataEntity().apply {
                                    id = "emby_ep_$itemId"
                                    title = "正片"
                                    videoUrl = "emby_play|$itemId"
                                    videoType = VideoType.Decode
                                    canDownload = true
                                })
                            })
                        }
                        runOnMainThread { onSuccess(detail) }
                    }

                    detailPageUrl.startsWith("cms://") -> {
                        val parts = detailPageUrl.removePrefix("cms://").split("/")
                        val srcIdx = parts.getOrNull(0)?.toIntOrNull()
                        val vodId = parts.getOrNull(2)
                        val cms = getCmsSources().firstOrNull { it.index == srcIdx }
                            ?: throw IllegalStateException("无效的 CMS 详情路由")
                        if (vodId.isNullOrEmpty()) throw IllegalStateException("缺少影片 ID")

                        val reqUrl = appendQuery(cms.apiUrl, "ac=videolist&ids=${URLEncoder.encode(vodId, "UTF-8")}")
                        val (raw, status) = httpGetWithStatus(reqUrl)
                        if (raw == null) throw IllegalStateException("[${cms.name}] 获取详情失败: $status")

                        val vod = JSONObject(raw).optJSONArray("list")?.optJSONObject(0)
                            ?: throw IllegalStateException("[${cms.name}] 未解析到详情")

                        val parsedChannels = parseCmsChannels(
                            vod.optString("vod_play_from"),
                            vod.optString("vod_play_url")
                        )

                        val detail = VideoDetailEntity().apply {
                            id = "cms_${cms.index}_$vodId"
                            title = vod.optString("vod_name")
                            subtitle = listOf(
                                cms.name,
                                vod.optString("type_name"),
                                vod.optString("vod_year"),
                                vod.optString("vod_remarks")
                            ).filter { it.isNotBlank() }.joinToString(" · ")
                            cover = vod.optString("vod_pic")
                            description = vod.optString("vod_content")
                                .ifEmpty { vod.optString("vod_blurb") }
                                .replace("&nbsp;", " ")
                                .replace(Regex("<[^>]*>"), "")
                                .trim()
                            browserUrl = reqUrl
                            url = detailPageUrl

                            parsedChannels.forEachIndexed { chIdx, ch ->
                                channels.add(VideoDetailChannelEntity().apply {
                                    id = (detailPageUrl + ch.groupName + chIdx).toMd5String()
                                    title = if (ch.isDirectStream) "${ch.groupName} (直链)" else ch.groupName
                                    weight = chIdx
                                    videoDataList.addAll(ch.episodes.mapIndexed { epIdx, ep ->
                                        VideoDetailDataEntity().apply {
                                            id = (detailPageUrl + ch.groupName + epIdx).toMd5String()
                                            title = ep.title
                                            videoUrl = "cms_play|${ep.url}"
                                            videoType = VideoType.Decode
                                            canDownload = true
                                        }
                                    })
                                })
                            }

                            sourceId = this@MultiMediaPlugin.id
                            sourceName = this@MultiMediaPlugin.name
                        }
                        runOnMainThread { onSuccess(detail) }
                    }

                    else -> throw IllegalArgumentException("未知详情路由: $detailPageUrl")
                }
            }.onFailure { err ->
                runOnMainThread { onError(err) }
            }
        }
    }

    // ==================== 5. 播放地址（含去切片广告）与下载 ====================

    override fun getPlayUrl(
        dataItem: VideoDetailDataEntity,
        requestConfigs: UrlRequest<*>.() -> Unit,
        onError: (Throwable) -> Unit,
        onSuccess: (PlayUrlEntity) -> Unit
    ) {
        ioExecutor.execute {
            val raw = dataItem.videoUrl
            when {
                raw.startsWith("emby_play|") -> {
                    val epId = raw.removePrefix("emby_play|").trim()
                    val server = embyServerPref.getText()
                    val key = URLEncoder.encode(embyApiKeyPref.getText(), "UTF-8")
                    val streamUrl = "$server/Videos/$epId/stream?static=true&api_key=$key"
                    runOnMainThread {
                        onSuccess(PlayUrlEntity(url = streamUrl, headers = buildEmbyHeaders()))
                    }
                }

                raw.startsWith("cms_play|") -> {
                    val actualUrl = raw.removePrefix("cms_play|").trim()
                    val playHeaders = hashMapOf("User-Agent" to DEFAULT_UA)
                    val rule = buildAdBlockRule()
                    val shouldClean = rule.enabled && actualUrl.contains(".m3u8", ignoreCase = true)

                    val finalPlayUrl = if (shouldClean) {
                        val (report, status) = M3u8AdCleaner.fetchAndCleanWithReport(actualUrl, playHeaders, rule)
                        context.putString("last_debug_log", "原始: $actualUrl\n状态: $status")
                        runOnMainThread { context.showToast("去广告: $status") }
                        if (report != null && report.keptSegCount < report.rawSegCount) {
                            LocalM3u8Proxy.register(report.cleanedContent)
                        } else if (report != null) {
                            report.finalUrl
                        } else {
                            actualUrl
                        }
                    } else {
                        actualUrl
                    }

                    runOnMainThread {
                        onSuccess(PlayUrlEntity(url = finalPlayUrl, headers = playHeaders))
                    }
                }

                else -> runOnMainThread { onError(IllegalArgumentException("未知播放协议: $raw")) }
            }
        }
    }

    override fun getDownloadUrl(
        dataItem: VideoDetailDataEntity,
        requestConfigs: UrlRequest<*>.() -> Unit,
        onError: (Throwable) -> Unit,
        onSuccess: (DownloadUrlEntity) -> Unit
    ) {
        getPlayUrl(dataItem, requestConfigs, onError = onError, onSuccess = {
            onSuccess(DownloadUrlEntity(url = it.url))
        })
    }

    // ==================== 辅助工具 ====================

    private fun parseCmsChannels(playFrom: String, playUrl: String): List<ParsedChannel> {
        val fromGroups = playFrom.split("$$$")
        val urlGroups = playUrl.split("$$$")
        val list = mutableListOf<ParsedChannel>()

        for (i in urlGroups.indices) {
            val gName = fromGroups.getOrNull(i)?.trim().orEmpty().ifEmpty { "线路${i + 1}" }
            val gBody = urlGroups[i].trim()
            if (gBody.isEmpty()) continue

            val eps = gBody.split("#").mapNotNull { entry ->
                val seg = entry.split("$", limit = 2)
                val u = (if (seg.size == 2) seg[1] else seg[0]).trim()
                val t = (if (seg.size == 2) seg[0] else "正片").trim().ifEmpty { "正片" }
                if (u.startsWith("http")) ParsedEpisode(t, u) else null
            }
            if (eps.isNotEmpty()) {
                val isDirect = gName.contains("m3u8", ignoreCase = true) ||
                    eps.first().url.contains(".m3u8", ignoreCase = true) ||
                    eps.first().url.contains(".mp4", ignoreCase = true)
                list.add(ParsedChannel(gName, isDirect, eps))
            }
        }
        return list.sortedByDescending { it.isDirectStream }
    }

    private fun resolveEmbyUserIdSync(): String {
        val saved = embyUserIdPref.getText()
        if (saved.isNotEmpty()) return saved

        val server = embyServerPref.getText()
        val (raw, status) = httpGetWithStatus("$server/Users", buildEmbyHeaders())
        if (raw == null) throw IllegalStateException("获取 Emby 用户失败: $status")
        val users = JSONArray(raw)
        if (users.length() == 0) throw IllegalStateException("未获取到 Emby 用户，请手动填写 User ID")
        val uid = users.getJSONObject(0).optString("Id")
        context.putString("emby_user_id", uid)
        return uid
    }

    private fun httpGetWithStatus(
        urlStr: String,
        headers: Map<String, String> = emptyMap(),
        timeoutMs: Int = 8000
    ): Pair<String?, String> {
        var currentUrl = urlStr
        for (hop in 0..4) {
            var conn: HttpURLConnection? = null
            try {
                val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = timeoutMs
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", headers["User-Agent"] ?: DEFAULT_UA)
                    setRequestProperty("Accept", "application/json, */*")
                    headers.forEach { (k, v) -> setRequestProperty(k, v) }
                }
                conn = connection
                val code = connection.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = connection.getHeaderField("Location") ?: return null to "重定向无Location"
                    currentUrl = URI(currentUrl).resolve(loc).toString()
                    continue
                }
                if (code !in 200..299) {
                    return null to "HTTP $code"
                }
                val body = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use {
                    it.readText()
                }
                return body to "OK"
            } catch (e: Exception) {
                return null to "${e.javaClass.simpleName}: ${e.message}"
            } finally {
                conn?.disconnect()
            }
        }
        return null to "重定向次数过多"
    }

    private fun appendQuery(base: String, query: String): String {
        return if (base.contains("?")) "$base&$query" else "$base?$query"
    }

    private fun buildEmbySubtitle(item: JSONObject): String {
        val year = item.optInt("ProductionYear", 0)
        val rating = item.optDouble("CommunityRating", 0.0)
        return buildList {
            if (year > 0) add(year.toString())
            if (rating > 0.0) add("★${String.format("%.1f", rating)}")
        }.joinToString(" · ")
    }

    private fun formatRuntimeTicks(ticks: Long): String {
        if (ticks <= 0L) return ""
        val totalSec = ticks / 10_000_000L
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
    }
}
