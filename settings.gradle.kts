pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    // IDE 自带 JBR 可能高于项目要求；缺少 JDK 21 时允许 Gradle 获取对应工具链。
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

// ASM 补丁插件（ComposeDetachedOwnerGuard）以组合构建提供，独立 classpath，不进入 buildSrc。
includeBuild("build-logic")

// Optional local checkout for deterministic development when GitHub Packages credentials are not
// available. Production/default resolution still uses the exact declared package coordinates.
providers.gradleProperty("bili.miuix.source").orNull?.let { sourcePath ->
    includeBuild(sourcePath) {
        dependencySubstitution {
            substitute(module("top.yukonga.miuix.kmp:miuix-core-android"))
                .using(project(":miuix-core"))
            substitute(module("top.yukonga.miuix.kmp:miuix-ui-android"))
                .using(project(":miuix-ui"))
            substitute(module("top.yukonga.miuix.kmp:miuix-material-android"))
                .using(project(":miuix-material"))
            substitute(module("top.yukonga.miuix.kmp:miuix-blur-android"))
                .using(project(":miuix-blur"))
            substitute(module("top.yukonga.miuix.kmp:miuix-preference-android"))
                .using(project(":miuix-preference"))
            substitute(module("top.yukonga.miuix.kmp:miuix-squircle-android"))
                .using(project(":miuix-squircle"))
            substitute(module("top.yukonga.miuix.kmp:miuix-icons-symbol-android"))
                .using(project(":miuix-icons-symbol"))
            substitute(module("top.yukonga.miuix.kmp:miuix-nav-android"))
                .using(project(":miuix-nav"))
        }
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
            content { excludeModule("org.jetbrains.kotlin", "compose-group-mapping") }
        }
        mavenCentral()
        maven {
            url = uri("https://jitpack.io")
            content { includeGroupByRegex("com\\.github\\..*") }
        }
        // 专用依赖只查询对应仓库，避免在公共仓库和其他私服逐个探测。
        exclusiveContent {
            forRepository {
                ivy {
                    name = "SharedViewKit"
                    url = uri("https://gitee.com/itgsa_sharedviewkit/SharedViewDemo/raw/8a353abbd49ca922ae70253236efab81c68f1c3c/app/libs/")
                    patternLayout { artifact("[module]-[revision].[ext]") }
                    metadataSources { artifact() }
                }
            }
            filter { includeModule("gsai.sdk", "sharedview-kit") }
        }
        // GitHub Packages (compose-miuix-ui/miuix) hosts -SNAPSHOT builds;
        // release / RC versions resolve from mavenCentral().
        // Authentication is required even for public GitHub Packages. Keep credentials outside
        // the repository in ~/.gradle/gradle.properties or environment variables.
        val gprUser = providers.gradleProperty("gpr.user")
            .orElse(providers.environmentVariable("GITHUB_ACTOR"))
        val gprKey = providers.gradleProperty("gpr.key")
            .orElse(providers.environmentVariable("GITHUB_TOKEN"))
        maven {
            name = "GitHubPackagesMiuix"
            url = uri("https://maven.pkg.github.com/compose-miuix-ui/miuix")
            mavenContent {
                snapshotsOnly()
            }
            content {
                includeGroup("top.yukonga.miuix.kmp")
            }
            if (gprUser.isPresent && gprKey.isPresent) {
                credentials {
                    username = gprUser.get()
                    password = gprKey.get()
                }
            }
        }
    }
}

rootProject.name = "BiliPai"
include(":app")
include(":system-animation-stubs")
include(":app-tv")
include(":app-wear")
include(":core-data")
include(":core-database")
include(":core-player")
include(":baselineprofile")
include(":settings-core")
include(":network-core")
include(":plugin-sdk")
include(":design-system")
include(":design-tokens")
include(":material-icons")
include(":brand-motion")
include(":dolby-ffmpeg-decoder")
include(":danmaku-engine")
include(":miuix-navigation")
include(":ci-lint")

 
