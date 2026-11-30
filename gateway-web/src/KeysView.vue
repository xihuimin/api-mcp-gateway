<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import {
  ElAlert, ElButton, ElCheckbox, ElCheckboxGroup, ElDialog, ElIcon, ElInput, ElMessage, ElTable, ElTableColumn,
} from 'element-plus'
import { CopyDocument, Key, Plus, Refresh } from '@element-plus/icons-vue'
import { api, errorText } from './api'
import type { Gateway, KeySummary } from './api'
import RateLimitDialog from './RateLimitDialog.vue'
import RateLimitField from './RateLimitField.vue'
import { formatRateLimit, invalidRateLimit, parseRateLimit } from './rateLimits'
import { useCompactLayout } from './useCompactLayout'

const props = defineProps<{ gateways: Gateway[]; refreshGateways: () => Promise<void> }>()
const compact = useCompactLayout('(max-width: 1220px)')
const narrow = useCompactLayout()
const keys = ref<KeySummary[]>([])
const loading = ref(false)
const listError = ref('')
let listRequest: AbortController | undefined
let editorRequest: AbortController | undefined
const dateFormat = new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'short' })

function expiresAt(key: KeySummary) {
  if (!key.expireTime) return null
  const iso = /Z$|[+-]\d{2}:\d{2}$/i.test(key.expireTime) ? key.expireTime : `${key.expireTime}Z`
  const date = new Date(iso)
  return Number.isNaN(date.getTime()) ? null : date
}

function keyStatus(key: KeySummary) {
  if (!key.status) return { label: '已撤销', kind: 'muted' }
  const deadline = expiresAt(key)
  return deadline && deadline.getTime() <= Date.now()
    ? { label: '已过期', kind: 'blocked' }
    : { label: '有效', kind: 'active' }
}

function expiryLabel(key: KeySummary) {
  const deadline = expiresAt(key)
  return deadline ? dateFormat.format(deadline) : '无到期时间'
}

async function load() {
  listRequest?.abort()
  const controller = new AbortController()
  listRequest = controller
  loading.value = true
  listError.value = ''
  try {
    const result = await api.keys(controller.signal)
    if (!controller.signal.aborted) keys.value = result
  } catch (cause) {
    if (!controller.signal.aborted) listError.value = errorText(cause)
  } finally {
    if (!controller.signal.aborted) loading.value = false
  }
}

onMounted(load)
onBeforeUnmount(() => {
  listRequest?.abort()
  editorRequest?.abort()
})

const editorOpen = ref(false)
const target = ref<KeySummary>()
const selected = ref<string[]>([])
const gatewayQuery = ref('')
const name = ref('')
const expires = ref('')
const rateLimit = ref<string | null>(null)
const defaultKeyLimit = ref<number>()
const editorError = ref('')
const editorLoading = ref(false)
const editorLoadFailed = ref(false)
const saving = ref(false)
const newKey = ref('')
const keyOpen = ref(false)
const revokeTarget = ref<KeySummary>()
const revokeOpen = ref(false)
const revoking = ref(false)
const revokeError = ref('')
const quotaOpen = ref(false)
const quotaTarget = ref<KeySummary>()
const matchingGateways = computed(() => {
  const query = gatewayQuery.value.trim().toLowerCase()
  return props.gateways.filter((gateway) =>
    gateway.gatewayName.toLowerCase().includes(query) || gateway.gatewayId.toLowerCase().includes(query),
  )
})

function openEditor(key?: KeySummary) {
  target.value = key
  selected.value = []
  gatewayQuery.value = ''
  name.value = ''
  expires.value = ''
  rateLimit.value = null
  defaultKeyLimit.value = undefined
  editorOpen.value = true
  void loadEditorData()
}

async function loadEditorData() {
  editorRequest?.abort()
  const controller = new AbortController()
  editorRequest = controller
  editorLoading.value = true
  editorLoadFailed.value = false
  editorError.value = ''
  try {
    if (target.value) {
      const scope = await api.keyScope(target.value.id, controller.signal)
      if (!controller.signal.aborted) selected.value = scope
    } else {
      const defaults = await api.rateLimitDefaults(controller.signal)
      if (!controller.signal.aborted) defaultKeyLimit.value = defaults.keyPerHour
    }
  } catch (cause) {
    if (!controller.signal.aborted) {
      editorLoadFailed.value = true
      editorError.value = errorText(cause)
    }
  } finally {
    if (!controller.signal.aborted) editorLoading.value = false
  }
}

async function save() {
  if (saving.value || editorLoading.value || editorLoadFailed.value) return
  if (!target.value && !name.value.trim()) {
    editorError.value = '请填写 Key 名称。'
    return
  }
  const expiry = expires.value ? new Date(expires.value) : undefined
  if (!target.value && expiry && (!Number.isFinite(expiry.getTime()) || expiry.getTime() <= Date.now())) {
    editorError.value = '到期时间必须晚于当前时间。'
    return
  }
  const quota = parseRateLimit(rateLimit.value)
  if (quota === undefined) {
    editorError.value = invalidRateLimit
    return
  }
  saving.value = true
  editorError.value = ''
  try {
    if (target.value) {
      await api.setKeyScope(target.value.id, selected.value)
      editorOpen.value = false
      ElMessage.success('网关授权已更新')
    } else {
      const result = await api.createKey(name.value.trim(), selected.value, quota, expiry?.toISOString())
      editorOpen.value = false
      newKey.value = result.key
      keyOpen.value = true
      void load()
    }
  } catch (cause) {
    editorError.value = errorText(cause)
  } finally {
    saving.value = false
  }
}

