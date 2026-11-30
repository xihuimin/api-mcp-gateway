import { isLosslessNumber, parse } from 'lossless-json'
import type { LosslessNumber } from 'lossless-json'

export type Status = 0 | 1

export interface Gateway {
  gatewayId: string
  gatewayName: string
  gatewayDesc: string | null
  serverVersion: string
  status: Status
  version: number
}

type GatewayConfig = Omit<Gateway, 'gatewayId' | 'version'>

export interface Source {
  code: string
  name: string
  status: Status
  version: number
  toolCount: number
}

export interface Tool {
  toolId: string
  name: string
  description: string | null
  source: string
  status: Status
  presentInSource: Status
}

export interface ToolDetail extends Tool {
  sourceName: string
  method: string
  path: string
  originalOperation: Record<string, unknown> | null
  pathParameters: Record<string, unknown>[]
  inputSchema: Record<string, unknown>
}

type ToolDetailResponse = Omit<ToolDetail, 'toolId' | 'status' | 'presentInSource'> & {
  toolId: string | LosslessNumber
  status: LosslessNumber
  presentInSource: LosslessNumber
}

export interface KeySummary {
  id: string
  name: string
  prefix: string
  expireTime: string | null
  status: Status
  rateLimitPerHour?: number | null
  effectiveRateLimitPerHour?: number | null
}

export interface RateLimitDefaults {
  keyPerHour: number
}

export interface AiDebugConfig {
  model: string
  ready: boolean
}

export interface AiDebugMessage {
  role: 'user' | 'assistant'
  text: string
}

export interface AiDebugCall {
  tool: string
  arguments: string
  result: string
  isError: boolean
  errorCode: string | null
  elapsedMs: number
}

export interface AiDebugTurn {
  reply: string
  calls: AiDebugCall[]
  error: string | null
}

interface ApiBody<T> {
  code?: string
  data?: T
  errorCode?: string
  errorMessage?: string
}

export class ApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
  ) {
    super(message)
  }
}

export function errorText(error: unknown) {
  return error instanceof ApiError ? error.message : '操作失败，请重试。'
}

let sessionGeneration = 0
export const advanceSession = () => ++sessionGeneration

function describeError(status: number, body: ApiBody<unknown> | null, path: string) {
  if (status === 401) {
    return path === '/login' ? '用户名或密码错误。' : '登录会话已失效，请重新登录。'
  }
  if (status === 403) return '当前账户没有访问该资源的权限。'
  if (status === 409) return '数据有冲突，请刷新后再试。'
  if (body?.errorCode?.startsWith('AI_') && body.errorMessage) return body.errorMessage
  if (body?.errorCode === 'A0402') {
    return body.errorMessage ? `导入失败。后端提示：${body.errorMessage}` : '导入失败，请检查 OpenAPI 规范。'
  }
  if (status === 400) return '请求内容无效，请检查填写的信息。'
  if (status === 404) return '资源不存在，或管理接口尚未启动。'
  if (status >= 500) return '网关服务暂时不可用，请确认后端已启动后重试。'
  return '操作失败，请重试。'
}

function parseAdminJson(text: string) {
  return parse(text, (key, value) => {
    if (!isLosslessNumber(value)) return value
    // Keep the full decimal representation of Java long identifiers.
    return key === 'toolId' || key === 'id' ? value.toString() : Number(value.toString())
  })
}

async function request<T>(path: string, init: RequestInit = {}, decode = parseAdminJson): Promise<T> {
  const generation = sessionGeneration
  let response: Response
  try {
    response = await fetch(`/admin${path}`, { ...init, credentials: 'same-origin', cache: 'no-store' })
  } catch (error) {
    if (init.signal?.aborted) throw error
    throw new ApiError('无法连接网关服务，请检查后端是否已启动。', 0)
  }

  const body = await response.text().then((text) => decode(text) as ApiBody<T>).catch(() => null)
  if (response.status === 401 && path !== '/login' && generation === sessionGeneration) {
    window.dispatchEvent(new Event('gateway:unauthenticated'))
  }
  if (!response.ok || body?.code !== '00000') {
    throw new ApiError(describeError(response.status, body, path), response.status)
  }
  return body.data as T
}

function json(method: string, data: unknown): RequestInit {
  return { method, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(data) }
}

