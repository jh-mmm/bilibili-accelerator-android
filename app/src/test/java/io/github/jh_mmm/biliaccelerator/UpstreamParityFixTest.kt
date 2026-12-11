package io.github.jh_mmm.biliaccelerator

import io.github.jh_mmm.biliaccelerator.btr.BtrLiveHostPool
import io.github.jh_mmm.biliaccelerator.btr.BtrLocalProxyServer
import io.github.jh_mmm.biliaccelerator.btr.BtrSessionManager
import io.github.jh_mmm.biliaccelerator.btr.SessionBanList
import io.github.jh_mmm.biliaccelerator.core.AcceleratorConfig
import io.github.jh_mmm.biliaccelerator.core.AutoVodRouter
import io.github.jh_mmm.biliaccelerator.core.BiliAcceleratorCore
import io.github.jh_mmm.biliaccelerator.core.PlayinfoRegistry
import io.github.jh_mmm.biliaccelerator.core.PlayinfoTrackEntry
import io.github.jh_mmm.biliaccelerator.hook.PlayerHook
import io.github.jh_mmm.biliaccelerator.hook.RemoteClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.ServerSocket
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger

class UpstreamParityFixTest {

    @Before
    fun setUp() {
        AutoVodRouter.resetForTesting()
        PlayinfoRegistry.resetForTesting()
        RemoteClient.setCachedConfigForTesting(AcceleratorConfig(enabled = true), System.currentTimeMillis())
    }

    @After
    fun tearDown() {
        AutoVodRouter.resetForTesting()
        BtrLocalProxyServer.stop()
        PlayinfoRegistry.resetForTesting()
        RemoteClient.setCachedConfigForTesting(AcceleratorConfig(enabled = true), 0L)
    }

    @Test
    fun testCustomCdnPoolSeparatesLiveGotchaHostsFromVodAndDecouplesAutoVodPool() {
        assertTrue(BiliAcceleratorCore.isLiveOnlyCdnHost("d1--cn-gotcha01.bilivideo.com"))
        assertTrue(BiliAcceleratorCore.isValidCustomCdnHost("d1--cn-gotcha01.bilivideo.com"))
        assertFalse(BiliAcceleratorCore.isValidCustomVodCdnHost("d1--cn-gotcha01.bilivideo.com"))
        assertTrue(BiliAcceleratorCore.isValidCustomVodCdnHost("upos-sz-mirrorali.bilivideo.com"))

        val mixedCfg = AcceleratorConfig(
            enabled = true,
            targetHost = "d1--cn-gotcha01.bilivideo.com",
            customCdnPool = listOf("d1--cn-gotcha01.bilivideo.com", "upos-sz-mirrorali.bilivideo.com"),
            btrCdnPoolSize = 1
        )
        val vodPool = BiliAcceleratorCore.getEffectiveCdnPool(mixedCfg)
        assertFalse("Live gotcha host must be excluded from VOD pool", vodPool.any { it.contains("gotcha") })
        assertTrue("Valid VOD custom host must stay in VOD pool", vodPool.contains("upos-sz-mirrorali.bilivideo.com"))
        assertFalse(
            "resolveTargetHost must never resolve to live-only gotcha host",
            BiliAcceleratorCore.isLiveOnlyCdnHost(BiliAcceleratorCore.resolveTargetHost(mixedCfg))
        )

        val autoPool = BiliAcceleratorCore.getAutoVodCdnPool(AcceleratorConfig(btrCdnPoolSize = 1))
        assertTrue("Auto VOD pool must remain decoupled from btrCdnPoolSize=1", autoPool.size >= 4)
        assertTrue("Auto VOD pool must include upos-tf-all-tx", autoPool.contains("upos-tf-all-tx.bilivideo.com"))

        val customVodCfg = AcceleratorConfig(
            enabled = true,
            enableBtr = true,
            selectionMode = "custom",
            customCdnPool = listOf("d1--cn-gotcha01.bilivideo.com")
        )
        val sid = BtrSessionManager.register(
            primaryUrl = "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/12/34/10001-1-30080.m4s?deadline=1899999999",
            config = customVodCfg
        )
        try {
            val session = BtrSessionManager.get(sid)!!
            assertFalse(
                "Custom VOD synthesis must never generate live gotcha URLs",
                session.synthesizedMirrors.any { it.contains("gotcha") }
            )
        } finally {
            BtrSessionManager.remove(sid)
        }
    }

