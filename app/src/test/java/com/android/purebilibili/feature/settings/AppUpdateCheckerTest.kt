package com.android.purebilibili.feature.settings

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.assertFailsWith
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {

    private val officialApi = AppUpdateRepository.apiReleasesUrl
    private val mirror = AppUpdateMirrorPreference(
        enabled = true,
        source = AppUpdateMirror.CUSTOM,
        customPrefix = "https://mirror.example/github/",
    )
    private val officialApk = "${AppUpdateRepository.downloadPrefix}v1.2.3/BiliPai.apk"
    private val releases = """
        [{"tag_name":"v1.2.3","immutable":true,"html_url":"https://example.com/",
          "assets":[{"name":"BiliPai.apk","browser_download_url":"$officialApk","digest":"sha256:123"}]}]
    """.trimIndent()

    @Test
    fun `release lookup falls back only for this project and keeps official download links`() = runTest {
        val requests = mutableListOf<String>()
        val release = AppUpdateChecker.loadReleaseCandidate(mirror, false) { url ->
            requests += url
            if (url == officialApi) throw IOException("offline")
            releases
        }
        assertEquals(listOf(officialApi, mirror.customPrefix + officialApi), requests)
        val result = requireNotNull(release)
        assertEquals(officialApk, result.assets.single().downloadUrl)
        assertEquals("${AppUpdateRepository.webReleasesUrl}/tag/v1.2.3", result.releaseUrl)
        assertTrue(result.assets.single().sha256Digest == null)
        assertFalse(result.isImmutable)
    }

    @Test
    fun `mirror cannot substitute another download origin or override an official response`() = runTest {
        val direct = AppUpdateChecker.loadReleaseCandidate(mirror, false) { url ->
            assertEquals(officialApi, url)
            releases
        }
        assertTrue(requireNotNull(direct).isImmutable)
        val invalid = AppUpdateChecker.loadReleaseCandidate(mirror, false) { url ->
            if (url == officialApi) "not JSON" else releases.replace("github.com", "other.example")
        }
        assertTrue(invalid == null)
    }

    @Test
    fun `disabled mirror and cancellation do not trigger fallback requests`() = runTest {
        val requests = mutableListOf<String>()
        assertFailsWith<IOException> {
            AppUpdateChecker.loadReleaseCandidate(mirror.copy(enabled = false), false) {
                requests += it
                throw IOException("offline")
            }
        }
        assertFailsWith<CancellationException> {
            AppUpdateChecker.loadReleaseCandidate(mirror, false) {
                requests += it
                throw CancellationException("cancelled")
            }
        }
        assertEquals(listOf(officialApi, officialApi), requests)
    }

    @Test
    fun `normalizeVersion should trim v prefix and preserve beta suffix`() {
        assertEquals("5.3.1 Beta1", AppUpdateChecker.normalizeVersion("v5.3.1 Beta1"))
        assertEquals("5.3.1-beta.1", AppUpdateChecker.normalizeVersion(" V5.3.1-beta.1 "))
    }

    @Test
    fun `isRemoteNewer should compare semantic version parts`() {
        assertTrue(AppUpdateChecker.isRemoteNewer("5.3.1", "5.3.2"))
        assertTrue(AppUpdateChecker.isRemoteNewer("5.3.1", "5.4.0"))
        assertFalse(AppUpdateChecker.isRemoteNewer("5.3.1", "5.3.1"))
        assertFalse(AppUpdateChecker.isRemoteNewer("5.3.2", "5.3.1"))
    }

    @Test
    fun `isRemoteNewer should handle different part lengths`() {
        assertTrue(AppUpdateChecker.isRemoteNewer("5.3", "5.3.1"))
        assertFalse(AppUpdateChecker.isRemoteNewer("5.3.1", "5.3"))
    }

    @Test
    fun `isRemoteNewer should detect newer beta within same base version`() {
        assertTrue(AppUpdateChecker.isRemoteNewer("7.0.0 Beta1", "7.0.0 Beta2"))
        assertFalse(AppUpdateChecker.isRemoteNewer("7.0.0 Beta2", "7.0.0 Beta1"))
    }

    @Test
    fun `stable release should be newer than beta of same version`() {
        assertTrue(AppUpdateChecker.isRemoteNewer("7.0.0 Beta2", "7.0.0"))
        assertFalse(AppUpdateChecker.isRemoteNewer("7.0.0", "7.0.0 Beta3"))
    }

    @Test
    fun `rc release should sort between beta and stable of same version`() {
        assertTrue(AppUpdateChecker.isRemoteNewer("7.0.0 Beta5", "7.0.0 RC"))
        assertTrue(AppUpdateChecker.isRemoteNewer("7.0.0 RC", "7.0.0 RC2"))
        assertTrue(AppUpdateChecker.isRemoteNewer("7.0.0 RC", "7.0.0"))
        assertFalse(AppUpdateChecker.isRemoteNewer("7.0.0 RC", "7.0.0 Beta5"))
    }

    @Test
    fun `selectLatestReleaseCandidate should ignore prereleases even on a beta install`() {
        val release = AppUpdateChecker.selectLatestReleaseCandidate(
            rawReleaseJson = """
            [
              {
                "tag_name": "v7.0.0 Beta2",
                "html_url": "https://example.com/beta2",
                "body": "beta2 notes",
                "published_at": "2026-03-15T10:00:00Z",
                "draft": false,
                "prerelease": true,
                "assets": []
              },
              {
                "tag_name": "v6.9.9",
                "html_url": "https://example.com/stable",
                "body": "stable notes",
                "published_at": "2026-03-14T10:00:00Z",
                "draft": false,
                "prerelease": false,
                "assets": [{
                  "name": "BiliPai-v6.9.9.apk",
                  "browser_download_url": "https://example.com/stable.apk",
                  "content_type": "application/vnd.android.package-archive"
                }]
              }
            ]
            """.trimIndent()
        )

        assertEquals("v6.9.9", release?.tagName)
    }

    @Test
    fun `selectLatestReleaseCandidate should ignore prerelease for stable channel`() {
        val release = AppUpdateChecker.selectLatestReleaseCandidate(
            rawReleaseJson = """
            [
              {
                "tag_name": "v7.0.1 Beta1",
                "html_url": "https://example.com/beta",
                "body": "beta notes",
                "published_at": "2026-03-15T10:00:00Z",
                "draft": false,
                "prerelease": true,
                "assets": []
              },
              {
                "tag_name": "v7.0.0",
                "html_url": "https://example.com/stable",
                "body": "stable notes",
                "published_at": "2026-03-14T10:00:00Z",
                "draft": false,
                "prerelease": false,
                "assets": [{
                  "name": "BiliPai-v7.0.0.apk",
                  "browser_download_url": "https://example.com/stable.apk",
                  "content_type": "application/vnd.android.package-archive"
                }]
              }
            ]
            """.trimIndent()
        )

        assertEquals("v7.0.0", release?.tagName)
    }

    @Test
    fun `selectLatestReleaseCandidate should ignore stable releases without an apk`() {
        val release = AppUpdateChecker.selectLatestReleaseCandidate(
            rawReleaseJson = """
            [{
              "tag_name": "v8.0.0",
              "draft": false,
              "prerelease": false,
              "assets": [{
                "name": "build-metadata.json",
                "browser_download_url": "https://example.com/build-metadata.json",
                "content_type": "application/json"
              }]
            }]
            """.trimIndent()
        )

        assertEquals(null, release)
    }

    @Test
    fun `selectLatestReleaseCandidate should include prerelease with apk for beta channel`() {
        val release = AppUpdateChecker.selectLatestReleaseCandidate(
            rawReleaseJson = """
            [
              {
                "tag_name": "v7.1.0 Beta1",
                "html_url": "https://example.com/beta",
                "body": "beta notes",
                "published_at": "2026-03-15T10:00:00Z",
                "draft": false,
                "prerelease": true,
                "assets": [{
                  "name": "BiliPai-v7.1.0-Beta1.apk",
                  "browser_download_url": "https://example.com/beta.apk",
                  "content_type": "application/vnd.android.package-archive"
                }]
              },
              {
                "tag_name": "v7.0.0",
                "html_url": "https://example.com/stable",
                "body": "stable notes",
                "published_at": "2026-03-14T10:00:00Z",
                "draft": false,
                "prerelease": false,
                "assets": [{
                  "name": "BiliPai-v7.0.0.apk",
                  "browser_download_url": "https://example.com/stable.apk",
                  "content_type": "application/vnd.android.package-archive"
                }]
              }
            ]
            """.trimIndent(),
            includePrerelease = true
        )

        assertEquals("v7.1.0 Beta1", release?.tagName)
    }

    @Test
    fun `beta channel should fall back to stable when prerelease has no apk`() {
        val release = AppUpdateChecker.selectLatestReleaseCandidate(
            rawReleaseJson = """
            [
              {
                "tag_name": "v7.1.0 Beta1",
                "html_url": "https://example.com/beta",
                "body": "beta notes",
                "published_at": "2026-03-15T10:00:00Z",
                "draft": false,
                "prerelease": true,
                "assets": [{
                  "name": "build-metadata.json",
                  "browser_download_url": "https://example.com/build-metadata.json",
                  "content_type": "application/json"
                }]
              },
              {
                "tag_name": "v7.0.0",
                "html_url": "https://example.com/stable",
                "body": "stable notes",
                "published_at": "2026-03-14T10:00:00Z",
                "draft": false,
                "prerelease": false,
                "assets": [{
                  "name": "BiliPai-v7.0.0.apk",
                  "browser_download_url": "https://example.com/stable.apk",
                  "content_type": "application/vnd.android.package-archive"
                }]
              }
            ]
            """.trimIndent(),
            includePrerelease = true
        )

        assertEquals("v7.0.0", release?.tagName)
    }

    @Test
    fun `stable channel should keep ignoring prerelease when includePrerelease is false`() {
        val release = AppUpdateChecker.selectLatestReleaseCandidate(
            rawReleaseJson = """
            [
              {
                "tag_name": "v7.1.0 Beta1",
                "html_url": "https://example.com/beta",
                "body": "beta notes",
                "published_at": "2026-03-15T10:00:00Z",
                "draft": false,
                "prerelease": true,
                "assets": [{
                  "name": "BiliPai-v7.1.0-Beta1.apk",
                  "browser_download_url": "https://example.com/beta.apk",
                  "content_type": "application/vnd.android.package-archive"
                }]
              },
              {
                "tag_name": "v7.0.0",
                "html_url": "https://example.com/stable",
                "body": "stable notes",
                "published_at": "2026-03-14T10:00:00Z",
                "draft": false,
                "prerelease": false,
                "assets": [{
                  "name": "BiliPai-v7.0.0.apk",
                  "browser_download_url": "https://example.com/stable.apk",
                  "content_type": "application/vnd.android.package-archive"
                }]
              }
            ]
            """.trimIndent(),
            includePrerelease = false
        )

        assertEquals("v7.0.0", release?.tagName)
    }

    @Test
    fun `parseReleaseAssets should keep apk metadata and sidecar assets`() {
        val assets = AppUpdateChecker.parseReleaseAssets(
            """
            {
              "assets": [
                {
                  "name": "BiliPai-v6.9.3.apk",
                  "browser_download_url": "https://example.com/BiliPai-v6.9.3.apk",
                  "size": 104857600,
                  "content_type": "application/vnd.android.package-archive"
                },
                {
                  "name": "BiliPai-v6.9.3-arm64-v8a.apk",
                  "browser_download_url": "https://example.com/BiliPai-v6.9.3-arm64-v8a.apk",
                  "size": 73400320,
                  "content_type": "application/vnd.android.package-archive"
                },
                {
                  "name": "checksums.txt",
                  "browser_download_url": "https://example.com/checksums.txt",
                  "size": 512,
                  "content_type": "text/plain"
                }
              ]
            }
            """.trimIndent()
        )

        assertEquals(3, assets.size)
        assertEquals("BiliPai-v6.9.3.apk", assets[0].name)
        assertEquals("https://example.com/BiliPai-v6.9.3.apk", assets[0].downloadUrl)
        assertEquals(104857600L, assets[0].sizeBytes)
        assertEquals("application/vnd.android.package-archive", assets[0].contentType)
        assertTrue(assets.take(2).all { it.isApk })
        assertTrue(assets.last().isChecksumsFile)
    }

    @Test
    fun `parseReleaseAssets should return empty list when assets are missing`() {
        assertTrue(AppUpdateChecker.parseReleaseAssets("""{"tag_name":"v6.9.3"}""").isEmpty())
    }

    @Test
    fun `selectLatestReleaseCandidate should parse immutable release and sidecar assets`() {
        val release = AppUpdateChecker.selectLatestReleaseCandidate(
            rawReleaseJson = """
            [
              {
                "tag_name": "v7.3.3",
                "html_url": "https://example.com/release",
                "body": "notes",
                "published_at": "2026-04-03T10:00:00Z",
                "draft": false,
                "prerelease": false,
                "immutable": true,
                "assets": [
                  {
                    "name": "BiliPai-release-7.3.3.apk",
                    "browser_download_url": "https://example.com/app.apk",
                    "size": 100,
                    "content_type": "application/vnd.android.package-archive",
                    "digest": "sha256:abc123"
                  },
                  {
                    "name": "build-metadata.json",
                    "browser_download_url": "https://example.com/build-metadata.json",
                    "size": 50,
                    "content_type": "application/json"
                  },
                  {
                    "name": "checksums.txt",
                    "browser_download_url": "https://example.com/checksums.txt",
                    "size": 12,
                    "content_type": "text/plain"
                  },
                  {
                    "name": "verification-metadata.json",
                    "browser_download_url": "https://example.com/verification-metadata.json",
                    "size": 64,
                    "content_type": "application/json"
                  }
                ]
              }
            ]
            """.trimIndent()
        )

        assertTrue(release?.isImmutable == true)
        assertEquals(4, release?.assets?.size)
        assertEquals("abc123", release?.assets?.firstOrNull()?.sha256Digest)
        assertTrue(release?.assets?.any { it.isBuildMetadata } == true)
        assertTrue(release?.assets?.any { it.isChecksumsFile } == true)
        assertTrue(release?.assets?.any { it.isVerificationMetadata } == true)
    }

    @Test
    fun `parseBuildMetadata should extract commit workflow and artifact digests`() {
        val metadata = AppUpdateChecker.parseBuildMetadata(
            """
            {
              "schemaVersion": 1,
              "appId": "com.android.purebilibili",
              "versionName": "7.3.3",
              "versionCode": 135,
              "gitCommitSha": "abcdef1234567890",
              "gitRef": "refs/tags/v7.3.3",
              "workflowRunId": "123456789",
              "workflowRunUrl": "https://github.com/jay3-yy/BiliPai/actions/runs/123456789",
              "releaseTag": "v7.3.3",
              "generatedAt": "2026-04-03T10:00:00Z",
              "artifacts": [
                {
                  "name": "BiliPai-release-7.3.3.apk",
                  "sha256": "feedbeef",
                  "sizeBytes": 100
                }
              ]
            }
            """.trimIndent()
        )

        assertEquals("abcdef1234567890", metadata?.gitCommitSha)
        assertEquals("123456789", metadata?.workflowRunId)
        assertEquals("v7.3.3", metadata?.releaseTag)
        assertEquals("feedbeef", metadata?.artifacts?.singleOrNull()?.sha256)
    }

    @Test
    fun `parseVerificationMetadata should extract attestation evidence`() {
        val metadata = AppUpdateChecker.parseVerificationMetadata(
            """
            {
              "attestationUrl": "https://github.com/jay3-yy/BiliPai/attestations/123",
              "bundleFileName": "build-provenance.intoto.jsonl",
              "predicateType": "https://slsa.dev/provenance/v1"
            }
            """.trimIndent()
        )

        assertEquals("https://github.com/jay3-yy/BiliPai/attestations/123", metadata?.attestationUrl)
        assertEquals("build-provenance.intoto.jsonl", metadata?.bundleFileName)
        assertEquals("https://slsa.dev/provenance/v1", metadata?.predicateType)
    }

    @Test
    fun `latest published stable release wins across version epochs`() {
        val release = AppUpdateChecker.selectLatestReleaseCandidate(
            rawReleaseJson = """
            [
              {
                "tag_name": "v9.9.9.8.7",
                "published_at": "2026-08-02T10:00:00Z",
                "draft": false,
                "prerelease": false,
                "assets": [{
                  "name": "BiliPai-9.9.9.8.7.apk",
                  "browser_download_url": "https://example.com/legacy.apk",
                  "content_type": "application/vnd.android.package-archive"
                }]
              },
              {
                "tag_name": "v0.1.0",
                "published_at": "2026-08-04T10:00:00Z",
                "draft": false,
                "prerelease": false,
                "assets": [{
                  "name": "BiliPai-0.1.0.apk",
                  "browser_download_url": "https://example.com/current.apk",
                  "content_type": "application/vnd.android.package-archive"
                }]
              }
            ]
            """.trimIndent()
        )

        assertEquals("v0.1.0", release?.tagName)
    }

    @Test
    fun `version code is authoritative when release metadata is available`() {
        val metadata = AppReleaseBuildMetadata(versionName = "0.1.1", versionCode = 283)

        assertTrue(
            AppUpdateChecker.shouldOfferUpdate(
                currentVersion = "0.1.0",
                currentVersionCode = 282,
                latestVersion = "0.1.1",
                buildMetadata = metadata
            )
        )
        assertFalse(
            AppUpdateChecker.shouldOfferUpdate(
                currentVersion = "0.1.0",
                currentVersionCode = 283,
                latestVersion = "0.1.1",
                buildMetadata = metadata
            )
        )
    }

    @Test
    fun `rate limited api falls back to public release web feed`() = runTest {
        val atomUrl = "${AppUpdateRepository.webReleasesUrl}.atom"
        val assetsUrl = "${AppUpdateRepository.webReleasesUrl}/expanded_assets/v0.14.5-fork.3"
        val atom = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <id>tag:github.com,2008:Repository/1/v0.14.5-fork.3</id>
                <updated>2026-12-19T05:52:46Z</updated>
                <link rel="alternate" type="text/html" href="https://github.com/cfjtt/BiliPai/releases/tag/v0.14.5-fork.3"/>
                <title>BiliPai 0.14.5-fork.3 (Fork)</title>
                <content type="html">&lt;h2&gt;BiliPai Fork 0.14.5-fork.3&lt;/h2&gt;
&lt;ul&gt;
&lt;li&gt;分支：&lt;code&gt;workbuddy-biliPai&lt;/code&gt;&lt;/li&gt;
&lt;/ul&gt;</content>
              </entry>
            </feed>
        """.trimIndent()
        val assetsHtml = """
            <div><ul>
              <li class="Box-row">
                <a href="/cfjtt/BiliPai/releases/download/v0.14.5-fork.3/BiliPai-0.14.5-fork.3-dev.apk"><span>BiliPai-0.14.5-fork.3-dev.apk</span></a>
                <span>sha256:691f65317203b7da51e3fb66b904e5f2203e07710daf36a0284bd4ae782c03c1</span>
                <span>36.6 MB</span>
              </li>
              <li class="Box-row">
                <a href="/cfjtt/BiliPai/releases/download/v0.14.5-fork.3/build-metadata.json"><span>build-metadata.json</span></a>
                <span>630 Bytes</span>
              </li>
            </ul></div>
        """.trimIndent()
        val requests = mutableListOf<String>()
        val release = AppUpdateChecker.loadReleaseCandidate(AppUpdateMirrorPreference(), false) { url ->
            requests += url
            when (url) {
                officialApi -> throw GitHubRateLimitException("HTTP 403 rate limit")
                atomUrl -> atom
                assetsUrl -> assetsHtml
                else -> throw IOException("unexpected request: ${'$'}url")
            }
        }
        assertEquals(listOf(officialApi, atomUrl, assetsUrl), requests)
        val result = requireNotNull(release)
        assertEquals("v0.14.5-fork.3", result.tagName)
        assertEquals("${AppUpdateRepository.webReleasesUrl}/tag/v0.14.5-fork.3", result.releaseUrl)
        assertEquals("2026-12-19T05:52:46Z", result.publishedAt)
        assertEquals("## BiliPai Fork 0.14.5-fork.3", result.releaseNotes.lines().first())
        assertTrue(result.releaseNotes.contains("- 分支：workbuddy-biliPai"))
        val apk = result.assets.first()
        assertEquals("BiliPai-0.14.5-fork.3-dev.apk", apk.name)
        assertEquals("${AppUpdateRepository.downloadPrefix}v0.14.5-fork.3/BiliPai-0.14.5-fork.3-dev.apk", apk.downloadUrl)
        assertEquals("691f65317203b7da51e3fb66b904e5f2203e07710daf36a0284bd4ae782c03c1", apk.sha256Digest)
        assertTrue(apk.isApk)
        assertTrue(apk.sizeBytes > 36L * 1024 * 1024)
        assertTrue(result.assets.any { it.isBuildMetadata })
    }

    @Test
    fun `web release feed skips tags without apk and prereleases on stable channel`() = runTest {
        val atomUrl = "${AppUpdateRepository.webReleasesUrl}.atom"
        val atom = """
            <feed>
              <entry>
                <updated>2026-12-20T00:00:00Z</updated>
                <link rel="alternate" type="text/html" href="https://github.com/cfjtt/BiliPai/releases/tag/v0.15.0-beta.1"/>
                <content type="html">beta notes</content>
              </entry>
              <entry>
                <updated>2026-12-19T00:00:00Z</updated>
                <link rel="alternate" type="text/html" href="https://github.com/cfjtt/BiliPai/releases/tag/v0.14.6"/>
                <content type="html">no apk here</content>
              </entry>
              <entry>
                <updated>2026-12-18T00:00:00Z</updated>
                <link rel="alternate" type="text/html" href="https://github.com/cfjtt/BiliPai/releases/tag/v0.14.5"/>
                <content type="html">stable notes</content>
              </entry>
            </feed>
        """.trimIndent()
        val requests = mutableListOf<String>()
        val release = AppUpdateChecker.loadReleaseCandidate(AppUpdateMirrorPreference(), false) { url ->
            requests += url
            when (url) {
                officialApi -> throw GitHubRateLimitException("HTTP 403 rate limit")
                atomUrl -> atom
                "${AppUpdateRepository.webReleasesUrl}/expanded_assets/v0.14.6" ->
                    "<ul><li><a href=\"/cfjtt/BiliPai/releases/download/v0.14.6/build-metadata.json\">build-metadata.json</a></li></ul>"
                "${AppUpdateRepository.webReleasesUrl}/expanded_assets/v0.14.5" ->
                    "<ul><li><a href=\"/cfjtt/BiliPai/releases/download/v0.14.5/BiliPai-0.14.5.apk\">BiliPai-0.14.5.apk</a></li></ul>"
                else -> throw IOException("unexpected request: ${'$'}url")
            }
        }
        assertEquals("v0.14.5", requireNotNull(release).tagName)
        assertEquals("stable notes", release.releaseNotes)
        assertFalse(requests.any { it.contains("v0.15.0-beta.1") })
    }

    @Test
    fun `metadata fallback compares version names only within the same epoch`() {
        assertTrue(
            AppUpdateChecker.shouldOfferUpdate(
                currentVersion = "0.1.0",
                currentVersionCode = 282,
                latestVersion = "0.1.1",
                buildMetadata = null
            )
        )
        assertFalse(
            AppUpdateChecker.shouldOfferUpdate(
                currentVersion = "9.9.9.8.7",
                currentVersionCode = 281,
                latestVersion = "0.1.0",
                buildMetadata = null
            )
        )
    }
}
