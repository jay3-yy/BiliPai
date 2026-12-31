/**
 * BiliPai BPX v2 Extension Runtime Type Definitions
 *
 * Usage in a `.bpx.js` file (for VS Code / WebStorm / TypeScript IntelliSense):
 * ```js
 * /// <reference path="../types/bpx-env.d.ts" />
 * /** @type {BpxPackage} *\/
 * globalThis.BPX = { manifest: { ... }, handlers: { ... } };
 * ```
 *
 * Host contract version: bpxVersion = 2 (QuickJS isolated sandbox).
 */

// ==================== Global Sandbox Bridge ====================

interface BpxHttpResponse {
  /** HTTP status code (e.g. 200, 404). */
  status: number;
  /** True when status is in 200..299. */
  ok: boolean;
  /** Response body decoded as UTF-8 text. */
  body: string;
  /** Lowercased/normalized response headers. */
  headers: Record<string, string>;
  /** Final URL after optional redirects. */
  finalUrl?: string;
}

interface BpxHttpRequestInit {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE' | 'HEAD';
  body?: string;
  headers?: Record<string, string>;
  /** Follow up to 5 HTTPS redirects (each hop validated against allowed domains). */
  followRedirects?: boolean;
}

interface BpxSseInit {
  method?: 'GET' | 'POST';
  body?: string;
  headers?: Record<string, string>;
}

interface BpxSseEvent {
  /** Raw SSE `data:` frame text. */
  data: string;
}

interface BpxHtmlElement {
  /** Lowercase HTML tag name (e.g. `"a"`, `"div"`). */
  tagName: string;
  /** Normalized inner text content. */
  text: string;
  /** Inner HTML fragment. */
  html: string;
  /** All element attributes as key-value pairs. */
  attrs: Record<string, string>;
  /** Read a single attribute by name, or `null` if absent. */
  attr(name: string): string | null;
  /** Query nested elements with a CSS selector (powered by Jsoup). */
  select(selector: string, limit?: number): BpxHtmlElement[];
  /** Query the first matching nested element, or `null`. */
  selectOne(selector: string): BpxHtmlElement | null;
}

interface BpxHtmlDocument {
  /** Parsed `<title>` text. */
  title: string;
  /** Full document body text. */
  text: string;
  /** Query matching elements with a CSS selector (powered by Jsoup). */
  select(selector: string, limit?: number): BpxHtmlElement[];
  /** Query the first matching element, or `null`. */
  selectOne(selector: string): BpxHtmlElement | null;
}

type BpxLogLevel = 'DEBUG' | 'INFO' | 'WARN' | 'ERROR' | 'debug' | 'info' | 'warn' | 'error';

interface BiliPaiBridge {
  /** Older clients can omit both version properties. */
  readonly bpxVersion?: number;
  readonly appVersionCode?: number;

  /**
   * Cookie-free HTTP client restricted to `manifest.permissions.networkDomains`
   * (plus user-configured `type: "url"` settings when `permissions.userDomains` is true)
   * with SSRF protection (blocks loopback, private IPs, link-local, `.local`).
   */
  readonly http: {
    get(url: string, headers?: Record<string, string>): Promise<BpxHttpResponse>;
    post(url: string, body?: string, headers?: Record<string, string>): Promise<BpxHttpResponse>;
    request(url: string, init?: BpxHttpRequestInit): Promise<BpxHttpResponse>;
    streamSse(
      url: string,
      init: BpxSseInit,
      onEvent: (event: BpxSseEvent) => void
    ): Promise<void>;
  };

  /** Native Jsoup-backed HTML parser (no browser DOM overhead). */
  readonly html: {
    parse(html: string, baseUri?: string): BpxHtmlDocument;
  };

  /** Native digest & encoding helpers. */
  readonly crypto: {
    md5(input: string): string;
    sha256(input: string): string;
    hmacSha256(key: string, message: string): string;
    base64Encode(input: string): string;
    base64Decode(base64: string): string;
  };