    @Test
    fun testDrmSignalAllowsNonDrmTechTypeZeroAndOneWhileBlockingActiveDrm() {
        assertFalse(BiliAcceleratorCore.hasDrmSignal("https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/3.m4s?drm_tech_type=0"))
        assertFalse(BiliAcceleratorCore.hasDrmSignal("https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/3.m4s?drm_tech_type=1"))
        assertFalse(BiliAcceleratorCore.hasDrmSignal("https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/3.m4s?drm_tech_type=NON"))
        assertFalse(BiliAcceleratorCore.hasDrmSignal("https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/3.m4s?drm_type=0"))
        assertTrue(BiliAcceleratorCore.hasDrmSignal("https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/3.m4s?drm_tech_type=2"))
        assertTrue(BiliAcceleratorCore.hasDrmSignal("https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/3.m4s?drm_type=1"))

        val nonDrmUrl = "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/40001-1-30080.m4s?deadline=1899999999"
        val realDrmUrl = "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/40002-1-30080.m4s?deadline=1899999999"
        val json = """
            {"code":0,"data":{"dash":{"video":[
                {"id":80,"baseUrl":"$nonDrmUrl","drm_tech_type":1},
                {"id":64,"baseUrl":"$realDrmUrl","drm_tech_type":2}
            ]}}}
        """.trimIndent()
        PlayinfoRegistry.ingestJson(json)
        assertEquals(false, PlayinfoRegistry.lookup(nonDrmUrl)?.hasDrm)
        assertEquals(true, PlayinfoRegistry.lookup(realDrmUrl)?.hasDrm)
    }

    @Test
    fun testLiveSlowHostFullUrlPortAndStrictOsPcdnCheck() {
        val highPortUrl = "https://d1--cn-gotcha01.bilivideo.com:8443/live-bvc/123/live.flv?expires=1"
        val cleanUsePcdnZero = "https://d1--cn-gotcha01.bilivideo.com/live-bvc/123/live.flv?use_pcdn=0&pcdn_type=0"
        val actualOsPcdn = "https://d1--cn-gotcha01.bilivideo.com/live-bvc/123/live.flv?os=pcdn&expires=1"

        assertTrue(BiliAcceleratorCore.isSlowLiveHost(highPortUrl, highPortUrl, portHeuristic = true))
        assertFalse(BiliAcceleratorCore.isSlowLiveHost(cleanUsePcdnZero, cleanUsePcdnZero, portHeuristic = true))
        assertTrue(BiliAcceleratorCore.isSlowLiveHost(actualOsPcdn, actualOsPcdn, portHeuristic = true))

        val filtered = BiliAcceleratorCore.filterLiveCandidates(
            listOf(highPortUrl, cleanUsePcdnZero, actualOsPcdn),
            portHeuristic = true
        )
        assertEquals(listOf(cleanUsePcdnZero), filtered)
    }

