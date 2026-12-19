# 食谱 1：去标题党与热点刷屏折叠（`feed.pipe`）

- **交付形态**：`.bpx.json`（声明式规则，宿主直接执行）
- **原位挂载**：首页推荐、热门与搜索卡片流
- **一键实操**：[⚡ 在校验扫码台打开此食谱](/playground?recipe=declickbait)

## 规则如何生效

1. `rewriteTitle` 用 `pattern` 匹配前缀，再用 `replacement` 替换。清理后标题为空时保留原题。
2. `fold` 和 `hide` 都会从主列表过滤命中的视频。需要保留视频时，可以用 `badge`。
3. `badge` 把 `text` 写入推荐理由。例如按 `durationSec` 筛出长视频并标注「深度长片」。

支持的字段与操作符见类型声明中的 `BpxFieldTest`。要同时匹配分区和标题，可以用 `and` 组合 `tname` 和 `title` 两个条件。