  /**
   * Extension-scoped, account-isolated key-value storage.
   * Requires `manifest.permissions.storage = true`.
   * Limit: 64 KiB per value, max 128 keys per extension.
   */
  readonly storage: {
    get(key: string): Promise<string | null>;
    set(key: string, value: string): Promise<void>;
    remove(key: string): Promise<void>;
    clear(): Promise<void>;
  };

  /** Append an entry to the extension's diagnostics log ring buffer. */
  log(message: string): void;
  log(level: BpxLogLevel, message: string): void;
}

// ==================== Manifest & Permissions ====================

type BpxSlotName =
  | 'detail.companion'
  | 'action.menu'
  | 'player.track'
  | 'player.control'
  | 'home.lens'
  | 'channel.feed'
  | 'search.source'
  | 'media.detail'
  | 'media.resolve'
  | 'community.craft'
  | 'comment.composer'
  | 'feed.pipe'
  | 'theme.skin';

type BpxActionTarget =
  | 'video_detail'
  | 'video_card'
  | 'related_video'
  | 'comment'
  | 'player_more';

type BpxVideoContextScope =
  | 'metadata'
  | 'subtitles'
  | 'comments'
  | 'candidates'
  | 'historySummary'
  | 'playbackPosition';

type BpxLifecycleEventName =
  | 'installed'
  | 'updated'
  | 'enabled'
  | 'settingsChanged'
  | 'restored'
  | 'accountChanged'
  | 'resumed'
  | 'player.started'
  | 'player.position'
  | 'player.paused'
  | 'player.ended'
  | 'player.rateChanged';

interface BpxAuthor {
  name: string;
  biliMid?: number;
  github?: string;
  bio?: string;
  avatar?: string;
}

interface BpxMount {
  /** Target host slot. */
  slot: BpxSlotName;
  /** Unique mount id within this extension (default: `"main"`). */
  id?: string;
  /** User-facing title shown in capsule / menu / lens tab. */
  title?: string;
  /**
   * Handler key inside `BPX.handlers`.
   * Defaults by slot:
   * - `detail.companion` -> `"onOpenSheet"`
   * - `action.menu` -> `"onAction"`
   * - `player.track` -> `"loadTracks"`
   * - `home.lens` -> `"rerankCandidates"`
   * - `community.craft` -> `"enhanceComments"`
   */
  entry?: string;
  /** Optional execution mode hint (e.g. `"streaming"`). */
  mode?: 'streaming' | 'rerank';
  /** Used when `slot === "action.menu"`. Defaults to `"video_detail"`. */
  target?: BpxActionTarget;
  /** Higher priority sorts first in menus and composer tabs. */
  priority?: number;
}

type BpxManagedAiTaskName = 'summarize_authorized_window';

interface BpxPermissions {
  /** Explicit context fields the host is allowed to pass into handlers. */
  videoContext?: BpxVideoContextScope[];
  /** Exact HTTPS domain allowlist for `BiliPai.http.*` (e.g. `["api.bgm.tv"]`). */
  networkDomains?: string[];
  /**
   * When true (BPX v2 `.bpx.js` only), public HTTPS hostnames explicitly entered by the user
   * in `type: "url"` settings are dynamically authorized alongside `networkDomains`.
   */
  userDomains?: boolean;
  /**
   * Host-managed fixed AI tasks (BPX v2 `.bpx.js` only).
   * The host owns consent, model config, API keys, prompt construction and streaming rendering.
   */
  managedAi?: BpxManagedAiTaskName[];
  /** Grants access to `BiliPai.storage.*`. */
  storage?: boolean;
  /** Reserved. Does not grant external playback. */
  externalPlayback?: boolean;
  /** Required to return `copyText` in `action.menu` or sheet buttons. */
  clipboardWrite?: boolean;
  /** Required to return `openUri` (HTTPS only) in `action.menu` or sheet buttons. */
  openExternalLink?: boolean;
  /** Allows reading the active comment draft only when user explicitly clicks a `script` composer key. */
  draftRead?: boolean;
  /** Allows returning mutating actions (`seek`, `setRate`, `pause`) from `player.control`. */
  playerControl?: boolean;
  /** Lifecycle or player events delivered to `handlers.onEvent` / `handlers.onPlayerEvent`. */
  events?: BpxLifecycleEventName[];
}

