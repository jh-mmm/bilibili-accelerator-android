package io.github.jh_mmm.biliaccelerator.btr

import android.util.Log
import io.github.jh_mmm.biliaccelerator.core.AcceleratorConfig
import io.github.jh_mmm.biliaccelerator.core.BiliAcceleratorCore
import io.github.jh_mmm.biliaccelerator.core.PlayinfoRefreshCallback
import io.github.jh_mmm.biliaccelerator.core.PlayinfoRegistry
import java.net.URLDecoder
import java.util.Collections
import java.util.UUID
import java.util.WeakHashMap
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

interface PlayerConcurrencySink {
    fun onStall(nowMs: Long = System.currentTimeMillis())
    fun onBufferHunger(bufferedBytes: Long = 0L, nowMs: Long = System.currentTimeMillis())
    fun onSlow(nowMs: Long = System.currentTimeMillis())
}

/**
 * 会话级拦截封禁名单（对齐 BTR cdn-resolver.js createBanList）：
 * - 基于 goodNodes 与 goodAddresses 交叉归因的三元责任判定 (node / address / pair)，
 *   避免冷启动首次 403/410 在未知过错方时误杀无辜节点或全池清空；
 * - 叠加单 URL / 单主机短时指数退避 (blockedUntil)，兼顾快速隔离与可恢复重试。
 */
class SessionBanList {
    private val goodHosts = ConcurrentHashMap.newKeySet<String>()
    private val goodAddresses = ConcurrentHashMap.newKeySet<String>()
    private val emptyReplies = ConcurrentHashMap<String, Int>()
    @Volatile
    private var permanentBans: Set<String> = emptySet()
    private val judgeLock = Any()
    private val urlBlockedUntil = ConcurrentHashMap<String, Long>()
    private val urlFailures = ConcurrentHashMap<String, Int>()
    private val hostBlockedUntil = ConcurrentHashMap<String, Long>()
    private val hostFailures = ConcurrentHashMap<String, Int>()

    private fun addressOf(url: String): String {
        if (url.isBlank()) return ""
        val noFrag = url.substringBefore('#')
        val schemeIdx = noFrag.indexOf("://")
        if (schemeIdx >= 0) {
            val pathIdx = noFrag.indexOf('/', schemeIdx + 3)
            if (pathIdx >= 0) return noFrag.substring(pathIdx)
            val queryIdx = noFrag.indexOf('?', schemeIdx + 3)
            if (queryIdx >= 0) return noFrag.substring(queryIdx)
            return "/"
        }
        return noFrag
    }

    private fun judgeLocked() {
        val strikes = HashMap<String, Int>()
        for ((key, count) in emptyReplies) {
            val parts = key.split('\n')
            if (parts.size < 3) continue
            val node = parts[0]
            val address = parts[1]
            val refused = parts[2].isNotEmpty()
            val blamed = when {
                !refused -> "node:$node"
                goodHosts.contains(node) -> if (goodAddresses.contains(address)) "pair:$node $address" else "address:$address"
                goodAddresses.contains(address) -> "node:$node"
                else -> ""
            }
            if (blamed.isNotEmpty()) {
                strikes[blamed] = (strikes[blamed] ?: 0) + count
            }
        }
        val nextBans = HashSet<String>()
        for ((blamedKey, strikeCount) in strikes) {
            if (strikeCount >= 2) {
                nextBans.add(blamedKey)
            }
        }
        permanentBans = nextBans
    }

    fun recordSuccess(url: String, host: String) {
        val address = addressOf(url)
        if (url.isNotBlank()) {
            urlBlockedUntil.remove(url)
            urlFailures.remove(url)
        }
        if (host.isNotBlank()) {
            hostBlockedUntil.remove(host)
            hostFailures.remove(host)
        }
        synchronized(judgeLock) {
            var changed = false
            if (address.isNotBlank() && goodAddresses.add(address)) {
                changed = true
            }
            if (host.isNotBlank() && goodHosts.add(host)) {
                changed = true
            }
            if (changed) {
                judgeLocked()
            }
        }
    }

    /**
     * 记录 HTTP 状态码故障。
     * @return true 表示属于节点限流或服务端故障，可额外施加全局短时冷却；false 表示仅当前地址或单会话鉴权隔离。
     */
    fun recordHttpFailure(
        url: String,
        host: String,
        code: Int,
        now: Long = System.currentTimeMillis(),
        receivedBytes: Long = 0L
    ): Boolean {
        val address = addressOf(url)
        return when {
            code == 416 -> false
            code == 412 || code == 429 -> {
                // 412/429 属于限流/风控临时推回（pushback），仅施加节点短时冷却，
                // 绝不写入 emptyReplies 触发 permanentBans，避免冷启动并发触发健康节点永久封禁。
                if (host.isNotBlank()) {
                    val ttl = if (code == 429) 45_000L else 30_000L
                    hostBlockedUntil.merge(host, now + ttl) { old, next -> maxOf(old, next) }
                }
                true
            }
            code == 408 || code == 425 -> {
                if (host.isNotBlank()) {
                    val f = (hostFailures[host] ?: 0) + 1
                    hostFailures[host] = f
                    val backoffMs = minOf(30_000L, 3_000L * (1 shl minOf(f - 1, 3)))
                    hostBlockedUntil.merge(host, now + backoffMs) { old, next -> maxOf(old, next) }
                }
                true
            }
            code in 400..499 -> {
                if (url.isNotBlank()) {
                    val f = (urlFailures[url] ?: 0) + 1
                    urlFailures[url] = f
                    val backoffMs = minOf(60_000L, 3_000L * (1 shl minOf(f - 1, 4)))
                    urlBlockedUntil.merge(url, now + backoffMs) { old, next -> maxOf(old, next) }
                }
                if (receivedBytes <= 0L && host.isNotBlank() && address.isNotBlank()) {
                    val key = "$host\n$address\nrefused"
                    synchronized(judgeLock) {
                        emptyReplies[key] = (emptyReplies[key] ?: 0) + 1
                        judgeLocked()
                    }
                }
                false
            }
            else -> {
                if (host.isNotBlank()) {
                    val f = (hostFailures[host] ?: 0) + 1
                    hostFailures[host] = f
                    val backoffMs = minOf(30_000L, 3_000L * (1 shl minOf(f - 1, 3)))
                    hostBlockedUntil.merge(host, now + backoffMs) { old, next -> maxOf(old, next) }
                    if (receivedBytes <= 0L && address.isNotBlank()) {
                        val key = "$host\n$address\n"
                        synchronized(judgeLock) {
                            emptyReplies[key] = (emptyReplies[key] ?: 0) + 1
                            judgeLocked()
                        }
                    }
                }
                true
            }
        }
    }

    fun recordTransportFailure(
        host: String,
        durationMs: Long = 15_000L,
        now: Long = System.currentTimeMillis(),
        url: String = "",
        receivedBytes: Long = 0L
    ) {
        if (host.isNotBlank()) {
            val f = (hostFailures[host] ?: 0) + 1
            hostFailures[host] = f
            val backoffMs = maxOf(durationMs, minOf(60_000L, 3_000L * (1 shl minOf(f - 1, 4))))
            hostBlockedUntil.merge(host, now + backoffMs) { old, next -> maxOf(old, next) }
            if (receivedBytes <= 0L && url.isNotBlank()) {
                val key = "$host\n${addressOf(url)}\n"
                synchronized(judgeLock) {
                    emptyReplies[key] = (emptyReplies[key] ?: 0) + 1
                    judgeLocked()
                }
            }
        }
    }

    fun isPermanentlyBanned(url: String, host: String): Boolean {
        val address = addressOf(url)
        val bans = permanentBans
        return bans.contains("node:$host") ||
                bans.contains("address:$address") ||
                bans.contains("pair:$host $address")
    }

    fun isBanned(url: String, host: String, now: Long = System.currentTimeMillis()): Boolean {
        if (isPermanentlyBanned(url, host)) return true
        val urlUntil = urlBlockedUntil[url]
        if (urlUntil != null && urlUntil > now) return true
        val hostUntil = hostBlockedUntil[host]
        if (hostUntil != null && hostUntil > now) return true
        return false
    }

    fun isHostKnownGood(host: String): Boolean = goodHosts.contains(host)

    /**
     * 清除由错误请求头（如 UA/Referer 失配）或旧伪装主源引发的瞬时 4xx 拒绝记录，
     * 避免切换到兼容请求头或提权官方源后仍被旧 403 记录封禁健康节点。
     */
    fun clearTransient4xxRefusals() {
        urlBlockedUntil.clear()
        urlFailures.clear()
        synchronized(judgeLock) {
            emptyReplies.entries.removeIf { it.key.endsWith("\nrefused") }
            judgeLocked()
        }
    }
}

data class BtrMediaSession(
    val sessionId: String,
    @Volatile var primaryUrl: String,
    @Volatile var backupUrls: List<String>,
    @Volatile var userAgent: String?,
    @Volatile var referer: String? = "https://www.bilibili.com/",
    val isAudio: Boolean = false,
    val isEpisode: Boolean = false,
    val isLive: Boolean = false,
    @Volatile var liveHostPool: BtrLiveHostPool? = null,
    val lastAccessed: AtomicLong = AtomicLong(System.currentTimeMillis()),
    @Volatile var totalLength: Long = -1L,
    @Volatile var contentType: String? = null,
    val globalChunkIndex: AtomicLong = AtomicLong(0L),
    val banList: SessionBanList = SessionBanList(),
    @Volatile var liveMapUrl: String? = null,
    val liveLastNum: AtomicLong = AtomicLong(0L),
    val liveSpeculativeMisses: AtomicInteger = AtomicInteger(0),
    val config: AcceleratorConfig? = null,
    @Volatile var synthesizedMirrors: List<String> = emptyList(),
    @Volatile var urlDeadlineEpochSec: Long = 0L,
    @Volatile var concurrencyController: Any? = null,
    @Volatile var proactiveRefreshTask: ScheduledFuture<*>? = null,
    val refreshInFlight: AtomicBoolean = AtomicBoolean(false),
    val refreshSignal: Object = Object(),
    @Volatile var nextRefreshAllowedAtMs: Long = 0L,
    val refreshConsecutiveFailures: AtomicInteger = AtomicInteger(0),
    @Volatile var refreshProvider: PlayinfoRefreshCallback? = null,
    val warmEnd: AtomicLong = AtomicLong(0L),
    val unmeasuredTrialWaited: AtomicInteger = AtomicInteger(0),
    val urlLock: Any = Any(),
    val liveHostUrls: ConcurrentHashMap<String, String> = ConcurrentHashMap(),
    @Volatile var liveCustomPoolOnly: Boolean = false,
    val activeStreamSeq: AtomicLong = AtomicLong(0L),
    val signatureGeneration: AtomicLong = AtomicLong(0L),
    val lastAbortedSeekHint: AtomicBoolean = AtomicBoolean(false),
    val lastObservedStart: AtomicLong = AtomicLong(-1L),
    @Volatile var extraHeaders: Map<String, String> = emptyMap(),
    @Volatile var rawPrimaryUrl: String? = null,
    @Volatile var primaryIsRewrittenFromUntrusted: Boolean = false
) {
    fun currentCandidateUrls(): List<String> = synchronized(urlLock) {
        (listOf(primaryUrl) + backupUrls).distinct()
    }
}

