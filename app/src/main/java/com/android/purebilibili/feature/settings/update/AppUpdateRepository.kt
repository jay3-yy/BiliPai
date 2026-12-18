package com.android.purebilibili.feature.settings

import com.android.purebilibili.BuildConfig

/**
 * 自动更新源：固定指向本 fork 仓库自己的 GitHub Release。
 *
 * owner / name 由 Gradle 属性 `bili.repo.owner` / `bili.repo.name` 注入 BuildConfig：
 * - CI 构建时由 workflow 自动传入当前仓库的 owner/name；
 * - 本地构建取 gradle.properties 中的配置（fork 后改成自己的 GitHub 用户名即可）。
 */
internal object AppUpdateRepository {
    private const val DEFAULT_OWNER = "chenfei"
    private const val DEFAULT_NAME = "BiliPai"

    val owner: String = BuildConfig.UPDATE_REPO_OWNER.trim().ifBlank { DEFAULT_OWNER }
    val name: String = BuildConfig.UPDATE_REPO_NAME.trim().ifBlank { DEFAULT_NAME }
    val slug: String get() = "$owner/$name"

    /** GitHub Releases API 列表地址（自动更新检查入口）。 */
    val apiReleasesUrl: String get() = "https://api.github.com/repos/$slug/releases"

    /** 仓库 Releases 网页地址。 */
    val webReleasesUrl: String get() = "https://github.com/$slug/releases"

    /** 最新 Release 下载页（无可用资产时跳转）。 */
    val webLatestReleaseUrl: String get() = "$webReleasesUrl/latest"

    /** Release 资产下载地址前缀（镜像只允许代理本仓库的 Release 资产）。 */
    val downloadPrefix: String get() = "$webReleasesUrl/download/"
}
