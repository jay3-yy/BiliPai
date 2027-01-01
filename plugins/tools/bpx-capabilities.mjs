export const actionTargets = ['video_detail', 'video_card', 'related_video', 'comment', 'player_more']
export const eventNames = [
  'installed', 'updated', 'enabled', 'settingsChanged', 'restored', 'accountChanged', 'resumed',
  'player.started', 'player.position', 'player.paused', 'player.ended', 'player.rateChanged',
]
export const referenceAppVersionCode = 715
export const currentBpxVersion = 2
export const registryVersion = 1
export const videoScopes = ['metadata', 'subtitles', 'comments', 'candidates', 'historySummary', 'playbackPosition']
export const managedAiTasks = ['summarize_authorized_window']
export const defaultHandlers = Object.freeze({
  'detail.companion': 'onOpenSheet',
  'action.menu': 'onAction',
  'player.track': 'loadTracks',
  'player.control': 'onPlayerEvent',
  'home.lens': 'rerankCandidates',
  'channel.feed': 'loadChannelFeed',
  'search.source': 'search',
  'media.detail': 'loadMediaDetail',
  'media.resolve': 'resolveMedia',
  'community.craft': 'enhanceComments',
})
export const declarativeSlots = ['feed.pipe', 'theme.skin', 'comment.composer']
export const slots = [...Object.keys(defaultHandlers), ...declarativeSlots]

export function isVersionCode(value) {
  return Number.isInteger(value) && value > 0 && value <= 2147483647
}

// Preserve the existing v2 registry floor. Composer arrived in build 686.
export function requiredAppVersionCode(manifest) {
  const composer = manifest.mounts.some(m => m.slot === 'comment.composer')
  return Math.max(manifest.minAppVersionCode ?? 1, composer ? 686 : manifest.bpxVersion === 2 ? 685 : 1)
}