// ==================== Native Settings DSL ====================

interface BpxSettingOption {
  label: string;
  value: string;
  description?: string;
}

interface BpxSettingVisibility {
  /** Key of another setting field in `manifest.settings`. */
  key: string;
  /** Show this field only when `String(settings[key]) === equals`. */
  equals: string;
}

interface BpxSettingFieldBase {
  key: string;
  title?: string;
  description?: string;
  required?: boolean;
  visibleWhen?: BpxSettingVisibility;
}

type BpxSettingField =
  | (Omit<BpxSettingFieldBase, 'key'> & { key?: string; type: 'header' | 'divider' })
  | (BpxSettingFieldBase & { type: 'switch'; default?: boolean })
  | (BpxSettingFieldBase & {
      type: 'segment' | 'select';
      default?: string;
      options: BpxSettingOption[];
    })
  | (BpxSettingFieldBase & {
      type: 'slider';
      default?: number;
      min?: number;
      max?: number;
      step?: number;
      unit?: string;
    })
  | (BpxSettingFieldBase & {
      type: 'secret';
      default?: never;
      placeholder?: string;
      multiline?: boolean;
    })
  | (BpxSettingFieldBase & {
      /** User-configured public HTTPS endpoint URL (BPX v2, no default allowed). */
      type: 'url';
      default?: never;
      placeholder?: string;
    })
  | (BpxSettingFieldBase & {
      type: 'text';
      default?: string;
      placeholder?: string;
      multiline?: boolean;
    })
  | (BpxSettingFieldBase & {
      type: 'stringList';
      default?: string[];
      placeholder?: string;
    });

/** Typed settings map passed as the 2nd argument to every handler. */
type BpxSettingsValues = Record<string, string | number | boolean | string[]>;

// ==================== Declarative Skin & Rule Specs ====================

interface BpxSkinModePalette {
  topAtmosphereTint?: string;
  topForegroundTint?: string;
  bottomBarTrimTint?: string;
  bottomBarIconTint?: string;
  bottomBarSelectedTint?: string;
  seekbarAccent?: string;
}

interface BpxLiquidGlassPalette {
  surfaceTint?: string;
  /** Reserved. Current renderers ignore this token. */
  refractionAccent?: string;
  tintOpacity?: number;
}

interface BpxSkinSpec {
  surfaces?: Array<'HOME_TOP_CHROME' | 'HOME_BOTTOM_BAR' | 'PLAYER_PROGRESS' |
    'HOME_DRAWER' | 'PROFILE' | 'DYNAMIC_PUBLISH' | 'COMMENT_CARD' | 'LOADING_INDICATOR' | 'LIKE_EFFECT' |
    /** @deprecated Use PLAYER_PROGRESS. */ 'PLAYER_CHROME'>;
  tokens?: {
    light?: BpxSkinModePalette;
    dark?: BpxSkinModePalette;
    liquidGlass?: BpxLiquidGlassPalette;
  };
}

