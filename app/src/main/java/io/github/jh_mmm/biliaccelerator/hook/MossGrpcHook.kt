package io.github.jh_mmm.biliaccelerator.hook

import android.util.Log
import io.github.jh_mmm.biliaccelerator.core.AcceleratorConfig
import io.github.jh_mmm.biliaccelerator.core.BiliAcceleratorCore
import io.github.jh_mmm.biliaccelerator.core.PlayinfoRefreshCallback
import io.github.jh_mmm.biliaccelerator.core.PlayinfoRegistry
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Constructor
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.lang.reflect.Proxy
import java.math.BigDecimal
import java.math.BigInteger
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.Executor
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

object MossGrpcHook {

    private const val TAG = "BiliAccelerator-Moss"

    @Volatile
    var isHooked: Boolean = false
        internal set

    private val hookedClasses = Collections.newSetFromMap(WeakHashMap<Class<*>, Boolean>())
    private val hookedMethods = Collections.newSetFromMap(WeakHashMap<Method, Boolean>())
    private val hookedConstructors = Collections.newSetFromMap(WeakHashMap<Constructor<*>, Boolean>())
    private val inPlayinfoInspect = ThreadLocal.withInitial { false }
    private val inGrpcRefresh = ThreadLocal.withInitial { false }
    private val inHttpRefresh = ThreadLocal.withInitial { false }

    internal data class HttpPlayurlIdentifiers(
        val cid: Long? = null,
        val aid: Long? = null,
        val bvid: String? = null,
        val epId: Long? = null,
        val roomId: Long? = null,
        val isLive: Boolean = false,
        val isPgc: Boolean = false
    )

    private data class CapturedHttpPlayurlCall(
        val client: Any,
        val request: Any,
        val url: String,
        val capturedAtMs: Long,
        val ids: HttpPlayurlIdentifiers
    )

    private data class CapturedGrpcCallMeta(
        val channel: Any,
        val methodDesc: Any,
        val callOptions: Any
    )

    private const val MAX_RECENT_HTTP_CALLS = 16
    private const val HTTP_CALL_TTL_MS = 10_000L
    internal const val SIGNED_HTTP_REPLAY_MAX_AGE_SEC = 600L
    internal const val SIGNED_HTTP_REPLAY_MAX_AGE_MS = SIGNED_HTTP_REPLAY_MAX_AGE_SEC * 1000L
    private const val SIGNED_HTTP_MAX_FUTURE_SKEW_SEC = 300L

    @Volatile
    internal var clockMs: () -> Long = { System.currentTimeMillis() }