function openQuotaEditor(key: KeySummary) {
  quotaTarget.value = key
  quotaOpen.value = true
}

async function saveRateLimit(value: number | null) {
  const key = quotaTarget.value
  if (!key) return
  await api.setKeyRateLimit(key.id, value)
  void load()
}

async function copyKey() {
  try {
    await navigator.clipboard.writeText(newKey.value)
    ElMessage.success('已复制 API Key')
  } catch {
    ElMessage.info('请选中完整的 Key 后手动复制。')
  }
}

function openRevoke(key: KeySummary) {
  revokeTarget.value = key
  revokeError.value = ''
  revokeOpen.value = true
}

async function revoke() {
  if (!revokeTarget.value || revoking.value) return
  revoking.value = true
  revokeError.value = ''
  try {
    await api.revokeKey(revokeTarget.value.id)
    revokeOpen.value = false
    ElMessage.success('API Key 已撤销')
    void load()
  } catch (cause) {
    revokeError.value = errorText(cause)
  } finally {
    revoking.value = false
  }
}
</script>

<template>
  <div class="page-heading">
    <div>
      <h1>API Key</h1>
      <p>为 MCP 客户端创建访问凭据，并指定可访问的网关。</p>
    </div>
    <div class="heading-actions">
      <ElButton type="primary" :icon="Plus" @click="openEditor()">创建 API Key</ElButton>
    </div>
  </div>

  <section class="surface listings" aria-labelledby="key-list-title">
    <div class="listing-bar">
      <h2 id="key-list-title">访问凭据</h2>
      <ElButton text :icon="Refresh" :loading="loading" @click="load">刷新</ElButton>
    </div>
    <div v-if="listError" class="inline-error"><ElAlert type="error" :title="listError" :closable="false" show-icon /></div>
    <div v-else-if="loading && !keys.length" class="table-status" role="status">正在读取 API Key…</div>
    <ElTable v-else-if="keys.length" :data="keys" row-key="id" class="data-table">
      <ElTableColumn label="名称" :min-width="narrow ? 95 : 150">
        <template #default="{ row }">
          {{ row.name }}
          <code v-if="compact" class="cell-meta key-prefix">{{ row.prefix }}…</code>
          <span v-if="compact" class="cell-meta">{{ expiryLabel(row as KeySummary) }}</span>
          <span v-if="narrow" class="state key-inline-state" :class="keyStatus(row as KeySummary).kind">{{ keyStatus(row as KeySummary).label }}</span>
        </template>
      </ElTableColumn>
      <ElTableColumn v-if="!compact" label="前缀" min-width="140">
        <template #default="{ row }"><code class="technical-name">{{ row.prefix }}…</code></template>
      </ElTableColumn>
      <ElTableColumn v-if="!narrow" label="状态" :width="compact ? 85 : 105">
        <template #default="{ row }"><span class="state" :class="keyStatus(row as KeySummary).kind">{{ keyStatus(row as KeySummary).label }}</span></template>
      </ElTableColumn>
      <ElTableColumn v-if="!compact" label="到期时间" min-width="175">
        <template #default="{ row }">{{ expiryLabel(row as KeySummary) }}</template>
      </ElTableColumn>
      <ElTableColumn label="限流配额" :width="narrow ? 112 : 136">
        <template #default="{ row }">
          <span class="quota-value">
            <span>{{ formatRateLimit(row.effectiveRateLimitPerHour ?? row.rateLimitPerHour) }}</span>
            <span class="quota-unit">次/小时</span>
          </span>
        </template>
      </ElTableColumn>
      <ElTableColumn label="操作" :width="compact ? 82 : 202">
        <template #default="{ row }">
          <div v-if="row.status" class="row-actions key-actions" :class="{ 'key-actions-stacked': compact }">
            <ElButton link type="primary" @click="openEditor(row as KeySummary)">编辑授权</ElButton>
            <ElButton link type="primary" :aria-label="`为 ${row.name} 设置配额`" @click="openQuotaEditor(row as KeySummary)">设置配额</ElButton>
            <ElButton link type="danger" @click="openRevoke(row as KeySummary)">撤销</ElButton>
          </div>
          <span v-else class="cell-meta">—</span>
        </template>
      </ElTableColumn>
    </ElTable>
    <div v-else class="empty-panel">
      <span class="empty-icon"><ElIcon><Key /></ElIcon></span>
      <h2>还没有 API Key</h2>
      <p>创建凭据后，MCP 客户端即可访问获授权的网关。</p>
      <ElButton :icon="Plus" @click="openEditor()">创建 API Key</ElButton>
    </div>
  </section>

  <ElDialog v-model="editorOpen" :title="target ? '编辑网关授权' : '创建 API Key'" width="min(540px, calc(100vw - 28px))" :show-close="!saving" :close-on-click-modal="false" :close-on-press-escape="!saving">
    <form id="key-form" class="form-stack" @submit.prevent="save">
      <p v-if="target" class="form-context">访问凭据 <strong>{{ target.name }}</strong></p>
      <ElAlert v-if="editorError" type="error" :title="editorError" :closable="false" show-icon />
      <div v-if="!target" class="form-field">
        <label for="key-name">Key 名称</label>
        <ElInput id="key-name" v-model="name" :disabled="saving" :maxlength="128" placeholder="例如 开发环境 MCP 客户端" required />
      </div>
      <fieldset class="form-field scope-field">
        <legend>授权网关</legend>
        <p v-if="target && editorLoading" class="cell-meta" role="status">正在读取授权范围…</p>
        <template v-else-if="!target || !editorLoadFailed">
          <ElInput v-if="gateways.length > 6" v-model="gatewayQuery" clearable placeholder="按网关名称或标识搜索" aria-label="搜索授权网关" />
          <ElCheckboxGroup v-if="matchingGateways.length" v-model="selected" :disabled="saving" class="scope-options" aria-label="选择可访问的网关">
            <ElCheckbox v-for="gateway in matchingGateways" :key="gateway.gatewayId" :value="gateway.gatewayId">
              {{ gateway.gatewayName }}
            </ElCheckbox>
          </ElCheckboxGroup>
          <span v-else class="cell-meta">{{ gateways.length ? '没有符合条件的网关' : '尚未创建网关' }}</span>
        </template>
        <small>留空时，此 Key 无法访问任何网关。</small>
      </fieldset>
      <p v-if="!target && editorLoading" class="cell-meta" role="status">正在读取默认配额…</p>
      <RateLimitField v-if="!target && defaultKeyLimit !== undefined" id="key-quota-hourly" v-model="rateLimit"
        :default-limit="defaultKeyLimit" :disabled="saving" @update:model-value="editorError = ''" />
      <div v-if="!target" class="form-field">
        <label for="key-expiry">到期时间 <small>选填</small></label>
        <ElInput id="key-expiry" v-model="expires" type="datetime-local" :disabled="saving" />
        <small>使用浏览器所在时区。</small>
      </div>
    </form>
    <template #footer>
      <ElButton :disabled="saving" @click="editorOpen = false">取消</ElButton>
      <ElButton v-if="editorLoadFailed" @click="loadEditorData">重新读取</ElButton>
      <ElButton type="primary" native-type="submit" form="key-form" :loading="saving" :disabled="editorLoading || editorLoadFailed">{{ target ? '保存授权' : '创建 Key' }}</ElButton>
    </template>
  </ElDialog>

  <RateLimitDialog v-if="quotaTarget" v-model="quotaOpen" :name="quotaTarget.name"
    :rate-limit-per-hour="quotaTarget.rateLimitPerHour ?? null" :save="saveRateLimit" @closed="quotaTarget = undefined" />

  <ElDialog v-model="keyOpen" title="保存新的 API Key" width="min(540px, calc(100vw - 28px))" :show-close="false" :close-on-click-modal="false" :close-on-press-escape="false" @closed="newKey = ''">
    <div class="form-stack">
      <ElAlert type="warning" title="完整的 Key 只显示这一次，请复制后保存。" :closable="false" show-icon />
      <ElInput :model-value="newKey" aria-label="新建的完整 API Key" readonly class="secret-input" />
    </div>
    <template #footer>
      <ElButton :icon="CopyDocument" @click="copyKey">复制 API Key</ElButton>
      <ElButton type="primary" @click="keyOpen = false">完成</ElButton>
    </template>
  </ElDialog>

  <ElDialog v-model="revokeOpen" title="撤销 API Key" width="min(460px, calc(100vw - 28px))" :show-close="!revoking" :close-on-click-modal="false" :close-on-press-escape="!revoking">
    <div class="form-stack">
      <p>撤销 <strong>{{ revokeTarget?.name }}</strong> 后，使用此 Key 的客户端将无法发起新的请求。</p>
      <ElAlert v-if="revokeError" type="error" :title="revokeError" :closable="false" show-icon />
    </div>
    <template #footer>
      <ElButton :disabled="revoking" @click="revokeOpen = false">取消</ElButton>
      <ElButton type="danger" :loading="revoking" @click="revoke">确认撤销</ElButton>
    </template>
  </ElDialog>
</template>

<style scoped>
.key-inline-state { margin-top: 4px; }
.key-prefix { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.quota-value { display: inline-flex; flex-wrap: wrap; align-items: baseline; gap: 0 4px; font-variant-numeric: tabular-nums; }
.quota-unit { color: var(--subtle); font-size: .8rem; white-space: nowrap; }
.key-actions { gap: 6px; }
.key-actions .el-button + .el-button { margin-left: 0; }
.key-actions-stacked { flex-direction: column; align-items: flex-start; gap: 5px; }
</style>
