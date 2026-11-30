<script setup lang="ts">
import { computed, ref, shallowRef, watch } from 'vue'
import { RouterLink } from 'vue-router'
import { ElAlert, ElButton, ElIcon } from 'element-plus'
import { ArrowLeft } from '@element-plus/icons-vue'
import { stringify } from 'lossless-json'
import { api, errorText } from './api'
import type { Gateway, ToolDetail } from './api'

defineOptions({ inheritAttrs: false })
const props = defineProps<{ gateways: Gateway[]; gatewayId: string; toolId: string }>()
const tool = shallowRef<ToolDetail>()
const loading = ref(true)
const error = ref('')
const attempt = ref(0)

const gatewayName = computed(() => props.gateways.find((gateway) => gateway.gatewayId === props.gatewayId)?.gatewayName ?? props.gatewayId)
const originalJson = computed(() => tool.value?.originalOperation && stringify(tool.value.originalOperation, undefined, 2))
const pathParametersJson = computed(() => tool.value?.pathParameters.length && stringify(tool.value.pathParameters, undefined, 2))
const schemaJson = computed(() => tool.value && stringify(tool.value.inputSchema, undefined, 2))

watch(() => [props.gatewayId, props.toolId, attempt.value] as const, async ([gatewayId, toolId], _, onCleanup) => {
  const controller = new AbortController()
  onCleanup(() => controller.abort())
  tool.value = undefined
  loading.value = true
  error.value = ''
  try {
    const result = await api.toolDetail(gatewayId, toolId, controller.signal)
    if (!controller.signal.aborted) tool.value = result
  } catch (cause) {
    if (!controller.signal.aborted) error.value = errorText(cause)
  } finally {
    if (!controller.signal.aborted) loading.value = false
  }
}, { immediate: true })
</script>

<template>
  <RouterLink class="back-link" :to="{ name: 'gateways', params: { gatewayId } }">
    <ElIcon aria-hidden="true"><ArrowLeft /></ElIcon>返回工具列表
  </RouterLink>

  <header class="page-heading detail-heading">
    <h1><code v-if="tool">{{ tool.name }}</code><template v-else>工具详情</template></h1>
    <span v-if="tool" class="state" :class="tool.presentInSource && tool.status ? 'active' : 'muted'">
      {{ !tool.presentInSource ? '已移除' : tool.status ? '工具已启用' : '工具已停用' }}
    </span>
  </header>

  <div v-if="loading" class="surface table-status" role="status">正在读取工具详情…</div>
  <div v-else-if="error" class="surface detail-error">
    <ElAlert type="error" :title="error" :closable="false" show-icon />
    <ElButton @click="attempt++">重试</ElButton>
  </div>
  <template v-else-if="tool">
    <section class="surface detail-overview" aria-label="工具信息">
      <div class="http-operation">
        <code class="http-method">{{ tool.method }}</code>
        <code class="operation-path">{{ tool.path }}</code>
      </div>
      <p v-if="tool.description" class="tool-description">{{ tool.description }}</p>
      <dl class="tool-context">
        <div><dt>所属网关</dt><dd>{{ gatewayName }}</dd></div>
        <div><dt>OpenAPI 来源</dt><dd>{{ tool.sourceName || tool.source }}</dd></div>
      </dl>
    </section>

    <div class="definition-grid">
      <section class="surface definition-panel" aria-labelledby="original-heading">
        <div class="listing-bar"><h2 id="original-heading">OpenAPI 原始字段</h2></div>
        <pre v-if="originalJson" class="definition-code" tabindex="0" role="region" aria-labelledby="original-heading"><code>{{ originalJson }}</code></pre>
        <p v-else class="table-status">
          {{ tool.presentInSource ? '该工具暂无可展示的 OpenAPI 原始字段。' : '此操作已从当前 OpenAPI 来源中移除。' }}
        </p>
        <details v-if="pathParametersJson" class="path-parameters">
          <summary>路径级参数 <span>{{ tool.pathParameters.length }}</span></summary>
          <pre class="definition-code" tabindex="0" role="region" aria-label="路径级参数"><code>{{ pathParametersJson }}</code></pre>
        </details>
      </section>

      <section class="surface definition-panel" aria-labelledby="schema-heading">
        <div class="listing-bar"><h2 id="schema-heading">MCP <code>inputSchema</code></h2></div>
        <pre class="definition-code" tabindex="0" role="region" aria-labelledby="schema-heading"><code>{{ schemaJson }}</code></pre>
      </section>
    </div>
  </template>
</template>

<style scoped>
.back-link {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 15px;
  color: var(--accent-ink);
  font-size: .875rem;
  font-weight: 600;
}
.back-link:hover { text-decoration: underline; text-underline-offset: 3px; }
.detail-heading { justify-content: flex-start; margin-bottom: 18px; }
.detail-heading h1 { min-width: 0; overflow-wrap: anywhere; }
.detail-error { display: flex; flex-wrap: wrap; gap: 12px; padding: 16px; }
.detail-overview { margin-bottom: 20px; padding: 17px 18px; }
.http-operation { display: flex; align-items: baseline; gap: 10px; }
.http-method {
  flex-shrink: 0;
  border-radius: 5px;
  padding: 4px 7px;
  background: var(--accent-light);
  color: var(--accent-ink);
  font-size: .8rem;
  font-weight: 700;
}
.operation-path { overflow-wrap: anywhere; font-size: .95rem; }
.tool-description { margin-top: 12px; line-height: 1.55; white-space: pre-wrap; overflow-wrap: anywhere; }
.tool-context {
  display: flex;
  flex-wrap: wrap;
  gap: 10px 24px;
  margin: 14px 0 0;
  font-size: .875rem;
  overflow-wrap: anywhere;
}
.tool-context div { display: flex; gap: 8px; min-width: 0; }
.tool-context dt { flex-shrink: 0; color: var(--subtle); }
.tool-context dd { margin: 0; font-weight: 600; }
.definition-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 16px; align-items: start; }
.definition-panel { overflow: hidden; }
.definition-code {
  margin: 0;
  max-height: min(58vh, 650px);
  overflow: auto;
  padding: 15px 18px;
  background: var(--canvas);
  font: .825rem/1.65 var(--mono);
  tab-size: 2;
}
.definition-code:focus-visible { outline-offset: -3px; }
.path-parameters { border-top: 1px solid var(--line); }
.path-parameters summary { padding: 10px 18px; color: var(--accent-ink); font-size: .875rem; font-weight: 600; cursor: pointer; }
.path-parameters summary:focus-visible { outline-offset: -3px; }
.path-parameters summary span { margin-left: 4px; color: var(--subtle); font-variant-numeric: tabular-nums; }

@media (max-width: 960px) {
  .definition-grid { grid-template-columns: minmax(0, 1fr); }
}

@media (max-width: 540px) {
  .definition-code { white-space: pre-wrap; overflow-wrap: anywhere; }
}
</style>
