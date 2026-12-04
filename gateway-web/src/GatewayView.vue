<script setup lang="ts">
import { computed, defineAsyncComponent, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import {
  ElAlert, ElButton, ElDialog, ElDropdown, ElDropdownItem, ElDropdownMenu, ElIcon, ElInput, ElMessage, ElOption, ElPagination,
  ElSelect, ElSwitch, ElTable, ElTableColumn,
} from 'element-plus'
import { ChatDotRound, Connection, CopyDocument, Document, Grid, MoreFilled, Plus, Refresh, Search, Setting, Upload } from '@element-plus/icons-vue'
import { api, errorText } from './api'
import type { Gateway, Source, Tool } from './api'
import ImportDialog from './ImportDialog.vue'
import McpConfigDialog from './McpConfigDialog.vue'
import { useCompactLayout } from './useCompactLayout'

const ChatDialog = defineAsyncComponent(() => import('./ChatDialog.vue'))

const props = defineProps<{ gateways: Gateway[]; refreshGateways: () => Promise<void> }>()
const route = useRoute()
const router = useRouter()
const compact = useCompactLayout()
const touchMenu = useCompactLayout('(hover: none)')
const compactTools = useCompactLayout('(max-width: 960px)')
const gateway = computed(() => props.gateways.find((item) => item.gatewayId === route.params.gatewayId) ?? props.gateways[0])
const gatewayId = computed(() => gateway.value?.gatewayId)
const mcpPrefix = (import.meta.env.VITE_GATEWAY_MCP_PATH?.trim() || '/mcp').replace(/\/+$/, '')
const connectionUrl = computed(() => new URL(
  `${mcpPrefix}/${encodeURIComponent(gatewayId.value ?? '')}`, window.location.origin,
).href)
const configOpen = ref(false)
const sources = ref<Source[]>([])
const tools = ref<Tool[]>([])
const loading = ref(false)
const debugOpen = ref(false)
const error = ref('')
const section = ref<'tools' | 'sources'>('tools')
const query = ref('')
const sourceFilter = ref('')
const page = ref(1)
const pageSize = 12
const pendingChanges = ref(new Set<string>())
const deleteOpen = ref(false)
const deleteTarget = ref<{ gatewayId: string; tool: Tool }>()
const deleteError = ref('')
const deleting = ref(false)
let loadedWith: AbortController | undefined

const sourceByCode = computed(() => new Map(sources.value.map((source) => [source.code, source])))
const currentTools = computed(() => tools.value.filter((tool) => tool.presentInSource === 1))
const availableCount = computed(() => currentTools.value.filter((tool) => toolState(tool).kind === 'active').length)
const filteredTools = computed(() => {
  const term = query.value.trim().toLowerCase()
  return tools.value.filter((tool) =>
    (!sourceFilter.value || tool.source === sourceFilter.value)
    && (!term || [tool.name, tool.source, sourceByCode.value.get(tool.source)?.name].some((text) => text?.toLowerCase().includes(term))),
  )
})
const visibleTools = computed(() => filteredTools.value.slice((page.value - 1) * pageSize, page.value * pageSize))
const availableSources = computed(() => sources.value.filter((source) => source.status === 1).length)

function toolState(tool: Tool) {
  if (!tool.presentInSource) return { label: '已移除', kind: 'muted' }
  if (!tool.status) return { label: '已停用', kind: 'muted' }
  if (!gateway.value?.status) return { label: '网关已停用', kind: 'blocked' }
  if (sourceByCode.value.get(tool.source)?.status !== 1) return { label: '来源已停用', kind: 'blocked' }
  return { label: '可用', kind: 'active' }
}

function selectGateway(id: string) {
  void router.push({ name: 'gateways', params: { gatewayId: id } })
}

async function load(id: string) {
  loadedWith?.abort()
  const controller = new AbortController()
  loadedWith = controller
  loading.value = true
  error.value = ''
  try {
    const [nextSources, nextTools] = await Promise.all([api.sources(id, controller.signal), api.tools(id, controller.signal)])
    if (controller.signal.aborted) return
    sources.value = nextSources
    tools.value = nextTools
    if (!nextSources.some((source) => source.code === sourceFilter.value)) sourceFilter.value = ''
  } catch (cause) {
    if (!controller.signal.aborted) error.value = errorText(cause)
  } finally {
    if (!controller.signal.aborted) loading.value = false
  }
}

async function reload() {
  try {
    await props.refreshGateways()
  } catch (cause) {
    ElMessage.error(errorText(cause))
  }
  if (gatewayId.value) await load(gatewayId.value)
}

watch(gatewayId, (id, _previous, onCleanup) => {
  configOpen.value = false
  deleteOpen.value = false
  sources.value = []
  tools.value = []
  error.value = ''
  section.value = 'tools'
  sourceFilter.value = ''
  query.value = ''
  if (id) void load(id)
  onCleanup(() => loadedWith?.abort())
}, { immediate: true })

watch([query, sourceFilter], () => { page.value = 1 })
watch(() => filteredTools.value.length, (count) => {
  page.value = Math.min(page.value, Math.max(1, Math.ceil(count / pageSize)))
})

async function setStatus(item: Tool | Source, checked: boolean) {
  const id = gatewayId.value
  if (!id) return
  const itemKey = changeKey(id, item)
  if (pendingChanges.value.has(itemKey)) return
  pendingChanges.value.add(itemKey)
  const status = checked ? 1 : 0
  try {
    if ('toolId' in item) await api.setToolStatus(id, item.toolId, status)
    else await api.setSourceStatus(id, item.code, status)
    if (id === gatewayId.value) await load(id)
    ElMessage.success(checked ? '已启用' : '已停用')
  } catch (cause) {
    if (gatewayId.value === id) ElMessage.error(errorText(cause))
  } finally {
    pendingChanges.value.delete(itemKey)
  }
}

function changeKey(id: string, item: Tool | Source) {
  return `${id}/${'toolId' in item ? 'tool/' + item.toolId : 'source/' + item.code}`
}

function changing(item: Tool | Source) {
  return !!gatewayId.value && pendingChanges.value.has(changeKey(gatewayId.value, item))
}

function openDelete(tool: Tool) {
  if (!gatewayId.value || changing(tool) || deleting.value) return
  deleteTarget.value = { gatewayId: gatewayId.value, tool }
  deleteError.value = ''
  deleteOpen.value = true
}

async function deleteTool() {
  const target = deleteTarget.value
  if (!target || target.gatewayId !== gatewayId.value || deleting.value || changing(target.tool)) return
  const { gatewayId: id, tool } = target
  const itemKey = changeKey(id, tool)
  pendingChanges.value.add(itemKey)
  deleting.value = true
  deleteError.value = ''
  try {
    await api.deleteTool(id, tool.toolId)
    deleteOpen.value = false
    ElMessage.success('工具已删除')
    if (gatewayId.value === id && !loadedWith?.signal.aborted) {
      tools.value = tools.value.filter((item) => item.toolId !== tool.toolId)
      await load(id)
    }
  } catch (cause) {
    if (deleteOpen.value) deleteError.value = errorText(cause)
    else ElMessage.error(errorText(cause))
  } finally {
    pendingChanges.value.delete(itemKey)
    deleting.value = false
  }
}

const importOpen = ref(false)
const importTarget = ref<Gateway>()
const importSource = ref<Source | null>(null)

function openImport(source: Source | null = null) {
  if (!gateway.value) return
  importTarget.value = gateway.value
  importSource.value = source
  importOpen.value = true
}

async function published(id: string, count: number) {
  ElMessage.success(`导入成功，规范包含 ${count} 个工具`)
  if (gatewayId.value !== id) return
  section.value = 'tools'
  sourceFilter.value = ''
  query.value = ''
  page.value = 1
  await load(id)
}

const editorOpen = ref(false)
const editing = ref(false)
const saving = ref(false)
const editorError = ref('')
const editor = ref<Gateway>(newGateway())

function newGateway(): Gateway {
  return { gatewayId: '', gatewayName: '', gatewayDesc: '', serverVersion: '1.0.0', status: 1, version: 0 }
}

function openEditor(existing?: Gateway) {
  editing.value = !!existing
  editor.value = existing ? { ...existing } : newGateway()
  editorError.value = ''
  editorOpen.value = true
}

async function saveGateway() {
  if (saving.value) return
  const data = {
    gatewayName: editor.value.gatewayName.trim(),
    gatewayDesc: editor.value.gatewayDesc?.trim() ?? '',
    serverVersion: editor.value.serverVersion.trim(),
    status: editor.value.status,
  }
  if (!data.gatewayName || !data.serverVersion) {
    editorError.value = '请填写有效的网关名称和服务版本。'
    return
  }
  saving.value = true
  editorError.value = ''
  try {
    let createdGatewayId: string | undefined
    if (editing.value) {
      await api.updateGateway({ ...data, gatewayId: editor.value.gatewayId, version: editor.value.version })
    } else {
      const created = await api.createGateway(data)
      createdGatewayId = created.gatewayId
    }
    editorOpen.value = false
    ElMessage.success(createdGatewayId ? '网关已创建' : '网关设置已保存')
    try {
      await props.refreshGateways()
      if (createdGatewayId) selectGateway(createdGatewayId)
    } catch (cause) {
      ElMessage.error(errorText(cause))
    }
  } catch (cause) {
    editorError.value = errorText(cause)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="page-heading">
    <h1>网关工作区</h1>
    <div class="heading-actions">
      <ElButton v-if="gateway" size="large" :icon="Plus" @click="openEditor()">新建网关</ElButton>
      <ElButton v-if="gateway" size="large" type="primary" :icon="Upload" @click="openImport()">导入 OpenAPI</ElButton>
    </div>
  </div>

  <section v-if="!gateway" class="surface empty-panel" aria-label="空工作区">
    <span class="empty-icon"><ElIcon><Connection /></ElIcon></span>
    <h2>还没有网关</h2>
    <p>先创建一个网关，再导入 OpenAPI 规范生成工具。</p>
    <ElButton type="primary" :icon="Plus" @click="openEditor()">创建网关</ElButton>
  </section>

  <template v-else>
    <section class="surface gateway-section" aria-label="所选网关">
      <div class="gateway-toolbar">
        <label for="gateway-picker">当前网关</label>
        <ElSelect id="gateway-picker" :model-value="gateway.gatewayId" class="gateway-picker" @update:model-value="selectGateway">
          <ElOption v-for="item in gateways" :key="item.gatewayId" :label="item.gatewayName" :value="item.gatewayId">
            <span>{{ item.gatewayName }}</span> <span class="option-meta">{{ item.gatewayId }}</span>
          </ElOption>
        </ElSelect>
        <div class="gateway-connection">
          <code class="endpoint">{{ connectionUrl }}</code>
          <ElDropdown :trigger="touchMenu ? 'click' : 'hover'" placement="bottom-end">
            <ElButton circle text :icon="MoreFilled" aria-label="网关操作" />
            <template #dropdown>
              <ElDropdownMenu>
                <ElDropdownItem :icon="CopyDocument" @click="configOpen = true">MCP 配置</ElDropdownItem>
                <ElDropdownItem :icon="Setting" @click="openEditor(gateway)">网关设置</ElDropdownItem>
                <ElDropdownItem :icon="ChatDotRound" :disabled="!gateway.status" @click="debugOpen = true">AI 工具调试</ElDropdownItem>
              </ElDropdownMenu>
            </template>
          </ElDropdown>
        </div>
      </div>
      <div class="release-map" aria-label="所选网关的发布关系" :aria-busy="loading">
        <div class="map-node">
          <span class="map-icon"><ElIcon><Document /></ElIcon></span>
          <div><span class="map-label">OpenAPI 来源</span><strong>{{ loading || error ? '—' : sources.length }}</strong><small>{{ loading || error ? '来源清单' : `${availableSources} 个已启用` }}</small></div>
        </div>
        <span class="map-connection" aria-hidden="true"></span>
        <div class="map-node map-gateway">
          <span class="map-icon"><ElIcon><Connection /></ElIcon></span>
          <div>
            <strong class="map-gateway-name">{{ gateway.gatewayName }}</strong>
            <div class="map-gateway-meta">
              <span class="state" :class="gateway.status ? 'active' : 'muted'">{{ gateway.status ? '已启用' : '已停用' }}</span>
              <small>版本 {{ gateway.serverVersion }}</small>
            </div>
          </div>
        </div>
        <span class="map-connection" aria-hidden="true"></span>
        <div class="map-node">
          <span class="map-icon"><ElIcon><Grid /></ElIcon></span>
          <div><span class="map-label">MCP 工具</span><strong>{{ loading || error ? '—' : currentTools.length }}</strong><small>{{ loading || error ? '工具清单' : `${availableCount} 个可用` }}</small></div>
        </div>
      </div>
    </section>

    <section class="surface listings" aria-label="发布清单">
      <div class="listing-bar">
        <div class="section-switch" aria-label="选择发布清单">
          <button type="button" :aria-pressed="section === 'tools'" @click="section = 'tools'">MCP 工具</button>
          <button type="button" :aria-pressed="section === 'sources'" @click="section = 'sources'">OpenAPI 来源</button>
        </div>
        <ElButton :icon="Refresh" text :loading="loading" @click="reload">刷新</ElButton>
      </div>
      <div v-if="error" class="inline-error"><ElAlert type="error" :title="error" :closable="false" show-icon /></div>
      <div v-else-if="loading && !sources.length && !tools.length" class="table-status" role="status">正在读取发布清单…</div>
      <template v-else-if="section === 'tools'">
        <div v-if="tools.length" class="table-controls">
          <ElInput v-model="query" clearable :prefix-icon="Search" placeholder="搜索工具名称或来源" aria-label="搜索工具名称或来源" />
          <ElSelect v-model="sourceFilter" placeholder="全部来源" aria-label="按来源筛选">
            <ElOption label="全部来源" value="" />
            <ElOption v-for="source in sources" :key="source.code" :label="source.name" :value="source.code" />
          </ElSelect>
        </div>
        <ElTable v-if="tools.length" :data="visibleTools" row-key="toolId" empty-text="没有符合条件的工具" class="data-table">
          <ElTableColumn label="工具名称" :min-width="compactTools ? 105 : 155">
            <template #default="{ row }">
              <RouterLink class="tool-name-link" :to="{ name: 'tool-detail', params: { gatewayId: gateway.gatewayId, toolId: row.toolId } }">
                <code class="technical-name">{{ row.name }}</code>
              </RouterLink>
              <template v-if="compactTools">
                <span v-if="row.description?.trim()" class="tool-list-description" :title="row.description">{{ row.description.trim() }}</span>
                <span class="cell-meta">{{ sourceByCode.get(row.source)?.name ?? row.source }}</span>
              </template>
            </template>
          </ElTableColumn>
          <ElTableColumn v-if="!compactTools" label="工具描述" min-width="184">
            <template #default="{ row }">
              <span class="tool-list-description" :title="row.description?.trim() || undefined">{{ row.description?.trim() || '—' }}</span>
            </template>
          </ElTableColumn>
          <ElTableColumn v-if="!compactTools" label="OpenAPI 来源" min-width="115">
            <template #default="{ row }">{{ sourceByCode.get(row.source)?.name ?? row.source }}</template>
          </ElTableColumn>
          <ElTableColumn label="可用状态" class-name="tool-status-cell" :width="compactTools ? 104 : 112">
            <template #default="{ row }"><span class="state" :class="toolState(row as Tool).kind">{{ toolState(row as Tool).label }}</span></template>
          </ElTableColumn>
          <ElTableColumn label="操作" :width="compactTools ? 67 : 128">
            <template #default="{ row }">
              <div class="tool-actions" :class="{ 'tool-actions-compact': compactTools }">
                <ElSwitch :model-value="row.status === 1" :disabled="!row.presentInSource || loading" :loading="changing(row as Tool)" :aria-label="`启用工具 ${row.name}`" @change="setStatus(row as Tool, Boolean($event))" />
                <ElButton link type="danger" :disabled="loading || deleting || changing(row as Tool)" :aria-label="`删除工具 ${row.name}`" @click="openDelete(row as Tool)">删除</ElButton>
              </div>
            </template>
          </ElTableColumn>
        </ElTable>
        <div v-if="tools.length" class="table-footer">
          <span>共 {{ filteredTools.length }} 个工具</span>
          <ElPagination v-if="filteredTools.length > pageSize" v-model:current-page="page" :page-size="pageSize" :total="filteredTools.length" layout="prev, pager, next" />
        </div>
        <div v-else class="empty-panel">
          <span class="empty-icon"><ElIcon><Grid /></ElIcon></span>
          <h2>{{ sources.length ? '此网关暂无已发布工具' : '导入第一份 OpenAPI 规范' }}</h2>
          <p>{{ sources.length ? '请检查规范是否声明了可发布的接口。' : '上传 JSON 或 YAML 文件，将规范中的接口发布为 MCP 工具。' }}</p>
          <ElButton :icon="Upload" @click="openImport()">导入 OpenAPI</ElButton>
        </div>
      </template>
      <template v-else>
        <ElTable v-if="sources.length" :data="sources" row-key="code" class="data-table">
          <ElTableColumn label="来源" :min-width="compact ? 132 : 190">
            <template #default="{ row }">
              <strong>{{ row.name }}</strong>
              <code class="cell-meta">{{ row.code }}</code>
              <span v-if="compact" class="cell-meta">{{ row.toolCount }} 个工具 · 版本 {{ row.version }}</span>
            </template>
          </ElTableColumn>
          <ElTableColumn v-if="!compact" label="工具数" prop="toolCount" width="90" />
          <ElTableColumn v-if="!compact" label="发布版本" prop="version" width="105" />
          <ElTableColumn label="启用" class-name="toggle-cell" :width="compact ? 64 : 100">
            <template #default="{ row }">
              <ElSwitch :model-value="row.status === 1" :disabled="loading" :loading="changing(row as Source)" :aria-label="`启用来源 ${row.name}`" @change="setStatus(row as Source, Boolean($event))" />
            </template>
          </ElTableColumn>
          <ElTableColumn label="操作" :width="compact ? 87 : 124">
            <template #default="{ row }"><ElButton link type="primary" @click="openImport(row as Source)">重新导入</ElButton></template>
          </ElTableColumn>
        </ElTable>
        <div v-else class="empty-panel">
          <span class="empty-icon"><ElIcon><Document /></ElIcon></span>
          <h2>还没有 OpenAPI 来源</h2>
          <ElButton :icon="Upload" @click="openImport()">导入 OpenAPI</ElButton>
        </div>
      </template>
    </section>
  </template>

  <ImportDialog v-if="importTarget" v-model="importOpen" :gateway="importTarget" :source="importSource" @published="published" />
  <ChatDialog v-if="debugOpen && gateway" v-model="debugOpen" :gateway="gateway" />

  <ElDialog v-model="deleteOpen" title="删除工具" width="min(460px, calc(100vw - 28px))" :show-close="!deleting" :close-on-click-modal="false" :close-on-press-escape="!deleting">
    <div class="form-stack">
      <p>删除 <strong>{{ deleteTarget?.tool.name }}</strong> 后，客户端将无法通过当前网关发起该工具的新调用。重新导入包含此接口的 OpenAPI 规范可重新生成工具。</p>
      <ElAlert v-if="deleteError" type="error" :title="deleteError" :closable="false" show-icon />
    </div>
    <template #footer>
      <ElButton :disabled="deleting" @click="deleteOpen = false">取消</ElButton>
      <ElButton class="confirm-tool-delete" type="danger" :loading="deleting" @click="deleteTool">确认删除</ElButton>
    </template>
  </ElDialog>
  <McpConfigDialog v-if="gateway" v-model="configOpen" :gateway-id="gateway.gatewayId" :url="connectionUrl" />

  <ElDialog v-model="editorOpen" :title="editing ? '网关设置' : '新建网关'" width="min(520px, calc(100vw - 28px))" :show-close="!saving" :close-on-click-modal="false" :close-on-press-escape="!saving">
    <form id="gateway-form" class="form-stack" @submit.prevent="saveGateway">
      <ElAlert v-if="editorError" type="error" :title="editorError" :closable="false" show-icon />
      <div class="form-field"><label for="gateway-name">网关名称</label><ElInput id="gateway-name" v-model="editor.gatewayName" :disabled="saving" required :maxlength="128" /></div>
      <div v-if="editing" class="form-field">
        <label for="gateway-id">网关标识</label>
        <ElInput id="gateway-id" class="readonly-gateway-id" :model-value="editor.gatewayId" readonly />
      </div>
      <div class="form-field"><label for="gateway-version">服务版本</label><ElInput id="gateway-version" v-model="editor.serverVersion" :disabled="saving" required :maxlength="16" /></div>
      <div class="form-field"><label for="gateway-desc">说明 <small>选填</small></label><ElInput id="gateway-desc" v-model="editor.gatewayDesc" :disabled="saving" type="textarea" :maxlength="512" /></div>
      <ElSwitch v-model="editor.status" :active-value="1" :inactive-value="0" :disabled="saving" active-text="启用网关" aria-label="启用网关" />
    </form>
    <template #footer>
      <ElButton :disabled="saving" @click="editorOpen = false">取消</ElButton>
      <ElButton type="primary" native-type="submit" form="gateway-form" :loading="saving">{{ editing ? '保存设置' : '创建网关' }}</ElButton>
    </template>
  </ElDialog>
</template>

<style scoped>
.gateway-connection { display: flex; align-items: center; justify-content: space-between; gap: 8px; min-width: 0; }
.gateway-connection .el-dropdown { flex: none; }
.readonly-gateway-id { --el-input-bg-color: #f1f3f6; --el-input-text-color: #5c6574; }
@media (max-width: 540px) {
  .gateway-connection { grid-column: 1 / -1; }
}

.tool-list-description {
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
  overflow-wrap: anywhere;
  white-space: pre-line;
  color: var(--subtle);
  font-size: .875rem;
  line-height: 1.45;
}
.tool-actions { display: flex; align-items: center; gap: 14px; }
.tool-actions .el-button.is-link:not(.is-disabled) {
  --el-button-text-color: #a42b3b;
  --el-button-hover-link-text-color: #861f2b;
}
.tool-actions-compact { flex-direction: column; align-items: flex-start; gap: 1px; }
.tool-actions-compact .el-switch { height: 26px; }
.tool-actions-compact .el-button { min-height: 25px; }
.confirm-tool-delete {
  --el-color-danger: #a42b3b;
  --el-color-danger-light-3: #861f2b;
  --el-color-danger-dark-2: #711824;
}

@media (max-width: 960px) {
  :deep(.tool-status-cell .cell) { padding-inline: 6px; }
  :deep(.tool-status-cell .state) { font-size: .8rem; }
}
</style>