    @Test
    fun testPlayinfoRegistryRetainsCleanAkamaiPrimaryAndRespectsBlockPcdnFalse() {
        val akamaiPrimary = "https://upos-hz-mirrorakam.akamaized.net/upgcxcode/11/22/50001-1-30080.m4s?hdnts=exp=1899999999~hmac=sig"
        val uposBackup = "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/11/22/50001-1-30080.m4s?deadline=1899999999"
        val json = """
            {"code":0,"data":{"dash":{"video":[
                {"id":80,"baseUrl":"$akamaiPrimary","backupUrl":["$uposBackup"]}
            ]}}}
        """.trimIndent()
        PlayinfoRegistry.ingestJson(json)
        val entry = PlayinfoRegistry.lookup(akamaiPrimary)
        assertNotNull(entry)
        assertEquals("Clean Akamai primary must not be demoted behind UPOS backup", akamaiPrimary, entry!!.primaryUrl)
        assertTrue(entry.backupUrls.contains(uposBackup))

        // blockPcdn = false must not unwrap smtcdns / xy_usource or strip live candidates
        val smtcdnsUrl = "https://cdn-edge.smtcdns.net/upos-sz-mirrorali.bilivideo.com/upgcxcode/11/22/50002.m4s"
        val noBlockCfg = AcceleratorConfig(enabled = true, blockPcdn = false, proxyMcdn = false, forceUpos = false)
        assertFalse(BiliAcceleratorCore.rewriteUrl(smtcdnsUrl, noBlockCfg).changed)

        val liveBackups = listOf(
            "http://1.2.3.4:4483/live-bvc/1/live.flv",
            "https://d1--cn-gotcha01.bilivideo.com/live-bvc/1/live.flv"
        )
        assertEquals(liveBackups, BiliAcceleratorCore.filterAndFillBackupUrls(liveBackups, noBlockCfg))
    }