interface BpxFieldTest {
  field: 'title' | 'durationSec' | 'duration' | 'bvid' | 'tid' | 'tname' | 'zoneName' |
    'owner.mid' | 'owner.name' | 'stat.view' | 'stat.like' | 'stat.reply' | 'stat.danmaku' | 'stat.coin' | 'stat.favorite';
  op: 'eq' | 'ne' | 'lt' | 'le' | 'gt' | 'ge' | 'contains' | 'startsWith' | 'endsWith' | 'regex' | 'in';
  value: string | number | Array<string | number>;
}
type BpxCondition = BpxFieldTest | { and: BpxCondition[] } | { or: BpxCondition[] };
type BpxFeedRule = ({ condition: BpxCondition } | BpxFieldTest) & (
  | { action: 'hide' }
  | { action: 'fold'; groupLabel?: string }
  | { action: 'badge'; text: string; tone?: string }
  | { action: 'rewriteTitle'; pattern: string; replacement?: string }
);

interface BpxManifest {
  /** New extensions use 2. Protocol 1 is supported for migration. */
  bpxVersion: 1 | 2;
  /** Minimum Android app versionCode, independent of the extension release. */
  minAppVersionCode?: number;
  /** Reverse-DNS unique id (e.g. `"community.author.my_ext"`). */
  id: string;
  name: string;
  /** SemVer string (e.g. `"1.0.0"`). */
  version: string;
  description?: string;
  license?: string;
  licenseNote?: string;
  author: BpxAuthor;
  mounts: BpxMount[];
  permissions?: BpxPermissions;
  settings?: BpxSettingField[];
  /** Declarative rules used by `.bpx.json` `feed.pipe` packages. */
  rules?: BpxFeedRule[];
  /** Declarative skin palette used by `.bpx.json` `theme.skin` packages. */
  skin?: BpxSkinSpec;
  /** Declarative custom keyboard / sticker tabs used by `comment.composer` packages. */
  composer?: BpxComposerSpec;
}

type BpxComposerLayout = 'keyboard' | 'kaomoji' | 'stickers';
type BpxComposerKeyAction = 'insert' | 'backspace' | 'newline' | 'clear_selection' | 'undo' | 'script';
type BpxComposerKeyStyle = 'normal' | 'accent' | 'muted';

interface BpxComposerKey {
  label: string;
  /** Supports {{bvid}}, {{title}}, {{owner}}, `{{time}}`, `{{selection}}`, `{{replyTo}}`, `{{date}}`, and `{{cursor}}` placeholders. */
  insert?: string;
  action?: BpxComposerKeyAction;
  span?: number;
  hint?: string;
  style?: BpxComposerKeyStyle;
  /** HTTPS URL declared in `permissions.networkDomains` (required for `stickers` tabs). */
  imageUrl?: string;
  /** Optional long-press variants (up to 12 items; placeholders supported). */
  variants?: string[];
  /** Handler function name in `handlers` when `action` is `"script"` (`.bpx.js` v2 only). */
  entry?: string;
}

interface BpxComposerContext extends Omit<BpxVideoContext, 'callback' | 'subtitles'> {
  keyLabel: string;
  /** Included only when `permissions.draftRead` is true. */
  draft?: string;
  /** Included only when `permissions.draftRead` is true. */
  selection?: string;
  positionMs?: number;
  replyTo?: string;
}

interface BpxComposerChoice {
  label: string;
  insertText?: string;
  replaceText?: string;
  /** HTTPS URL declared in `permissions.networkDomains` (attaches as comment image on tap). */
  imageUrl?: string;
  hint?: string;
}

interface BpxComposerTransformResult {
  /** Shown as a preview banner; user must click Apply before replacing the draft. */
  replaceText?: string;
  /** Inserted at cursor when `replaceText` is omitted. */
  insertText?: string;
  toast?: string;
  /** Optional selectable candidates (text inserts, rewrites, or image stickers). */
  choices?: BpxComposerChoice[];
}

interface BpxComposerTab {
  id: string;
  title: string;
  layout?: BpxComposerLayout;
  columns?: number;
  /** Optional `stringList` setting key whose lines are expanded dynamically into buttons. */
  settingsKey?: string;
  keys?: BpxComposerKey[];
}

interface BpxComposerSpec {
  tabs: BpxComposerTab[];
}