    private val JSON_CID_REGEX = Regex(""""cid"\s*:\s*"?(\d+)"?""")
    private val JSON_AID_REGEX = Regex(""""(?:aid|avid)"\s*:\s*"?(\d+)"?""")
    private val JSON_BVID_REGEX = Regex(""""bvid"\s*:\s*"(BV[0-9A-Za-z]+)"""")
    private val JSON_EP_ID_REGEX = Regex(""""(?:ep_id|epid|episode_id)"\s*:\s*"?(\d+)"?""")
    private val JSON_ROOM_ID_REGEX = Regex(""""room_id"\s*:\s*"?(\d+)"?""")
    private val JSON_CODE_REGEX = Regex(""""code"\s*:\s*(-?\d+)""")
    private val URL_UPGCXCODE_CID_REGEX = Regex("""/upgcxcode/[^/]+/[^/]+/(\d{5,})/""", RegexOption.IGNORE_CASE)
    private val URL_FILENAME_CID_REGEX = Regex("""/(\d{5,})-\d+-\d+\.(?:m4s|mp4)""", RegexOption.IGNORE_CASE)

    private val recentCallsLock = Any()
    private val recentCapturedCalls = ArrayDeque<CapturedHttpPlayurlCall>()
    private val requestToCapturedCall = Collections.synchronizedMap(WeakHashMap<Any, CapturedHttpPlayurlCall>())
    private val bodyToCapturedCall = Collections.synchronizedMap(WeakHashMap<Any, CapturedHttpPlayurlCall>())
    private val clientCallToMeta = Collections.synchronizedMap(WeakHashMap<Any, CapturedGrpcCallMeta>())
    private val inspectedRepliesLock = Any()

    private class WeakIdentityKey(referent: Any) : java.lang.ref.WeakReference<Any>(referent) {
        private val hash: Int = System.identityHashCode(referent)
        override fun hashCode(): Int = hash
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is WeakIdentityKey) return false
            val a = get() ?: return false
            val b = other.get() ?: return false
            return a === b
        }
    }
    private val inspectedReplyFlags = HashMap<WeakIdentityKey, Boolean>()

    private val RUNTIME_HELPER_CLASSES = listOf(
        "com.bilibili.lib.moss.utils.RuntimeHelper",
        "com.bilibili.lib.moss.RuntimeHelper",
        "com.bilibili.moss.utils.RuntimeHelper"
    )

    private val PLAY_VIEW_REPLY_CLASSES = listOf(
        "com.bapis.bilibili.app.playurl.v1.PlayViewReply",
        "com.bapis.bilibili.playershared.PlayViewReply",
        "com.bapis.bilibili.app.playerunite.v1.PlayViewUniteReply",
        "com.bapis.bilibili.pgc.gateway.player.v2.PlayViewReply",
        "com.bapis.bilibili.pgc.gateway.player.v1.PlayViewReply",
        "com.bapis.bilibili.cheese.gateway.player.v1.PlayViewReply",
        "com.bapis.bilibili.app.playurl.v1.PlayURLReply",
        "com.bapis.bilibili.live.xroom.v1.RoomPlayInfoReply",
        "com.bapis.bilibili.live.app.room.v1.RoomPlayInfoReply",
        "com.bapis.bilibili.live.xroom.v2.PlayInfoReply"
    )

    fun init(module: XposedModule, classLoader: ClassLoader) {
        var hooked = false
        for (className in RUNTIME_HELPER_CLASSES) {
            val runtimeHelper = try {
                classLoader.loadClass(className)
            } catch (_: Throwable) {
                null
            } ?: continue

            val alreadyHooked = synchronized(hookedClasses) {
                !hookedClasses.add(runtimeHelper)
            }
            if (alreadyHooked) {
                hooked = true
                break
            }

            try {
                // 仅拦截无参或单个上下文参数的 tf() 方法，避免误命中同名其他重载方法
                val tfMethods = (runtimeHelper.declaredMethods + runtimeHelper.methods)
                    .distinct()
                    .filter { it.name == "tf" && it.returnType != Void.TYPE && it.parameterTypes.size <= 1 }

                for (method in tfMethods) {
                    module.hook(method).intercept { chain ->
                        // 非阻塞检查：先使用缓存配置，避免在未启用 Moss Hook 时阻塞冷启动或关键线程进行同步 IPC
                        val cachedConfig = RemoteClient.getCachedConfig()
                        val result = chain.proceed()
                        if (!cachedConfig.enabled || !cachedConfig.enableMossHook) {
                            RemoteClient.refreshConfigAsyncIfStale()
                            return@intercept result
                        }
                        val config = RemoteClient.fetchConfig()
                        if (!shouldIntercept(config, result)) {
                            return@intercept result
                        }

                        val returnType = method.returnType

                        // 1. Boolean / boolean 返回类型
                        if (returnType == java.lang.Boolean.TYPE || returnType == java.lang.Boolean::class.java || result is Boolean) {
                            if (result == false) {
                                Log.i(TAG, "Injected TF=true (Boolean) to force official mirror CDN from server")
                                return@intercept true
                            }
                            return@intercept result
                        }

                        // 2. String 返回类型
                        if (returnType == String::class.java || result is String) {
                            val str = result.toString()
                            if (str == "0" || str.equals("false", ignoreCase = true) || str.isEmpty()) {
                                Log.i(TAG, "Injected TF='1' (String) to force official mirror CDN from server")
                                return@intercept "1"
                            }
                            return@intercept result
                        }

                        // 3. Primitive/Boxed number 返回类型：严格按 method.returnType 匹配，杜绝拆箱 ClassCastException
                        if (result is Number) {
                            if (result.toDouble() == 0.0) {
                                val modified = convertNumberToTfOne(returnType, result)
                                Log.i(TAG, "Injected TF=1 (${modified.javaClass.simpleName}) to force official mirror CDN from server")
                                return@intercept modified
                            }
                            return@intercept result
                        }

                        // 4. Protobuf Enum 返回类型
                        if (result != null) {
                            try {
                                val getNumber = result.javaClass.getMethod("getNumber").apply {
                                    if (!isAccessible) runCatching { isAccessible = true }
                                }
                                val currentNum = getNumber.invoke(result) as? Int
                                if (currentNum == 0) {
                                    val forNumberMethod = try {
                                        result.javaClass.getMethod("forNumber", Int::class.javaPrimitiveType)
                                    } catch (_: NoSuchMethodException) {
                                        result.javaClass.getMethod("valueOf", Int::class.javaPrimitiveType)
                                    }.apply {
                                        if (!isAccessible) runCatching { isAccessible = true }
                                    }
                                    val mirrorTf = forNumberMethod.invoke(null, 1)
                                    if (mirrorTf != null) {
                                        Log.i(TAG, "Injected TF=1 (protobuf enum: ${result.javaClass.simpleName}) to force official mirror CDN from server")
                                        return@intercept mirrorTf
                                    }
                                }
                            } catch (_: Throwable) {}
                        }

                        result
                    }
                }

                if (tfMethods.isNotEmpty()) {
                    Log.i(TAG, "Successfully hooked ${tfMethods.size} RuntimeHelper.tf() methods on $className")
                    hooked = true
                    HookStatusTracker.recordStatus("moss_grpc", className)
                    break
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to hook RuntimeHelper.tf() on $className: ${t.message}")
            }
        }

        if (hookPlayViewReplies(module, classLoader)) hooked = true
        if (hookGrpcClientCalls(module, classLoader)) hooked = true
        if (hookHttpPlayinfo(module, classLoader)) hooked = true

        if (hooked) {
            isHooked = true
        } else {
            Log.i(TAG, "RuntimeHelper / Playinfo classes not found, skipping Moss hooks")
        }
    }

    internal fun resetPlayinfoCaptureForTesting() {
        synchronized(recentCallsLock) {
            recentCapturedCalls.clear()
        }
        requestToCapturedCall.clear()
        bodyToCapturedCall.clear()
        clientCallToMeta.clear()
        synchronized(inspectedRepliesLock) {
            inspectedReplyFlags.clear()
        }
        clockMs = { System.currentTimeMillis() }
    }

    internal fun hasCapturedHttpPlayurlCallForTesting(): Boolean {
        return synchronized(recentCallsLock) { recentCapturedCalls.isNotEmpty() } ||
            requestToCapturedCall.isNotEmpty() ||
            bodyToCapturedCall.isNotEmpty()
    }

    internal fun inspectPlayViewReplyIfEnabled(
        reply: Any?,
        sourceTag: String,
        refreshCallback: PlayinfoRefreshCallback? = null
    ): Boolean {
        if (!RemoteClient.getCachedConfig().enabled) return false
        if (reply == null || inPlayinfoInspect.get() == true) return false
        val hasCallback = refreshCallback != null
        val key = WeakIdentityKey(reply)
        synchronized(inspectedRepliesLock) {
            if (inspectedReplyFlags.size > 128) {
                inspectedReplyFlags.entries.removeIf { it.key.get() == null }
            }
            val prevHadCb = inspectedReplyFlags[key]
            if (prevHadCb != null && (!hasCallback || prevHadCb)) {
                return false
            }
        }
        inPlayinfoInspect.set(true)
        return try {
            val ok = PlayinfoRegistry.ingestPlayViewReply(
                reply,
                sourceTag = sourceTag,
                refreshCallback = refreshCallback,
                refreshSource = PlayinfoRegistry.RefreshSource.GRPC
            ).isNotEmpty()
            synchronized(inspectedRepliesLock) {
                val prev = inspectedReplyFlags[key] == true
                inspectedReplyFlags[key] = prev || hasCallback
            }
            ok
        } catch (_: Throwable) {
            false
        } finally {
            inPlayinfoInspect.set(false)
        }
    }

    private fun invokeZeroArgAccessible(target: Any, methodName: String): Any? {
        val m = target.javaClass.getMethod(methodName)
        if (!m.isAccessible) {
            runCatching { m.isAccessible = true }
        }
        return m.invoke(target)
    }

    private fun pruneExpiredHttpCallsLocked(nowMs: Long) {
        while (recentCapturedCalls.isNotEmpty()) {
            val oldest = recentCapturedCalls.first()
            if (nowMs - oldest.capturedAtMs > HTTP_CALL_TTL_MS || nowMs < oldest.capturedAtMs) {
                recentCapturedCalls.removeFirst()
                requestToCapturedCall.remove(oldest.request)
            } else {
                break
            }
        }
        while (recentCapturedCalls.size > MAX_RECENT_HTTP_CALLS) {
            val evicted = recentCapturedCalls.removeFirst()
            requestToCapturedCall.remove(evicted.request)
        }
    }

    internal fun extractUrlPlayurlIdentifiers(url: String): HttpPlayurlIdentifiers {
        val parsed = BiliAcceleratorCore.parseUri(url) ?: return HttpPlayurlIdentifiers()
        val pathLower = parsed.path.lowercase()
        val cid = parsed.queryParam("cid")?.toLongOrNull()?.takeIf { it > 0L }
        val aid = (parsed.queryParam("avid") ?: parsed.queryParam("aid"))?.toLongOrNull()?.takeIf { it > 0L }
        val bvid = parsed.queryParam("bvid")?.trim()?.takeIf { it.startsWith("BV", ignoreCase = true) }
        val epId = (parsed.queryParam("ep_id") ?: parsed.queryParam("epid") ?: parsed.queryParam("episode_id"))
            ?.toLongOrNull()?.takeIf { it > 0L }
        val isLive = pathLower.contains("getroomplayinfo") ||
            pathLower.contains("/roomplayinfo") ||
            pathLower.contains("/xlive/") ||
            pathLower.contains("/room/v1/room/playurl")
        val roomId = if (isLive) {
            (parsed.queryParam("room_id") ?: parsed.queryParam("id"))?.toLongOrNull()?.takeIf { it > 0L }
        } else {
            parsed.queryParam("room_id")?.toLongOrNull()?.takeIf { it > 0L }
        }
        val isPgc = epId != null ||
            pathLower.contains("/pgc/") ||
            pathLower.contains("/ogv/") ||
            pathLower.contains("/bangumi/")
        return HttpPlayurlIdentifiers(
            cid = cid,
            aid = aid,
            bvid = bvid,
            epId = epId,
            roomId = roomId,
            isLive = isLive,
            isPgc = isPgc
        )
    }

    internal fun extractJsonPlayurlIdentifiers(jsonText: String): HttpPlayurlIdentifiers {
        val cid = JSON_CID_REGEX.find(jsonText)?.groupValues?.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0L }
            ?: URL_UPGCXCODE_CID_REGEX.find(jsonText)?.groupValues?.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0L }
            ?: URL_FILENAME_CID_REGEX.find(jsonText)?.groupValues?.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0L }
        val aid = JSON_AID_REGEX.find(jsonText)?.groupValues?.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0L }
        val bvid = JSON_BVID_REGEX.find(jsonText)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }
        val epId = JSON_EP_ID_REGEX.find(jsonText)?.groupValues?.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0L }
        val roomId = JSON_ROOM_ID_REGEX.find(jsonText)?.groupValues?.getOrNull(1)?.toLongOrNull()?.takeIf { it > 0L }
        val isLive = jsonText.contains("\"playurl_info\"") && jsonText.contains("\"url_info\"")
        val isPgc = epId != null ||
            jsonText.contains("\"ogv_episode_info\"") ||
            jsonText.contains("\"ogv_season_info\"") ||
            jsonText.contains("/pgc/", ignoreCase = true) ||
            jsonText.contains("/ogv/", ignoreCase = true) ||
            jsonText.contains("/bangumi/", ignoreCase = true)
        return HttpPlayurlIdentifiers(
            cid = cid,
            aid = aid,
            bvid = bvid,
            epId = epId,
            roomId = roomId,
            isLive = isLive,
            isPgc = isPgc
        )
    }

    private fun conflictsHttpPlayurlIdentifiers(req: HttpPlayurlIdentifiers, resp: HttpPlayurlIdentifiers): Boolean {
        if (req.isLive != resp.isLive) return true
        if (!req.isPgc && resp.isPgc) return true
        if (req.cid != null && resp.cid != null && req.cid != resp.cid) return true
        if (req.epId != null && resp.epId != null && req.epId != resp.epId) return true
        if (req.aid != null && resp.aid != null && req.aid != resp.aid) return true
        if (req.bvid != null && resp.bvid != null && !req.bvid.equals(resp.bvid, ignoreCase = true)) return true
        if (req.roomId != null && resp.roomId != null && req.roomId != resp.roomId) return true
        return false
    }

    private fun hasExplicitIdentifierMatch(req: HttpPlayurlIdentifiers, resp: HttpPlayurlIdentifiers): Boolean {
        if (req.cid != null && resp.cid != null && req.cid == resp.cid) return true
        if (req.epId != null && resp.epId != null && req.epId == resp.epId) return true
        if (req.aid != null && resp.aid != null && req.aid == resp.aid) return true
        if (req.bvid != null && resp.bvid != null && req.bvid.equals(resp.bvid, ignoreCase = true)) return true
        if (req.roomId != null && resp.roomId != null && req.roomId == resp.roomId) return true
        return false
    }

    private fun consumeMatchingHttpCaller(
        bodyObj: Any?,
        jsonText: String,
        nowMs: Long
    ): CapturedHttpPlayurlCall? {
        if (bodyObj != null) {
            val bound = bodyToCapturedCall.remove(bodyObj)
            if (bound != null) {
                synchronized(recentCallsLock) {
                    recentCapturedCalls.remove(bound)
                    pruneExpiredHttpCallsLocked(nowMs)
                }
                requestToCapturedCall.remove(bound.request)
                val ageMs = nowMs - bound.capturedAtMs
                if (ageMs in 0L..HTTP_CALL_TTL_MS) {
                    return bound
                }
                return null
            }
        }
        val respIds = extractJsonPlayurlIdentifiers(jsonText)
        return synchronized(recentCallsLock) {
            pruneExpiredHttpCallsLocked(nowMs)
            if (recentCapturedCalls.isEmpty()) return@synchronized null

            // 1. Prefer an exact identifier match (cid / ep_id / avid / bvid / room_id) with zero conflicts
            val exactIdx = recentCapturedCalls.indexOfLast { cand ->
                !conflictsHttpPlayurlIdentifiers(cand.ids, respIds) &&
                    hasExplicitIdentifierMatch(cand.ids, respIds)
            }
            if (exactIdx >= 0) {
                val matched = recentCapturedCalls.removeAt(exactIdx)
                requestToCapturedCall.remove(matched.request)
                return@synchronized matched
            }

            // 2. Never blindly pop when a specific ResponseBody was passed without binding/ID match,
            //    or when multiple concurrent calls are in flight without an explicit ID match.
            if (bodyObj != null || recentCapturedCalls.size > 1) {
                return@synchronized null
            }

            val only = recentCapturedCalls.first()
            if (conflictsHttpPlayurlIdentifiers(only.ids, respIds)) {
                return@synchronized null
            }
            recentCapturedCalls.removeFirst()
            requestToCapturedCall.remove(only.request)
            only
        }
    }

    internal fun bindResponseBodyPlayurlCall(
        responseObj: Any?,
        bodyObj: Any?,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (!RemoteClient.getCachedConfig().enabled || responseObj == null || bodyObj == null) return false
        val respReq = runCatching { invokeZeroArgAccessible(responseObj, "request") }.getOrNull()
        // 仅读取绑定而不提前移除 requestToCapturedCall/recentCapturedCalls：
        // OkHttp BridgeInterceptor 对 gzip 响应会先后对底层原始 body 与解压包装 body 两次调用 response.body()，
        // 真正读取 JSON 消费时再由 consumeMatchingHttpCaller 统一弹出
        val matched = if (respReq != null) {
            requestToCapturedCall[respReq] ?: run {
                val respUrl = runCatching { invokeZeroArgAccessible(respReq, "url")?.toString() }.getOrNull()
                if (respUrl != null) {
                    synchronized(recentCallsLock) {
                        pruneExpiredHttpCallsLocked(nowMs)
                        recentCapturedCalls.lastOrNull { it.url == respUrl }
                    }
                } else null
            }
        } else null
        if (matched != null && (nowMs - matched.capturedAtMs) in 0L..HTTP_CALL_TTL_MS) {
            bodyToCapturedCall[bodyObj] = matched
            return true
        }
        return false
    }

    internal fun inspectHttpPlayinfoJsonIfEnabled(
        text: String?,
        allowRefreshCallback: Boolean,
        nowMs: Long = System.currentTimeMillis(),
        bodyObj: Any? = null
    ): Boolean {
        if (!RemoteClient.getCachedConfig().enabled) return false
        if (text == null || inPlayinfoInspect.get() == true || (allowRefreshCallback && inHttpRefresh.get() == true)) {
            return false
        }
        if (!fastLooksLikePlayinfoJson(text)) return false
        inPlayinfoInspect.set(true)
        return try {
            val recentCaller = if (allowRefreshCallback) consumeMatchingHttpCaller(bodyObj, text, nowMs) else null
            val recentRefreshCb = recentCaller?.let { buildHttpRefreshCallback(it) }
            PlayinfoRegistry.ingestJson(
                text,
                sourceUrl = recentCaller?.url.orEmpty(),
                refreshCallback = recentRefreshCb,
                refreshSource = PlayinfoRegistry.RefreshSource.HTTP
            ).isNotEmpty()
        } catch (_: Throwable) {
            false
        } finally {
            inPlayinfoInspect.set(false)
        }
    }

    internal fun captureHttpPlayurlCallIfEnabled(
        client: Any?,
        req: Any?,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (!RemoteClient.getCachedConfig().enabled) return false
        if (client == null || req == null || inHttpRefresh.get() == true) return false
        val methodStr = runCatching { invokeZeroArgAccessible(req, "method")?.toString() }.getOrNull()
        val urlStr = runCatching { invokeZeroArgAccessible(req, "url")?.toString() }.getOrNull()
        if (urlStr == null || !isPlayurlApiUrl(urlStr)) return false
        val isGet = methodStr.equals("GET", ignoreCase = true)
        val isReplayablePlayviewPost = methodStr.equals("POST", ignoreCase = true) &&
            (BiliAcceleratorCore.parseUri(urlStr)?.path?.contains("/playview", ignoreCase = true) == true) &&
            run {
                val body = runCatching { invokeZeroArgAccessible(req, "body") }.getOrNull()
                val isOneShot = body?.let { runCatching { invokeZeroArgAccessible(it, "isOneShot") as? Boolean }.getOrNull() }
                isOneShot != true
            }
        if (isGet || isReplayablePlayviewPost) {
            val captured = CapturedHttpPlayurlCall(client, req, urlStr, nowMs, extractUrlPlayurlIdentifiers(urlStr))
            requestToCapturedCall[req] = captured
            synchronized(recentCallsLock) {
                pruneExpiredHttpCallsLocked(nowMs)
                recentCapturedCalls.addLast(captured)
                pruneExpiredHttpCallsLocked(nowMs)
            }
            return true
        }
        return false
    }

    private fun hookPlayViewReplies(module: XposedModule, classLoader: ClassLoader): Boolean {
        var anyHooked = false
        for (className in PLAY_VIEW_REPLY_CLASSES) {
            val replyClass = try {
                classLoader.loadClass(className)
            } catch (_: Throwable) {
                null
            } ?: continue

            val newlyAdded = synchronized(hookedClasses) { hookedClasses.add(replyClass) }
            if (!newlyAdded) {
                anyHooked = true
                continue
            }

            try {
                val parseFromMethods = replyClass.declaredMethods.filter { m ->
                    m.name == "parseFrom" &&
                        Modifier.isStatic(m.modifiers) &&
                        replyClass.isAssignableFrom(m.returnType)
                }
                for (m in parseFromMethods) {
                    module.hook(m).intercept { chain ->
                        if (!RemoteClient.getCachedConfig().enabled) {
                            RemoteClient.refreshConfigAsyncIfStale()
                            return@intercept chain.proceed()
                        }
                        val reply = chain.proceed()
                        inspectPlayViewReplyIfEnabled(reply, sourceTag = className)
                        reply
                    }
                }
                if (parseFromMethods.isNotEmpty()) {
                    anyHooked = true
                    HookStatusTracker.recordStatus("moss_playview", className)
                    Log.i(TAG, "Hooked ${parseFromMethods.size} parseFrom methods on $className")
                }
            } catch (t: Throwable) {
                Log.d(TAG, "Failed to hook parseFrom on $className: ${t.message}")
            }
        }
        return anyHooked
    }

    internal fun attachFuturePlayViewListener(
        futureObj: Any?,
        executor: Executor = Executor { runnable -> runnable.run() },
        refreshCallback: PlayinfoRefreshCallback? = null
    ): Boolean {
        if (!RemoteClient.getCachedConfig().enabled) return false
        if (futureObj !is Future<*> || inGrpcRefresh.get() == true) return false
        return runCatching {
            val addListener = futureObj.javaClass.getMethod("addListener", Runnable::class.java, Executor::class.java)
            if (!addListener.isAccessible) {
                runCatching { addListener.isAccessible = true }
            }
            addListener.invoke(
                futureObj,
                Runnable {
                    if (!RemoteClient.getCachedConfig().enabled) return@Runnable
                    val doneVal = runCatching { futureObj.get() }.getOrNull()
                    if (doneVal != null && looksLikePlayViewObject(doneVal)) {
                        inspectPlayViewReplyIfEnabled(
                            doneVal,
                            sourceTag = "grpc-future",
                            refreshCallback = refreshCallback
                        )
                    }
                },
                executor
            )
            true
        }.getOrDefault(false)
    }

    internal fun wrapAsyncStreamObserver(
        streamObserverClass: Class<*>,
        origObserver: Any?,
        classLoader: ClassLoader = streamObserverClass.classLoader ?: MossGrpcHook::class.java.classLoader,
        refreshCallback: PlayinfoRefreshCallback? = null
    ): Any? {
        if (!RemoteClient.getCachedConfig().enabled) return null
        if (origObserver == null || !streamObserverClass.isInstance(origObserver) || inGrpcRefresh.get() == true) {
            return null
        }
        return runCatching {
            Proxy.newProxyInstance(
                streamObserverClass.classLoader ?: classLoader,
                arrayOf(streamObserverClass)
            ) { _, method, proxyArgs ->
                if (method.name == "onNext" && proxyArgs != null && proxyArgs.isNotEmpty() && RemoteClient.getCachedConfig().enabled) {
                    val value = proxyArgs[0]
                    if (value != null && looksLikePlayViewObject(value)) {
                        inspectPlayViewReplyIfEnabled(
                            value,
                            sourceTag = "grpc-async",
                            refreshCallback = refreshCallback
                        )
                    }
                }
                if (!method.isAccessible) {
                    runCatching { method.isAccessible = true }
                }
                try {
                    method.invoke(origObserver, *(proxyArgs ?: emptyArray()))
                } catch (ite: InvocationTargetException) {
                    throw ite.targetException ?: ite
                }
            }
        }.getOrNull()
    }

    private val KNOWN_GRPC_CHANNEL_CLASSES = listOf(
        "io.grpc.internal.ManagedChannelImpl",
        "io.grpc.internal.ManagedChannelImpl\$RealChannel",
        "io.grpc.ClientInterceptors\$InterceptorChannel",
        "io.grpc.internal.ManagedChannelOrphanWrapper",
        "io.grpc.internal.ForwardingManagedChannel"
    )

    internal fun isPlayViewMethodDescriptor(methodDesc: Any?): Boolean {
        if (methodDesc == null) return false
        val fullMethodName = runCatching {
            invokeZeroArgAccessible(methodDesc, "getFullMethodName")?.toString()
        }.getOrNull().orEmpty()
        return fullMethodName.contains("PlayView", ignoreCase = true) ||
            fullMethodName.contains("PlayURL", ignoreCase = true) ||
            fullMethodName.contains("RoomPlayInfo", ignoreCase = true) ||
            (fullMethodName.contains("xroom", ignoreCase = true) && fullMethodName.contains("PlayInfo", ignoreCase = true))
    }

    internal fun recordClientCallMetaForTesting(
        clientCall: Any,
        channel: Any,
        methodDesc: Any,
        callOptions: Any
    ) {
        if (isPlayViewMethodDescriptor(methodDesc)) {
            clientCallToMeta[clientCall] = CapturedGrpcCallMeta(channel, methodDesc, callOptions)
        }
    }

    internal fun resolveGrpcRefreshCallbackFromArgs(
        blockingMethod: Method?,
        args: List<Any?>
    ): PlayinfoRefreshCallback? {
        if (blockingMethod == null) return null
        if (args.size >= 4) {
            return buildGrpcRefreshCallback(blockingMethod, args)
        }
        if (args.size >= 2) {
            val clientCall = args[0] ?: return null
            val reqMsg = args[1] ?: return null
            val meta = clientCallToMeta.remove(clientCall) ?: return null
            return buildGrpcRefreshCallback(
                blockingMethod,
                listOf(meta.channel, meta.methodDesc, meta.callOptions, reqMsg)
            )
        }
        return null
    }

    private fun hookChannelNewCall(module: XposedModule, channelClass: Class<*>?) {
        if (channelClass == null || Modifier.isAbstract(channelClass.modifiers)) return
        val newlyAdded = synchronized(hookedClasses) { hookedClasses.add(channelClass) }
        if (!newlyAdded) return
        runCatching {
            var cls: Class<*>? = channelClass
            while (cls != null && cls != Any::class.java) {
                for (m in cls.declaredMethods) {
                    if (m.name == "newCall" &&
                        !Modifier.isAbstract(m.modifiers) &&
                        m.parameterTypes.size == 2
                    ) {
                        val shouldHook = synchronized(hookedMethods) { hookedMethods.add(m) }
                        if (!shouldHook) continue
                        runCatching {
                            module.hook(m).intercept { chain ->
                                val clientCall = chain.proceed()
                                if (clientCall != null &&
                                    RemoteClient.getCachedConfig().enabled &&
                                    inGrpcRefresh.get() != true
                                ) {
                                    val channel = chain.thisObject
                                    val methodDesc = chain.args.getOrNull(0)
                                    val callOptions = chain.args.getOrNull(1)
                                    if (channel != null && methodDesc != null && callOptions != null &&
                                        isPlayViewMethodDescriptor(methodDesc)
                                    ) {
                                        clientCallToMeta[clientCall] = CapturedGrpcCallMeta(channel, methodDesc, callOptions)
                                    }
                                }
                                clientCall
                            }
                        }
                    }
                }
                cls = cls.superclass
            }
        }
    }

    private fun hookGrpcClientCalls(module: XposedModule, classLoader: ClassLoader): Boolean {
        val clientCallsClass = try {
            classLoader.loadClass("io.grpc.stub.ClientCalls")
        } catch (_: Throwable) {
            null
        } ?: return false

        val newlyAdded = synchronized(hookedClasses) { hookedClasses.add(clientCallsClass) }
        if (!newlyAdded) return true

        var anyHooked = false
        try {
            val channelInterfaceClass = runCatching { classLoader.loadClass("io.grpc.Channel") }.getOrNull()
            for (chName in KNOWN_GRPC_CHANNEL_CLASSES) {
                runCatching { classLoader.loadClass(chName) }.getOrNull()?.let { hookChannelNewCall(module, it) }
            }
            val abstractStubClass = runCatching { classLoader.loadClass("io.grpc.stub.AbstractStub") }.getOrNull()
            if (abstractStubClass != null && synchronized(hookedClasses) { hookedClasses.add(abstractStubClass) }) {
                for (ctor in abstractStubClass.declaredConstructors) {
                    if (synchronized(hookedConstructors) { hookedConstructors.add(ctor) }) {
                        runCatching {
                            module.hook(ctor).intercept { chain ->
                                val channelArg = chain.args.firstOrNull { arg ->
                                    arg != null && (channelInterfaceClass == null || channelInterfaceClass.isInstance(arg))
                                }
                                if (channelArg != null) {
                                    hookChannelNewCall(module, channelArg.javaClass)
                                }
                                chain.proceed()
                            }
                        }
                    }
                }
            }

            val methods = (clientCallsClass.declaredMethods + clientCallsClass.methods).distinct()
            val blockingUnaryMethod = methods.firstOrNull {
                it.name == "blockingUnaryCall" && it.parameterTypes.size == 4
            }
            val directExecutor = Executor { runnable -> runnable.run() }
            val streamObserverClass = runCatching { classLoader.loadClass("io.grpc.stub.StreamObserver") }.getOrNull()

            for (m in methods) {
                if (m.name == "blockingUnaryCall") {
                    if (!synchronized(hookedMethods) { hookedMethods.add(m) }) continue
                    module.hook(m).intercept { chain ->
                        if (!RemoteClient.getCachedConfig().enabled) {
                            RemoteClient.refreshConfigAsyncIfStale()
                            return@intercept chain.proceed()
                        }
                        if (chain.args.size >= 4) {
                            chain.args.getOrNull(0)?.let { hookChannelNewCall(module, it.javaClass) }
                        }
                        val res = chain.proceed()
                        if (RemoteClient.getCachedConfig().enabled && res != null && inGrpcRefresh.get() != true && looksLikePlayViewObject(res)) {
                            val refreshCb = resolveGrpcRefreshCallbackFromArgs(blockingUnaryMethod ?: m, chain.args)
                            inspectPlayViewReplyIfEnabled(res, sourceTag = "grpc-blocking", refreshCallback = refreshCb)
                        }
                        res
                    }
                    anyHooked = true
                } else if (m.name == "futureUnaryCall") {
                    if (!synchronized(hookedMethods) { hookedMethods.add(m) }) continue
                    module.hook(m).intercept { chain ->
                        if (!RemoteClient.getCachedConfig().enabled) {
                            RemoteClient.refreshConfigAsyncIfStale()
                            return@intercept chain.proceed()
                        }
                        val refreshCb = resolveGrpcRefreshCallbackFromArgs(blockingUnaryMethod, chain.args)
                        val futureObj = chain.proceed()
                        attachFuturePlayViewListener(futureObj, directExecutor, refreshCallback = refreshCb)
                        futureObj
                    }
                    anyHooked = true
                } else if (m.name == "asyncUnaryCall" && streamObserverClass != null && m.parameterTypes.lastOrNull() == streamObserverClass) {
                    if (!synchronized(hookedMethods) { hookedMethods.add(m) }) continue
                    module.hook(m).intercept { chain ->
                        if (!RemoteClient.getCachedConfig().enabled) {
                            RemoteClient.refreshConfigAsyncIfStale()
                            return@intercept chain.proceed()
                        }
                        val args = chain.args
                        val observerIdx = args.lastIndex
                        val origObserver = args.getOrNull(observerIdx)
                        val refreshCb = resolveGrpcRefreshCallbackFromArgs(blockingUnaryMethod, args)
                        val proxyObserver = wrapAsyncStreamObserver(
                            streamObserverClass,
                            origObserver,
                            classLoader,
                            refreshCallback = refreshCb
                        )
                        if (proxyObserver != null) {
                            val newArgs = args.toTypedArray().apply { this[observerIdx] = proxyObserver }
                            return@intercept chain.proceed(newArgs)
                        }
                        chain.proceed()
                    }
                    anyHooked = true
                }
            }
            if (anyHooked) {
                HookStatusTracker.recordStatus("moss_grpc_calls", "io.grpc.stub.ClientCalls")
                Log.i(TAG, "Hooked io.grpc.stub.ClientCalls for PlayView inspection & proactive refresh")
            }
        } catch (t: Throwable) {
            Log.d(TAG, "Failed to hook io.grpc.stub.ClientCalls: ${t.message}")
        }
        return anyHooked
    }

    internal fun buildGrpcRefreshCallback(method: Method, args: List<Any?>): PlayinfoRefreshCallback? {
        if (args.size < 4) return null
        val channel = args[0] ?: return null
        val methodDesc = args[1] ?: return null
        val rawCallOptions = args[2] ?: return null
        val reqMsg = args[3] ?: return null
        if (!isPlayViewMethodDescriptor(methodDesc)) {
            return null
        }

        return PlayinfoRefreshCallback {
            if (!RemoteClient.getCachedConfig().enabled) return@PlayinfoRefreshCallback false
            if (inGrpcRefresh.get() == true) return@PlayinfoRefreshCallback false
            inGrpcRefresh.set(true)
            try {
                val freshOptions = runCatching {
                    val withDeadlineAfter = rawCallOptions.javaClass.getMethod(
                        "withDeadlineAfter",
                        Long::class.javaPrimitiveType,
                        TimeUnit::class.java
                    ).apply {
                        if (!isAccessible) runCatching { isAccessible = true }
                    }
                    withDeadlineAfter.invoke(rawCallOptions, 10L, TimeUnit.SECONDS)
                }.getOrElse { rawCallOptions }
                if (!method.isAccessible) {
                    runCatching { method.isAccessible = true }
                }
                val freshReply = method.invoke(null, channel, methodDesc, freshOptions, reqMsg) ?: return@PlayinfoRefreshCallback false
                val tracks = PlayinfoRegistry.ingestPlayViewReply(freshReply, sourceTag = "grpc-refresh")
                tracks.isNotEmpty()
            } catch (_: Throwable) {
                false
            } finally {
                inGrpcRefresh.set(false)
            }
        }
    }

    private fun hookHttpPlayinfo(module: XposedModule, classLoader: ClassLoader): Boolean {
        var anyHooked = false

        // 1. OkHttp ResponseBody.string() + ResponseBody.bytes() + Response.body() + OkHttpClient.newCall()
        val responseBodyClass = runCatching { classLoader.loadClass("okhttp3.ResponseBody") }.getOrNull()
        if (responseBodyClass != null && synchronized(hookedClasses) { hookedClasses.add(responseBodyClass) }) {
            runCatching {
                val strMethod = responseBodyClass.getDeclaredMethod("string")
                if (synchronized(hookedMethods) { hookedMethods.add(strMethod) }) {
                    module.hook(strMethod).intercept { chain ->
                        if (!RemoteClient.getCachedConfig().enabled) {
                            RemoteClient.refreshConfigAsyncIfStale()
                            return@intercept chain.proceed()
                        }
                        val text = chain.proceed() as? String
                        inspectHttpPlayinfoJsonIfEnabled(
                            text,
                            allowRefreshCallback = true,
                            bodyObj = chain.thisObject
                        )
                        text
                    }
                    anyHooked = true
                }
            }
            runCatching {
                val bytesMethod = responseBodyClass.getDeclaredMethod("bytes")
                if (synchronized(hookedMethods) { hookedMethods.add(bytesMethod) }) {
                    module.hook(bytesMethod).intercept { chain ->
                        if (!RemoteClient.getCachedConfig().enabled) {
                            RemoteClient.refreshConfigAsyncIfStale()
                            return@intercept chain.proceed()
                        }
                        val rawBytes = chain.proceed() as? ByteArray
                        if (rawBytes != null && rawBytes.size in 128..2_000_000) {
                            var start = 0
                            if (rawBytes.size >= 3 &&
                                rawBytes[0] == 0xEF.toByte() &&
                                rawBytes[1] == 0xBB.toByte() &&
                                rawBytes[2] == 0xBF.toByte()
                            ) {
                                start = 3
                            }
                            while (start < minOf(rawBytes.size, 16) && rawBytes[start].toInt().toChar().isWhitespace()) {
                                start++
                            }
                            if (start < rawBytes.size && rawBytes[start] == '{'.code.toByte()) {
                                val text = String(rawBytes, start, rawBytes.size - start, Charsets.UTF_8)
                                inspectHttpPlayinfoJsonIfEnabled(
                                    text,
                                    allowRefreshCallback = true,
                                    bodyObj = chain.thisObject
                                )
                            }
                        }
                        rawBytes
                    }
                    anyHooked = true
                }
            }
        }

        val responseClass = runCatching { classLoader.loadClass("okhttp3.Response") }.getOrNull()
        if (responseClass != null && synchronized(hookedClasses) { hookedClasses.add(responseClass) }) {
            runCatching {
                val bodyMethod = responseClass.getDeclaredMethod("body")
                if (synchronized(hookedMethods) { hookedMethods.add(bodyMethod) }) {
                    module.hook(bodyMethod).intercept { chain ->
                        val bodyObj = chain.proceed()
                        if (bodyObj != null && RemoteClient.getCachedConfig().enabled) {
                            bindResponseBodyPlayurlCall(chain.thisObject, bodyObj)
                        }
                        bodyObj
                    }
                    anyHooked = true
                }
            }
        }

        val okClientClass = runCatching { classLoader.loadClass("okhttp3.OkHttpClient") }.getOrNull()
        val reqClass = runCatching { classLoader.loadClass("okhttp3.Request") }.getOrNull()
        if (okClientClass != null && reqClass != null && synchronized(hookedClasses) { hookedClasses.add(okClientClass) }) {
            runCatching {
                val newCallMethod = okClientClass.getDeclaredMethod("newCall", reqClass)
                if (synchronized(hookedMethods) { hookedMethods.add(newCallMethod) }) {
                    module.hook(newCallMethod).intercept { chain ->
                        if (RemoteClient.getCachedConfig().enabled) {
                            captureHttpPlayurlCallIfEnabled(chain.thisObject, chain.args.firstOrNull())
                        } else {
                            RemoteClient.refreshConfigAsyncIfStale()
                        }
                        chain.proceed()
                    }
                    anyHooked = true
                }
            }
        }

        // 2. org.json.JSONObject(String) 兜底（覆盖 Cronet / HttpURLConnection 等解析路径）
        val jsonObjectClass = runCatching { classLoader.loadClass("org.json.JSONObject") }.getOrNull()
        if (jsonObjectClass != null && synchronized(hookedClasses) { hookedClasses.add(jsonObjectClass) }) {
            runCatching {
                val ctor = jsonObjectClass.getConstructor(String::class.java)
                module.hook(ctor).intercept { chain ->
                    if (!RemoteClient.getCachedConfig().enabled) {
                        RemoteClient.refreshConfigAsyncIfStale()
                        return@intercept chain.proceed()
                    }
                    val jsonStr = chain.args.firstOrNull() as? String
                    val obj = chain.proceed()
                    inspectHttpPlayinfoJsonIfEnabled(jsonStr, allowRefreshCallback = false)
                    obj
                }
                anyHooked = true
            }
        }

        if (anyHooked) {
            HookStatusTracker.recordStatus("http_playinfo", "OkHttp/JSONObject")
        }
        return anyHooked
    }

    private fun parseEpochSeconds(raw: String?): Long? {
        val v = raw?.trim()?.toLongOrNull() ?: return null
        if (v <= 0L) return null
        return if (v >= 10_000_000_000L) v / 1000L else v
    }

    /**
     * 检查捕获的 HTTP playurl 请求是否仍处于签名有效窗口内，避免重放带过期 ts/sign 或 WBI wts/w_rid 的旧请求触发 403/412。
     */
    internal fun isCapturedHttpRequestFreshForReplay(
        url: String,
        capturedAtMs: Long,
        nowMs: Long = clockMs()
    ): Boolean {
        val parsed = BiliAcceleratorCore.parseUri(url) ?: return false
        val wtsSec = parseEpochSeconds(parsed.queryParam("wts"))
        val tsSec = parseEpochSeconds(parsed.queryParam("ts"))
        val signedTsSec = wtsSec ?: tsSec
        val hasSignature = !parsed.queryParam("sign").isNullOrBlank() ||
            !parsed.queryParam("w_rid").isNullOrBlank()
        if (signedTsSec != null) {
            val nowSec = nowMs / 1000L
            val ageSec = nowSec - signedTsSec
            return ageSec in -SIGNED_HTTP_MAX_FUTURE_SKEW_SEC..SIGNED_HTTP_REPLAY_MAX_AGE_SEC
        }
        if (hasSignature) {
            val ageMs = nowMs - capturedAtMs
            return ageMs in 0L..SIGNED_HTTP_REPLAY_MAX_AGE_MS
        }
        return true
    }

    private fun buildHttpRefreshCallback(caller: CapturedHttpPlayurlCall): PlayinfoRefreshCallback {
        val invalidated = AtomicBoolean(false)
        return PlayinfoRefreshCallback {
            if (!RemoteClient.getCachedConfig().enabled) return@PlayinfoRefreshCallback false
            if (invalidated.get()) return@PlayinfoRefreshCallback false
            if (!isCapturedHttpRequestFreshForReplay(caller.url, caller.capturedAtMs, clockMs())) {
                invalidated.set(true)
                return@PlayinfoRefreshCallback false
            }
            if (inHttpRefresh.get() == true) return@PlayinfoRefreshCallback false
            inHttpRefresh.set(true)
            try {
                val newCall = caller.client.javaClass.methods.firstOrNull {
                    it.name == "newCall" && it.parameterTypes.size == 1 && it.parameterTypes[0].isInstance(caller.request)
                } ?: return@PlayinfoRefreshCallback false
                if (!newCall.isAccessible) {
                    runCatching { newCall.isAccessible = true }
                }
                val callObj = newCall.invoke(caller.client, caller.request) ?: return@PlayinfoRefreshCallback false
                val respObj = invokeZeroArgAccessible(callObj, "execute") ?: return@PlayinfoRefreshCallback false
                try {
                    val statusCode = runCatching {
                        (invokeZeroArgAccessible(respObj, "code") as? Number)?.toInt()
                    }.getOrNull()
                    if (statusCode == 401 || statusCode == 403 || statusCode == 412) {
                        invalidated.set(true)
                        return@PlayinfoRefreshCallback false
                    }
                    val isSuccessful = runCatching {
                        invokeZeroArgAccessible(respObj, "isSuccessful") as? Boolean
                    }.getOrNull() ?: true
                    if (!isSuccessful) return@PlayinfoRefreshCallback false
                    val bodyObj = invokeZeroArgAccessible(respObj, "body") ?: return@PlayinfoRefreshCallback false
                    val bodyText = invokeZeroArgAccessible(bodyObj, "string") as? String
                        ?: return@PlayinfoRefreshCallback false
                    val apiCode = JSON_CODE_REGEX.find(bodyText)?.groupValues?.getOrNull(1)?.toIntOrNull()
                    if (apiCode == -3 || apiCode == -101 || apiCode == -403 || apiCode == -412) {
                        invalidated.set(true)
                        return@PlayinfoRefreshCallback false
                    }
                    PlayinfoRegistry.ingestJson(
                        bodyText,
                        sourceUrl = caller.url,
                        refreshSource = PlayinfoRegistry.RefreshSource.HTTP
                    ).isNotEmpty()
                } finally {
                    runCatching { invokeZeroArgAccessible(respObj, "close") }
                }
            } catch (_: Throwable) {
                false
            } finally {
                inHttpRefresh.set(false)
            }
        }
    }

    internal fun fastLooksLikePlayinfoJson(text: String): Boolean {
        if (text.length !in 128..2_000_000) return false
        if (text.startsWith("#EXTM3U", ignoreCase = true)) return false
        val trimmedStart = text.indexOf('{')
        if (trimmedStart !in 0..16) return false
        val hasTrackField = text.contains("\"dash\"") || text.contains("\"durl\"") ||
            text.contains("\"support_formats\"") || text.contains("\"video_info\"") ||
            text.contains("\"vod_info\"") || text.contains("\"stream_list\"") ||
            (text.contains("\"playurl_info\"") && text.contains("\"url_info\"")) ||
            (text.contains("\"base_url\"") && text.contains("\"url_info\""))
        if (!hasTrackField) return false
        return text.contains("bilivideo") || text.contains("bstarstatic") ||
            text.contains("akamaized") || text.contains("upgcxcode") ||
            text.contains("mountaintoys") || text.contains("szbdyd") ||
            text.contains("nexusedgeio") || text.contains("ahdohpiechei") ||
            text.contains("mcdn") || text.contains("smtcdns") ||
            text.contains("xycdn") || text.contains("hdslb") ||
            text.contains("live-bvc") || text.contains("live-stream") ||
            text.contains("live-flv") || text.contains("xy_usource") ||
            text.contains("is_drm") || text.contains("drm_tech_type") ||
            text.contains("drm_type") || text.contains("is_preview") ||
            text.contains("trial_info") || text.contains("watch_time_limit")
    }

    internal fun isPlayurlApiUrl(url: String): Boolean {
        if (!url.startsWith("http", ignoreCase = true)) return false
        val parsed = BiliAcceleratorCore.parseUri(url) ?: return false
        val host = BiliAcceleratorCore.normalizeHost(parsed.host)
        val isBiliApiHost = host == "bilibili.com" || host.endsWith(".bilibili.com") ||
            host == "biliapi.net" || host.endsWith(".biliapi.net") ||
            host == "biliapi.com" || host.endsWith(".biliapi.com") ||
            host == "biliintl.com" || host.endsWith(".biliintl.com") ||
            host == "bilibili.tv" || host.endsWith(".bilibili.tv")
        return isBiliApiHost && (
            parsed.path.contains("/playurl", ignoreCase = true) ||
                parsed.path.contains("/playview", ignoreCase = true) ||
                parsed.path.contains("getRoomPlayInfo", ignoreCase = true) ||
                parsed.path.contains("/roomplayinfo", ignoreCase = true) ||
                parsed.path.contains("/room/v1/room/playurl", ignoreCase = true)
            )
    }

    internal fun looksLikePlayViewObject(obj: Any): Boolean {
        val name = obj.javaClass.name
        return name.contains("PlayView", ignoreCase = true) || name.contains("PlayURL", ignoreCase = true) ||
            name.contains("RoomPlayInfo", ignoreCase = true) ||
            (name.contains(".live.", ignoreCase = true) && name.contains("PlayInfo", ignoreCase = true))
    }

    internal fun shouldIntercept(config: AcceleratorConfig, result: Any?): Boolean {
        return config.enabled && config.blockPcdn && config.enableMossHook && result != null
    }

    internal fun convertNumberToTfOne(returnType: Class<*>, result: Number): Any {
        return when {
            returnType == java.lang.Long.TYPE || returnType == java.lang.Long::class.java || result is Long -> 1L
            returnType == java.lang.Integer.TYPE || returnType == java.lang.Integer::class.java || result is Int -> 1
            returnType == java.lang.Short.TYPE || returnType == java.lang.Short::class.java || result is Short -> 1.toShort()
            returnType == java.lang.Byte.TYPE || returnType == java.lang.Byte::class.java || result is Byte -> 1.toByte()
            returnType == java.lang.Float.TYPE || returnType == java.lang.Float::class.java || result is Float -> 1.0f
            returnType == java.lang.Double.TYPE || returnType == java.lang.Double::class.java || result is Double -> 1.0
            result is BigDecimal -> BigDecimal.ONE
            result is BigInteger -> BigInteger.ONE
            else -> 1
        }
    }
}