object BtrSessionManager {

    private const val TAG = "BiliAccelerator-Session"
    private const val MAX_SESSIONS = 50
    private const val MAX_LIVE_SESSIONS = 3
    private const val SESSION_TTL_MS = 30 * 60 * 1000L // 30 分钟无访问自动清理
    internal const val PROACTIVE_REFRESH_LEAD_SEC = 120L
    internal const val REFRESH_BASE_COOLDOWN_MS = 45_000L
    internal const val REFRESH_MAX_COOLDOWN_MS = 300_000L

    private class IdentityWeakMap<V> {
        private val refQueue = java.lang.ref.ReferenceQueue<Any>()
        private val map = HashMap<IdentityWeakKey, V>()

        private class IdentityWeakKey(
            referent: Any,
            queue: java.lang.ref.ReferenceQueue<Any>?
        ) : java.lang.ref.WeakReference<Any>(referent, queue) {
            val hash: Int = System.identityHashCode(referent)
            override fun hashCode(): Int = hash
            override fun equals(other: Any?): Boolean {
                if (this === other) return true
                if (other !is IdentityWeakKey) return false
                val cur = get()
                return cur != null && cur === other.get()
            }
        }

        private fun expungeStale() {
            while (true) {
                val ref = refQueue.poll() ?: break
                map.remove(ref as IdentityWeakKey)
            }
        }

        @Synchronized
        operator fun get(key: Any): V? {
            expungeStale()
            return map[IdentityWeakKey(key, null)]
        }

        @Synchronized
        operator fun set(key: Any, value: V) {
            expungeStale()
            map[IdentityWeakKey(key, refQueue)] = value
        }

        @Synchronized
        fun remove(key: Any): V? {
            expungeStale()
            return map.remove(IdentityWeakKey(key, null))
        }
    }

    private val sessions = ConcurrentHashMap<String, BtrMediaSession>()
    private val builderSessionMap = IdentityWeakMap<String>()

    private val refreshScheduler = ScheduledThreadPoolExecutor(1) { r ->
        Thread(r, "BTR-SigRefresh").apply { isDaemon = true }
    }.apply {
        setKeepAliveTime(45L, TimeUnit.SECONDS)
        allowCoreThreadTimeOut(true)
        removeOnCancelPolicy = true
    }

    internal val playinfoDefaultRefreshProvider: (BtrMediaSession) -> Boolean = { session ->
        PlayinfoRegistry.requestRefresh(
            url = session.primaryUrl,
            currentDeadlineSec = session.urlDeadlineEpochSec
        )
    }

    @Volatile
    var defaultRefreshProvider: ((BtrMediaSession) -> Boolean)? = playinfoDefaultRefreshProvider

    internal fun resetDefaultRefreshProvider() {
        defaultRefreshProvider = playinfoDefaultRefreshProvider
    }

    @Volatile
    private var latestSessionId: String? = null

    fun defaultWebRefererFor(isEpisode: Boolean, isLive: Boolean): String {
        return when {
            isEpisode -> "https://www.bilibili.com/bangumi/play/"
            isLive -> "https://live.bilibili.com/"
            else -> "https://www.bilibili.com/"
        }
    }

    fun applyClientHeaders(
        sessionId: String,
        userAgent: String? = null,
        referer: String? = null,
        extraHeaders: Map<String, String> = emptyMap()
    ) {
        val session = sessions[sessionId] ?: return
        synchronized(session.urlLock) {
            val cleanUa = userAgent?.trim()?.takeIf { BtrLocalProxyServer.isUsableClientUserAgent(it) }
            if (!cleanUa.isNullOrBlank()) {
                session.userAgent = cleanUa
            }
            val cleanRef = referer?.trim()?.takeIf { BtrLocalProxyServer.isAllowedReferer(it) }
            if (!cleanRef.isNullOrBlank()) {
                session.referer = cleanRef
            }
            if (extraHeaders.isNotEmpty()) {
                val merged = BtrLocalProxyServer.extractForwardableExtraHeaders(extraHeaders, session.extraHeaders)
                if (merged.isNotEmpty()) {
                    session.extraHeaders = merged
                }
            }
        }
    }