// ==================== Slot Context & Output Contracts ====================

interface BpxCallbackContext {
  action: string;
  payload?: string | null;
  turn: number;
}

interface BpxVideoContext {
  bvid?: string;
  aid?: number;
  cid?: number;
  title?: string;
  desc?: string;
  durationSec?: number;
  ownerMid?: number;
  ownerName?: string;
  url?: string;
  subtitles?: Array<{ fromSec: number; toSec: number; content: string }>;
  /** Present when triggered by a sheet button with `callbackAction`. */
  callback?: BpxCallbackContext;
}

interface BpxActionMenuContext extends BpxVideoContext {
  target: BpxActionTarget;
  /** Available when `target === "player_more"` and `playbackPosition` scope is granted. */
  positionMs?: number;
  /** Available when `target === "comment"` and `comments` scope is granted. */
  comment?: {
    /** Stringified reply ID (exceeds JS `Number.MAX_SAFE_INTEGER`). */
    rpid: string;
    memberName: string;
    content: string;
  };
}

interface BpxLensCandidate {
  bvid: string;
  title: string;
  ownerName?: string;
  durationSec?: number;
  playCount?: number;
  likeCount?: number;
}

interface BpxHomeLensContext {
  candidates?: BpxLensCandidate[];
  consumedBvids?: string[];
}

interface BpxCommentSnapshotItem {
  rpid: number | string;
  memberName: string;
  content: string;
  likeCount?: number;
}

interface BpxCommunityCraftContext {
  bvid?: string;
  comments?: BpxCommentSnapshotItem[];
}

interface BpxLifecycleEvent {
  type: BpxLifecycleEventName;
  sequence: number;
  version: string;
}

// ---- Sheet Document (`detail.companion` & `action.menu.sheet`) ----

interface BpxTimestampAnchor {
  timeSec: number;
  label: string;
  summary?: string;
}

interface BpxKvRow {
  label: string;
  value: string;
}

interface BpxActionButton {
  id?: string;
  label: string;
  /** Requires `permissions.clipboardWrite = true`. */
  copyText?: string;
  /** HTTPS URL only. Requires `permissions.openExternalLink = true`. */
  openUri?: string;
  /** Local playback jump target in seconds (no extra permission required). */
  seekSec?: number;
  /** Re-invokes the same mount handler with `ctx.callback` (max 12 turns per sheet session). */
  callbackAction?: string;
  /** Optional UTF-8 payload (<= 4 KiB) passed back as `ctx.callback.payload`. */
  callbackPayload?: string;
  /** Optional in-sheet page navigation action (`"pop"` returns to the previous page). */
  navigate?: 'replace' | 'push' | 'pop';
}

interface BpxFormField {
  key: string;
  type: 'text' | 'textarea' | 'switch' | 'select';
  label?: string;
  placeholder?: string;
  default?: string;
  required?: boolean;
  options?: BpxSettingOption[];
}

interface BpxListItem {
  id?: string;
  title: string;
  subtitle?: string;
  badge?: string;
  meta?: string;
  seekSec?: number;
  copyText?: string;
  openUri?: string;
  callbackAction?: string;
  callbackPayload?: string;
  navigate?: 'replace' | 'push' | 'pop';
}

interface BpxImageCardItem {
  id?: string;
  title: string;
  subtitle?: string;
  /** HTTPS URL whose domain must be declared in `permissions.networkDomains`. */
  imageUrl?: string;
  badge?: string;
  meta?: string;
  seekSec?: number;
  copyText?: string;
  openUri?: string;
  callbackAction?: string;
  callbackPayload?: string;
  navigate?: 'replace' | 'push' | 'pop';
}

