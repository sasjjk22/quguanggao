import com.jason.network.OkHttpClientUtil
import com.jason.network.cache.CacheMode
import com.jason.network.cache.CacheValidDuration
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
import java.net.URLEncoder
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * 自建 Emby/Jellyfin + 多 CMS 资源站（量子/光速/极速等）+ M3U8 去切片广告 聚合插件
 * 打包命令：./gradlew jar（Windows 使用 gradlew.bat jar）
 * 输出目录：build/libs/xxx_Dex_4K_Aligned.jar
 */
class MultiMediaPlugin(context: JarSourceContext) : BaseJarSource(context) {

    private val defaultUa =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125.0.0.0 Safari/537.36"

    private val defaultIcon =
        "data:image/webp;base64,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"

    private val playExecutor = Executors.newCachedThreadPool()

    // ==================== 偏好设置定义 ====================

    private val embyServerPref = object : TextEditPreference(
        title = "Emby / Jellyfin 地址",
        summary = "输入自建地址（如 https://nas.example.com:8096），留空则仅用 CMS 源",
        hint = "https://..."
    ) {
        override fun getText(): String = context.getString("emby_server", "")
        override fun onTextChanged(text: String) {
            context.putString("emby_server", text.trim().trimEnd('/'))
            refreshUserViews()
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
        hint = "量子|https://.../api.php/provide/vod/\n光速|https://.../api.php/provide/vod/\n极速|https://.../api.php/provide/vod/"
    ) {
        override fun getText(): String = context.getString("cms_sources", "")
        override fun onTextChanged(text: String) {
            context.putString("cms_sources", text.trim())
        }
    }

    private val adBlockPref = object : TextEditPreference(
        title = "CMS 去切片广告设置",
        summary = "填 1 开启（默认剔除≤45秒广告段），填 0 关闭；也可直接填最大广告秒数如 60",
        hint = "1"
    ) {
        override fun getText(): String = context.getString("ad_block_mode", "1")
        override fun onTextChanged(text: String) {
            context.putString("ad_block_mode", text.trim())
        }
    }

    init {
        id = "quguanggao_multi_media"
        name = "聚合媒体库 (Emby + 多CMS去广告)"
        versionCode = 1
        versionName = "1.0.0"
        description = "支持自建 Emby/Jellyfin（含反代鉴权头）及可配置多 CMS 资源站（内置 M3U8 去切片广告）"
    }

    // ==================== 内部数据模型与配置解析 ====================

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
        val headers = hashMapOf("User-Agent" to defaultUa)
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
        return AdBlockRule(
            enabled = true,
            maxAdGroupDurationSec = maxSec
        )
    }

    // ==================== 基础能力声明 ====================

    override fun isSupportClass(): Boolean = true
    override fun isSupportSearch(): Boolean = true
    override fun isSupportHomeRecommends(): Boolean = false

    override fun getFaviconUrl(): String {
        val server = embyServerPref.getText()
        return if (server.isNotEmpty()) "$server/web/favicon.png" else defaultIcon
    }

    override fun getPreferences(): List<BasePreference> {
        return listOf(
            embyServerPref,
            embyApiKeyPref,
            embyUserIdPref,
            embyHeadersPref,
            cmsSourcesPref,
            adBlockPref
        )
    }

    override fun getHomeRecommends(
        requestConfigs: UrlRequest<*>.() -> Unit,
        onError: (Throwable) -> Unit,
        onSuccess: (HomeRecommendsEntity) -> Unit
    ) {
        onError(Exception("Not support"))
    }

    // ==================== 1. 分类获取 ====================

