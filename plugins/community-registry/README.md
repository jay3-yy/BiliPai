# BiliPai 社区扩展源（Standalone BPX v2 Registry）

> 官方插件市场与开发者文档已独立建仓：[jay3-yy/BiliPai-Plugins](https://github.com/jay3-yy/BiliPai-Plugins)（在线源：`https://jay3-yy.github.io/BiliPai-Plugins/registry.json`）。本目录保留作为自建第三方扩展源的模板。

本目录是一套**可独立建仓运行**的 BiliPai BPX v2 社区扩展仓库模板。

## 维护开发契约

[协议与兼容说明](https://github.com/jay3-yy/BiliPai-Plugins/blob/main/docs/SLOTS_AND_RUNTIME.md) 覆盖八个插槽与版本要求。独立建仓后运行 `node --test scripts/bpx-compatibility.test.mjs` 检查兼容行为。

在 BiliPai 主仓库维护 `plugins/tools/`、`plugins/types/bpx-env.d.ts` 和 `docs-site/reference/spec.md`。从主仓库根目录运行 `node plugins/tools/sync-bpx.mjs --registry=../BiliPai-Plugins` 可只读检查模板与独立仓库。确认差异后加 `--write` 同步，随后运行 `node --test plugins/tools/bpx-*.test.mjs`（Node 24）。不提供 `--registry` 时仅检查或同步主仓库的模板和 AI 上下文。

## 用户如何订阅

1. 打开 BiliPai → **设置 → 插件中心 → 外部扩展 → 管理扩展源**
2. 添加以下 `registry.json` 订阅地址（启用 GitHub Pages 后推荐使用 Pages 地址，也可直接使用 raw 地址）：
   - `https://<你的GitHub用户名>.github.io/<仓库名>/registry.json`
   - 或 `https://raw.githubusercontent.com/<你的GitHub用户名>/<仓库名>/main/registry.json`
3. 列表出现「已验签」徽章后即可按槽位浏览、审查源码并一键安装。

---

## 仓库维护者：2 分钟独立建仓与签名初始化

```bash
# 1. 将本目录作为独立仓库初始化并推送到 GitHub（例如 BiliPai-Plugins）
cd plugins/community-registry
git init -b main
git add .
git commit -m "chore: init BiliPai BPX v2 community registry"
git remote add origin https://github.com/<你的用户名>/BiliPai-Plugins.git
git push -u origin main

# 2. 本地生成签名密钥对（默认 ECDSA P-256，全版本兼容 Android 8+；切勿把私钥提交进 Git！）
node scripts/build-registry.mjs --keygen --key-out-dir=/tmp/bpx-keys
```

3. 打开 GitHub 仓库 → **Settings → Secrets and variables → Actions → New repository secret**：
   - Name: `BPX_REGISTRY_PRIVATE_KEY`
   - Value: 粘贴 `/tmp/bpx-keys/bpx-registry-private.pem` 全部内容（含 `-----BEGIN PRIVATE KEY-----` 与 `-----END PRIVATE KEY-----`）
4. 打开 **Settings → Pages → Build and deployment → Source** 选择 **GitHub Actions**。
5. 每次合并 PR 到 `main` 后，`.github/workflows/publish-registry.yml` 会自动：
   - 校验 `extensions/` 下全部 `.bpx.js` / `.bpx.json`；
   - 计算规范化 SHA-256 与加密签名（默认 ECDSA P-256，原生兼容 Android 8+ 全版本，亦支持 Ed25519）；
   - 读取 `revoked.json` 吊销列表；
   - 生成带 `publicKeyPem` 的 `registry.json`，复验所有签名后自动发布到 GitHub Pages。

---

## 社区作者如何开发与投稿

1. Fork 本仓库，在 `extensions/` 下新建 `<扩展短名>.bpx.js`（或 `.bpx.json`）。
2. 在脚本首行加入类型引用，获得 VS Code / WebStorm 完整补全：
   ```js
   /// <reference path="../types/bpx-env.d.ts" />
   /** @type {BpxPackage} */
   globalThis.BPX = { ... };
   ```
3. 本地运行静态体检与电脑端试跑：
   ```bash
   node scripts/validate-bpx.mjs extensions
   node scripts/run-bpx.mjs extensions/<你的文件>.bpx.js
   ```
4. 提交 Pull Request，CI（`validate-pr.yml`）会自动完成格式、权限、域名与 ReDoS 检查，审核合并后自动签名上线。

更多规范请阅读 [CONTRIBUTING.md](./CONTRIBUTING.md)。