type BpxSheetBlock =
  | { type: 'markdown'; content: string }
  | { type: 'timestamps'; items: BpxTimestampAnchor[] }
  | { type: 'kv'; rows: BpxKvRow[] }
  | { type: 'callout'; title?: string; content: string; tone?: 'neutral' | 'info' | 'success' | 'warning' | 'danger' }
  | { type: 'table'; title?: string; headers?: string[]; tableRows: string[][] }
  | { type: 'form'; title?: string; formFields: BpxFormField[]; submitLabel?: string; callbackAction?: string }
  | { type: 'list'; title?: string; listItems: BpxListItem[] }
  | { type: 'imageCard'; title?: string; cards: BpxImageCardItem[] }
  | {
      type: 'managedAi';
      title?: string;
      managedAiTask: BpxManagedAiTaskName;
      windowStartSec: number;
      windowEndSec: number;
      submitLabel?: string;
    }
  | { type: 'actions'; buttons: BpxActionButton[] };

interface BpxSheetDocument {
  blocks: BpxSheetBlock[];
  /** Optional page title shown in the sheet header. */
  title?: string;
  /** Optional logical page id for multi-page navigation. */
  pageId?: string;
  /** `"push"` adds the previous page to the back stack; `"pop"` returns to it. */
  navigation?: 'replace' | 'push' | 'pop';
}

// ---- `channel.feed`, `search.source`, `media.detail` & `media.resolve` ----

interface BpxMediaStream {
  id?: string;
  title?: string;
  /** Playable public HTTP/HTTPS media URL (HLS `.m3u8`, DASH `.mpd`, MP4, FLV, audio, etc.). */
  url: string;
  /** Optional separate audio stream URL merged with `url` via ExoPlayer MergingMediaSource (e.g. YouTube 1080p+/4K). */
  audioUrl?: string;
  mimeType?: string;
  quality?: string;
  headers?: Record<string, string>;
  isLive?: boolean;
  /** Optional stream expiration epoch millis; host re-invokes `media.resolve` when expired. */
  expiresAtMs?: number;
}

interface BpxMediaSubtitleTrack {
  id?: string;
  label: string;
  language?: string;
  /** Remote VTT/SRT/TTML/ASS subtitle URL. */
  url?: string;
  mimeType?: string;
  /** Optional inline cues rendered directly without an extra HTTP request. */
  cues?: BpxExternalSubtitleCue[];
  isDefault?: boolean;
}

interface BpxChannelCategory {
  id: string;
  title: string;
}

interface BpxEpgItem {
  title: string;
  startTime?: string;
  endTime?: string;
  isCurrent?: boolean;
}

interface BpxFeedItem {
  id?: string;
  title: string;
  subtitle?: string;
  authorName?: string;
  /** HTTPS URL whose domain must be declared in `permissions.networkDomains` (or any public HTTP/HTTPS URL when `permissions.externalPlayback = true`). */
  coverUrl?: string;
  /** HTTPS URL requiring `permissions.openExternalLink = true`. */
  openUri?: string;
  /** Bilibili video ID (`BV...`). */
  bvid?: string;
  durationSec?: number;
  badge?: string;
  /** Semantic badge color token mapped to host MD3 / Miuix / Liquid Glass palette. */
  badgeTone?: 'default' | 'accent' | 'live' | 'warning' | 'success';
  publishedAt?: string;
  /** Universal external media fields (requires `permissions.externalPlayback = true`). */
  mediaKind?: 'vod' | 'live' | 'series' | 'audio' | 'folder';
  mediaId?: string;
  detailId?: string;
  playable?: boolean;
  isLive?: boolean;
  epgNow?: string;
  aspectRatio?: '16:9' | '2:3' | '1:1';
  streams?: BpxMediaStream[];
  meta?: Record<string, string>;
}

interface BpxChannelFeedContext {
  channelId?: string;
  page: number;
  pageSize: number;
  cursor?: string;
  filter?: string;
}

interface BpxChannelFeedResult {
  items: BpxFeedItem[];
  hasMore?: boolean;
  nextCursor?: string;
  emptyHint?: string;
  categories?: BpxChannelCategory[];
  layout?: 'list' | 'grid' | 'poster';
}

