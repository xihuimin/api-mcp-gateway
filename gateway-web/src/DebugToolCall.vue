<script setup lang="ts">
import { computed } from 'vue'
import { ElIcon } from 'element-plus'
import { ArrowRight } from '@element-plus/icons-vue'
import { parse, stringify } from 'lossless-json'
import type { ChatCall } from './api'

const props = defineProps<{ call: ChatCall; expanded: boolean }>()

function formatPayload(text: string) {
  const first = text.trimStart()[0]
  if (first !== '{' && first !== '[') return text
  try {
    return stringify(parse(text), undefined, 2) ?? text
  } catch {
    return text
  }
}

const args = computed(() => formatPayload(props.call.arguments))
const result = computed(() => formatPayload(props.call.result))
</script>

<template>
  <details class="trace-call" :open="expanded">
    <summary>
      <ElIcon class="trace-chevron" aria-hidden="true"><ArrowRight /></ElIcon>
      <code class="trace-name">{{ call.tool }}</code>
      <span class="trace-outcome" :class="{ failed: call.isError }">{{ call.isError ? '失败' : '成功' }}</span>
      <span class="trace-elapsed">{{ call.elapsedMs }} ms</span>
    </summary>
    <dl>
      <template v-if="call.errorCode"><dt>错误码</dt><dd class="trace-error"><code>{{ call.errorCode }}</code></dd></template>
      <dt>参数</dt><dd><pre>{{ args }}</pre></dd>
      <dt>结果</dt><dd><pre>{{ result }}</pre></dd>
    </dl>
  </details>
</template>

<style scoped>
.trace-call { min-width: 0; border: 1px solid var(--line); border-radius: 9px; background: white; color: var(--ink); }
.trace-call summary { display: flex; align-items: baseline; flex-wrap: wrap; gap: 6px; min-height: 44px; padding: 12px 10px; border-radius: 8px; list-style: none; cursor: pointer; }
.trace-call summary::-webkit-details-marker { display: none; }
.trace-call summary:focus-visible { outline-offset: -2px; }
.trace-chevron { align-self: center; color: var(--subtle); font-size: .75rem; }
.trace-call[open] .trace-chevron { transform: rotate(90deg); }
.trace-name { flex: 1 1 8ch; overflow-wrap: anywhere; font-size: .875rem; font-weight: 650; }
.trace-outcome { padding: 1px 6px; border-radius: 4px; background: #e1f4e9; color: #216748; font-size: .75rem; font-weight: 600; }
.trace-outcome.failed { background: #fce8ea; color: #96333d; }
.trace-elapsed { color: var(--subtle); font-size: .75rem; font-variant-numeric: tabular-nums; }
dl { margin: 0; padding: 0 12px 12px; overflow-wrap: anywhere; }
dt { margin: 8px 0 4px; color: var(--subtle); font-size: .8125rem; font-weight: 600; }
dd { margin: 0; }
.trace-error { color: #96333d; }
pre { margin: 0; padding: 8px 10px; max-height: 16rem; overflow: auto; border-radius: 5px; color: var(--ink); background: var(--canvas); white-space: pre-wrap; font: .8125rem/1.55 var(--mono); }
@media (hover: hover) {
  .trace-call summary:hover { background: var(--canvas); }
}
</style>
