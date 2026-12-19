export interface BpxInspection {
  file: string
  ok: boolean
  format: 'json' | 'js'
  manifest: Record<string, any> | null
  rawBytes: number
  minAppVersionCode?: number
  issues: Array<{ severity: 'error' | 'warning'; code: string; message: string; hint?: string }>
}

export function inspectBpxSource(source: string, fileLabel?: string, targetAppVersionCode?: number): BpxInspection