interface BpxSearchSourceContext {
  query: string;
  page: number;
  pageSize: number;
}

interface BpxSearchSourceResult {
  items: BpxFeedItem[];
  hasMore?: boolean;
  total?: number;
  layout?: 'list' | 'grid' | 'poster';
}

interface BpxMediaEpisode {
  id?: string;
  title: string;
  subtitle?: string;
  badge?: string;
  durationSec?: number;
  coverUrl?: string;
  mediaId?: string;
  isLive?: boolean;
  streams?: BpxMediaStream[];
  meta?: Record<string, string>;
}

interface BpxMediaEpisodeGroup {
  id?: string;
  title: string;
  episodes: BpxMediaEpisode[];
}

interface BpxMediaDetailContext {
  detailId: string;
  mediaId?: string;
  itemTitle?: string;
  mediaKind?: string;
  meta?: Record<string, string>;
}

interface BpxMediaDetailResult {
  id?: string;
  title: string;
  subtitle?: string;
  description?: string;
  coverUrl?: string;
  backdropUrl?: string;
  authorName?: string;
  mediaKind?: 'vod' | 'live' | 'series' | 'audio' | 'folder';
  statusText?: string;
  tags?: string[];
  isLive?: boolean;
  epgList?: BpxEpgItem[];
  groups?: BpxMediaEpisodeGroup[];
  related?: BpxFeedItem[];
  openUri?: string;
  meta?: Record<string, string>;
}

interface BpxMediaResolveContext {
  mediaId: string;
  episodeId?: string;
  itemTitle?: string;
  mediaKind?: string;
  isLive?: boolean;
  preferredQuality?: string;
  meta?: Record<string, string>;
}

interface BpxMediaResolveResult {
  title?: string;
  subtitle?: string;
  coverUrl?: string;
  isLive?: boolean;
  streams: BpxMediaStream[];
  subtitles?: BpxMediaSubtitleTrack[];
  danmaku?: BpxExternalDanmakuItem[];
  chapters?: BpxPlayerMarkerItem[];
  defaultStreamIndex?: number;
}

// ---- `player.control` ----

interface BpxPlayerControlContext extends BpxVideoContext {
  event: 'player.started' | 'player.position' | 'player.paused' | 'player.ended' | 'player.rateChanged';
  positionMs?: number;
  rate?: number;
  isPlaying?: boolean;
}

interface BpxPlayerControlResult {
  /** `seek`, `setRate`, and `pause` require `permissions.playerControl = true`. */
  action: 'none' | 'seek' | 'setRate' | 'pause' | 'toast';
  seekSec?: number;
  playbackRate?: number;
  toast?: string;
  reason?: string;
}

// ---- `action.menu` ----

interface BpxActionMenuResult {
  toast?: string;
  /** Requires `permissions.clipboardWrite = true`. */
  copyText?: string;
  /** HTTPS URL only. Requires `permissions.openExternalLink = true`. */
  openUri?: string;
  sheet?: BpxSheetDocument;
  /** Optional host linear-motor haptic cue mapped to BiliPai AppHapticScene. */
  haptic?: 'none' | 'light' | 'confirm' | 'warning';
}

// ---- `player.track` ----

type BpxExternalDanmakuItem = (
  | { timeSec: number; timeMs?: number }
  | { /** @deprecated Prefer timeSec. */ timeMs: number; timeSec?: never }
) & {
  text: string;
  /** Optional `#RRGGBB` hex color. */
  color?: string;
  mode?: 'scroll' | 'top' | 'bottom';
};

interface BpxPlayerMarkerItem {
  startSec: number;
  endSec?: number;
  label: string;
  color?: string;
}

interface BpxExternalSubtitleCue {
  fromSec: number;
  toSec: number;
  content: string;
}

