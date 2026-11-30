const maxRateLimit = 4_294_967_295
const defaultKeyRateLimit = 600
const formatCount = new Intl.NumberFormat('zh-CN')
export const invalidRateLimit = `请输入 0 到 ${formatCount.format(maxRateLimit)} 之间的整数。`

export function parseRateLimit(draft: string | null): number | null | undefined {
  if (draft === null) return null
  const text = draft.trim()
  const count = Number(text)
  if (!/^\d+$/.test(text) || count > maxRateLimit) return undefined
  return count
}

export function formatRateLimit(value: number | null | undefined): string {
  return formatCount.format(value ?? defaultKeyRateLimit)
}