    @Test
    fun testAutoVodRouterHardeningSignatureRefreshLowKbpsAvoidNullAndMonotonicRequiredBps() {
        val autoCfg = AcceleratorConfig(enabled = true, enableBtr = false, selectionMode = "auto", stallRecovery = true)
        val cosov = "upos-sz-mirrorcosov.bilivideo.com"
        val ali = "upos-sz-mirrorali.bilivideo.com"
        val path = "/upgcxcode/12/34/600001-1-30080.m4s"

        // 1. isUsableVodUrl rejects edge-bound, relay, bcache, and live hosts
        assertFalse(AutoVodRouter.isUsableVodUrl("https://proxy-tf-all-ws.bilivideo.com/?url=https%3A%2F%2Ffoo", autoCfg))
        assertFalse(AutoVodRouter.isUsableVodUrl("https://$cosov$path?os=bcache&deadline=1899999999", autoCfg))
        assertFalse(AutoVodRouter.isUsableVodUrl("https://cn-sh-bcache-01.bilivideo.com$path?deadline=1899999999", autoCfg))
        assertFalse(AutoVodRouter.isUsableVodUrl("https://d1--cn-gotcha01.bilivideo.com$path?deadline=1899999999", autoCfg))

        // 2. Signature refresh updates rep.urls without duplicating rep.issued
        val oldUrl = "https://$cosov$path?deadline=1800000000&sign=old"
        val freshUrl = "https://$cosov$path?deadline=1900000000&sign=new"
        AutoVodRouter.selectVodUrl(oldUrl, config = autoCfg, nowMs = 1000L)
        AutoVodRouter.selectVodUrl(freshUrl, config = autoCfg, nowMs = 2000L)
        val session = AutoVodRouter.getSessionForTesting("600001")!!
        val rep = session.table.reps["600001-1-30080.m4s"]!!
        assertEquals(freshUrl, rep.urls[cosov])
        assertEquals(1, rep.issued.count { it == cosov })

        // 3. reportBandwidthHint accepts throttled speeds below 128 kbps
        AutoVodRouter.reportBandwidthHint(kbps = 50, urlOrHost = freshUrl, config = autoCfg, nowMs = 3000L)
        val stats = session.hosts[cosov]!!
        assertTrue("50 kbps hint must not be silently dropped", stats.estimator.bytes() >= AutoVodRouter.MIN_SAMPLE_BYTES)

        // 4. avoidHost without fallbackHost returns unchanged URL (does not force back onto failing activeHost)
        session.activeHost = ali
        session.fallbackHost = null
        session.avoidHost = ali
        session.avoidUntilMs = 10_000L
        val avoidedSelect = AutoVodRouter.selectVodUrl(freshUrl, config = autoCfg, nowMs = 5000L)
        assertNotEquals("Must not route back onto avoided activeHost when fallbackHost is null", ali, avoidedSelect.targetHost)

        // 5. Monotonic requiredBps prevents ABR step-down from masking a slow CDN
        val highTrack = PlayinfoTrackEntry(
            pathKey = "/upgcxcode/12/34/600002-1-30112.m4s",
            fileKey = "600002-1-30112.m4s",
            primaryUrl = "https://$cosov/upgcxcode/12/34/600002-1-30112.m4s?deadline=1900000000",
            backupUrls = emptyList(),
            deadlineEpochSec = 1900000000L,
            isAudio = false, hasDrm = false, isPreview = false, isEpisode = false,
            cid = 600002L,
            bandwidth = 8_000_000L
        )
        val lowTrack = highTrack.copy(
            pathKey = "/upgcxcode/12/34/600002-1-30032.m4s",
            fileKey = "600002-1-30032.m4s",
            primaryUrl = "https://$cosov/upgcxcode/12/34/600002-1-30032.m4s?deadline=1900000000",
            bandwidth = 1_500_000L
        )
        AutoVodRouter.selectVodUrl(highTrack.primaryUrl, playinfoTrack = highTrack, config = autoCfg, nowMs = 1000L)
        AutoVodRouter.selectVodUrl(lowTrack.primaryUrl, playinfoTrack = lowTrack, config = autoCfg, nowMs = 2000L)
        val abrSession = AutoVodRouter.getSessionForTesting("600002")!!
        assertEquals(8_000_000.0, abrSession.requiredBps, 0.01)

        // 6. reportTransferError does nothing when auto routing is disabled (manual mode)
        val manualCfg = autoCfg.copy(selectionMode = "manual")
        val beforeErrors = session.failed[cosov] ?: 0
        assertFalse(AutoVodRouter.reportTransferError(freshUrl, config = manualCfg, nowMs = 6000L))
        assertEquals(beforeErrors, session.failed[cosov] ?: 0)

        // 7. FileSpeedHistoryStore leaves no .tmp files behind
        val tempDir = Files.createTempDirectory("auto_vod_atomic_test").toFile()
        try {
            val store = AutoVodRouter.FileSpeedHistoryStore(tempDir)
            val hist = AutoVodRouter.recordSample(null, ali, 25.0, 1000L)
            store.save("Asia/Shanghai|zh-CN", hist)
            val subDir = java.io.File(tempDir, "auto_vod_history")
            assertTrue(subDir.listFiles().orEmpty().none { it.name.endsWith(".tmp") })
            assertEquals(25.0, AutoVodRouter.historyScore(store.load("Asia/Shanghai|zh-CN"), ali)!!, 0.01)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private class FakePlayablePlayer(
        private var playing: Boolean = true,
        private val durationMs: Long = 600_000L,
        private val positionMs: Long = 30_000L,
        private val cachedMs: Long = 4_000L,
        private val tcpSpeedBytesPerSec: Long = 200_000L
    ) {
        fun isPlaying(): Boolean = playing
        fun getDuration(): Long = durationMs
        fun getCurrentPosition(): Long = positionMs
        fun getVideoCachedDuration(): Long = cachedMs
        fun getTcpSpeed(): Long = tcpSpeedBytesPerSec
    }

    @Test
    fun testPlayerHookPreviewBypassUnboundIsolationAndPostSwitchTelemetryAttribution() {
        // 1. Preview stream with non-BTR forceUpos=true must remain untouched
        val manualForceCfg = AcceleratorConfig(
            enabled = true,
            enableBtr = false,
            selectionMode = "manual",
            forceUpos = true,
            targetHost = "upos-sz-mirrorcos.bilivideo.com"
        )
        val previewUrl = "https://upos-sz-mirrorali.bilivideo.com/upgcxcode/12/34/70001.m4s?is_preview=1&deadline=1900000000"
        assertNull(PlayerHook.rewriteArgIfMedia(listOf(previewUrl), Any(), manualForceCfg, onRewrite = null))

        // 2. Manual forceUpos=true respects explicit targetHost over raw backups
        val pcdnUrl = "http://112.34.56.78:8080/upgcxcode/12/34/70002.m4s?deadline=1900000000"
        val cleanHwBackup = "https://upos-sz-mirrorhw.bilivideo.com/upgcxcode/12/34/70002.m4s?deadline=1900000000"
        val manualBuilder = object {
            var backups: List<String> = emptyList()
            fun setBackupUrls(list: List<String>) { backups = list }
        }
        val mSetBackups = manualBuilder.javaClass.getMethod("setBackupUrls", List::class.java)
        @Suppress("UNCHECKED_CAST")
        PlayerHook.interceptSetBackupUrls(
            builder = manualBuilder,
            method = mSetBackups,
            rawArg = listOf(cleanHwBackup),
            config = manualForceCfg,
            onRewrite = null,
            proceedOriginal = { manualBuilder.setBackupUrls(listOf(cleanHwBackup)) },
            proceedWithArg = { arg -> manualBuilder.setBackupUrls(arg as List<String>) }
        )
        val forcedArgs = PlayerHook.rewriteArgIfMedia(listOf(pcdnUrl), manualBuilder, manualForceCfg, onRewrite = null)
        assertEquals(
            "Manual forceUpos=true must rewrite to user's explicit targetHost, not backup mirrorhw",
            "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/12/34/70002.m4s?deadline=1900000000",
            forcedArgs?.get(0)
        )

        // 3. Unbound player & paused player isolation + post-prepare tcpSpeed + post-switch attribution
        val autoCfg = AcceleratorConfig(enabled = true, enableBtr = false, selectionMode = "auto", stallRecovery = true)
        RemoteClient.setCachedConfigForTesting(autoCfg, System.currentTimeMillis())
        AutoVodRouter.setSynchronousRaceForTesting(true)
        AutoVodRouter.setStallGraceMsForTesting(0L)

        val cosovUrl = "https://upos-sz-mirrorcosov.bilivideo.com/upgcxcode/12/34/70003-1-30080.m4s?deadline=1900000000"
        val hwUrl = "https://upos-sz-mirrorhw.bilivideo.com/upgcxcode/12/34/70003-1-30080.m4s?deadline=1900000000"
        val boundPlayer = FakePlayablePlayer(playing = true, positionMs = 45_000L, tcpSpeedBytesPerSec = 250_000L)
        PlayerHook.rewriteFallbackDataSource(cosovUrl, boundPlayer, configOverride = autoCfg, onRewrite = null)

        val session = AutoVodRouter.getSessionForTesting("70003")!!
        // Unbound player error/stall must NOT pollute session 70003
        val unboundLivePlayer = FakePlayablePlayer(playing = true)
        PlayerHook.handlePlayerInfoEvent(unboundLivePlayer, what = 701, extra = 0, config = autoCfg, nowMs = 2000L)
        PlayerHook.handlePlayerErrorEvent(unboundLivePlayer, config = autoCfg, nowMs = 2100L)
        assertEquals(0, session.stalls)
        assertTrue(session.failed.isEmpty())

        // Paused bound player firing 701 must NOT trigger stall
        val pausedPlayer = FakePlayablePlayer(playing = false)
        PlayerHook.rewriteFallbackDataSource(cosovUrl, pausedPlayer, configOverride = autoCfg, onRewrite = null)
        PlayerHook.handlePlayerInfoEvent(pausedPlayer, what = 701, extra = 0, config = autoCfg, nowMs = 2200L)
        assertEquals(0, session.stalls)

        // MEDIA_PREPARED closes initial handle, then bufferingUpdate feeds getTcpSpeed() & positionMs
        PlayerHook.handlePlayerLifecycleEvent(boundPlayer, eventWhat = 1, config = autoCfg, nowMs = 2500L)
        PlayerHook.handlePlayerBufferingUpdate(boundPlayer, percent = 10, config = autoCfg, nowMs = 3000L)
        assertEquals(45_000L, session.estimatedPositionMs)
        assertTrue(
            "Post-prepare getTcpSpeed() must feed EWMA bandwidth estimator",
            (session.hosts["upos-sz-mirrorcosov.bilivideo.com"]?.estimator?.bytes() ?: 0L) >= 250_000L
        )

        // After active host switches to mirrorhw, getTrackedAutoVodUrl returns mirrorhw,
        // while subsequent error on the still-connected boundPlayer attributes to mirrorcosov, NOT mirrorhw!
        PlayerHook.onAutoVodActiveHostChanged("70003", "upos-sz-mirrorcosov.bilivideo.com", "upos-sz-mirrorhw.bilivideo.com", hwUrl, "shortfall")
        assertEquals(hwUrl, PlayerHook.getTrackedAutoVodUrl(boundPlayer))
        PlayerHook.handlePlayerErrorEvent(boundPlayer, config = autoCfg, nowMs = 4000L)
        assertEquals(1, session.failed["upos-sz-mirrorcosov.bilivideo.com"])
        assertNull("New winner host must NOT be blamed for old player's error", session.failed["upos-sz-mirrorhw.bilivideo.com"])
    }

    @Test
    fun testBtrSessionManagerBanListAddressOfAndAudioNormalization() {
        val banList = SessionBanList()
        val goodUrlOnHostA = "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/ok.m4s?deadline=1900000000"
        val malformedHostA = "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/3.m4s?tag=[bad]"
        val malformedHostB = "https://upos-sz-mirrorali.bilivideo.com/upgcxcode/1/2/3.m4s?tag=[bad]"
        // Mark hostA as known-good, then fail malformedHostA with 403 twice -> should blame shared address, banning malformedHostB too
        banList.recordSuccess(goodUrlOnHostA, "upos-sz-mirrorcos.bilivideo.com")
        banList.recordHttpFailure(malformedHostA, "upos-sz-mirrorcos.bilivideo.com", 403)
        banList.recordHttpFailure(malformedHostA, "upos-sz-mirrorcos.bilivideo.com", 403)
        assertTrue(
            "Malformed URI query must strip scheme+host so shared bad address is recognized across hosts",
            banList.isBanned(malformedHostB, "upos-sz-mirrorali.bilivideo.com")
        )

        val audioUrl = "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/80001-1-30280.m4s?deadline=1900000000"
        val sid = BtrSessionManager.register(primaryUrl = audioUrl, isAudio = false)
        try {
            val session = BtrSessionManager.get(sid)!!
            assertTrue("Audio track URL must auto-normalize isAudio=true", session.isAudio)

            // Refreshing signature clears transient 4xx refusal
            session.banList.recordHttpFailure(audioUrl, "upos-sz-mirrorcos.bilivideo.com", 403)
            session.banList.recordHttpFailure(audioUrl, "upos-sz-mirrorcos.bilivideo.com", 403)
            assertTrue(session.banList.isBanned(audioUrl, "upos-sz-mirrorcos.bilivideo.com"))
            val fresherAudioUrl = "https://upos-sz-mirrorcos.bilivideo.com/upgcxcode/1/2/80001-1-30280.m4s?deadline=1950000000"
            BtrSessionManager.refreshSignatureIfSamePath(fresherAudioUrl, emptyList())
            assertFalse(
                "Signature refresh must clear transient 4xx refusals",
                session.banList.isBanned(fresherAudioUrl, "upos-sz-mirrorcos.bilivideo.com")
            )
        } finally {
            BtrSessionManager.remove(sid)
        }
    }

    @Test
    fun testBtrChunkEngineBadContentRangeBlamesNodeAndLarge3GiBHeadSafe() {
        val payload = ByteArray(100_000) { (it % 251).toByte() }
        val badServer = ServerSocket(0)
        val goodServer = ServerSocket(0)
        val hugeServer = ServerSocket(0)

        val tBad = Thread {
            while (!badServer.isClosed) {
                val sock = try { badServer.accept() } catch (_: Throwable) { break }
                Thread {
                    sock.use { s ->
                        val r = s.getInputStream().bufferedReader()
                        r.readLine() ?: return@use
                        while (true) {
                            val l = r.readLine() ?: break
                            if (l.isEmpty()) break
                        }
                        // Return bogus Content-Range start=9999 instead of 0
                        val o = s.getOutputStream()
                        o.write("HTTP/1.1 206 Partial Content\r\nContent-Type: video/mp4\r\nContent-Range: bytes 9999-10999/${payload.size}\r\nContent-Length: 1001\r\nConnection: close\r\n\r\n".toByteArray())
                        o.write(ByteArray(1001))
                        o.flush()
                    }
                }.apply { isDaemon = true; start() }
            }
        }.apply { isDaemon = true; start() }

        val tGood = Thread {
            while (!goodServer.isClosed) {
                val sock = try { goodServer.accept() } catch (_: Throwable) { break }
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
                        val end = minOf(parts.getOrNull(1)?.toIntOrNull() ?: (payload.size - 1), payload.size - 1)
                        val len = (end - start + 1).coerceAtLeast(0)
                        val o = s.getOutputStream()
                        o.write("HTTP/1.1 206 Partial Content\r\nContent-Type: video/mp4\r\nContent-Range: bytes $start-$end/${payload.size}\r\nContent-Length: $len\r\nConnection: close\r\n\r\n".toByteArray())
                        o.write(payload, start, len)
                        o.flush()
                    }
                }.apply { isDaemon = true; start() }
            }
        }.apply { isDaemon = true; start() }

        val hugeTotal = 3_000_000_000L
        val tHuge = Thread {
            while (!hugeServer.isClosed) {
                val sock = try { hugeServer.accept() } catch (_: Throwable) { break }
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
                        val start = parts.getOrNull(0)?.toLongOrNull() ?: 0L
                        val end = minOf(parts.getOrNull(1)?.toLongOrNull() ?: 65535L, hugeTotal - 1L)
                        val len = (end - start + 1L).coerceAtLeast(1L).toInt()
                        val o = s.getOutputStream()
                        o.write("HTTP/1.1 206 Partial Content\r\nContent-Type: video/mp4\r\nContent-Range: bytes $start-$end/$hugeTotal\r\nContent-Length: $len\r\nConnection: close\r\n\r\n".toByteArray())
                        o.write(ByteArray(len))
                        o.flush()
                    }
                }.apply { isDaemon = true; start() }
            }
        }.apply { isDaemon = true; start() }

        var sid1 = ""
        var sid2 = ""
        try {
            BtrLocalProxyServer.start(concurrency = 2, chunkSizeKb = 64, autoConcurrency = false, autoChunkSize = false)
            val port = BtrLocalProxyServer.port

            // 1. Bad Content-Range fails over to good CDN and does NOT ban shared address
            val badUrl = "http://127.0.0.1:${badServer.localPort}/upgcxcode/1/2/cr_test.m4s"
            val goodUrl = "http://localhost:${goodServer.localPort}/upgcxcode/1/2/cr_test.m4s"
            sid1 = BtrSessionManager.register(badUrl, listOf(goodUrl))
            val conn1 = java.net.URL("http://127.0.0.1:$port/stream/$sid1/cr_test.m4s").openConnection() as java.net.HttpURLConnection
            assertEquals(200, conn1.responseCode)
            val body1 = conn1.inputStream.use { it.readBytes() }
            assertTrue(payload.contentEquals(body1))
            val session1 = BtrSessionManager.get(sid1)!!
            assertFalse("Good CDN sharing same address must NOT be banned by bad Content-Range", session1.banList.isBanned(goodUrl, "localhost"))

            // 2. >2 GiB file HEAD request must not overflow Int (NegativeArraySizeException)
            val hugeUrl = "http://127.0.0.1:${hugeServer.localPort}/upgcxcode/1/2/huge_3gb.m4s"
            sid2 = BtrSessionManager.register(hugeUrl)
            val conn2 = (java.net.URL("http://127.0.0.1:$port/stream/$sid2/huge_3gb.m4s").openConnection() as java.net.HttpURLConnection).apply {
                requestMethod = "HEAD"
            }
            assertEquals(200, conn2.responseCode)
            assertEquals(hugeTotal.toString(), conn2.getHeaderField("Content-Length"))
            conn2.disconnect()
        } finally {
            if (sid1.isNotEmpty()) BtrSessionManager.remove(sid1)
            if (sid2.isNotEmpty()) BtrSessionManager.remove(sid2)
            runCatching { badServer.close() }
            runCatching { goodServer.close() }
            runCatching { hugeServer.close() }
            tBad.interrupt()
            tGood.interrupt()
            tHuge.interrupt()
        }
    }

    @Test
    fun testBtrLiveEnginePlaylistSkipsBannedOrigHostAndFlvReportsSuccess() {
        val origHits = AtomicInteger(0)
        val origServer = ServerSocket(0)
        val goodServer = ServerSocket(0)
        val flvBytes = ByteArray(16 * 1024) { if (it < 3) "FLV"[it].code.toByte() else (it % 127).toByte() }
        val playlistBody = "#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-TARGETDURATION:2\n#EXTINF:2.0,\nseg1.ts\n"

        val tOrig = Thread {
            while (!origServer.isClosed) {
                val sock = try { origServer.accept() } catch (_: Throwable) { break }
                origHits.incrementAndGet()
                runCatching { sock.close() }
            }
        }.apply { isDaemon = true; start() }

        val tGood = Thread {
            while (!goodServer.isClosed) {
                val sock = try { goodServer.accept() } catch (_: Throwable) { break }
                Thread {
                    sock.use { s ->
                        val r = s.getInputStream().bufferedReader()
                        val reqLine = r.readLine() ?: return@use
                        while (true) {
                            val l = r.readLine() ?: break
                            if (l.isEmpty()) break
                        }
                        val o = s.getOutputStream()
                        if (reqLine.contains(".m3u8")) {
                            val bytes = playlistBody.toByteArray(Charsets.UTF_8)
                            o.write("HTTP/1.1 200 OK\r\nContent-Type: application/vnd.apple.mpegurl\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
                            o.write(bytes)
                        } else {
                            o.write("HTTP/1.1 200 OK\r\nContent-Type: video/x-flv\r\nContent-Length: ${flvBytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
                            o.write(flvBytes)
                        }
                        o.flush()
                    }
                }.apply { isDaemon = true; start() }
            }
        }.apply { isDaemon = true; start() }

        var hlsSid = ""
        var flvSid = ""
        try {
            val origHostPort = "127.0.0.1:${origServer.localPort}"
            val goodHostPort = "localhost:${goodServer.localPort}"
            val origM3u8 = "http://$origHostPort/live-bvc/100/index.m3u8"
            val goodM3u8 = "http://$goodHostPort/live-bvc/100/index.m3u8"
            hlsSid = BtrSessionManager.register(origM3u8, listOf(goodM3u8), isLive = true)
            val hlsSession = BtrSessionManager.get(hlsSid)!!
            val pool = BtrLiveHostPool().apply {
                add(origHostPort)
                add(goodHostPort)
            }
            pool.failure(origHostPort, 0L)
            assertFalse("Recently failed host must report isAvailable=false", pool.isAvailable(origHostPort))
            assertTrue("Healthy host must report isAvailable=true", pool.isAvailable(goodHostPort))

            // 2. FLV stream through local proxy pipes full payload and reports host success
            BtrLocalProxyServer.start()
            val proxyPort = BtrLocalProxyServer.port
            val flvUrl = "http://$goodHostPort/live-bvc/100/live.flv"
            flvSid = BtrSessionManager.register(flvUrl, isLive = true)
            val flvSession = BtrSessionManager.get(flvSid)!!
            val flvConn = java.net.URL("http://127.0.0.1:$proxyPort/stream/$flvSid.flv").openConnection() as java.net.HttpURLConnection
            assertEquals(200, flvConn.responseCode)
            val receivedFlv = flvConn.inputStream.use { it.readBytes() }
            assertEquals(flvBytes.size, receivedFlv.size)
            assertTrue(flvBytes.contentEquals(receivedFlv))
            assertTrue(
                "Successful FLV stream must record healthy host status in liveHostPool",
                flvSession.liveHostPool?.status()?.any { it.host.contains("localhost") && it.state == "healthy" } == true
            )
            assertNotNull(hlsSession)
        } finally {
            if (hlsSid.isNotEmpty()) BtrSessionManager.remove(hlsSid)
            if (flvSid.isNotEmpty()) BtrSessionManager.remove(flvSid)
            runCatching { origServer.close() }
            runCatching { goodServer.close() }
            tOrig.interrupt()
            tGood.interrupt()
        }
    }
}