interface BpxPlayerTrackResult {
  danmaku?: BpxExternalDanmakuItem[];
  markers?: BpxPlayerMarkerItem[];
  subtitles?: BpxExternalSubtitleCue[];
}

// ---- `home.lens` ----

interface BpxLensScoreItem {
  bvid: string;
  score: number;
  reasonBadge?: string;
}

// ---- `community.craft` ----

interface BpxCommentCraftResult {
  pinnedCard?: {
    title?: string;
    summary?: string;
    timestamps?: BpxTimestampAnchor[];
  };
  foldRpids?: Array<number | string>;
}

// ==================== Handlers & Package Root ====================

type BpxEmitFn = (partialDoc: BpxSheetDocument) => void;

type BpxHandlerFn = (
  ctx: any,
  settings: BpxSettingsValues,
  emit: BpxEmitFn
) => unknown | Promise<unknown>;

interface BpxHandlers {
  onOpenSheet?: (
    ctx: BpxVideoContext,
    settings: BpxSettingsValues,
    emit: BpxEmitFn
  ) => BpxSheetDocument | Promise<BpxSheetDocument>;

  onAction?: (
    ctx: BpxActionMenuContext,
    settings: BpxSettingsValues,
    emit: BpxEmitFn
  ) => BpxActionMenuResult | Promise<BpxActionMenuResult>;

  loadTracks?: (
    ctx: BpxVideoContext,
    settings: BpxSettingsValues,
    emit: BpxEmitFn
  ) => BpxPlayerTrackResult | Promise<BpxPlayerTrackResult>;

  onPlayerEvent?: (
    ctx: BpxPlayerControlContext,
    settings: BpxSettingsValues
  ) => BpxPlayerControlResult | Promise<BpxPlayerControlResult>;

  loadChannelFeed?: (
    ctx: BpxChannelFeedContext,
    settings: BpxSettingsValues
  ) => BpxChannelFeedResult | Promise<BpxChannelFeedResult>;

  search?: (
    ctx: BpxSearchSourceContext,
    settings: BpxSettingsValues
  ) => BpxSearchSourceResult | Promise<BpxSearchSourceResult>;

  loadMediaDetail?: (
    ctx: BpxMediaDetailContext,
    settings: BpxSettingsValues
  ) => BpxMediaDetailResult | Promise<BpxMediaDetailResult>;

  resolveMedia?: (
    ctx: BpxMediaResolveContext,
    settings: BpxSettingsValues
  ) => BpxMediaResolveResult | Promise<BpxMediaResolveResult>;

  rerankCandidates?: (
    ctx: BpxHomeLensContext,
    settings: BpxSettingsValues,
    emit: BpxEmitFn
  ) => BpxLensScoreItem[] | Promise<BpxLensScoreItem[]>;

  enhanceComments?: (
    ctx: BpxCommunityCraftContext,
    settings: BpxSettingsValues,
    emit: BpxEmitFn
  ) => BpxCommentCraftResult | Promise<BpxCommentCraftResult>;

  /** For a script key that explicitly declares entry: "onComposerAction". */
  onComposerAction?: (
    ctx: BpxComposerContext,
    settings: BpxSettingsValues
  ) => BpxComposerTransformResult | Promise<BpxComposerTransformResult>;

  /** Lifecycle callback (no UI, no networking, no secret settings). */
  onEvent?: (event: BpxLifecycleEvent) => void | Promise<void>;

  /** Custom named handler functions referenced via `mount.entry`. */
  [customEntry: string]: BpxHandlerFn | undefined;
}

interface BpxPackage {
  manifest: BpxManifest;
  handlers?: BpxHandlers;
}

// ==================== Global Scope ====================

/** BiliPai QuickJS sandbox bridge (frozen at runtime). */
declare const BiliPai: BiliPaiBridge;

/** Extension entry point assigned by every `.bpx.js` file. */
declare var BPX: BpxPackage;
