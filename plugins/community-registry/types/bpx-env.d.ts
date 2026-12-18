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

type BpxLogLevel = 'DEBUG' | 'INFO' | 'WARN' | 'ERROR';

interface BiliPaiBridge {
  /**
   * Cookie-free HTTP client restricted to `manifest.permissions.networkDomains`
   * with SSRF protection (blocks loopback, private IPs, link-local, `.local`).
   */
  readonly http: {
    get(url: string, headers?: Record<string, string>): Promise<BpxHttpResponse>;
    post(url: string, body?: string, headers?: Record<string, string>): Promise<BpxHttpResponse>;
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
  | 'home.lens'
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
  | 'resumed';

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
  mode?: string;
  /** Required when `slot === "action.menu"`. Defaults to `"video_detail"`. */
  target?: BpxActionTarget;
  /** Higher priority sorts first when multiple mounts share a slot. */
  priority?: number;
}

interface BpxPermissions {
  /** Explicit context fields the host is allowed to pass into handlers. */
  videoContext?: BpxVideoContextScope[];
  /** Exact HTTPS domain allowlist for `BiliPai.http.*` (e.g. `["api.bgm.tv"]`). */
  networkDomains?: string[];
  /** Grants access to `BiliPai.storage.*`. */
  storage?: boolean;
  /** Reserved for external playback streams. */
  externalPlayback?: boolean;
  /** Required to return `copyText` in `action.menu` or sheet buttons. */
  clipboardWrite?: boolean;
  /** Required to return `openUri` (HTTPS only) in `action.menu` or sheet buttons. */
  openExternalLink?: boolean;
  /** Allows reading the active comment draft only when user explicitly clicks a `script` composer key. */
  draftRead?: boolean;
  /** Lifecycle events delivered to `handlers.onEvent`. */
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
  | (BpxSettingFieldBase & { type: 'header' | 'divider' })
  | (BpxSettingFieldBase & { type: 'switch'; default?: boolean })
  | (BpxSettingFieldBase & {
      type: 'segment' | 'select';
      default?: string;
      options: BpxSettingOption[];
    })
  | (BpxSettingFieldBase & {
      type: 'slider';
      default?: number;
      min: number;
      max: number;
      step?: number;
      unit?: string;
    })
  | (BpxSettingFieldBase & {
      type: 'text' | 'secret';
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
  refractionAccent?: string;
  tintOpacity?: number;
}

interface BpxSkinSpec {
  surfaces?: Array<'HOME_TOP_CHROME' | 'HOME_BOTTOM_BAR' | 'PLAYER_CHROME'>;
  tokens?: {
    light?: BpxSkinModePalette;
    dark?: BpxSkinModePalette;
    liquidGlass?: BpxLiquidGlassPalette;
  };
}

interface BpxManifest {
  bpxVersion: 1 | 2;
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
  rules?: Record<string, unknown>[];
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
  /** Supports `{{time}}`, `{{selection}}`, `{{replyTo}}`, `{{date}}`, and `{{cursor}}` placeholders. */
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

interface BpxComposerContext {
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
}

type BpxSheetBlock =
  | { type: 'markdown'; content: string }
  | { type: 'timestamps'; items: BpxTimestampAnchor[] }
  | { type: 'kv'; rows: BpxKvRow[] }
  | { type: 'callout'; title?: string; content: string }
  | { type: 'table'; title?: string; headers?: string[]; tableRows: string[][] }
  | { type: 'actions'; buttons: BpxActionButton[] };

interface BpxSheetDocument {
  blocks: BpxSheetBlock[];
}

// ---- `action.menu` ----

interface BpxActionMenuResult {
  toast?: string;
  /** Requires `permissions.clipboardWrite = true`. */
  copyText?: string;
  /** HTTPS URL only. Requires `permissions.openExternalLink = true`. */
  openUri?: string;
  sheet?: BpxSheetDocument;
}

// ---- `player.track` ----

interface BpxExternalDanmakuItem {
  /** Timestamp in seconds (preferred over `timeMs`). */
  timeSec: number;
  /** Legacy millisecond timestamp fallback. */
  timeMs?: number;
  text: string;
  /** Optional `#RRGGBB` hex color. */
  color?: string;
  mode?: 'scroll' | 'top' | 'bottom';
}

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