    override fun getClassEntities(
        requestConfigs: UrlRequest<*>.() -> Unit,
        onError: (Throwable) -> Unit,
        onSuccess: (List<VideoClassEntity>) -> Unit
    ) {
        val cmsList = getCmsSources()
        val hasEmby = embyServerPref.getText().isNotEmpty() && embyApiKeyPref.getText().isNotEmpty()
        val total = (if (hasEmby) 1 else 0) + cmsList.size

        if (total == 0) {
            onError(IllegalStateException("请先在插件设置中配置 Emby/Jellyfin 或 CMS 资源站"))
            return
        }

        val collected = mutableListOf<VideoClassEntity>()
        val remaining = AtomicInteger(total)
        val lock = Any()

        val finishOne = {
            if (remaining.decrementAndGet() == 0) {
                if (collected.isEmpty()) {
                    onError(IllegalStateException("所有数据源分类拉取失败，请检查配置与网络"))
                } else {
                    onSuccess(collected.sortedBy { it.weight })
                }
            }
        }

        if (hasEmby) {
            resolveEmbyUserId(requestConfigs, onError = { finishOne() }) { uid ->
                val server = embyServerPref.getText()
                val headers = buildEmbyHeaders()
                OkHttpClientUtil.enqueue<String> {
                    url("$server/Users/$uid/Views")
                    headers.forEach { (k, v) -> header(k, v) }
                    apply(requestConfigs)
                    setCacheMode(CacheMode.NETWORK_ELSE_CACHE)
                    setCacheValidDuration(CacheValidDuration.FOREVER)
                    onError { finishOne() }
                    onSuccess { raw ->
                        try {
                            val items = JSONObject(raw).optJSONArray("Items")
                            synchronized(lock) {
                                if (items != null) {
                                    for (i in 0 until items.length()) {
                                        val obj = items.getJSONObject(i)
                                        collected.add(VideoClassEntity().apply {
                                            title = "[Emby] ${obj.optString("Name")}"
                                            url = "emby://lib/${obj.optString("Id")}"
                                            weight = i
                                        })
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        } finally {
                            finishOne()
                        }
                    }
                }
            }
        }

        cmsList.forEachIndexed { srcOrder, cms ->
            val baseWeight = (srcOrder + 1) * 100
            synchronized(lock) {
                collected.add(VideoClassEntity().apply {
                    title = "[${cms.name}] 最新"
                    url = "cms://${cms.index}/all"
                    weight = baseWeight
                })
            }

            OkHttpClientUtil.enqueue<String> {
                url(appendQuery(cms.apiUrl, "ac=list"))
                header("User-Agent", defaultUa)
                apply(requestConfigs)
                setCacheMode(CacheMode.NETWORK_ELSE_CACHE)
                setCacheValidDuration(CacheValidDuration.FOREVER)
                onError { finishOne() }
                onSuccess { raw ->
                    try {
                        val classes = JSONObject(raw).optJSONArray("class")
                        synchronized(lock) {
                            if (classes != null) {
                                for (i in 0 until classes.length()) {
                                    val obj = classes.getJSONObject(i)
                                    val typeId = obj.optString("type_id")
                                    val typeName = obj.optString("type_name")
                                    if (typeId.isNotEmpty() && typeName.isNotEmpty()) {
                                        collected.add(VideoClassEntity().apply {
                                            title = "[${cms.name}] $typeName"
                                            url = "cms://${cms.index}/$typeId"
                                            weight = baseWeight + i + 1
                                        })
                                    }
                                }
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    } finally {
                        finishOne()
                    }
                }
            }
        }
    }

    // ==================== 2. 分类列表（page 从 0 开始） ====================

    override fun getVideoClassList(
        clazz: VideoClassEntity,
        page: Int,
        requestConfigs: UrlRequest<*>.() -> Unit,
        onError: (Throwable) -> Unit,
        onSuccess: (BaseClassResultEntity) -> Unit
    ) {
        val route = clazz.url
        when {
            route.startsWith("emby://lib/") -> {
                val parentId = route.removePrefix("emby://lib/")
                val limit = 24
                val startIndex = page.coerceAtLeast(0) * limit
                resolveEmbyUserId(requestConfigs, onError) { uid ->
                    val server = embyServerPref.getText()
                    val apiUrl = "$server/Items?UserId=$uid&ParentId=$parentId" +
                        "&Recursive=true&IncludeItemTypes=Movie,Series" +
                        "&StartIndex=$startIndex&Limit=$limit" +
                        "&SortBy=DateCreated&SortOrder=Descending&Fields=Overview,RunTimeTicks"
                    val headers = buildEmbyHeaders()
                    OkHttpClientUtil.enqueue<String> {
                        url(apiUrl)
                        headers.forEach { (k, v) -> header(k, v) }
                        apply(requestConfigs)
                        setCacheMode(CacheMode.NETWORK_ELSE_CACHE)
                        setCacheKey((apiUrl + page).toMd5String())
                        setCacheValidDuration(CacheValidDuration.FOREVER)
                        onError { onError(it) }
                        onSuccess { raw ->
                            try {
                                val resp = JSONObject(raw)
                                val totalCount = resp.optInt("TotalRecordCount", 0)
                                val items = resp.optJSONArray("Items") ?: JSONArray()
                                val list = buildList {
                                    for (i in 0 until items.length()) {
                                        val item = items.getJSONObject(i)
                                        val itemId = item.optString("Id")
                                        add(VideoClassResultEntity().apply {
                                            title = item.optString("Name")
                                            subtitle = buildEmbySubtitle(item)
                                            cover = "$server/Items/$itemId/Images/Primary"
                                            duration = formatRuntimeTicks(item.optLong("RunTimeTicks", 0L))
                                            detailPageUrl = "emby://item/$itemId"
                                            sourceId = this@MultiMediaPlugin.id
                                            sourceName = this@MultiMediaPlugin.name
                                        })
                                    }
                                }
                                onSuccess(BaseClassResultEntity(hasMore = (startIndex + items.length()) < totalCount, list))
                            } catch (e: Exception) {
                                onError(e)
                            }
                        }
                    }
                }
            }

            route.startsWith("cms://") -> {
                val parts = route.removePrefix("cms://").split("/", limit = 2)
                val srcIdx = parts.getOrNull(0)?.toIntOrNull()
                val typeId = parts.getOrNull(1) ?: "all"
                val cms = getCmsSources().firstOrNull { it.index == srcIdx }
                if (cms == null) {
                    onError(IllegalStateException("未找到对应 CMS 资源站配置"))
                    return
                }
                val cmsPage = page.coerceAtLeast(0) + 1
                val query = if (typeId == "all") {
                    "ac=videolist&pg=$cmsPage"
                } else {
                    "ac=videolist&t=$typeId&pg=$cmsPage"
                }
                val reqUrl = appendQuery(cms.apiUrl, query)
                OkHttpClientUtil.enqueue<String> {
                    url(reqUrl)
                    header("User-Agent", defaultUa)
                    apply(requestConfigs)
                    setCacheMode(CacheMode.NETWORK_ELSE_CACHE)
                    setCacheKey(reqUrl.toMd5String())
                    setCacheValidDuration(CacheValidDuration.FOREVER)
                    onError { onError(it) }
                    onSuccess { raw ->
                        try {
                            val resp = JSONObject(raw)
                            val pageCount = resp.optInt("pagecount", 1)
                            val arr = resp.optJSONArray("list") ?: JSONArray()
                            val list = buildList {
                                for (i in 0 until arr.length()) {
                                    val vod = arr.getJSONObject(i)
                                    val vodId = vod.optString("vod_id")
                                    add(VideoClassResultEntity().apply {
                                        title = vod.optString("vod_name")
                                        subtitle = listOf(
                                            vod.optString("type_name"),
                                            vod.optString("vod_remarks")
                                        ).filter { it.isNotEmpty() }.joinToString(" · ")
                                        cover = vod.optString("vod_pic")
                                        duration = vod.optString("vod_remarks")
                                        detailPageUrl = "cms://${cms.index}/item/$vodId"
                                        sourceId = this@MultiMediaPlugin.id
                                        sourceName = this@MultiMediaPlugin.name
                                    })
                                }
                            }
                            onSuccess(BaseClassResultEntity(hasMore = cmsPage < pageCount, list))
                        } catch (e: Exception) {
                            onError(e)
                        }
                    }
                }
            }

            else -> onError(IllegalArgumentException("未知分类路由: $route"))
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
        val cmsList = getCmsSources()
        val hasEmby = embyServerPref.getText().isNotEmpty() && embyApiKeyPref.getText().isNotEmpty()
        val total = (if (hasEmby) 1 else 0) + cmsList.size

        if (total == 0) {
            onError(IllegalStateException("请先在插件设置中配置数据源"))
            return
        }

        val encoded = URLEncoder.encode(keywords, "UTF-8")
        val collected = mutableListOf<VideoSearchResultEntity>()
        val anyHasMore = AtomicBoolean(false)
        val remaining = AtomicInteger(total)
        val lock = Any()

        val finishOne = {
            if (remaining.decrementAndGet() == 0) {
                onSuccess(BaseSearchResultEntity(hasMore = anyHasMore.get(), value = collected))
            }
        }

        if (hasEmby) {
            val limit = 20
            val startIndex = (page - 1).coerceAtLeast(0) * limit
            resolveEmbyUserId(requestConfigs, onError = { finishOne() }) { uid ->
                val server = embyServerPref.getText()
                val apiUrl = "$server/Items?UserId=$uid&SearchTerm=$encoded" +
                    "&Recursive=true&IncludeItemTypes=Movie,Series" +
                    "&StartIndex=$startIndex&Limit=$limit&Fields=Overview,RunTimeTicks"
                val headers = buildEmbyHeaders()
                OkHttpClientUtil.enqueue<String> {
                    url(apiUrl)
                    headers.forEach { (k, v) -> header(k, v) }
                    apply(requestConfigs)
                    onError { finishOne() }
                    onSuccess { raw ->
                        try {
                            val resp = JSONObject(raw)
                            val totalCount = resp.optInt("TotalRecordCount", 0)
                            val items = resp.optJSONArray("Items") ?: JSONArray()
                            if (startIndex + items.length() < totalCount) anyHasMore.set(true)
                            synchronized(lock) {
                                for (i in 0 until items.length()) {
                                    val item = items.getJSONObject(i)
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
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        } finally {
                            finishOne()
                        }
                    }
                }
            }
        }

        cmsList.forEach { cms ->
            val reqUrl = appendQuery(cms.apiUrl, "ac=videolist&wd=$encoded&pg=$page")
            OkHttpClientUtil.enqueue<String> {
                url(reqUrl)
                header("User-Agent", defaultUa)
                apply(requestConfigs)
                onError { finishOne() }
                onSuccess { raw ->
                    try {
                        val resp = JSONObject(raw)
                        val pageCount = resp.optInt("pagecount", 1)
                        if (page < pageCount) anyHasMore.set(true)
                        val arr = resp.optJSONArray("list") ?: JSONArray()
                        synchronized(lock) {
                            for (i in 0 until arr.length()) {
                                val vod = arr.getJSONObject(i)
                                val vodId = vod.optString("vod_id")
                                collected.add(VideoSearchResultEntity().apply {
                                    title = "[${cms.name}] ${vod.optString("vod_name")}"
                                    subtitle = listOf(
                                        vod.optString("type_name"),
                                        vod.optString("vod_remarks"),
                                        vod.optString("vod_year")
                                    ).filter { it.isNotEmpty() }.joinToString(" / ")
                                    cover = vod.optString("vod_pic")
                                    duration = vod.optString("vod_remarks")
                                    detailPageUrl = "cms://${cms.index}/item/$vodId"
                                    sourceId = this@MultiMediaPlugin.id
                                    sourceName = this@MultiMediaPlugin.name
                                })
                            }
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    } finally {
                        finishOne()
                    }
                }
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
        doGetDetail(result.detailPageUrl, requestConfigs, onError, onSuccess)
    }

    override fun getDetail(
        detailPageUrl: String,
        requestConfigs: UrlRequest<*>.() -> Unit,
        onError: (Throwable) -> Unit,
        onSuccess: (VideoDetailEntity) -> Unit
    ) {
        doGetDetail(detailPageUrl, requestConfigs, onError, onSuccess)
    }

    private fun doGetDetail(
        detailPageUrl: String,
        requestConfigs: UrlRequest<*>.() -> Unit,
        onError: (Throwable) -> Unit,
        onSuccess: (VideoDetailEntity) -> Unit
    ) {
        when {
            detailPageUrl.startsWith("emby://item/") -> {
                val itemId = detailPageUrl.removePrefix("emby://item/")
                fetchEmbyDetail(detailPageUrl, itemId, requestConfigs, onError, onSuccess)
            }

            detailPageUrl.startsWith("cms://") -> {
                val parts = detailPageUrl.removePrefix("cms://").split("/")
                val srcIdx = parts.getOrNull(0)?.toIntOrNull()
                val vodId = parts.getOrNull(2)
                val cms = getCmsSources().firstOrNull { it.index == srcIdx }
                if (cms == null || vodId.isNullOrEmpty()) {
                    onError(IllegalStateException("无效的 CMS 详情地址: $detailPageUrl"))
                    return
                }
                val reqUrl = appendQuery(cms.apiUrl, "ac=videolist&ids=$vodId")
                OkHttpClientUtil.enqueue<String> {
                    url(reqUrl)
                    header("User-Agent", defaultUa)
                    apply(requestConfigs)
                    onError { onError(it) }
                    onSuccess { raw ->
                        try {
                            val arr = JSONObject(raw).optJSONArray("list")
                            if (arr == null || arr.length() == 0) {
                                onError(IllegalStateException("[${cms.name}] 未找到影片详情"))
                                return@onSuccess
                            }
                            val vod = arr.getJSONObject(0)
                            val parsedChannels = parseCmsChannels(
                                vod.optString("vod_play_from"),
                                vod.optString("vod_play_url")
                            )

                            onSuccess(VideoDetailEntity().apply {
                                id = "cms_${cms.index}_$vodId"
                                title = vod.optString("vod_name")
                                subtitle = listOf(
                                    cms.name,
                                    vod.optString("type_name"),
                                    vod.optString("vod_year"),
                                    vod.optString("vod_remarks")
                                ).filter { it.isNotEmpty() }.joinToString(" · ")
                                cover = vod.optString("vod_pic")
                                description = vod.optString("vod_content")
                                    .ifEmpty { vod.optString("vod_blurb") }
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
                            })
                        } catch (e: Exception) {
                            onError(e)
                        }
                    }
                }
            }

            else -> onError(IllegalArgumentException("未知详情路由: $detailPageUrl"))
        }
    }

    private fun fetchEmbyDetail(
        detailPageUrl: String,
        itemId: String,
        requestConfigs: UrlRequest<*>.() -> Unit,
        onError: (Throwable) -> Unit,
        onSuccess: (VideoDetailEntity) -> Unit
    ) {
        resolveEmbyUserId(requestConfigs, onError) { uid ->
            val server = embyServerPref.getText()
            val headers = buildEmbyHeaders()
            OkHttpClientUtil.enqueue<String> {
                url("$server/Users/$uid/Items/$itemId?Fields=Overview,Genres,RunTimeTicks")
                headers.forEach { (k, v) -> header(k, v) }
                apply(requestConfigs)
                onError { onError(it) }
                onSuccess { raw ->
                    try {
                        val item = JSONObject(raw)
                        val type = item.optString("Type")
                        val baseEntity = VideoDetailEntity().apply {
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
                            OkHttpClientUtil.enqueue<String> {
                                url("$server/Shows/$itemId/Episodes?UserId=$uid&Fields=Overview")
                                headers.forEach { (k, v) -> header(k, v) }
                                apply(requestConfigs)
                                onError { onError(it) }
                                onSuccess { epRaw ->
                                    try {
                                        val eps = JSONObject(epRaw).optJSONArray("Items") ?: JSONArray()
                                        val seasonMap = linkedMapOf<Int, MutableList<JSONObject>>()
                                        for (i in 0 until eps.length()) {
                                            val ep = eps.getJSONObject(i)
                                            val seasonNum = ep.optInt("ParentIndexNumber", 1)
                                            seasonMap.getOrPut(seasonNum) { mutableListOf() }.add(ep)
                                        }
                                        seasonMap.entries.sortedBy { it.key }.forEachIndexed { idx, (season, epList) ->
                                            baseEntity.channels.add(VideoDetailChannelEntity().apply {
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
                                        onSuccess(baseEntity)
                                    } catch (e: Exception) {
                                        onError(e)
                                    }
                                }
                            }
                        } else {
                            baseEntity.channels.add(VideoDetailChannelEntity().apply {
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
                            onSuccess(baseEntity)
                        }
                    } catch (e: Exception) {
                        onError(e)
                    }
                }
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
        val raw = dataItem.videoUrl
        when {
            raw.startsWith("emby_play|") -> {
                val epId = raw.removePrefix("emby_play|")
                val server = embyServerPref.getText()
                val key = URLEncoder.encode(embyApiKeyPref.getText(), "UTF-8")
                val streamUrl = "$server/Videos/$epId/stream?static=true&api_key=$key"
                onSuccess(
                    PlayUrlEntity(
                        url = streamUrl,
                        headers = buildEmbyHeaders(),
                        danmakuFile = null
                    )
                )
            }

            raw.startsWith("cms_play|") -> {
                val playUrl = raw.removePrefix("cms_play|")
                resolveCmsPlayUrl(playUrl, onSuccess)
            }

            else -> onError(IllegalArgumentException("未知播放协议: $raw"))
        }
    }

    private fun resolveCmsPlayUrl(
        rawUrl: String,
        onSuccess: (PlayUrlEntity) -> Unit
    ) {
        val rule = buildAdBlockRule()
        val headers = hashMapOf("User-Agent" to defaultUa)

        if (!rule.enabled || !rawUrl.contains(".m3u8", ignoreCase = true)) {
            onSuccess(
                PlayUrlEntity(
                    url = rawUrl,
                    headers = headers,
                    danmakuFile = null
                )
            )
            return
        }

        playExecutor.execute {
            val targetUrl = try {
                val (report, _) = M3u8AdCleaner.fetchAndCleanWithReport(
                    url = rawUrl,
                    headers = headers,
                    rule = rule
                )
                when {
                    report != null && report.keptSegCount < report.rawSegCount -> {
                        LocalM3u8Proxy.register(report.cleanedContent)
                    }
                    report != null -> {
                        report.finalUrl
                    }
                    else -> rawUrl
                }
            } catch (e: Throwable) {
                e.printStackTrace()
                rawUrl
            }

            onSuccess(
                PlayUrlEntity(
                    url = targetUrl,
                    headers = headers,
                    danmakuFile = null
                )
            )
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

    private fun resolveEmbyUserId(
        requestConfigs: UrlRequest<*>.() -> Unit,
        onError: (Throwable) -> Unit,
        onResolved: (String) -> Unit
    ) {
        val saved = embyUserIdPref.getText()
        if (saved.isNotEmpty()) {
            onResolved(saved)
            return
        }
        val server = embyServerPref.getText()
        val headers = buildEmbyHeaders()
        OkHttpClientUtil.enqueue<String> {
            url("$server/Users")
            headers.forEach { (k, v) -> header(k, v) }
            apply(requestConfigs)
            onError { onError(it) }
            onSuccess { raw ->
                try {
                    val users = JSONArray(raw)
                    if (users.length() > 0) {
                        val uid = users.getJSONObject(0).optString("Id")
                        context.putString("emby_user_id", uid)
                        onResolved(uid)
                    } else {
                        onError(IllegalStateException("未获取到 Emby/Jellyfin 用户，请手动填写 User ID"))
                    }
                } catch (e: Exception) {
                    onError(e)
                }
            }
        }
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