const gatewayPath = (gateway: string) => `/gateways/${encodeURIComponent(gateway)}`
const sourcePath = (gateway: string, source: string) => `${gatewayPath(gateway)}/sources/${encodeURIComponent(source)}`
const toolPath = (gateway: string, id: string) => `${gatewayPath(gateway)}/tools/${encodeURIComponent(id)}`
const scopePath = (id: string) => `/keys/${encodeURIComponent(id)}/gateways`

export const api = {
  login: (username: string, password: string) =>
    request<void>('/login', json('POST', { username, password })),
  logout: () => request<void>('/logout', json('POST', {})),
  gateways: (signal?: AbortSignal) => request<Gateway[]>('/gateways', { signal }),
  createGateway: (config: GatewayConfig) =>
    request<{ gatewayId: string }>('/gateways', json('POST', config)),
  updateGateway: (gateway: Gateway) =>
    request<void>(gatewayPath(gateway.gatewayId), json('PUT', gateway)),
  aiDebugConfig: (gateway: string, signal?: AbortSignal) =>
    request<AiDebugConfig>(gatewayPath(gateway) + '/ai-debug', { signal }),
  aiDebugChat: (gateway: string, mcpApiKey: string, messages: AiDebugMessage[], signal?: AbortSignal) =>
    request<AiDebugTurn>(gatewayPath(gateway) + '/ai-debug', {
      ...json('POST', { mcpApiKey, messages }),
      signal,
    }),
  sources: (gateway: string, signal?: AbortSignal) =>
    request<Source[]>(`${gatewayPath(gateway)}/sources`, { signal }),
  tools: (gateway: string, signal?: AbortSignal) =>
    request<Tool[]>(`${gatewayPath(gateway)}/tools`, { signal }),
  async toolDetail(gateway: string, id: string, signal?: AbortSignal): Promise<ToolDetail> {
    // OpenAPI and Schema documents can contain arbitrary property names and precise numeric values.
    const detail = await request<ToolDetailResponse>(toolPath(gateway, id), { signal }, (text) => parse(text))
    return {
      ...detail,
      toolId: detail.toolId.toString(),
      status: Number(detail.status) as Status,
      presentInSource: Number(detail.presentInSource) as Status,
    }
  },
  setToolStatus: (gateway: string, id: string, status: Status) =>
    request<void>(`${toolPath(gateway, id)}/status`, json('PUT', { status })),
  deleteTool: (gateway: string, id: string) => request<void>(toolPath(gateway, id), { method: 'DELETE' }),
  setSourceStatus: (gateway: string, source: string, status: Status) =>
    request<void>(`${sourcePath(gateway, source)}/status`, json('PUT', { status })),
  importSource(gateway: string, code: string, name: string, baseUrl: string, document: File | string) {
    const params = new URLSearchParams()
    if (name) params.set('name', name)
    if (baseUrl) params.set('baseUrl', baseUrl)
    const query = params.size ? `?${params}` : ''
    const path = sourcePath(gateway, code)
    if (typeof document === 'string') {
      return request<{ toolCount: number }>(`${path}/import-url${query}`, json('POST', { url: document }))
    }
    const type = document.name.toLowerCase().endsWith('.json') ? 'application/json' : 'application/yaml'
    return request<{ toolCount: number }>(`${path}/import${query}`, {
      method: 'POST',
      headers: { 'Content-Type': type },
      body: document,
    })
  },
  keys: (signal?: AbortSignal) => request<KeySummary[]>('/keys', { signal }),
  rateLimitDefaults: (signal?: AbortSignal) => request<RateLimitDefaults>('/rate-limits/defaults', { signal }),
  createKey: (name: string, gateways: string[], rateLimitPerHour: number | null, expireTime?: string) =>
    request<{ id: string; key: string }>('/keys', json('POST', { name, gateways, expireTime, rateLimitPerHour })),
  setKeyRateLimit: (id: string, rateLimitPerHour: number | null) =>
    request<void>(`/keys/${encodeURIComponent(id)}/rate-limit`, json('PUT', { rateLimitPerHour })),
  keyScope: (id: string, signal?: AbortSignal) => request<string[]>(scopePath(id), { signal }),
  setKeyScope: (id: string, gateways: string[]) =>
    request<void>(scopePath(id), json('PUT', { gateways })),
  revokeKey: (id: string) => request<void>(`/keys/${encodeURIComponent(id)}`, { method: 'DELETE' }),
}