    fun register(
        primaryUrl: String,
        backupUrls: List<String> = emptyList(),
        userAgent: String? = null,
        isAudio: Boolean = false,
        isEpisode: Boolean = false,
        isLive: Boolean = false,
        config: AcceleratorConfig? = null,
        referer: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
        rawPrimaryUrl: String? = null,
        primaryRewrittenFromUntrusted: Boolean = false
    ): String {
        cleanupStaleSessions()
        val id = UUID.randomUUID().toString().replace("-", "").take(12)
        val validBackups = backupUrls.filter { it.isNotBlank() && it != primaryUrl }.distinct()
        val isPrimaryRelay = BiliAcceleratorCore.isRelayUrl(primaryUrl)
        val sanitizedUserAgent = userAgent?.trim()?.takeIf { BtrLocalProxyServer.isUsableClientUserAgent(it) }
        val sanitizedExtraHeaders = BtrLocalProxyServer.extractForwardableExtraHeaders(extraHeaders)

        // Android App 签名流 (platform=android/android_i/ios 等) 原生不携带 Web Referer，避免强制塞入 www.bilibili.com 触发 CDN 403
        val resolvedReferer: String? = when {
            !referer.isNullOrBlank() && BtrLocalProxyServer.isAllowedReferer(referer) -> referer.trim()
            isLive -> "https://live.bilibili.com/"
            BiliAcceleratorCore.isAppPlatformUrl(primaryUrl) ||
                (!rawPrimaryUrl.isNullOrBlank() && BiliAcceleratorCore.isAppPlatformUrl(rawPrimaryUrl)) -> null
            isEpisode -> "https://www.bilibili.com/bangumi/play/"
            else -> "https://www.bilibili.com/"
        }
        val effectiveSanitizedExtraHeaders = if (resolvedReferer == null) {
            sanitizedExtraHeaders.filterKeys { !it.equals("Origin", ignoreCase = true) }
        } else {
            sanitizedExtraHeaders
        }

        val cleanPrimaryLiveUrl = if (isLive) BtrLiveCore.unwrapProxyUrl(primaryUrl).ifBlank { primaryUrl } else primaryUrl
        val isFlvLive = isLive && cleanPrimaryLiveUrl.substringBefore('?').substringBefore('#').endsWith(".flv", ignoreCase = true)
        val isConfirmedFmp4LiveSegment = isLive && BtrLiveCore.isLiveSegmentUrl(cleanPrimaryLiveUrl)
        val liveHostUrlsMap = ConcurrentHashMap<String, String>()
        var isLiveCustomOnly = false

        val pool: BtrLiveHostPool? = if (isLive) {
            val livePool = BtrLiveHostPool()
            val primaryHost = BiliAcceleratorCore.normalizeHost(BiliAcceleratorCore.parseUri(cleanPrimaryLiveUrl)?.host)
            if (primaryHost.isNotBlank() && !BtrLiveCore.isP2pUrl(cleanPrimaryLiveUrl)) {
                livePool.add(primaryHost, proven = true)
                liveHostUrlsMap[primaryHost] = cleanPrimaryLiveUrl
            }
            // 注入备用节点中包含的候选官方直播域名（保留各线路完整 URL 含独立签名/extra 参数）
            for (backup in validBackups) {
                val unwrappedBackup = BtrLiveCore.unwrapProxyUrl(backup).ifBlank { backup }
                val bHost = BiliAcceleratorCore.normalizeHost(BiliAcceleratorCore.parseUri(unwrappedBackup)?.host)
                if (bHost.isNotBlank() && !BtrLiveCore.isP2pUrl(unwrappedBackup)) {
                    livePool.add(bHost, proven = false)
                    liveHostUrlsMap.putIfAbsent(bHost, unwrappedBackup)
                }
            }
            // Issue 13: 仅允许直播兼容域名进入直播自定义池；绝不将 VOD customCdnPool (upos-sz-mirror*) 注入 livePool 或设置 liveCustomPoolOnly = true。
            // 非自定义模式下仅对已确认的 .m4s 分片注入 KNOWN_FMP4_HOSTS，.m3u8 需在 pipePlaylist 确认 #EXT-X-MAP 后再注入，避免污染 HLS-TS。
            val validCustomLiveHosts = BtrLiveCore.filterLiveCustomHosts(config?.customCdnPool)
            if (validCustomLiveHosts.isNotEmpty()) {
                isLiveCustomOnly = true
                for (cHost in validCustomLiveHosts) {
                    livePool.add(cHost, proven = false)
                }
            } else if (!isFlvLive && isConfirmedFmp4LiveSegment) {
                for (knownHost in BtrLiveCore.KNOWN_FMP4_HOSTS) {
                    if (knownHost != primaryHost) {
                        livePool.add(knownHost, proven = false)
                    }
                }
            }
            livePool
        } else {
            null
        }

        // 若宿主未传入完整多源池，合成兼容的跨区 UPOS 镜像池（对齐 realzza V5 与 BTR cdn-resolver.js）
        var resolvedPrimaryUrl = cleanPrimaryLiveUrl
        var effectiveRawPrimary = rawPrimaryUrl?.trim()?.takeIf { it.isNotEmpty() }
        var effectivePrimaryUntrusted = primaryRewrittenFromUntrusted
        var synthesizedList: List<String> = emptyList()
        val finalBackups = if (isLive) {
            validBackups
        } else {
            val isolated = if (isPrimaryRelay) {
                validBackups.filter { BiliAcceleratorCore.isRelayUrl(it) }
            } else {
                validBackups.filter { !BiliAcceleratorCore.isRelayUrl(it) }
            }
            val cleanIsolated = if (isPrimaryRelay) {
                isolated
            } else {
                isolated.filter {
                    !isFallbackOrP2pUrl(it) &&
                        !isAkamaiSignedUrl(it) &&
                        !BiliAcceleratorCore.isEdgeBoundSignatureUrl(it)
                }
            }
            val akamaiOrP2pFallbacks = if (isPrimaryRelay) {
                emptyList()
            } else {
                isolated.filter { isAkamaiSignedUrl(it) } +
                    isolated.filter {
                        (isFallbackOrP2pUrl(it) || BiliAcceleratorCore.isEdgeBoundSignatureUrl(it)) &&
                            !isAkamaiSignedUrl(it)
                    }
            }
            // 非中继会话不主动丢弃原列表中的中继/代理/PCDN备选，而是降级置于末尾作 403 兜底（绝不作为 Donor 合成普通 UPOS）
            val relayFallbacks = if (isPrimaryRelay) {
                emptyList()
            } else {
                validBackups.filter { BiliAcceleratorCore.isRelayUrl(it) }
            }
            val primaryHostLower = hostKeyOf(primaryUrl)
            val isPrimaryBstar = primaryHostLower.endsWith(".bstarstatic.com")
            val isPrimaryEdgeBound = BiliAcceleratorCore.isEdgeBoundSignatureUrl(primaryUrl)
            val customVodHosts = effectiveCustomVodHosts(config)
            val isCustomMode = customVodHosts.isNotEmpty()
            val p2pFallbackAddresses = akamaiOrP2pFallbacks
                .filter { isFallbackOrP2pUrl(it) || BiliAcceleratorCore.isEdgeBoundSignatureUrl(it) }
                .map { addressKeyOf(it) }
                .filter { it.isNotBlank() }
                .toSet()
            val primaryMatchesP2pFallback = cleanIsolated.isEmpty() &&
                p2pFallbackAddresses.isNotEmpty() &&
                addressKeyOf(primaryUrl).let { it.isNotBlank() && it in p2pFallbackAddresses }
            if (effectiveRawPrimary == null && primaryMatchesP2pFallback) {
                effectiveRawPrimary = akamaiOrP2pFallbacks.firstOrNull {
                    (isFallbackOrP2pUrl(it) || BiliAcceleratorCore.isEdgeBoundSignatureUrl(it)) &&
                        addressKeyOf(it) == addressKeyOf(primaryUrl)
                }
            }
            if (primaryMatchesP2pFallback) {
                effectivePrimaryUntrusted = true
            }

            val shouldSynthesize = !isPrimaryRelay && !isPrimaryBstar && (
                isCustomMode || config != null || isolated.none { !isAkamaiSignedUrl(it) }
            )
            if (shouldSynthesize) {
                val akamaiBackupAddresses = if (isAkamaiDonorEnabled(config)) {
                    isolated.filter { isAkamaiSignedUrl(it) }
                        .map { addressKeyOf(it) }
                        .filter { it.isNotBlank() }
                        .toSet()
                } else emptySet()
                val primaryIsRewrittenAkamai = cleanIsolated.isEmpty() &&
                    akamaiBackupAddresses.isNotEmpty() &&
                    addressKeyOf(primaryUrl).let { it.isNotBlank() && it in akamaiBackupAddresses }

                // 被提前换壳的 PCDN/边缘主源（effectivePrimaryUntrusted）与边缘强绑定主源严禁充当 cleanDonor 投毒合成池
                // 对齐上游 cdn-resolver.js：primaryUrl 优先于备选列表，防止误选过期更早或跨区的 backup 作为 donor
                val cleanDonorCandidates = if (primaryIsRewrittenAkamai || effectivePrimaryUntrusted || isPrimaryEdgeBound) {
                    cleanIsolated
                } else {
                    listOf(primaryUrl) + cleanIsolated
                }
                val cleanDonor = cleanDonorCandidates.firstOrNull { isEligibleCleanDonor(it) }
                // 若主源是换壳 PCDN/边缘源且备选中已存在真实干净官方 UPOS 源（携带独立合法签名），立即提权为真主源
                val promotedOriginFallback = if (cleanDonor != null &&
                    (effectivePrimaryUntrusted || isPrimaryEdgeBound) &&
                    addressKeyOf(cleanDonor) != addressKeyOf(primaryUrl)
                ) {
                    val origFallback = if (effectivePrimaryUntrusted) effectiveRawPrimary else primaryUrl
                    resolvedPrimaryUrl = cleanDonor
                    effectivePrimaryUntrusted = false
                    origFallback
                } else {
                    null
                }
                val extraOriginFallbacks = listOfNotNull(promotedOriginFallback)
                val activePrimaryHostLower = hostKeyOf(resolvedPrimaryUrl)
                // 对齐上游 cdn-resolver.js：仅当不存在任何非 Akamai donor 且 rewriteAkamai+BTR 开启时，
                // 收集全部 Akamai donor 并按 node-first 顺序展开，保留不同签名变体交由 banList 淘汰 403 签名。
                val akamaiDonors = if (cleanDonor == null && isAkamaiDonorEnabled(config)) {
                    findAkamaiDonors(isolated, resolvedPrimaryUrl)
                } else emptyList()
                val isAllAkamaiMultiDonor = cleanDonor == null && akamaiDonors.size > 1

                synthesizedList = when {
                    cleanDonor != null -> synthesizeCompatibleBackupsForDonors(
                        donors = listOf(cleanDonor),
                        config = config,
                        isEpisode = isEpisode,
                        allowAkamaiDonor = false,
                        excludeUrl = if (isCustomMode) "" else resolvedPrimaryUrl,
                        excludeDonorHost = !isCustomMode
                    )
                    akamaiDonors.isNotEmpty() -> synthesizeCompatibleBackupsForDonors(
                        donors = akamaiDonors,
                        config = config,
                        isEpisode = isEpisode,
                        allowAkamaiDonor = true,
                        excludeUrl = if (isCustomMode) "" else resolvedPrimaryUrl,
                        excludeDonorHost = false
                    )
                    else -> emptyList()
                }

                if (isCustomMode) {
                    // 对齐上游 cdn-resolver.js custom 模式：仅使用用户自定义 CDN 池内的节点，
                    // 仅当合成结果为零且原始列表中也没有自定义节点时才回退至原始地址。
                    val customHostSet = customVodHosts.toSet()
                    val allowedOriginals = (listOf(resolvedPrimaryUrl) + validBackups)
                        .filter {
                            it.isNotBlank() &&
                                !BiliAcceleratorCore.isRelayUrl(it) &&
                                !BiliAcceleratorCore.isEdgeBoundSignatureUrl(it) &&
                                isHostInCustomSet(it, customHostSet)
                        }
                    val customCandidates = if (isAllAkamaiMultiDonor) {
                        deduplicateUrlsPreservingVariants(allowedOriginals + synthesizedList)
                    } else {
                        deduplicateUrlsByHost(allowedOriginals + synthesizedList)
                    }
                    if (customCandidates.isNotEmpty()) {
                        resolvedPrimaryUrl = customCandidates.first()
                        customCandidates.drop(1)
                    } else {
                        deduplicateUrlsByHost(
                            cleanIsolated + akamaiOrP2pFallbacks + relayFallbacks,
                            excludeHost = activePrimaryHostLower
                        )
                    }
                } else if (isAllAkamaiMultiDonor) {
                    deduplicateUrlsPreservingVariants(
                        cleanIsolated + synthesizedList + akamaiOrP2pFallbacks + extraOriginFallbacks + relayFallbacks,
                        excludeUrl = resolvedPrimaryUrl
                    )
                } else {
                    deduplicateUrlsByHost(
                        cleanIsolated + synthesizedList + akamaiOrP2pFallbacks + extraOriginFallbacks + relayFallbacks,
                        excludeHost = activePrimaryHostLower
                    )
                }
            } else {
                deduplicateUrlsByHost(
                    cleanIsolated + akamaiOrP2pFallbacks + relayFallbacks,
                    excludeHost = primaryHostLower
                )
            }
        }

        val resolvedIsAudio = isAudio || (!isLive && BiliAcceleratorCore.isAudioTrack(resolvedPrimaryUrl))
        val deadlineSec = extractDeadlineSeconds(resolvedPrimaryUrl)
        val refreshCb = if (!isLive) {
            PlayinfoRegistry.findRefreshCallback(resolvedPrimaryUrl)
                ?: if (resolvedPrimaryUrl != cleanPrimaryLiveUrl) PlayinfoRegistry.findRefreshCallback(cleanPrimaryLiveUrl) else null
        } else null
        val session = BtrMediaSession(
            sessionId = id,
            primaryUrl = resolvedPrimaryUrl,
            backupUrls = finalBackups,
            userAgent = sanitizedUserAgent,
            referer = resolvedReferer,
            isAudio = resolvedIsAudio,
            isEpisode = isEpisode,
            isLive = isLive,
            liveHostPool = pool,
            config = config,
            synthesizedMirrors = synthesizedList,
            urlDeadlineEpochSec = deadlineSec,
            refreshProvider = refreshCb,
            liveHostUrls = liveHostUrlsMap,
            liveCustomPoolOnly = isLiveCustomOnly,
            extraHeaders = effectiveSanitizedExtraHeaders,
            rawPrimaryUrl = effectiveRawPrimary,
            primaryIsRewrittenFromUntrusted = effectivePrimaryUntrusted
        )
        sessions[id] = session
        latestSessionId = id
        if (isLive) {
            evictExcessLiveSessions(keepSessionId = id)
        }
        if (!isLive && deadlineSec > 0L) {
            scheduleProactiveRefresh(session, minDelayMs = 250L)
        }
        return id
    }

    fun remove(sessionId: String) {
        val removed = sessions.remove(sessionId)
        if (removed != null) {
            onSessionEvicted(sessionId, removed)
        }
    }

    fun attachRefreshProvider(sessionId: String, provider: PlayinfoRefreshCallback) {
        val session = sessions[sessionId] ?: return
        val hadExplicitProvider = session.refreshProvider != null
        session.refreshProvider = provider
        if (!hadExplicitProvider) {
            session.nextRefreshAllowedAtMs = 0L
            session.refreshConsecutiveFailures.set(0)
        }
        if (!session.isLive && session.urlDeadlineEpochSec > 0L) {
            scheduleProactiveRefresh(session)
        }
    }

    fun scheduleProactiveRefresh(
        session: BtrMediaSession,
        nowMs: Long = System.currentTimeMillis(),
        minDelayMs: Long = 0L
    ) {
        session.proactiveRefreshTask?.cancel(false)
        session.proactiveRefreshTask = null
        val deadlineSec = session.urlDeadlineEpochSec
        if (session.isLive || deadlineSec <= 0L) return
        if (sessions[session.sessionId] !== session) return

        val triggerAtMs = (deadlineSec - PROACTIVE_REFRESH_LEAD_SEC) * 1000L
        val delayMs = maxOf(minDelayMs, triggerAtMs - nowMs, session.nextRefreshAllowedAtMs - nowMs)
        try {
            session.proactiveRefreshTask = refreshScheduler.schedule(
                {
                    if (sessions[session.sessionId] === session) {
                        runCatching { maybeTriggerProactiveRefresh(session) }
                    }
                },
                delayMs,
                TimeUnit.MILLISECONDS
            )
        } catch (_: Throwable) {
        }
    }

