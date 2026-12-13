package io.github.jh_mmm.biliaccelerator

import io.github.jh_mmm.biliaccelerator.btr.BtrChunkEngine
import io.github.jh_mmm.biliaccelerator.btr.BtrLiveCore
import io.github.jh_mmm.biliaccelerator.btr.BtrLiveEngine
import io.github.jh_mmm.biliaccelerator.btr.BtrLiveHostPool
import io.github.jh_mmm.biliaccelerator.btr.BtrLocalProxyServer
import io.github.jh_mmm.biliaccelerator.btr.BtrSessionManager
import io.github.jh_mmm.biliaccelerator.btr.LiveSegment
import io.github.jh_mmm.biliaccelerator.btr.PlayerConcurrencySink
import io.github.jh_mmm.biliaccelerator.btr.SessionBanList
import io.github.jh_mmm.biliaccelerator.core.AcceleratorConfig
import io.github.jh_mmm.biliaccelerator.core.AutoVodRouter
import io.github.jh_mmm.biliaccelerator.core.BiliAcceleratorCore
import io.github.jh_mmm.biliaccelerator.core.PlayinfoRefreshCallback
import io.github.jh_mmm.biliaccelerator.core.PlayinfoRegistry
import io.github.jh_mmm.biliaccelerator.core.PlayinfoTrackEntry
import io.github.jh_mmm.biliaccelerator.core.RewriteResult
import io.github.jh_mmm.biliaccelerator.hook.MossGrpcHook
import io.github.jh_mmm.biliaccelerator.hook.NetworkSecurityHook
import io.github.jh_mmm.biliaccelerator.hook.PlayerHook
import io.github.jh_mmm.biliaccelerator.hook.RemoteClient
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.BufferedSink
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.net.ServerSocket
import java.net.URLEncoder
import java.util.Collections
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class ReferenceAuditFixesTest {

    @Before
    fun setUp() {
        AutoVodRouter.resetForTesting()
        PlayinfoRegistry.resetForTesting()
        MossGrpcHook.resetPlayinfoCaptureForTesting()
        BtrLiveEngine.clearCache()
        RemoteClient.setCachedConfigForTesting(AcceleratorConfig(enabled = true), System.currentTimeMillis())
    }

    @After
    fun tearDown() {
        AutoVodRouter.resetForTesting()
        PlayinfoRegistry.resetForTesting()
        MossGrpcHook.resetPlayinfoCaptureForTesting()
        BtrLiveEngine.clearCache()
        BtrLocalProxyServer.stop()
        RemoteClient.setCachedConfigForTesting(AcceleratorConfig(enabled = true), 0L)
    }

    // =========================================================================
    // 1. Core URL Rewriting, Config Normalization & Signal Detection
    // =========================================================================

    @Test
    fun testCoreRewriteProxyGuardCleanHostLivePcdnAndConfigClamping() {
        // 1. Already-proxied URL with a DIFFERENT proxy host + forceUpos=true must NOT be re-wrapped or overwritten
        val otherProxyWrapped =
            "https://proxy-tf-all-tx.bilivideo.com/?url=" +
                URLEncoder.encode("https://xy123.mcdn.bilivideo.cn/upgcxcode/1/2/3.m4s?os=mcdn", "UTF-8")
        val cfgWsForce = AcceleratorConfig(
            enabled = true,
            proxyHost = "proxy-tf-all-ws.bilivideo.com",
            forceUpos = true,
            proxyMcdn = true,
            blockPcdn = true
        )
        val proxyRes = BiliAcceleratorCore.rewriteUrl(otherProxyWrapped, cfgWsForce)
        assertFalse("Already-proxied URL from another proxy host must not be rewritten", proxyRes.changed)
        assertEquals("already-proxied", proxyRes.reason)
        assertEquals(otherProxyWrapped, proxyRes.finalUrl)

        // 2. cleanHost strips ?query and #fragment BEFORE user@
        assertEquals("cdn.example.com", BiliAcceleratorCore.cleanHost("https://cdn.example.com?email=a@b.com"))
        assertEquals("cdn.example.com", BiliAcceleratorCore.cleanHost("https://cdn.example.com#frag@other.com"))
        assertEquals("cdn.example.com", BiliAcceleratorCore.cleanHost("https://user:pass@cdn.example.com/path?x=a@b"))

        // 3. Bare mcdn.bilivideo.cn matched by isMcdnHost
        assertTrue(BiliAcceleratorCore.isMcdnHost("mcdn.bilivideo.cn"))
        assertTrue(BiliAcceleratorCore.isMcdnHost("mcdn.bilivideo.com"))

        // 4. smtcdns-wrapped live URL detected by isLiveMediaUrl
        assertTrue(
            BiliAcceleratorCore.isLiveMediaUrl(
                "",
                "https://relay.smtcdns.net/d1--cn-gotcha208.bilivideo.com/room/stream.flv?sign=abc"
            )
        )

        // 5. Live ?os=pcdn and non-upos *302* detected as slow/PCDN in classify & rewriteUrl
        val liveOsPcdn = "https://d1--cn-gotcha01.bilivideo.com/live-bvc/123/live.flv?os=pcdn&expires=1"
        val live302 = "https://cn-sh-302-01.bilivideo.com/live-bvc/123/live.flv?expires=1"
        val clsOsPcdn = BiliAcceleratorCore.classify(liveOsPcdn, AcceleratorConfig(enabled = true, blockPcdn = true))
        val cls302 = BiliAcceleratorCore.classify(live302, AcceleratorConfig(enabled = true, blockPcdn = true))
        assertTrue(clsOsPcdn!!.isPcdn && clsOsPcdn.isSlow)
        assertTrue(cls302!!.isPcdn && cls302.isSlow)
        assertTrue(BiliAcceleratorCore.rewriteUrl(liveOsPcdn, AcceleratorConfig(enabled = true, blockPcdn = true)).isPcdn)
        assertTrue(BiliAcceleratorCore.rewriteUrl(live302, AcceleratorConfig(enabled = true, blockPcdn = true)).isPcdn)

        // 6. Expanded DRM signals
        assertTrue(BiliAcceleratorCore.hasDrmSignal("https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/3.m4s?is_drm=true"))
        assertTrue(BiliAcceleratorCore.hasDrmSignal("https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/3.m4s?has_drm=true"))
        assertTrue(BiliAcceleratorCore.hasDrmSignal("https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/3.m4s?drm=true"))
        assertTrue(BiliAcceleratorCore.hasDrmSignal("https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/3.m4s?enc=cenc"))
        assertTrue(BiliAcceleratorCore.hasDrmSignal("https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/3.m4s?scheme=fairplay"))
        assertTrue(BiliAcceleratorCore.hasDrmSignal("https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/3.m4s?scheme=chinadrm"))

        // 7. normalizeConfig clamps numeric ranges and caps customCdnPool at 32
        val hugePool = (1..45).map { "upos-sz-mirror$it.bilivideo.com" }
        val normalized = BiliAcceleratorCore.normalizeConfig(
            AcceleratorConfig(
                btrConcurrency = 99,
                btrChunkSizeKb = 9999,
                btrCdnPoolSize = 99,
                customCdnPool = hugePool
            )
        )
        assertEquals(16, normalized.btrConcurrency)
        assertEquals(2048, normalized.btrChunkSizeKb)
        assertEquals(32, normalized.btrCdnPoolSize)
        assertEquals(32, normalized.customCdnPool.size)

        val tiny = BiliAcceleratorCore.normalizeConfig(
            AcceleratorConfig(btrConcurrency = 0, btrChunkSizeKb = 16, btrCdnPoolSize = 0)
        )
        assertEquals(2, tiny.btrConcurrency)
        assertEquals(128, tiny.btrChunkSizeKb)
        assertEquals(1, tiny.btrCdnPoolSize)
    }

    // =========================================================================
    // 2. AutoVodRouter Parity & Telemetry Hardening
    // =========================================================================

    @Test
    fun testAutoVodRouterCidAlignmentIncompleteRaceLowKbpsDeliberateCancelAndAll416() {
        val autoCfg = AcceleratorConfig(enabled = true, enableBtr = false, selectionMode = "auto", stallRecovery = true)
        val cosov = "upos-sz-mirrorcosov.bilivideo.com"
        val ali = "upos-sz-mirrorali.bilivideo.com"
        val url = "https://$cosov/upgcxcode/12/34/123456-1-30080.m4s?deadline=1900000000"

        // 1. CID split-brain fix: cidOf(fileKey)="123456" wins over mismatched playinfoTrack.cid=999999
        val mismatchedTrack = PlayinfoTrackEntry(
            pathKey = "/upgcxcode/12/34/123456-1-30080.m4s",
            fileKey = "123456-1-30080.m4s",
            primaryUrl = url,
            backupUrls = listOf("https://$ali/upgcxcode/12/34/123456-1-30080.m4s?deadline=1900000000"),
            deadlineEpochSec = 1900000000L,
            isAudio = false, hasDrm = false, isPreview = false, isEpisode = false,
            cid = 999999L,
            bandwidth = 6_000_000L
        )
        AutoVodRouter.selectVodUrl(url, playinfoTrack = mismatchedTrack, config = autoCfg, nowMs = 1000L)
        val session = AutoVodRouter.getSessionForTesting("123456")
        assertNotNull("Session must be keyed by cidOf(fileKey)=123456", session)
        assertNull("Session must NOT split under mismatched playinfoTrack.cid=999999", AutoVodRouter.getSessionForTesting("999999"))

        // Bare-URL error event lands in the SAME session 123456
        AutoVodRouter.reportTransferError(url, config = autoCfg, nowMs = 1500L)
        assertEquals(1, session!!.failed[cosov])

        // 2. RangeFetchResponse completed=false MUST mark isOk == false even with status=206 and bytes > 0
        val abortedResp = AutoVodRouter.RangeFetchResponse(
            status = 206,
            bytes = AutoVodRouter.RACE_BYTES,
            durationMs = 100L,
            completed = false
        )
        assertFalse("Incomplete/aborted fetch must not be treated as ok", abortedResp.isOk)

        // 3. Single low-kbps reportBandwidthHint must NOT fabricate 10s duration that instantly trips SHORTFALL_MIN_MS
        AutoVodRouter.resetForTesting()
        AutoVodRouter.setSynchronousRaceForTesting(true)
        var raceCount = 0
        AutoVodRouter.configureRangeFetcher { _, _, _, _ ->
            raceCount++
            AutoVodRouter.RangeFetchResponse(status = 206, bytes = AutoVodRouter.RACE_BYTES, durationMs = 200L)
        }
        val lowTrack = mismatchedTrack.copy(cid = 123456L, bandwidth = 4_000_000L)
        AutoVodRouter.selectVodUrl(url, playinfoTrack = lowTrack, config = autoCfg, nowMs = 1000L)
        AutoVodRouter.reportBandwidthHint(kbps = 50, urlOrHost = url, config = autoCfg, nowMs = 2000L)
        assertEquals("Single 50kbps hint must not fabricate 10s shortfall and trigger immediate race", 0, raceCount)

        // 4. Deliberate cancel after 3000ms must NOT trip missedDeadline or increment failures
        val handle = AutoVodRouter.beginInflightRequest(url = url, requiredBps = 4_000_000.0, nowMs = 3000L)!!
        AutoVodRouter.endInflightRequest(
            handle = handle,
            httpStatus = 0,
            loadedBytes = 0L,
            aborted = true,
            deliberateCancel = true,
            config = autoCfg,
            nowMs = 6000L
        )
        val s2 = AutoVodRouter.getSessionForTesting("123456")!!
        assertEquals("Deliberate cancel must not count as failure", 0, s2.failed[cosov] ?: 0)

        // 5. All-416 range race must NOT set 15s NO_SWITCH_COOLDOWN_MS
        AutoVodRouter.configureRangeFetcher { _, _, _, _ ->
            AutoVodRouter.RangeFetchResponse(status = 416, bytes = 0, durationMs = 50L)
        }
        AutoVodRouter.reportPlayerStall(urlOrHost = url, bufferAheadS = 0.0, config = autoCfg, nowMs = 10_000L, immediate = true)
        assertTrue(
            "All-416 race must not set 15s backoff (nextRaceAtMs=${s2.nextRaceAtMs})",
            s2.nextRaceAtMs <= 12_000L
        )
    }

    @Test
    fun testAutoVodRouterBuildTablePreviewDrmStreamListAndMultiTrackRequiredBps() {
        val autoCfg = AcceleratorConfig(enabled = true, enableBtr = false, selectionMode = "auto")
        // 1. Preview container rejected completely
        val previewJson = """
            {"code":0,"data":{"is_preview":1,"dash":{"video":[{"id":80,"bandwidth":5000000,"baseUrl":"https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/333333-1-30080.m4s"}]}}}
        """.trimIndent()
        assertNull("Preview playinfo must return null table", AutoVodRouter.buildTableFromJson(previewJson) { AutoVodRouter.isUsableVodUrl(it, autoCfg) })

        // 2. stream_list + loss_less_item + backup_url_list + per-stream DRM rejection
        val uniteJson = """
            {
              "code": 0,
              "vod_info": {
                "stream_list": [
                  {
                    "stream_info": { "is_drm": true },
                    "dash_video": { "id": 120, "bandwidth": 20000000, "base_url": "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/444444-1-30120.m4s" }
                  },
                  {
                    "stream_info": { "is_drm": false },
                    "dash_video": {
                      "id": 80,
                      "bandwidth": 6000000,
                      "base_url": "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/444444-1-30080.m4s",
                      "backup_url_list": ["https://upos-sz-mirrorali.bilivideo.com/upgcxcode/1/2/444444-1-30080.m4s"]
                    }
                  },
                  {
                    "stream_info": { "is_drm": false },
                    "dash_video": { "id": 64, "bandwidth": 2000000, "base_url": "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/444444-1-30064.m4s" }
                  }
                ],
                "loss_less_item": {
                  "audio": { "id": 30251, "bandwidth": 1200000, "base_url": "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/444444-1-30251.m4s" }
                }
              }
            }
        """.trimIndent()
        val table = AutoVodRouter.buildTableFromJson(uniteJson) { AutoVodRouter.isUsableVodUrl(it, autoCfg) }
        assertNotNull(table)
        assertNull("DRM stream must be excluded from table", table!!.reps["444444-1-30120.m4s"])
        assertNotNull(table.reps["444444-1-30080.m4s"])
        assertTrue(table.reps["444444-1-30080.m4s"]!!.urls.containsKey("upos-sz-mirrorali.bilivideo.com"))
        assertNotNull("loss_less_item audio must be ingested", table.reps["444444-1-30251.m4s"])

        // 3. Multi-track Playinfo ingestion must NOT poison requiredBps with unselected higher bitrate before track selection
        AutoVodRouter.ingestPlayinfoJson(uniteJson, autoCfg)
        val s = AutoVodRouter.getSessionForTesting("444444")!!
        assertFalse("Multi-track playinfo must not pre-set explicit requiredBps before player selects a track", s.hasExplicitRequiredBps)
    }

    // =========================================================================
    // 3. BTR Proxy, SessionManager & ChunkEngine Fixes
    // =========================================================================

    @Test
    fun testBtrProxyRangeParsingBanListCooldownRefreshGuardAndLiveBackupPreservation() {
        // 1. Multi-range & non-numeric Range ignored (200 OK); reversed numeric Range invalid (416)
        val multi = BtrLocalProxyServer.parseRangeHeader("bytes=0-10, 20-30")
        assertFalse(multi.hasRange)
        assertFalse(multi.isInvalid)
        val bogus = BtrLocalProxyServer.parseRangeHeader("bytes=abc-def")
        assertFalse(bogus.hasRange)
        assertFalse(bogus.isInvalid)
        val reversed = BtrLocalProxyServer.parseRangeHeader("bytes=200-100")
        assertTrue(reversed.hasRange)
        assertTrue(reversed.isInvalid)

        // 2. SessionBanList 429 45s cooldown must NOT be shortened by subsequent 500 failure
        val banList = SessionBanList()
        val testUrl = "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/99001.m4s"
        banList.recordHttpFailure(testUrl, "upos-sz-mirrorcos.bilivideo.com", 429)
        banList.recordHttpFailure(testUrl, "upos-sz-mirrorcos.bilivideo.com", 500)
        val blockedUntilField = SessionBanList::class.java.getDeclaredField("hostBlockedUntil").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val blockedMap = blockedUntilField.get(banList) as Map<String, Long>
        val remainingMs = (blockedMap["upos-sz-mirrorcos.bilivideo.com"] ?: 0L) - System.currentTimeMillis()
        assertTrue("429 cooldown (~45s) must not be shortened to 3s by subsequent 500 (remaining=${remainingMs}ms)", remainingMs > 30_000L)

        // 3. Live session with MCDN primary preserves official backup in updateBackups
        val mcdnLive = "https://xy123.mcdn.bilivideo.cn/live-bvc/111/room/index.m3u8?os=mcdn"
        val officialLive = "https://d1--cn-gotcha208.bilivideo.com/live-bvc/222/room/index.m3u8?sign=good"
        val liveSid = BtrSessionManager.register(primaryUrl = mcdnLive, isLive = true)
        try {
            BtrSessionManager.updateBackups(liveSid, listOf(officialLive))
            val session = BtrSessionManager.get(liveSid)!!
            assertTrue("Official live backup must be stored even when primary is MCDN", session.backupUrls.contains(officialLive))
            assertEquals(officialLive, session.liveHostUrls["d1--cn-gotcha208.bilivideo.com"])
        } finally {
            BtrSessionManager.remove(liveSid)
        }

        // 4. App-platform URL (resolvedReferer == null) strips Origin from extraHeaders
        val appSid = BtrSessionManager.register(
            primaryUrl = "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/app.m4s?platform=android&deadline=1900000000",
            extraHeaders = mapOf("Origin" to "https://www.bilibili.com", "X-Custom" to "ok")
        )
        try {
            val s = BtrSessionManager.get(appSid)!!
            assertNull(s.referer)
            assertFalse("Origin must be stripped when referer is null (App platform)", s.extraHeaders.containsKey("Origin"))
            assertEquals("ok", s.extraHeaders["X-Custom"])
        } finally {
            BtrSessionManager.remove(appSid)
        }

        // 5. maybeTriggerProactiveRefresh(forceOnAuthFailure=true) must return false if provider returned true WITHOUT changing URL/deadline
        val nowSec = System.currentTimeMillis() / 1000L
        val noopSid = BtrSessionManager.register(
            primaryUrl = "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/noop.m4s?deadline=${nowSec + 3600}"
        )
        try {
            val session = BtrSessionManager.get(noopSid)!!
            BtrSessionManager.attachRefreshProvider(noopSid) { true } // lies without updating URLs
            val ok = BtrSessionManager.maybeTriggerProactiveRefresh(session, forceOnAuthFailure = true)
            assertFalse("No-op refresh callback must not be treated as success", ok)
            assertTrue("Cooldown must be armed after no-op refresh", session.nextRefreshAllowedAtMs > System.currentTimeMillis())
        } finally {
            BtrSessionManager.remove(noopSid)
        }

        // 6. DynamicConcurrencyController 429 during startup sprint must NOT raise persistedLearnedConcurrency above sprint base
        BtrChunkEngine.resetConcurrencyPersistenceForTesting(clearDisk = false)
        try {
            val dc = BtrChunkEngine.DynamicConcurrencyController(
                initialConcurrency = 6,
                autoScale = true,
                minConcurrency = 2,
                maxConcurrency = 16,
                initialNowMs = 1000L,
                enablePersistence = true
            )
            dc.startSprint(targetConcurrency = 12, nowMs = 1000L)
            assertEquals(12, dc.currentConcurrency)
            dc.onPushback(nowMs = 2000L, isHard = true)
            assertTrue(
                "429 during startup sprint must drop currentConcurrency <= 8 (was ${dc.currentConcurrency})",
                dc.currentConcurrency <= 8
            )
            val nextSessionDc = BtrChunkEngine.DynamicConcurrencyController(
                initialConcurrency = 6,
                autoScale = true,
                minConcurrency = 2,
                maxConcurrency = 16,
                initialNowMs = 200_000L, // after hard-cap expires
                enablePersistence = true
            )
            assertTrue(
                "Persisted learned concurrency after 429 during sprint must NOT exceed sprint base 6 (was ${nextSessionDc.currentConcurrency})",
                nextSessionDc.currentConcurrency <= 6
            )
        } finally {
            BtrChunkEngine.resetConcurrencyPersistenceForTesting(clearDisk = false)
        }
    }

    @Test
    fun testBtrUnknownLengthPartialCapCdnDoesNotTruncateOpenEndedStream() {
        val fullPayload = ByteArray(300 * 1024) { ((it * 29 + 13) and 0xFF).toByte() }
        val maxPerRange = 128 * 1024
        val server = ServerSocket(0)
        val tServer = Thread {
            while (!server.isClosed) {
                val sock = try { server.accept() } catch (_: Throwable) { break }
                Thread {
                    sock.use { s ->
                        val r = s.getInputStream().bufferedReader()
                        r.readLine() ?: return@use
                        var rangeHeader = ""
                        while (true) {
                            val l = r.readLine() ?: break
                            if (l.isEmpty()) break
                            if (l.startsWith("Range:", ignoreCase = true)) rangeHeader = l.substringAfter(':').trim()
                        }
                        val parts = rangeHeader.removePrefix("bytes=").split("-")
                        val start = parts.getOrNull(0)?.toIntOrNull() ?: 0
                        val reqEnd = parts.getOrNull(1)?.toIntOrNull() ?: (fullPayload.size - 1)
                        val out = s.getOutputStream()
                        if (start >= fullPayload.size) {
                            out.write("HTTP/1.1 416 Range Not Satisfiable\r\nContent-Range: bytes */*\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                        } else {
                            // Cap every 206 response at 128KB AND omit total length (`/*`)
                            val end = minOf(reqEnd, start + maxPerRange - 1, fullPayload.size - 1)
                            val len = end - start + 1
                            out.write(
                                ("HTTP/1.1 206 Partial Content\r\n" +
                                    "Content-Type: video/mp4\r\n" +
                                    "Content-Range: bytes $start-$end/*\r\n" +
                                    "Content-Length: $len\r\n" +
                                    "Connection: close\r\n\r\n").toByteArray()
                            )
                            out.write(fullPayload, start, len)
                        }
                        out.flush()
                    }
                }.apply { isDaemon = true; start() }
            }
        }.apply { isDaemon = true; start() }

        var sid = ""
        try {
            BtrLocalProxyServer.start(concurrency = 2, chunkSizeKb = 256, autoConcurrency = false, autoChunkSize = false)
            val port = BtrLocalProxyServer.port
            sid = BtrSessionManager.register("http://127.0.0.1:${server.localPort}/upgcxcode/1/2/unknown_cap.m4s")
            val conn = java.net.URL("http://127.0.0.1:$port/stream/$sid/unknown_cap.m4s").openConnection() as java.net.HttpURLConnection
            assertEquals(200, conn.responseCode)
            val received = conn.inputStream.use { it.readBytes() }
            assertEquals("Open-ended unknown-length stream must NOT truncate after first capped 206", fullPayload.size, received.size)
            assertTrue(fullPayload.contentEquals(received))
        } finally {
            if (sid.isNotBlank()) BtrSessionManager.remove(sid)
            runCatching { server.close() }
            tServer.interrupt()
        }
    }

    // =========================================================================
    // 4. Live Core & Live Engine Fixes
    // =========================================================================

    @Test
    fun testLivePoolConcurrentSafetyAllBannedRecoveryUrlResolveAndTokenStrip() {
        // 1. Concurrent BtrLiveHostPool.pick() under heavy mutations must never throw TimSort IllegalArgumentException
        val pool = BtrLiveHostPool()
        val hosts = (1..20).map { "d1--cn-gotcha$it.bilivideo.com" }
        hosts.forEach { pool.add(it, proven = false) }
        val stop = AtomicBoolean(false)
        val errors = Collections.synchronizedList(mutableListOf<Throwable>())
        val exec = Executors.newFixedThreadPool(4)
        try {
            val mutator = exec.submit {
                var i = 0
                while (!stop.get()) {
                    val h = hosts[i++ % hosts.size]
                    if (i % 3 == 0) pool.failure(h, 0L) else pool.success(h, (i % 200 + 1).toDouble(), (i % 5000 + 100).toDouble())
                }
            }
            val pickers = (1..3).map {
                exec.submit {
                    repeat(500) {
                        try {
                            pool.pick(5)
                            pool.status()
                        } catch (t: Throwable) {
                            errors.add(t)
                        }
                    }
                }
            }
            pickers.forEach { it.get(5, TimeUnit.SECONDS) }
            stop.set(true)
            mutator.get(5, TimeUnit.SECONDS)
        } finally {
            exec.shutdownNow()
        }
        assertTrue("BtrLiveHostPool.pick() threw during concurrent mutation: $errors", errors.isEmpty())

        // 2. All-banned recovery after network handover unbans peer host when one host recovers
        val handoverPool = BtrLiveHostPool()
        handoverPool.add("host-a.bilivideo.com", proven = true)
        handoverPool.add("host-b.bilivideo.com", proven = true)
        repeat(2) {
            handoverPool.failure("host-a.bilivideo.com", 0L)
            handoverPool.failure("host-b.bilivideo.com", 0L)
        }
        assertTrue(handoverPool.status().all { it.state == "banned" })
        handoverPool.success("host-a.bilivideo.com", 50.0, 500_000.0)
        assertEquals("healthy", handoverPool.status().first { it.host == "host-a.bilivideo.com" }.state)
        assertEquals("Peer host must unban to short blocked cooldown after all-banned recovery", "blocked", handoverPool.status().first { it.host == "host-b.bilivideo.com" }.state)

        // 3. Unencoded `|` in live segment/playlist query must not crash resolveUrl or detectors
        val baseWithPipe = "https://d1--cn-gotcha208.bilivideo.com/live-bvc/123/room/index.m3u8?a=1|2&sign=xyz"
        assertTrue(BtrLiveCore.isLivePlaylistUrl(baseWithPipe))
        val segWithPipe = "https://d1--cn-gotcha208.bilivideo.com/live-bvc/123/room/h0009.m4s?a=1|2&sign=xyz"
        assertTrue(BtrLiveCore.isLiveSegmentUrl(segWithPipe))
        assertEquals(
            "https://d1--cn-gotcha208.bilivideo.com/live-bvc/123/room/h0010.m4s?a=1|2",
            BtrLiveCore.resolveUrl("h0010.m4s?a=1|2", baseWithPipe)
        )

        // 4. Leading zeros preserved in guessNextSegmentUrl
        val nextUrl = BtrLiveCore.guessNextSegmentUrl(LiveSegment("h0009.m4s", segWithPipe, 9L))
        assertEquals("https://d1--cn-gotcha208.bilivideo.com/live-bvc/123/room/h0010.m4s?a=1|2&sign=xyz", nextUrl)

        // 5. Multiple #EXT-X-MAP entries parsed across #EXT-X-DISCONTINUITY
        val multiMapM3u8 = """
            #EXTM3U
            #EXT-X-MAP:URI="init1.m4s"
            #EXTINF:1.0,
            seg1.m4s
            #EXT-X-DISCONTINUITY
            #EXT-X-MAP:URI="init2.m4s"
            #EXTINF:1.0,
            seg2.m4s
        """.trimIndent()
        val parsed = BtrLiveCore.parseM3u8(multiMapM3u8, "https://d1--cn-gotcha208.bilivideo.com/live-bvc/1/r/index.m3u8")
        assertEquals(2, parsed.mapUrls.size)
        assertTrue(parsed.mapUrls[0].endsWith("/init1.m4s"))
        assertTrue(parsed.mapUrls[1].endsWith("/init2.m4s"))

        // 6. os=pcdn flagged by BtrLiveCore.isP2pUrl
        assertTrue(BtrLiveCore.isP2pUrl("https://d1--cn-gotcha01.bilivideo.com/live-bvc/1/h1.m4s?os=pcdn"))
    }

    @Test
    fun testLiveFlvRejectsHtml200AndPlaylistUsesColdOfficialBackupAndStripsToken() {
        val htmlServer = ServerSocket(0)
        val validServer = ServerSocket(0)
        val validFlv = "FLV\u0001\u0005\u0000\u0000\u0000\u0009good_live_payload".toByteArray()
        val m3u8Body = "#EXTM3U\n#EXT-X-TARGETDURATION:2\n#EXTINF:2.0,\nseg1.ts\n"

        val tHtml = Thread {
            while (!htmlServer.isClosed) {
                val sock = try { htmlServer.accept() } catch (_: Throwable) { break }
                Thread {
                    sock.use { s ->
                        val r = s.getInputStream().bufferedReader()
                        while (true) { val l = r.readLine() ?: break; if (l.isEmpty()) break }
                        val body = "<html><body>Access Denied</body></html>"
                        val out = s.getOutputStream()
                        out.write("HTTP/1.1 200 OK\r\nContent-Type: text/html\r\nContent-Length: ${body.length}\r\nConnection: close\r\n\r\n$body".toByteArray())
                        out.flush()
                    }
                }.apply { isDaemon = true; start() }
            }
        }.apply { isDaemon = true; start() }

        val tValid = Thread {
            while (!validServer.isClosed) {
                val sock = try { validServer.accept() } catch (_: Throwable) { break }
                Thread {
                    sock.use { s ->
                        val r = s.getInputStream().bufferedReader()
                        val reqLine = r.readLine() ?: return@use
                        while (true) { val l = r.readLine() ?: break; if (l.isEmpty()) break }
                        val out = s.getOutputStream()
                        if (reqLine.contains(".m3u8")) {
                            out.write("HTTP/1.1 200 OK\r\nContent-Type: application/vnd.apple.mpegurl\r\nContent-Length: ${m3u8Body.length}\r\nConnection: close\r\n\r\n$m3u8Body".toByteArray())
                        } else if (reqLine.contains(".flv")) {
                            out.write("HTTP/1.1 200 OK\r\nContent-Type: video/x-flv\r\nContent-Length: ${validFlv.size}\r\nConnection: close\r\n\r\n".toByteArray())
                            out.write(validFlv)
                        } else {
                            // 403 with HTML error body for probe test
                            val errHtml = "<html>forbidden</html>"
                            out.write("HTTP/1.1 403 Forbidden\r\nContent-Type: text/html\r\nContent-Length: ${errHtml.length}\r\nConnection: close\r\n\r\n$errHtml".toByteArray())
                        }
                        out.flush()
                    }
                }.apply { isDaemon = true; start() }
            }
        }.apply { isDaemon = true; start() }

        var flvSid = ""
        var playlistSid = ""
        val reported = Collections.synchronizedList(mutableListOf<RewriteResult>())
        val prevSink = BtrLiveEngine.notifyRewriteSink
        BtrLiveEngine.notifyRewriteSink = { reported.add(it) }
        try {
            // 1. FLV race rejects 200 OK HTML error page and wins on backup with valid FLV magic
            val badFlvUrl = "http://127.0.0.1:${htmlServer.localPort}/live-bvc/1/room.flv?sign=a"
            val goodFlvUrl = "http://localhost:${validServer.localPort}/live-bvc/2/room.flv?sign=b"
            flvSid = BtrSessionManager.register(badFlvUrl, listOf(goodFlvUrl), isLive = true)
            val flvSession = BtrSessionManager.get(flvSid)!!
            val flvOut = ByteArrayOutputStream()
            BtrLiveEngine.pipeLiveFlvStream(flvSession, emptyMap(), flvOut)
            val flvResp = flvOut.toString(Charsets.ISO_8859_1.name())
            assertTrue("FLV response must be 200 OK from backup", flvResp.startsWith("HTTP/1.1 200 OK"))
            assertTrue("FLV response must carry real FLV bytes, not HTML error page", flvResp.contains("good_live_payload"))
            assertFalse("HTML 200 body must be rejected", flvResp.contains("Access Denied"))
            assertEquals("HTML-200 host must be penalized", "blocked", flvSession.liveHostPool!!.status().first { it.host == "127.0.0.1" }.state)

            // 2. Cold-start playlist with PCDN primary promotes untested official backup in liveHostUrls + Cache-Control header
            val pcdnM3u8 = "http://1.2.3.4:4483/live-bvc/1/room/index.m3u8?os=pcdn"
            val cleanM3u8 = "http://localhost:${validServer.localPort}/live-bvc/2/room/index.m3u8?sign=ok"
            playlistSid = BtrSessionManager.register(pcdnM3u8, listOf(cleanM3u8), isLive = true)
            val plSession = BtrSessionManager.get(playlistSid)!!
            val plOut = ByteArrayOutputStream()
            BtrLiveEngine.pipePlaylist(plSession, "/stream/$playlistSid.m3u8", emptyMap(), plOut, proxyPort = 18080)
            val plResp = plOut.toString(Charsets.UTF_8.name())
            assertTrue("Cold-start playlist must succeed via official liveHostUrls backup", plResp.startsWith("HTTP/1.1 200 OK"))
            assertTrue("Playlist must emit Cache-Control: no-cache, no-store", plResp.contains("Cache-Control: no-cache, no-store"))

            // 3. probeCandidates 403 HTML error body penalizes with receivedBytes=0 (2nd failure bans host!)
            val probePool = BtrLiveHostPool()
            probePool.add("localhost", proven = false)
            probePool.failure("localhost", 0L) // emptyReplies=1, wait past cooldown not needed if we test single 403 -> banned?
            // Force blockedUntil to 0 to allow immediate re-probe
            val probeSession = BtrSessionManager.get(playlistSid)!!
            probeSession.liveHostPool = BtrLiveHostPool().apply { add("localhost", proven = false) }
            BtrLiveEngine.probeCandidates(probeSession, "http://localhost:${validServer.localPort}/live-bvc/2/room/probe403.m4s")
            val dl = System.currentTimeMillis() + 3000L
            while (System.currentTimeMillis() < dl && probeSession.liveHostPool!!.status().first { it.host == "localhost" }.state == "untested") {
                Thread.sleep(20L)
            }
            assertEquals("403 HTML body in probeCandidates must penalize host", "blocked", probeSession.liveHostPool!!.status().first { it.host == "localhost" }.state)

            // 4. RemoteClient.sanitizeForIpc strips query token from segmentKey
            val sanitized = RemoteClient.sanitizeForIpc(
                RewriteResult(
                    changed = true,
                    originalUrl = "https://d1--cn-gotcha208.bilivideo.com/live-bvc/1/h100.m4s?sign=TOPSECRET",
                    finalUrl = "",
                    originalHost = "d1--cn-gotcha208.bilivideo.com",
                    targetHost = "d1--cn-gotcha204.bilivideo.com",
                    reason = "test",
                    isPcdn = false,
                    isMcdn = false,
                    segmentKey = "h100.m4s?sign=TOPSECRET"
                )
            )
            assertFalse("segmentKey must never leak query tokens over IPC", sanitized.segmentKey.contains("TOPSECRET"))
            assertEquals("h100.m4s", sanitized.segmentKey)
        } finally {
            BtrLiveEngine.notifyRewriteSink = prevSink
            if (flvSid.isNotBlank()) BtrSessionManager.remove(flvSid)
            if (playlistSid.isNotBlank()) BtrSessionManager.remove(playlistSid)
            runCatching { htmlServer.close() }
            runCatching { validServer.close() }
            tHtml.interrupt()
            tValid.interrupt()
        }
    }

    @Test
    fun testLiveSegmentCoalescingFallbackRunsOnceForBothWaiters() {
        val primaryHits = AtomicInteger(0)
        val fallbackHits = AtomicInteger(0)
        val payload = ByteArray(1024) { 42 }
        val server = ServerSocket(0)
        val primaryStarted = CountDownLatch(1)

        val tServer = Thread {
            while (!server.isClosed) {
                val sock = try { server.accept() } catch (_: Throwable) { break }
                Thread {
                    sock.use { s ->
                        val r = s.getInputStream().bufferedReader()
                        while (true) { val l = r.readLine() ?: break; if (l.isEmpty()) break }
                        val hit = primaryHits.incrementAndGet()
                        val out = s.getOutputStream()
                        if (hit == 1) {
                            // First attempt (race) delays briefly so waiter joins, then fails 503
                            primaryStarted.countDown()
                            runCatching { Thread.sleep(250L) }
                            out.write("HTTP/1.1 503 Service Unavailable\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                        } else {
                            // Fallback attempt succeeds
                            fallbackHits.incrementAndGet()
                            out.write("HTTP/1.1 200 OK\r\nContent-Type: video/iso.segment\r\nContent-Length: ${payload.size}\r\nConnection: close\r\n\r\n".toByteArray())
                            out.write(payload)
                        }
                        out.flush()
                    }
                }.apply { isDaemon = true; start() }
            }
        }.apply { isDaemon = true; start() }

        var sid = ""
        val exec = Executors.newFixedThreadPool(2)
        try {
            val url = "http://127.0.0.1:${server.localPort}/live-bvc/1/room/h500.m4s?sign=ok"
            sid = BtrSessionManager.register(url, isLive = true)
            val session = BtrSessionManager.get(sid)!!
            session.liveHostPool = BtrLiveHostPool().apply { add("127.0.0.1", proven = true) }
            session.liveHostUrls.clear()
            session.liveHostUrls["127.0.0.1"] = url

            val fOwner = exec.submit(Callable {
                BtrLiveEngine.downloadLiveSegment(session, url, urgent = false)
            })
            assertTrue(primaryStarted.await(2, TimeUnit.SECONDS))
            val fWaiter = exec.submit(Callable {
                BtrLiveEngine.downloadLiveSegment(session, url, urgent = true)
            })

            val seg1 = fOwner.get(5, TimeUnit.SECONDS)
            val seg2 = fWaiter.get(5, TimeUnit.SECONDS)
            assertTrue(payload.contentEquals(seg1.bytes))
            assertTrue(payload.contentEquals(seg2.bytes))
            assertEquals("Coalesced fallback must execute only ONCE for owner + urgent waiter", 1, fallbackHits.get())
        } finally {
            exec.shutdownNow()
            if (sid.isNotBlank()) BtrSessionManager.remove(sid)
            runCatching { server.close() }
            tServer.interrupt()
        }
    }

    // =========================================================================
    // 5. Playinfo, Hooks & NetworkSecurity Fixes
    // =========================================================================

    private enum class ObfDrmTech(private val num: Int) {
        A(0), // UNKNOWN_DRM
        B(1), // NON
        C(2); // FAIR_PLAY
        fun getNumber(): Int = num
    }

    private class FakeDefaultOgvInfo {
        companion object {
            val DEFAULT = FakeDefaultOgvInfo()
        }
        fun getDefaultInstanceForType(): FakeDefaultOgvInfo = DEFAULT
        fun getSerializedSize(): Int = if (this === DEFAULT) 0 else 12
    }

    private class FakeUgcPlayViewUniteReply(
        private val url: String
    ) {
        fun hasOgvInfo(): Boolean = false
        fun getOgvInfo(): FakeDefaultOgvInfo = FakeDefaultOgvInfo.DEFAULT
        fun getBaseUrl(): String = url
        fun getDrmTechType(): ObfDrmTech = ObfDrmTech.B
    }

    private class FakeBuilderWithObfDrm(
        @Suppress("unused") val drmTechType: ObfDrmTech,
        @Suppress("unused") val drmList: List<String> = emptyList()
    ) {
        var backups: List<String> = emptyList()
        fun setBackupUrls(list: List<String>) { backups = list }
    }

    private class FakePausedOrEofPlayer(
        private val playing: Boolean,
        private val durationMs: Long,
        private val positionMs: Long,
        private val cachedMs: Long
    ) {
        fun isPlaying(): Boolean = playing
        fun getDuration(): Long = durationMs
        fun getCurrentPosition(): Long = positionMs
        fun getVideoCachedDuration(): Long = cachedMs
    }

    private class RecordingSink : PlayerConcurrencySink {
        var hungerCount = 0
        override fun onStall(nowMs: Long) {}
        override fun onBufferHunger(bufferedBytes: Long, nowMs: Long) { hungerCount++ }
        override fun onSlow(nowMs: Long) {}
    }

    @Test
    fun testPlayinfoProtoDefaultInstanceDrmEnumLiveJoinAndHooksFixes() {
        // 1. Unset default OgvInfo inside UGC PlayViewUniteReply must NOT flip isEpisode=true,
        //    and obfuscated DrmTechType.B (number=1=NON) must NOT false-positive hasDrm=true!
        val ugcUrl = "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/12/34/880001-1-30080.m4s?deadline=1900000000"
        val entries = PlayinfoRegistry.ingestPlayViewReply(FakeUgcPlayViewUniteReply(ugcUrl), "grpc-unite")
        assertEquals(1, entries.size)
        val meta = PlayinfoRegistry.lookup(ugcUrl)!!
        assertFalse("Unset default OgvInfo must NOT mark UGC track as episode", meta.isEpisode)
        assertFalse("Obfuscated DrmTechType number=1 (NON) must NOT trigger hasDrm", meta.hasDrm)

        // 2. PlayinfoRegistry.isDrmValueActive handles obfuscated enums + empty collections + active DRM
        assertFalse(PlayinfoRegistry.isDrmValueActive("drmTechType", ObfDrmTech.A))
        assertFalse(PlayinfoRegistry.isDrmValueActive("drmTechType", ObfDrmTech.B))
        assertTrue(PlayinfoRegistry.isDrmValueActive("drmTechType", ObfDrmTech.C))
        assertFalse(PlayinfoRegistry.isDrmValueActive("drmList", emptyList<String>()))
        assertTrue(PlayinfoRegistry.isDrmValueActive("drmList", listOf("widevine")))

        // 3. PlayerHook builder hints use isDrmValueActive (non-DRM enum passes, active DRM enum bypasses)
        val nonDrmBuilder = FakeBuilderWithObfDrm(ObfDrmTech.B)
        val manualCfg = AcceleratorConfig(enabled = true, enableBtr = false, selectionMode = "manual", forceUpos = true, targetHost = "upos-sz-mirrorali.bilivideo.com")
        val rewrittenNonDrm = PlayerHook.rewriteArgIfMedia(listOf(ugcUrl), nonDrmBuilder, manualCfg, onRewrite = null)
        assertNotNull("Builder with DrmTechType.NON and empty drmList must NOT be falsely bypassed", rewrittenNonDrm)
        val drmBuilder = FakeBuilderWithObfDrm(ObfDrmTech.C)
        val skippedDrm = PlayerHook.rewriteArgIfMedia(listOf(ugcUrl), drmBuilder, manualCfg, onRewrite = null)
        assertNull("Builder with active DRM enum must be bypassed", skippedDrm)

        // 4. Deferred preview backups flush RAW untouched when setUrl reveals preview
        val previewUrl = "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/12/34/880002-1-30080.m4s?is_preview=1&deadline=1900000000"
        val rawBackups = listOf("http://112.34.56.78:8080/upgcxcode/12/34/880002-1-30080.m4s?deadline=1900000000")
        val previewBuilder = FakeBuilderWithObfDrm(ObfDrmTech.B)
        val mBackups = FakeBuilderWithObfDrm::class.java.getMethod("setBackupUrls", List::class.java)
        val btrCfg = AcceleratorConfig(enabled = true, enableBtr = true, blockPcdn = true)
        @Suppress("UNCHECKED_CAST")
        PlayerHook.interceptSetBackupUrls(
            builder = previewBuilder,
            method = mBackups,
            rawArg = rawBackups,
            config = btrCfg,
            onRewrite = null,
            proceedOriginal = { previewBuilder.setBackupUrls(rawBackups) },
            proceedWithArg = { previewBuilder.setBackupUrls(it as List<String>) }
        )
        assertNull(PlayerHook.rewriteArgIfMedia(listOf(previewUrl), previewBuilder, btrCfg, onRewrite = null))
        assertEquals("Deferred backups on preview track must flush raw untouched", rawBackups, previewBuilder.backups)

        // 5. joinLiveUrl avoids double `?` and `https:////`, and lookupLiveBackups normalizes /live-bvc/<routeId>/
        assertEquals(
            "https://d1--cn-gotcha208.bilivideo.com/live-bvc/123/live.flv?expires=1&sign=a",
            PlayinfoRegistry.joinLiveUrl("//d1--cn-gotcha208.bilivideo.com", "/live-bvc/123/live.flv?", "?expires=1&sign=a")
        )
        assertEquals(
            "https://d1--cn-gotcha208.bilivideo.com/live-bvc/123/live.flv?fmt=fmp4&expires=1",
            PlayinfoRegistry.joinLiveUrl("d1--cn-gotcha208.bilivideo.com", "/live-bvc/123/live.flv?fmt=fmp4", "?expires=1")
        )
        // Legacy /room/v1/Room/playUrl durl with differing route IDs
        val legacyLiveJson = """
            {"code":0,"data":{"durl":[
              {"url":"https://d1--cn-gotcha204.bilivideo.com/live-bvc/111111/live_555/index.m3u8?sign=a"},
              {"url":"https://cn-gdgz-fx-01.bilivideo.com/live-bvc/222222/live_555/index.m3u8?wsSecret=b"}
            ]}}
        """.trimIndent()
        PlayinfoRegistry.ingestJson(legacyLiveJson)
        val matchedBackups = PlayinfoRegistry.lookupLiveBackups(
            "https://d1--cn-gotcha204.bilivideo.com/live-bvc/111111/live_555/index.m3u8?sign=a"
        )
        assertEquals(
            listOf("https://cn-gdgz-fx-01.bilivideo.com/live-bvc/222222/live_555/index.m3u8?wsSecret=b"),
            matchedBackups
        )

        // 6. MossGrpcHook gzipped double Response.body() binding preserves caller + POST /playview support
        val pgcUrl = "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/99/88/880003.m4s?deadline=1800000000"
        val pgcJson = """{"code":0,"data":{"dash":{"video":[{"id":80,"baseUrl":"$pgcUrl","is_drm":false}]}}}"""
        val okClient = OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(pgcJson.toResponseBody("application/json".toMediaType())).build()
        }.build()
        val req = Request.Builder().url("https://api.bilibili.com/pgc/player/web/playurl?ep_id=909").get().build()
        val rawBody = pgcJson.toResponseBody("application/json".toMediaType())
        val unzippedBody = pgcJson.toResponseBody("application/json".toMediaType())
        val respNet = Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK").body(rawBody).build()
        val respUser = Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("OK").body(unzippedBody).build()

        assertTrue(MossGrpcHook.captureHttpPlayurlCallIfEnabled(okClient, req, nowMs = 1000L))
        assertTrue(MossGrpcHook.bindResponseBodyPlayurlCall(respNet, rawBody, nowMs = 1010L))
        assertTrue("Second bind on decompressed gzip ResponseBody must still succeed", MossGrpcHook.bindResponseBodyPlayurlCall(respUser, unzippedBody, nowMs = 1020L))
        assertTrue(MossGrpcHook.inspectHttpPlayinfoJsonIfEnabled(pgcJson, allowRefreshCallback = true, nowMs = 1030L, bodyObj = unzippedBody))
        assertTrue("PGC flag must survive gzip double-body bind", PlayinfoRegistry.lookup(pgcUrl)!!.isEpisode)
        assertNotNull("Refresh callback must survive gzip double-body bind", PlayinfoRegistry.findRefreshCallback(pgcUrl))

        val replayablePostReq = Request.Builder()
            .url("https://api.bilibili.com/ogv/player/playview?ep_id=123")
            .post(object : RequestBody() {
                override fun contentType() = "application/json".toMediaType()
                override fun writeTo(sink: BufferedSink) { sink.writeUtf8("{}") }
            })
            .build()
        val oneShotPostReq = Request.Builder()
            .url("https://api.bilibili.com/ogv/player/playview?ep_id=124")
            .post(object : RequestBody() {
                override fun contentType() = "application/json".toMediaType()
                override fun isOneShot(): Boolean = true
                override fun writeTo(sink: BufferedSink) { sink.writeUtf8("{}") }
            })
            .build()
        assertTrue("Replayable POST /playview should be captured", MossGrpcHook.captureHttpPlayurlCallIfEnabled(okClient, replayablePostReq, nowMs = 2000L))
        assertFalse("One-shot POST /playview must NOT be captured", MossGrpcHook.captureHttpPlayurlCallIfEnabled(okClient, oneShotPostReq, nowMs = 2010L))

        // 7. Paused player & near-EOF player must NOT trigger BTR buffer hunger; reset/release removes live BTR session
        val vodSid = BtrSessionManager.register("https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/880004.m4s?deadline=1900000000")
        val liveSid = BtrSessionManager.register("https://d1--cn-gotcha204.bilivideo.com/live-bvc/1/r/index.m3u8", isLive = true)
        try {
            val sink = RecordingSink()
            BtrSessionManager.get(vodSid)!!.concurrencyController = sink
            val pausedPlayer = FakePausedOrEofPlayer(playing = false, durationMs = 600_000L, positionMs = 10_000L, cachedMs = 500L)
            val eofPlayer = FakePausedOrEofPlayer(playing = true, durationMs = 600_000L, positionMs = 595_000L, cachedMs = 500L)
            BtrSessionManager.bindBuilderSession(pausedPlayer, vodSid)
            BtrSessionManager.bindBuilderSession(eofPlayer, vodSid)
            PlayerHook.handlePlayerBufferingUpdate(pausedPlayer, percent = 1, config = btrCfg)
            PlayerHook.handlePlayerBufferingUpdate(eofPlayer, percent = 99, config = btrCfg)
            assertEquals("Paused and near-EOF players must not trigger BTR buffer hunger", 0, sink.hungerCount)

            val livePlayer = FakePausedOrEofPlayer(playing = true, durationMs = -1L, positionMs = 0L, cachedMs = 1000L)
            BtrSessionManager.bindBuilderSession(livePlayer, liveSid)
            PlayerHook.handlePlayerResetOrRelease(livePlayer)
            assertNull("Reset/release on live player must remove bound live BTR session", BtrSessionManager.get(liveSid))
        } finally {
            BtrSessionManager.remove(vodSid)
            BtrSessionManager.remove(liveSid)
        }

        // 8. NetworkSecurityHook delegates full loopback coverage
        assertTrue(NetworkSecurityHook.isLocalLoopbackHost("127.0.0.2"))
        assertTrue(NetworkSecurityHook.isLocalLoopbackHost("[::1]:45678"))
        assertTrue(NetworkSecurityHook.isLocalLoopbackHost("::ffff:127.0.0.1"))
        assertFalse(NetworkSecurityHook.isLocalLoopbackHost("192.168.1.1"))
    }
}
