# 投稿与自建订阅源

## 发布到默认社区源

1. 在[校验台](/playground)检查代码、权限和最低版本码。v1 的迁移提醒不会阻止投稿。
2. 在 [BiliPai-Plugins](https://github.com/jay3-yy/BiliPai-Plugins) 的 `extensions/` 目录添加单文件扩展，附上使用场景、所需权限和自检结果。
3. 按[投稿规范](https://github.com/jay3-yy/BiliPai-Plugins/blob/main/CONTRIBUTING.md) 提交 PR。合并后由该仓库的发布流程生成订阅源。

## 向主项目提供示例

也可以通过[主项目投稿表单](https://github.com/jay3-yy/BiliPai/issues/new?template=submit-extension.yml)提交精选示例。主项目示例库与默认社区源分别维护。请使用自己的反向域名 ID，保留原创或再分发许可，移除密钥与私人数据，保持代码明文可读。

## 自建订阅源

参考[独立社区源模板](https://github.com/jay3-yy/BiliPai/tree/main/plugins/community-registry)。用 `build-registry.mjs` 生成清单，使用 `--verify` 检查扩展版本、最低应用版本码以及摘要与签名。通过 HTTPS 发布清单和扩展文件。用户在插件中心的「管理扩展源」中添加 `registry.json` 地址。

[版本兼容说明](../reference/spec.md) 解释了清单字段。更新功能时请保留原 ID、提高扩展版本，并将所需最低应用版本写入扩展源码。