    fun maybeTriggerProactiveRefresh(
        session: BtrMediaSession,
        forceOnAuthFailure: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (session.isLive) return false
        val entryWallMs = System.currentTimeMillis()
        fun currentNowMs(): Long = nowMs + (System.currentTimeMillis() - entryWallMs).coerceAtLeast(0L)

        val currentDeadlineSec = session.urlDeadlineEpochSec
        val startGen = session.signatureGeneration.get()
        val urlsBefore = session.currentCandidateUrls()

        val cachedFresher = PlayinfoRegistry.findFresherTrack(session.primaryUrl, currentDeadlineSec)
        if (cachedFresher != null && cachedFresher.deadlineEpochSec > currentDeadlineSec) {
            refreshSignatureIfSamePath(cachedFresher.primaryUrl, cachedFresher.backupUrls)
            if (session.urlDeadlineEpochSec > currentDeadlineSec ||
                session.signatureGeneration.get() > startGen ||
                session.currentCandidateUrls() != urlsBefore
            ) {
                return true
            }
        }

        val nowSec = nowMs / 1000L
        val withinLeadWindow = currentDeadlineSec > 0L && nowSec >= (currentDeadlineSec - PROACTIVE_REFRESH_LEAD_SEC)
        if (!forceOnAuthFailure && !withinLeadWindow) return false
        if (nowMs < session.nextRefreshAllowedAtMs) return false

        val provider = session.refreshProvider ?: PlayinfoRegistry.findRefreshCallback(session.primaryUrl)
        val fallbackProvider = defaultRefreshProvider
        if (provider == null && fallbackProvider == null) return false

        if (!session.refreshInFlight.compareAndSet(false, true)) {
            if (!forceOnAuthFailure) return false
            // 等待在途刷新完成，避免后台刷新尚未写回新签名或旧默认刷新刚结束就立即向播放器返回 403
            val waitDeadline = System.currentTimeMillis() + 5_000L
            synchronized(session.refreshSignal) {
                while (session.refreshInFlight.get()) {
                    val rem = waitDeadline - System.currentTimeMillis()
                    if (rem <= 0L) break
                    runCatching { session.refreshSignal.wait(rem) }
                }
            }
            if (session.urlDeadlineEpochSec > currentDeadlineSec ||
                session.signatureGeneration.get() > startGen ||
                session.currentCandidateUrls() != urlsBefore
            ) return true
            if (currentNowMs() < session.nextRefreshAllowedAtMs) return false
            if (!session.refreshInFlight.compareAndSet(false, true)) return false
        }
        return try {
            // 拿到锁后重新读取最新 provider（等待期间宿主可能已通过 attachRefreshProvider 挂载了显式回调）
            val activeProvider = session.refreshProvider ?: PlayinfoRegistry.findRefreshCallback(session.primaryUrl)
            val activeFallback = defaultRefreshProvider
            val usedExplicitProvider = activeProvider != null
            try {
                when {
                    activeProvider != null -> activeProvider.refresh()
                    activeFallback != null -> activeFallback.invoke(session)
                    else -> false
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Proactive signature refresh failed: ${t.message}")
                false
            }
            val updatedTrack = PlayinfoRegistry.findFresherTrack(session.primaryUrl, currentDeadlineSec)
            if (updatedTrack != null && updatedTrack.deadlineEpochSec > currentDeadlineSec) {
                refreshSignatureIfSamePath(updatedTrack.primaryUrl, updatedTrack.backupUrls)
            }
            val advanced = session.urlDeadlineEpochSec > currentDeadlineSec ||
                session.signatureGeneration.get() > startGen ||
                session.currentCandidateUrls() != urlsBefore
            val afterNowMs = currentNowMs()
            if (advanced) {
                session.refreshConsecutiveFailures.set(0)
                session.nextRefreshAllowedAtMs = 0L
                true
            } else {
                // 若在默认 fallbackProvider 执行期间刚刚挂载了显式 refreshProvider，不得用旧失败写入 45s 冷却阻塞新 provider
                val newlyAttachedExplicit = !usedExplicitProvider && session.refreshProvider != null
                if (!newlyAttachedExplicit) {
                    val failures = session.refreshConsecutiveFailures.incrementAndGet()
                    val cooldownMs = minOf(REFRESH_MAX_COOLDOWN_MS, REFRESH_BASE_COOLDOWN_MS * (1L shl minOf(failures - 1, 4)))
                    session.nextRefreshAllowedAtMs = afterNowMs + cooldownMs
                    scheduleProactiveRefresh(session, afterNowMs)
                }
                false
            }
        } finally {
            session.refreshInFlight.set(false)
            synchronized(session.refreshSignal) {
                session.refreshSignal.notifyAll()
            }
        }
    }

    fun notifyPlayerStall(sessionId: String? = null, nowMs: Long = System.currentTimeMillis()) {
        if (!sessionId.isNullOrBlank()) {
            (sessions[sessionId]?.concurrencyController as? PlayerConcurrencySink)?.onStall(nowMs)
            return
        }
        val cutoff = nowMs - 60_000L
        for (s in sessions.values) {
            if (!s.isLive && (s.lastAccessed.get() >= cutoff || BtrChunkEngine.hasActiveStreams(s.sessionId))) {
                (s.concurrencyController as? PlayerConcurrencySink)?.onStall(nowMs)
            }
        }
    }

    fun notifyPlayerBufferHunger(
        sessionId: String? = null,
        bufferedBytes: Long = 0L,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (!sessionId.isNullOrBlank()) {
            (sessions[sessionId]?.concurrencyController as? PlayerConcurrencySink)?.onBufferHunger(bufferedBytes, nowMs)
            return
        }
        val cutoff = nowMs - 60_000L
        for (s in sessions.values) {
            if (!s.isLive && (s.lastAccessed.get() >= cutoff || BtrChunkEngine.hasActiveStreams(s.sessionId))) {
                (s.concurrencyController as? PlayerConcurrencySink)?.onBufferHunger(bufferedBytes, nowMs)
            }
        }
    }

    private fun hostKeyOf(url: String): String {
        val parsed = BiliAcceleratorCore.parseUri(url) ?: return ""
        val host = BiliAcceleratorCore.normalizeHost(parsed.host)
        if (host.isBlank()) return ""
        val port = parsed.port
        return if (port > 0 && port != 80 && port != 443) {
            if (host.contains(':')) "[$host]:$port" else "$host:$port"
        } else {
            host
        }
    }

    private fun addressKeyOf(url: String): String {
        if (url.isBlank()) return ""
        val noFrag = url.substringBefore('#')
        val schemeIdx = noFrag.indexOf("://")
        if (schemeIdx >= 0) {
            val pathIdx = noFrag.indexOf('/', schemeIdx + 3)
            if (pathIdx >= 0) return noFrag.substring(pathIdx)
        }
        return noFrag
    }

    private fun urlVariantKeyOf(url: String): String {
        val hostKey = hostKeyOf(url)
        val addr = addressKeyOf(url)
        return if (hostKey.isNotBlank() && addr.isNotBlank()) "$hostKey\n$addr" else url
    }

    private fun deduplicateUrlsByHost(urls: List<String>, excludeHost: String = ""): List<String> {
        if (urls.isEmpty()) return emptyList()
        val seenHosts = HashSet<String>()
        if (excludeHost.isNotBlank()) seenHosts.add(excludeHost.lowercase())
        val out = ArrayList<String>(urls.size)
        for (url in urls) {
            if (url.isBlank()) continue
            val host = hostKeyOf(url)
            val dedupKey = host.ifBlank { url }
            if (seenHosts.add(dedupKey)) {
                out.add(url)
            }
        }
        return out
    }

    private fun deduplicateUrlsPreservingVariants(urls: List<String>, excludeUrl: String = ""): List<String> {
        if (urls.isEmpty()) return emptyList()
        val seen = HashSet<String>()
        if (excludeUrl.isNotBlank()) {
            val exKey = urlVariantKeyOf(excludeUrl)
            if (exKey.isNotBlank()) seen.add(exKey)
            seen.add(excludeUrl)
        }
        val out = ArrayList<String>(urls.size)
        for (url in urls) {
            if (url.isBlank()) continue
            val key = urlVariantKeyOf(url).ifBlank { url }
            if (seen.add(key)) {
                out.add(url)
            }
        }
        return out
    }

    internal fun isLoopbackHost(rawHost: String?): Boolean {
        if (rawHost.isNullOrBlank()) return false
        if (BiliAcceleratorCore.isLoopbackHost(rawHost)) return true
        val normalized = BiliAcceleratorCore.normalizeHost(rawHost)
            .substringBefore('%')
            .trimEnd('.')
        if (normalized.isEmpty()) return false
        if (normalized == "localhost" || normalized.endsWith(".localhost")) return true
        parseIpv4Octets(normalized)?.let { octets ->
            return octets[0] == 127
        }
        val groups = parseIpv6Groups(normalized) ?: return false
        val isIpv6Loopback = (0..6).all { groups[it] == 0 } && groups[7] == 1
        val isIpv4MappedLoopback = (0..4).all { groups[it] == 0 } &&
            groups[5] == 0xFFFF &&
            (groups[6] ushr 8) == 127
        val isIpv4CompatLoopback = (0..5).all { groups[it] == 0 } &&
            (groups[6] ushr 8) == 127
        return isIpv6Loopback || isIpv4MappedLoopback || isIpv4CompatLoopback
    }

    private fun parseIpv4Octets(ip: String): IntArray? {
        val parts = ip.split('.')
        if (parts.size != 4) return null
        val out = IntArray(4)
        for (i in 0 until 4) {
            val p = parts[i]
            if (p.isEmpty() || p.length > 3 || !p.all { it.isDigit() }) return null
            val v = p.toIntOrNull() ?: return null
            if (v !in 0..255) return null
            out[i] = v
        }
        return out
    }

    private fun parseIpv6Groups(raw: String): IntArray? {
        if (!raw.contains(':')) return null
        val s = raw.lowercase()
        val expanded = if (s.contains('.')) {
            val lastColon = s.lastIndexOf(':')
            if (lastColon < 0) return null
            val octets = parseIpv4Octets(s.substring(lastColon + 1)) ?: return null
            val hi = (octets[0] shl 8) or octets[1]
            val lo = (octets[2] shl 8) or octets[3]
            "${s.substring(0, lastColon + 1)}${hi.toString(16)}:${lo.toString(16)}"
        } else {
            s
        }
        val doubleColonSplit = expanded.split("::")
        if (doubleColonSplit.size > 2) return null
        val leftParts = if (doubleColonSplit[0].isEmpty()) emptyList() else doubleColonSplit[0].split(':')
        val rightParts = if (doubleColonSplit.size == 2 && doubleColonSplit[1].isNotEmpty()) {
            doubleColonSplit[1].split(':')
        } else {
            emptyList()
        }
        val totalExplicit = leftParts.size + rightParts.size
        if (doubleColonSplit.size == 1 && totalExplicit != 8) return null
        if (doubleColonSplit.size == 2 && totalExplicit >= 8) return null

        val out = IntArray(8)
        var idx = 0
        for (part in leftParts) {
            if (part.isEmpty() || part.length > 4) return null
            val v = part.toIntOrNull(16) ?: return null
            out[idx++] = v
        }
        idx += 8 - totalExplicit
        for (part in rightParts) {
            if (part.isEmpty() || part.length > 4) return null
            val v = part.toIntOrNull(16) ?: return null
            out[idx++] = v
        }
        return out
    }

    private fun effectiveCustomVodHosts(config: AcceleratorConfig?): List<String> {
        if (config == null || config.customCdnPool.isEmpty()) return emptyList()
        return config.customCdnPool
            .map { BiliAcceleratorCore.normalizeHost(it) }
            .filter { it.isNotBlank() && BiliAcceleratorCore.isValidCustomVodCdnHost(it, config.proxyHost) }
            .distinct()
            .take(32)
    }

    private fun isHostInCustomSet(url: String, customHostSet: Set<String>): Boolean {
        val parsed = BiliAcceleratorCore.parseUri(url) ?: return false
        if (parsed.port != -1 && parsed.port != 80 && parsed.port != 443) return false
        return BiliAcceleratorCore.normalizeHost(parsed.host) in customHostSet
    }

    internal fun isAkamaiSignedUrl(url: String): Boolean {
        if (url.isBlank()) return false
        if (url.contains("hdnts=", ignoreCase = true)) return true
        val parsed = BiliAcceleratorCore.parseUri(url) ?: return false
        val host = BiliAcceleratorCore.normalizeHost(parsed.host)
        if (BiliAcceleratorCore.isAkamaiHost(host)) return true
        return parsed.queryParam("os")?.equals("akam", ignoreCase = true) == true
    }

    private fun isEligibleCleanDonor(url: String): Boolean {
        if (url.isBlank() || isAkamaiSignedUrl(url)) return false
        val parsed = BiliAcceleratorCore.parseUri(url) ?: return false
        val host = BiliAcceleratorCore.normalizeHost(parsed.host)
        if (host.isBlank() || isLoopbackHost(host)) return false
        return BiliAcceleratorCore.isCleanUposDonor(url, requireUpgcxcode = true)
    }

    private fun extractDeadlineSeconds(url: String): Long {
        val direct = BiliAcceleratorCore.extractUrlDeadlineSeconds(url)
        if (direct > 0L) return direct
        val unwrapped = unwrapCandidateUrl(url)
        return if (unwrapped != url) BiliAcceleratorCore.extractUrlDeadlineSeconds(unwrapped) else 0L
    }

    fun refreshSignatureIfSamePath(primaryUrl: String, backupUrls: List<String>) {
        val rawAll = (listOf(primaryUrl) + backupUrls).filter { it.isNotBlank() }.distinct()
        if (rawAll.isEmpty()) return
        val newPath = rawAll.firstNotNullOfOrNull {
            extractNormalizedPathAndKey(it).first.takeIf { p -> p.isNotBlank() }
        }.orEmpty()
        if (newPath.isBlank()) return
        val normalizedAll = rawAll.map { BiliAcceleratorCore.unwrapSmtcdnsUrl(it).ifBlank { it } }.distinct()
        val nonRelayDeadlines = normalizedAll
            .filter { !BiliAcceleratorCore.isRelayUrl(it) }
            .map { extractDeadlineSeconds(it) }
            .filter { it > 0L }
        val allDeadlines = rawAll.map { extractDeadlineSeconds(it) }.filter { it > 0L }
        val newDeadline = nonRelayDeadlines.minOrNull() ?: allDeadlines.minOrNull() ?: 0L

        for (session in sessions.values) {
            if (session.isLive) continue
            synchronized(session.urlLock) {
                val existingPath = extractNormalizedPathAndKey(session.primaryUrl).first
                if (existingPath != newPath) continue
                val existingDeadline = session.urlDeadlineEpochSec
                // 拒绝严格更旧的签名（对齐上游 native-mse-player.js），允许更晚或同秒重签且地址变化的刷新
                if (newDeadline > 0L && existingDeadline > 0L && newDeadline < existingDeadline) continue
                val hasNewerDeadline = newDeadline > existingDeadline
                val hasDifferentFreshUrl = (newDeadline == existingDeadline) &&
                    normalizedAll.any { it != session.primaryUrl && it !in session.backupUrls }
                if (!hasNewerDeadline && !hasDifferentFreshUrl) continue

                val isExistingCleanUpgcxcode = BiliAcceleratorCore.isCleanUposDonor(
                    session.primaryUrl,
                    requireUpgcxcode = true
                )
                val isExistingRelay = BiliAcceleratorCore.isRelayUrl(session.primaryUrl)
                val cleanDonorFromRefresh = normalizedAll.firstOrNull {
                    !isAkamaiSignedUrl(it) && BiliAcceleratorCore.isCleanUposDonor(it)
                }
                val rewrittenPrimary = session.config?.let { cfg ->
                    val candidate = normalizedAll.firstOrNull { !BiliAcceleratorCore.isRelayUrl(it) } ?: primaryUrl
                    val res = BiliAcceleratorCore.rewriteUrl(candidate, cfg)
                    res.finalUrl.takeIf { res.changed && !isAkamaiSignedUrl(it) && BiliAcceleratorCore.isCleanUposDonor(it) }
                }
                val preservedCleanUposPrimary = if (isExistingCleanUpgcxcode && cleanDonorFromRefresh == null && rewrittenPrimary == null) {
                    val existingHost = BiliAcceleratorCore.normalizeHost(
                        BiliAcceleratorCore.parseUri(session.primaryUrl)?.host
                    )
                    val freshUpgcxcode = normalizedAll.firstOrNull {
                        !BiliAcceleratorCore.isRelayUrl(it) &&
                            !isFallbackOrP2pUrl(it) &&
                            !isAkamaiSignedUrl(it) &&
                            !BiliAcceleratorCore.isEdgeBoundSignatureUrl(it) &&
                            BiliAcceleratorCore.parseUri(it)?.path?.contains("/upgcxcode/") == true
                    }
                    freshUpgcxcode?.let { fresh ->
                        BiliAcceleratorCore.parseUri(fresh)?.replaceAuthority(existingHost)
                    }?.takeIf { BiliAcceleratorCore.isCleanUposDonor(it, requireUpgcxcode = true) }
                } else {
                    null
                }

                val resolvedPrimary = cleanDonorFromRefresh
                    ?: rewrittenPrimary
                    ?: preservedCleanUposPrimary
                    ?: if (isExistingRelay) {
                        primaryUrl
                    } else {
                        normalizedAll.firstOrNull { !BiliAcceleratorCore.isRelayUrl(it) } ?: primaryUrl
                    }

                val primaryDeadline = extractDeadlineSeconds(resolvedPrimary)
                val effectiveDeadline = when {
                    primaryDeadline > 0L -> primaryDeadline
                    newDeadline > 0L -> newDeadline
                    else -> existingDeadline
                }
                session.urlDeadlineEpochSec = effectiveDeadline
                session.signatureGeneration.incrementAndGet()
                session.refreshConsecutiveFailures.set(0)
                session.nextRefreshAllowedAtMs = 0L
                if (cleanDonorFromRefresh != null) {
                    session.primaryIsRewrittenFromUntrusted = false
                }
                // 每次成功换入新签名后均清理旧签名引发的 4xx 封禁，避免历史过期 403 持续误杀健康节点
                session.banList.clearTransient4xxRefusals()

                val isPrimaryRelay = BiliAcceleratorCore.isRelayUrl(resolvedPrimary)
                val customVodHosts = effectiveCustomVodHosts(session.config)
                val isCustomMode = customVodHosts.isNotEmpty()
                val cleanDonor = (listOf(resolvedPrimary) + normalizedAll)
                    .firstOrNull { isEligibleCleanDonor(it) && BiliAcceleratorCore.isCleanUposDonor(it) }
                val akamaiDonors = if (cleanDonor == null && isAkamaiDonorEnabled(session.config)) {
                    findAkamaiDonors(normalizedAll, resolvedPrimary)
                } else emptyList()
                val isAllAkamaiMultiDonor = cleanDonor == null && akamaiDonors.size > 1

                if (!isPrimaryRelay && (isCustomMode || session.config != null || session.synthesizedMirrors.isNotEmpty())) {
                    session.synthesizedMirrors = when {
                        cleanDonor != null -> synthesizeCompatibleBackupsForDonors(
                            donors = listOf(cleanDonor),
                            config = session.config,
                            isEpisode = session.isEpisode,
                            allowAkamaiDonor = false,
                            excludeUrl = if (isCustomMode) "" else resolvedPrimary,
                            excludeDonorHost = !isCustomMode
                        )
                        akamaiDonors.isNotEmpty() -> synthesizeCompatibleBackupsForDonors(
                            donors = akamaiDonors,
                            config = session.config,
                            isEpisode = session.isEpisode,
                            allowAkamaiDonor = true,
                            excludeUrl = if (isCustomMode) "" else resolvedPrimary,
                            excludeDonorHost = false
                        )
                        else -> emptyList()
                    }
                } else if (isPrimaryRelay) {
                    session.synthesizedMirrors = emptyList()
                }

                if (!isPrimaryRelay && isCustomMode) {
                    val customHostSet = customVodHosts.toSet()
                    val allowedOriginals = (listOf(resolvedPrimary) + normalizedAll)
                        .filter {
                            it.isNotBlank() &&
                                !BiliAcceleratorCore.isRelayUrl(it) &&
                                !BiliAcceleratorCore.isEdgeBoundSignatureUrl(it) &&
                                isHostInCustomSet(it, customHostSet)
                        }
                    val customCandidates = if (isAllAkamaiMultiDonor) {
                        deduplicateUrlsPreservingVariants(allowedOriginals + session.synthesizedMirrors)
                    } else {
                        deduplicateUrlsByHost(allowedOriginals + session.synthesizedMirrors)
                    }
                    if (customCandidates.isNotEmpty()) {
                        session.primaryUrl = customCandidates.first()
                        session.backupUrls = customCandidates.drop(1)
                        scheduleProactiveRefresh(session)
                        return@synchronized
                    }
                }

                session.primaryUrl = resolvedPrimary
                val validBackups = normalizedAll.filter { it.isNotBlank() && it != resolvedPrimary }.distinct()
                val isolatedBackups = if (isPrimaryRelay) {
                    rawAll.filter { it.isNotBlank() && it != resolvedPrimary && BiliAcceleratorCore.isRelayUrl(it) }.distinct()
                } else {
                    validBackups.filter { !BiliAcceleratorCore.isRelayUrl(it) }
                }
                val cleanIsolated = if (isPrimaryRelay) {
                    isolatedBackups
                } else {
                    isolatedBackups.filter {
                        !isFallbackOrP2pUrl(it) && !isAkamaiSignedUrl(it) && !BiliAcceleratorCore.isEdgeBoundSignatureUrl(it)
                    }
                }
                val akamaiOrP2pFallbacks = if (isPrimaryRelay) {
                    emptyList()
                } else {
                    isolatedBackups.filter { isAkamaiSignedUrl(it) } +
                        isolatedBackups.filter {
                            (isFallbackOrP2pUrl(it) || BiliAcceleratorCore.isEdgeBoundSignatureUrl(it)) && !isAkamaiSignedUrl(it)
                        }
                }
                val relayFallbacks = if (isPrimaryRelay) {
                    emptyList()
                } else {
                    rawAll.filter { it.isNotBlank() && it != resolvedPrimary && BiliAcceleratorCore.isRelayUrl(it) }.distinct()
                }
                val primaryHostLower = hostKeyOf(resolvedPrimary)
                session.backupUrls = if (!isPrimaryRelay && isAllAkamaiMultiDonor) {
                    deduplicateUrlsPreservingVariants(
                        session.synthesizedMirrors + akamaiOrP2pFallbacks + relayFallbacks,
                        excludeUrl = resolvedPrimary
                    )
                } else if (!isPrimaryRelay && (session.config != null || session.synthesizedMirrors.isNotEmpty())) {
                    deduplicateUrlsByHost(
                        cleanIsolated + session.synthesizedMirrors + akamaiOrP2pFallbacks + relayFallbacks,
                        excludeHost = primaryHostLower
                    )
                } else if (isolatedBackups.isNotEmpty() || relayFallbacks.isNotEmpty()) {
                    deduplicateUrlsByHost(
                        cleanIsolated + akamaiOrP2pFallbacks + relayFallbacks,
                        excludeHost = primaryHostLower
                    )
                } else {
                    session.backupUrls.filter { url ->
                        val d = extractDeadlineSeconds(url)
                        d <= 0L || effectiveDeadline <= 0L || d >= effectiveDeadline
                    }
                }
                scheduleProactiveRefresh(session)
            }
        }
    }

    private fun onSessionEvicted(sessionId: String, session: BtrMediaSession) {
        session.proactiveRefreshTask?.cancel(false)
        session.proactiveRefreshTask = null
        runCatching { BtrChunkEngine.cancelSessionCalls(sessionId) }
        if (session.isLive) {
            runCatching { BtrLiveEngine.onSessionEvicted(session) }
        }
    }

    fun bindBuilderSession(builder: Any, sessionId: String) {
        builderSessionMap[builder] = sessionId
    }

    fun unbindBuilderSession(builder: Any) {
        builderSessionMap.remove(builder)
    }

    fun getSessionForBuilder(builder: Any): String? {
        return builderSessionMap[builder]
    }

    fun get(sessionId: String): BtrMediaSession? {
        val s = sessions[sessionId]
        s?.lastAccessed?.set(System.currentTimeMillis())
        return s
    }

    private fun isFallbackOrP2pUrl(url: String): Boolean {
        if (url.isBlank() || BiliAcceleratorCore.isRelayUrl(url) || isAkamaiSignedUrl(url)) {
            return false
        }
        val parsed = BiliAcceleratorCore.parseUri(url) ?: return false
        val host = BiliAcceleratorCore.normalizeHost(parsed.host)
        val port = parsed.port
        return BiliAcceleratorCore.isKnownP2pHost(host) ||
            BiliAcceleratorCore.isSchedulerHost(host) ||
            BiliAcceleratorCore.isIpAddress(host) ||
            (port != -1 && port != 80 && port != 443)
    }

    fun updateBackups(sessionId: String, backups: List<String>) {
        val current = sessions[sessionId] ?: return
        synchronized(current.urlLock) {
            val validBackups = backups.filter { it.isNotBlank() && it != current.primaryUrl }.distinct()
            if (current.isLive) {
                // 直播会话：绝不套用 VOD 的 isPrimaryRelay / Akamai / edge-bound 过滤，确保 MCDN/PCDN 主源也能接纳官方直播备选
                if (validBackups.isNotEmpty()) {
                    current.backupUrls = (current.backupUrls + validBackups)
                        .filter { it.isNotBlank() && it != current.primaryUrl }
                        .distinct()
                    current.liveHostPool?.let { pool ->
                        for (b in validBackups) {
                            val unwrappedBackup = BtrLiveCore.unwrapProxyUrl(b).ifBlank { b }
                            val host = BiliAcceleratorCore.normalizeHost(BiliAcceleratorCore.parseUri(unwrappedBackup)?.host)
                            if (host.isNotBlank() && !BtrLiveCore.isP2pUrl(unwrappedBackup)) {
                                pool.add(host, proven = false)
                                current.liveHostUrls.putIfAbsent(host, unwrappedBackup)
                            }
                        }
                    }
                }
                return
            }
            val isPrimaryRelay = BiliAcceleratorCore.isRelayUrl(current.primaryUrl)
            val currentPath = extractNormalizedPathAndKey(current.primaryUrl).first
            val customVodHosts = if (!current.isLive) effectiveCustomVodHosts(current.config) else emptyList()
            val isCustomMode = customVodHosts.isNotEmpty()
            val customHostSet = if (isCustomMode) customVodHosts.toSet() else emptySet()

            // 当初始 URL 为带 /upgcxcode/ 的 MCDN/PCDN/边缘节点（含已被提前换壳为 UPOS 的伪主源）
            // 且后续补充到同资产真实官方 UPOS 备用镜像时，立即升级主地址并用真实签名释放全池镜像
            val currentPrimaryHostClean = BiliAcceleratorCore.isCleanUposDonor(current.primaryUrl, requireUpgcxcode = true)
            val currentPrimaryAddr = addressKeyOf(current.primaryUrl)
            val primaryNeedsPromotion = !currentPrimaryHostClean || current.primaryIsRewrittenFromUntrusted
            val promotedUposDonor = if (
                !current.isLive &&
                currentPath.contains("/upgcxcode/") &&
                primaryNeedsPromotion
            ) {
                validBackups
                    .map { u ->
                        val step1 = BiliAcceleratorCore.unwrapSmtcdnsUrl(u).ifBlank { u }
                        BiliAcceleratorCore.extractSchedulerSourceUrl(step1) ?: step1
                    }
                    .firstOrNull { backup ->
                        !isAkamaiSignedUrl(backup) &&
                            BiliAcceleratorCore.isCleanUposDonor(backup, requireUpgcxcode = true) &&
                            extractNormalizedPathAndKey(backup).first == currentPath &&
                            (!currentPrimaryHostClean || addressKeyOf(backup) != currentPrimaryAddr)
                    }
            } else {
                null
            }
            if (promotedUposDonor != null) {
                val previousPrimary = current.primaryUrl
                val wasUntrustedRewritten = current.primaryIsRewrittenFromUntrusted
                val previousRawPrimary = current.rawPrimaryUrl
                val previousSynth = current.synthesizedMirrors.toSet()
                val existingRealNonRelay = current.backupUrls.filter {
                    it !in previousSynth && !BiliAcceleratorCore.isRelayUrl(it)
                }
                val existingRelayAndOrig = buildList {
                    if (!current.isLive) {
                        val origToKeep = if (wasUntrustedRewritten) previousRawPrimary else previousPrimary
                        if (!origToKeep.isNullOrBlank() && origToKeep != promotedUposDonor) {
                            add(origToKeep)
                        }
                    }
                    addAll(current.backupUrls.filter { BiliAcceleratorCore.isRelayUrl(it) })
                }

                val deadlineSec = extractDeadlineSeconds(promotedUposDonor)
                if (deadlineSec > current.urlDeadlineEpochSec) {
                    current.urlDeadlineEpochSec = deadlineSec
                }
                current.primaryIsRewrittenFromUntrusted = false
                current.banList.clearTransient4xxRefusals()
                if (isCustomMode) {
                    val synth = synthesizeCompatibleBackupsForDonors(
                        donors = listOf(promotedUposDonor),
                        config = current.config,
                        isEpisode = current.isEpisode,
                        allowAkamaiDonor = false,
                        excludeUrl = "",
                        excludeDonorHost = false
                    )
                    val allowedOriginals = (listOf(promotedUposDonor) + validBackups)
                        .map { u ->
                            val step1 = BiliAcceleratorCore.unwrapSmtcdnsUrl(u).ifBlank { u }
                            BiliAcceleratorCore.extractSchedulerSourceUrl(step1) ?: step1
                        }
                        .filter {
                            !BiliAcceleratorCore.isRelayUrl(it) &&
                                !BiliAcceleratorCore.isEdgeBoundSignatureUrl(it) &&
                                isHostInCustomSet(it, customHostSet)
                        }
                    val customCandidates = deduplicateUrlsByHost(allowedOriginals + synth)
                    if (customCandidates.isNotEmpty()) {
                        current.synthesizedMirrors = synth
                        current.primaryUrl = customCandidates.first()
                        current.backupUrls = customCandidates.drop(1)
                        scheduleProactiveRefresh(current)
                        return
                    }
                }

                current.primaryUrl = promotedUposDonor
                if (current.config != null || current.synthesizedMirrors.isNotEmpty() || isPrimaryRelay || wasUntrustedRewritten) {
                    current.synthesizedMirrors = synthesizeCompatibleBackups(
                        promotedUposDonor,
                        current.config,
                        isEpisode = current.isEpisode
                    )
                }
                val unwrappedIncoming = validBackups.map { u ->
                    val step1 = BiliAcceleratorCore.unwrapSmtcdnsUrl(u).ifBlank { u }
                    BiliAcceleratorCore.extractSchedulerSourceUrl(step1) ?: step1
                }
                val incomingNonRelay = unwrappedIncoming.filter { !BiliAcceleratorCore.isRelayUrl(it) }
                val incomingRelay = validBackups.filter { BiliAcceleratorCore.isRelayUrl(it) }
                val cleanBackups = (incomingNonRelay + existingRealNonRelay).filter {
                    !isFallbackOrP2pUrl(it) && !isAkamaiSignedUrl(it) && !BiliAcceleratorCore.isEdgeBoundSignatureUrl(it)
                }
                val akamaiFallbacks = (incomingNonRelay + existingRealNonRelay).filter {
                    isAkamaiSignedUrl(it)
                }
                val p2pFallbacks = (incomingNonRelay + existingRealNonRelay).filter {
                    (isFallbackOrP2pUrl(it) || BiliAcceleratorCore.isEdgeBoundSignatureUrl(it)) && !isAkamaiSignedUrl(it)
                }
                current.backupUrls = deduplicateUrlsByHost(
                    cleanBackups + current.synthesizedMirrors + akamaiFallbacks + p2pFallbacks + incomingRelay + existingRelayAndOrig,
                    excludeHost = hostKeyOf(current.primaryUrl)
                )
                scheduleProactiveRefresh(current)
                return
            }

            val isolatedBackups = if (isPrimaryRelay) {
                validBackups.filter { BiliAcceleratorCore.isRelayUrl(it) }
            } else {
                validBackups.filter { !BiliAcceleratorCore.isRelayUrl(it) }
            }
            val incomingRelayFallbacks = if (!current.isLive && !isPrimaryRelay) {
                validBackups.filter { BiliAcceleratorCore.isRelayUrl(it) }
            } else {
                emptyList()
            }
            if (isolatedBackups.isNotEmpty() || incomingRelayFallbacks.isNotEmpty()) {
                val primaryHostLower = hostKeyOf(current.primaryUrl)
                val existingSynth = current.synthesizedMirrors.toSet()
                val existingRealNonRelay = if (isPrimaryRelay) {
                    emptyList()
                } else {
                    current.backupUrls.filter { it !in existingSynth && !BiliAcceleratorCore.isRelayUrl(it) }
                }
                val existingRelayFallbacks = if (isPrimaryRelay || !current.isLive) {
                    current.backupUrls.filter { BiliAcceleratorCore.isRelayUrl(it) }
                } else {
                    emptyList()
                }
                val cleanIncoming = if (isPrimaryRelay) {
                    isolatedBackups
                } else {
                    isolatedBackups.filter {
                        !isFallbackOrP2pUrl(it) &&
                            !isAkamaiSignedUrl(it) &&
                            !BiliAcceleratorCore.isEdgeBoundSignatureUrl(it)
                    }
                }
                val cleanExisting = existingRealNonRelay.filter {
                    !isFallbackOrP2pUrl(it) &&
                        !isAkamaiSignedUrl(it) &&
                        !BiliAcceleratorCore.isEdgeBoundSignatureUrl(it)
                }
                val incomingAkamai = if (isPrimaryRelay) emptyList() else isolatedBackups.filter { isAkamaiSignedUrl(it) }
                val existingAkamai = existingRealNonRelay.filter { isAkamaiSignedUrl(it) }
                val incomingP2p = if (isPrimaryRelay) emptyList() else isolatedBackups.filter {
                    (isFallbackOrP2pUrl(it) || BiliAcceleratorCore.isEdgeBoundSignatureUrl(it)) && !isAkamaiSignedUrl(it)
                }
                val existingP2p = existingRealNonRelay.filter {
                    (isFallbackOrP2pUrl(it) || BiliAcceleratorCore.isEdgeBoundSignatureUrl(it)) && !isAkamaiSignedUrl(it)
                }

                // 自定义 CDN 池隔离：已处于自定义池中的 VOD 会话仅接纳自定义池内的备份，不混入非自定义节点
                if (!current.isLive && !isPrimaryRelay && isCustomMode) {
                    val allowedIncoming = isolatedBackups.filter {
                        !BiliAcceleratorCore.isEdgeBoundSignatureUrl(it) && isHostInCustomSet(it, customHostSet)
                    }
                    val allowedExisting = current.backupUrls.filter {
                        !BiliAcceleratorCore.isEdgeBoundSignatureUrl(it) && isHostInCustomSet(it, customHostSet)
                    }
                    if (isHostInCustomSet(current.primaryUrl, customHostSet)) {
                        val hasMultiVariants = current.synthesizedMirrors
                            .groupingBy { hostKeyOf(it) }.eachCount().values.any { it > 1 }
                        current.backupUrls = if (hasMultiVariants) {
                            deduplicateUrlsPreservingVariants(
                                allowedIncoming + allowedExisting + current.synthesizedMirrors,
                                excludeUrl = current.primaryUrl
                            )
                        } else {
                            deduplicateUrlsByHost(
                                allowedIncoming + allowedExisting + current.synthesizedMirrors,
                                excludeHost = primaryHostLower
                            )
                        }
                        return
                    } else {
                        val lateCleanDonor = (cleanIncoming + cleanExisting + listOf(current.primaryUrl))
                            .firstOrNull { isEligibleCleanDonor(it) }
                        val lateAkamaiDonors = if (lateCleanDonor == null && isAkamaiDonorEnabled(current.config)) {
                            findAkamaiDonors(incomingAkamai + existingAkamai, current.primaryUrl)
                        } else emptyList()
                        val synth = when {
                            lateCleanDonor != null -> synthesizeCompatibleBackupsForDonors(
                                donors = listOf(lateCleanDonor),
                                config = current.config,
                                isEpisode = current.isEpisode,
                                allowAkamaiDonor = false,
                                excludeUrl = "",
                                excludeDonorHost = false
                            )
                            lateAkamaiDonors.isNotEmpty() -> synthesizeCompatibleBackupsForDonors(
                                donors = lateAkamaiDonors,
                                config = current.config,
                                isEpisode = current.isEpisode,
                                allowAkamaiDonor = true,
                                excludeUrl = "",
                                excludeDonorHost = false
                            )
                            else -> emptyList()
                        }
                        val customCandidates = if (lateCleanDonor == null && lateAkamaiDonors.size > 1) {
                            deduplicateUrlsPreservingVariants(allowedIncoming + synth)
                        } else {
                            deduplicateUrlsByHost(allowedIncoming + synth)
                        }
                        if (customCandidates.isNotEmpty()) {
                            current.synthesizedMirrors = synth
                            current.primaryUrl = customCandidates.first()
                            current.backupUrls = customCandidates.drop(1)
                            return
                        }
                    }
                }

                // All-Akamai 场景追加新 Akamai 变体时重新按 node-first 展开并保留全部签名变体
                val allAkamaiDonors = if (
                    !current.isLive &&
                    !isPrimaryRelay &&
                    cleanIncoming.isEmpty() &&
                    cleanExisting.isEmpty() &&
                    !isEligibleCleanDonor(current.primaryUrl) &&
                    isAkamaiDonorEnabled(current.config) &&
                    incomingAkamai.isNotEmpty()
                ) {
                    findAkamaiDonors(incomingAkamai + existingAkamai, current.primaryUrl)
                } else emptyList()

                if (allAkamaiDonors.isNotEmpty()) {
                    current.synthesizedMirrors = synthesizeCompatibleBackupsForDonors(
                        donors = allAkamaiDonors,
                        config = current.config,
                        isEpisode = current.isEpisode,
                        allowAkamaiDonor = true,
                        excludeUrl = current.primaryUrl,
                        excludeDonorHost = false
                    )
                    current.backupUrls = if (allAkamaiDonors.size > 1) {
                        deduplicateUrlsPreservingVariants(
                            current.synthesizedMirrors + incomingAkamai + existingAkamai +
                                incomingP2p + existingP2p + incomingRelayFallbacks + existingRelayFallbacks,
                            excludeUrl = current.primaryUrl
                        )
                    } else {
                        deduplicateUrlsByHost(
                            current.synthesizedMirrors + incomingAkamai + existingAkamai +
                                incomingP2p + existingP2p + incomingRelayFallbacks + existingRelayFallbacks,
                            excludeHost = primaryHostLower
                        )
                    }
                } else {
                    val shouldKeepSynthesized = !current.isLive && !isPrimaryRelay && (
                        current.config != null ||
                            (current.synthesizedMirrors.isNotEmpty() && isolatedBackups.none { !isAkamaiSignedUrl(it) })
                        )
                    if (!current.isLive && !isPrimaryRelay && current.synthesizedMirrors.isEmpty() && current.config != null) {
                        val verifiedDonor = cleanIncoming.firstOrNull { isEligibleCleanDonor(it) }
                        if (verifiedDonor != null) {
                            current.primaryIsRewrittenFromUntrusted = false
                            current.synthesizedMirrors = synthesizeCompatibleBackupsForDonors(
                                donors = listOf(verifiedDonor),
                                config = current.config,
                                isEpisode = current.isEpisode,
                                allowAkamaiDonor = false,
                                excludeUrl = current.primaryUrl,
                                excludeDonorHost = true
                            )
                        }
                    }
                    val synthMirrors = if (shouldKeepSynthesized) current.synthesizedMirrors else emptyList()
                    val hasMultiVariants = synthMirrors.groupingBy { hostKeyOf(it) }.eachCount().values.any { it > 1 }
                    current.backupUrls = if (hasMultiVariants) {
                        deduplicateUrlsPreservingVariants(
                            cleanIncoming + cleanExisting + synthMirrors +
                                incomingAkamai + existingAkamai + incomingP2p + existingP2p +
                                incomingRelayFallbacks + existingRelayFallbacks,
                            excludeUrl = current.primaryUrl
                        )
                    } else {
                        deduplicateUrlsByHost(
                            cleanIncoming + cleanExisting + synthMirrors +
                                incomingAkamai + existingAkamai + incomingP2p + existingP2p +
                                incomingRelayFallbacks + existingRelayFallbacks,
                            excludeHost = primaryHostLower
                        )
                    }
                }
            }

            // 若为直播会话，同时同步至直播节点池及逐线路 URL 映射表
            current.liveHostPool?.let { pool ->
                for (b in isolatedBackups) {
                    val unwrappedBackup = BtrLiveCore.unwrapProxyUrl(b).ifBlank { b }
                    val host = BiliAcceleratorCore.normalizeHost(BiliAcceleratorCore.parseUri(unwrappedBackup)?.host)
                    if (host.isNotBlank() && !BtrLiveCore.isP2pUrl(unwrappedBackup)) {
                        pool.add(host, proven = false)
                        current.liveHostUrls.putIfAbsent(host, unwrappedBackup)
                    }
                }
            }
        }
    }

    fun updateBackupsForLatest(backups: List<String>) {
        val id = latestSessionId ?: return
        updateBackups(id, backups)
    }

    fun updateBackupsByCandidateUrls(backups: List<String>) {
        if (backups.isEmpty()) return
        val incomingSigs = backups.map { extractNormalizedPathAndKey(it) }
        val incomingPaths = incomingSigs.mapNotNull { it.first.takeIf(String::isNotBlank) }.toSet()
        val incomingKeys = incomingSigs.mapNotNull { it.second.takeIf { key -> key.isNotBlank() && key.contains('.') } }.toSet()
        val incomingIsAudio = backups.any { BiliAcceleratorCore.isAudioTrack(unwrapCandidateUrl(it)) }
        val incomingIsLive = backups.any { BiliAcceleratorCore.isLiveMediaUrl("", unwrapCandidateUrl(it)) }

        val orderedSessions = sessions.values.sortedByDescending { it.lastAccessed.get() }

        // 1. 优先精确路径匹配（涵盖主备任一地址，规避代理外衣或单地址路径偏移）
        if (incomingPaths.isNotEmpty()) {
            val exactPathMatch = orderedSessions.firstOrNull { session ->
                val sessionUrls = listOf(session.primaryUrl) + session.backupUrls
                sessionUrls.any { extractNormalizedPathAndKey(it).first in incomingPaths }
            }
            if (exactPathMatch != null) {
                updateBackups(exactPathMatch.sessionId, backups)
                return
            }
        }

        // 2. 次级回退：同轨道类型 (isAudio/isLive 一致) + 文件名片段关键帧一致，严禁跨视频/跨轨道串台
        if (incomingKeys.isNotEmpty()) {
            val keyMatch = orderedSessions.firstOrNull { session ->
                session.isAudio == incomingIsAudio &&
                    session.isLive == incomingIsLive &&
                    extractNormalizedPathAndKey(session.primaryUrl).second in incomingKeys
            }
            if (keyMatch != null) {
                updateBackups(keyMatch.sessionId, backups)
                return
            }
        }
    }

    private fun unwrapCandidateUrl(rawUrl: String): String {
        val step1 = BtrLiveCore.unwrapProxyUrl(rawUrl).ifBlank { rawUrl }
        val innerProxy = BiliAcceleratorCore.extractProxyWrappedInnerUrl(step1)
        if (!innerProxy.isNullOrBlank()) {
            return BtrLiveCore.unwrapProxyUrl(innerProxy).ifBlank { innerProxy }
        }
        val parsed = BiliAcceleratorCore.parseUri(step1) ?: return step1
        val host = BiliAcceleratorCore.normalizeHost(parsed.host)
        val wrapped = if (BiliAcceleratorCore.isProxyHost(host) || parsed.path == "/") {
            parsed.queryParam("url")
        } else null
        return if (!wrapped.isNullOrBlank()) {
            runCatching { URLDecoder.decode(wrapped, "UTF-8") }.getOrDefault(wrapped)
        } else {
            step1
        }
    }

    private fun extractNormalizedPathAndKey(rawUrl: String): Pair<String, String> {
        val unwrapped = unwrapCandidateUrl(rawUrl)
        val path = BiliAcceleratorCore.parseUri(unwrapped)?.path?.trim()?.trimEnd('/')?.lowercase().orEmpty()
        val key = path.substringAfterLast('/')
        return path to key
    }

    /**
     * 安全合成同源通用 UPOS 备用节点（对齐 realzza V5 与 BTR）：
     * - 允许大陆 UPOS 与海外 *ov.bilivideo.com 跨区共同竞速（不硬隔离，由测速决定最优节点）；
     * - 严格排除 bstarstatic.com（区域专属签名与 bilivideo 不互通）；
     * - 港澳台专属专线 cn-hk-eq-* 仅在主地址本身为 cn-hk-eq-* 时合成，严禁混入常规流导致 403。
     */
    internal fun isAkamaiDonorEnabled(config: AcceleratorConfig?): Boolean =
        config != null && config.rewriteAkamai && config.enableBtr

    /** All-Akamai 场景的全部可用 donor：按地址去重保留不同签名/路径变体，排除中继/DRM/P2P/IP/非标端口/回环/bstar。 */
    internal fun findAkamaiDonors(candidates: List<String>, primaryUrl: String): List<String> {
        val ordered = (candidates + listOf(primaryUrl)).filter { it.isNotBlank() }
        val akamaiHostFirst = ordered.filter {
            val h = BiliAcceleratorCore.normalizeHost(BiliAcceleratorCore.parseUri(it)?.host)
            BiliAcceleratorCore.isAkamaiHost(h)
        } + ordered.filter {
            val h = BiliAcceleratorCore.normalizeHost(BiliAcceleratorCore.parseUri(it)?.host)
            !BiliAcceleratorCore.isAkamaiHost(h)
        }
        val seenAddresses = HashSet<String>()
        val result = mutableListOf<String>()
        for (c in akamaiHostFirst) {
            if (!isAkamaiSignedUrl(c)) continue
            if (BiliAcceleratorCore.isRelayUrl(c) || BiliAcceleratorCore.hasDrmSignal(c)) continue
            val parsed = BiliAcceleratorCore.parseUri(c) ?: continue
            if (!parsed.path.contains("/upgcxcode/")) continue
            if (parsed.path.startsWith("/v1/resource/", ignoreCase = true)) continue
            val host = BiliAcceleratorCore.normalizeHost(parsed.host)
            if (host.isBlank() || isLoopbackHost(host) || host.endsWith(".bstarstatic.com")) continue
            if (BiliAcceleratorCore.isIpAddress(host) ||
                BiliAcceleratorCore.isKnownP2pHost(host) ||
                BiliAcceleratorCore.isMcdnHost(host) ||
                BiliAcceleratorCore.isSchedulerHost(host)
            ) continue
            if (parsed.port != -1 && parsed.port != 80 && parsed.port != 443) continue
            val addr = addressKeyOf(c)
            if (addr.isNotBlank() && seenAddresses.add(addr)) {
                result.add(c)
            }
        }
        return result
    }

    /** All-Akamai 场景的首选 donor（向后兼容接口）。 */
    internal fun findAkamaiDonor(candidates: List<String>, primaryUrl: String): String? =
        findAkamaiDonors(candidates, primaryUrl).firstOrNull()

    fun synthesizeCompatibleBackups(
        primaryUrl: String,
        config: AcceleratorConfig? = null,
        isEpisode: Boolean = false,
        allowAkamaiDonor: Boolean = false
    ): List<String> {
        return synthesizeCompatibleBackupsForDonors(
            donors = listOf(primaryUrl),
            config = config,
            isEpisode = isEpisode,
            allowAkamaiDonor = allowAkamaiDonor,
            excludeUrl = primaryUrl,
            excludeDonorHost = true
        )
    }

    internal fun synthesizeCompatibleBackupsForDonors(
        donors: List<String>,
        config: AcceleratorConfig? = null,
        isEpisode: Boolean = false,
        allowAkamaiDonor: Boolean = false,
        excludeUrl: String = "",
        excludeDonorHost: Boolean = donors.size <= 1
    ): List<String> {
        if (donors.isEmpty()) return emptyList()
        val eligibleDonors = mutableListOf<Pair<BiliAcceleratorCore.ParsedUri, String>>()
        for (donor in donors) {
            val uri = BiliAcceleratorCore.parseUri(donor) ?: continue
            val path = uri.path
            if (!path.contains("/upgcxcode/")) continue
            if (path.startsWith("/v1/resource/", ignoreCase = true)) continue

            val host = BiliAcceleratorCore.normalizeHost(uri.host)
            // 本地回环（含 IPv4/IPv6/IPv4-mapped）、IP/P2P/非标端口、中继、DRM、BCache/边缘专属 os=、未开启允许时的 Akamai 与 bstarstatic 严禁合成普通 UPOS 镜像
            if (host.isBlank() ||
                isLoopbackHost(host) ||
                BiliAcceleratorCore.isIpAddress(host) ||
                BiliAcceleratorCore.isKnownP2pHost(host) ||
                BiliAcceleratorCore.isMcdnHost(host) ||
                BiliAcceleratorCore.isSchedulerHost(host) ||
                BiliAcceleratorCore.isBcacheHost(host) ||
                (uri.port != -1 && uri.port != 80 && uri.port != 443) ||
                BiliAcceleratorCore.isRelayUrl(donor) ||
                BiliAcceleratorCore.isEdgeBoundOsParam(donor) ||
                BiliAcceleratorCore.hasDrmSignal(donor) ||
                host.endsWith(".bstarstatic.com")
            ) {
                continue
            }
            if (isAkamaiSignedUrl(donor)) {
                if (!allowAkamaiDonor || (config != null && !isAkamaiDonorEnabled(config))) {
                    continue
                }
            } else if (!BiliAcceleratorCore.isCleanUposDonor(donor, requireUpgcxcode = true)) {
                continue
            }
            eligibleDonors.add(uri to host)
        }
        if (eligibleDonors.isEmpty()) return emptyList()

        val isHkRegional = eligibleDonors.any { (_, h) -> h.contains("cn-hk-eq") }
        val customHosts = effectiveCustomVodHosts(config)
        val isCustom = customHosts.isNotEmpty()

        val candidateList = when {
            isCustom -> customHosts
            isHkRegional -> BiliAcceleratorCore.HK_REGIONAL_CANDIDATE_POOL + BiliAcceleratorCore.CANDIDATE_POOL
            else -> BiliAcceleratorCore.CANDIDATE_POOL
        }

        val maxHosts = when {
            isCustom -> customHosts.size
            config != null -> config.btrCdnPoolSize.coerceIn(1, candidateList.size)
            else -> minOf(8, candidateList.size)
        }
        val singleDonorHost = if (excludeDonorHost && eligibleDonors.size == 1) eligibleDonors[0].second else ""

        val targetHosts = mutableListOf<String>()
        val seenTargetHosts = HashSet<String>()
        for (m in candidateList) {
            val cleanM = BiliAcceleratorCore.normalizeHost(m)
            if (cleanM.isBlank() || !seenTargetHosts.add(cleanM)) continue
            if (singleDonorHost.isNotEmpty() && cleanM == singleDonorHost) continue
            if (BiliAcceleratorCore.isAkamaiHost(cleanM) || cleanM.endsWith(".bstarstatic.com")) continue
            if (!isCustom && !isHkRegional && cleanM.contains("cn-hk-eq")) continue
            targetHosts.add(cleanM)
            if (targetHosts.size >= maxHosts) break
        }

        // Node-major (node-first) 顺序展开，对齐上游 cdn-resolver.js：
        // 外层遍历 targetHosts，内层遍历 eligibleDonors，确保首轮请求分散到多节点且完整保留所有签名变体
        val results = mutableListOf<String>()
        val seenUrls = HashSet<String>()
        if (excludeUrl.isNotBlank()) seenUrls.add(excludeUrl)
        for (targetHost in targetHosts) {
            for ((donorUri, donorHost) in eligibleDonors) {
                if (excludeDonorHost && eligibleDonors.size == 1 && targetHost == donorHost) continue
                val synthesized = donorUri.replaceAuthority(targetHost)
                if (synthesized.isNotBlank() && seenUrls.add(synthesized)) {
                    results.add(synthesized)
                }
            }
        }
        return results
    }

    private fun isSessionActive(sessionId: String, session: BtrMediaSession): Boolean {
        return if (session.isLive) {
            BtrLiveEngine.hasActiveStreams(sessionId)
        } else {
            BtrChunkEngine.hasActiveStreams(sessionId)
        }
    }

    private fun evictExcessLiveSessions(keepSessionId: String) {
        val liveEntries = sessions.entries.filter { it.value.isLive && it.key != keepSessionId }
        if (liveEntries.size < MAX_LIVE_SESSIONS) return
        val overflow = liveEntries.size - (MAX_LIVE_SESSIONS - 1)
        val victims = liveEntries
            .sortedWith(compareBy<Map.Entry<String, BtrMediaSession>> { isSessionActive(it.key, it.value) }.thenBy { it.value.lastAccessed.get() })
            .take(overflow)
        for (victim in victims) {
            if (sessions.remove(victim.key, victim.value)) {
                onSessionEvicted(victim.key, victim.value)
            }
        }
    }

    private fun cleanupStaleSessions() {
        val now = System.currentTimeMillis()
        val iterator = sessions.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (isSessionActive(entry.key, entry.value)) continue
            if (now - entry.value.lastAccessed.get() > SESSION_TTL_MS) {
                iterator.remove()
                onSessionEvicted(entry.key, entry.value)
            }
        }
        if (sessions.size >= MAX_SESSIONS) {
            val overflow = sessions.size - MAX_SESSIONS + 1
            val victims = sessions.entries
                .filter { !isSessionActive(it.key, it.value) }
                .sortedBy { it.value.lastAccessed.get() }
                .take(overflow)
            for (victim in victims) {
                if (sessions.remove(victim.key, victim.value)) {
                    onSessionEvicted(victim.key, victim.value)
                }
            }
        }
    }
}
