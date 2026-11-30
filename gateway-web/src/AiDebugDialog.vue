<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { ElAlert, ElButton, ElDialog, ElInput } from 'element-plus'
import { Promotion, Refresh } from '@element-plus/icons-vue'
import { api, errorText } from './api'
import type { AiDebugCall, AiDebugConfig, AiDebugMessage, Gateway } from './api'

type Entry = AiDebugMessage & { calls?: AiDebugCall[]; error?: string | null }

const props = defineProps<{ gateway: Gateway }>()
const open = defineModel<boolean>({ required: true })
const config = ref<AiDebugConfig>()
const configError = ref('')
const loadingConfig = ref(false)
const apiKey = ref('')
const prompt = ref('')
const error = ref('')
const sending = ref(false)
const entries = ref<Entry[]>([])
const transcript = ref<HTMLElement>()
let configRequest: AbortController | undefined
let chatRequest: AbortController | undefined

const calls = computed(() => entries.value.flatMap((entry) => entry.calls ?? []))
const canSend = computed(() => config.value?.ready && !loadingConfig.value && !sending.value
  && Boolean(apiKey.value.trim() && prompt.value.trim()))

async function loadConfig() {
  configRequest?.abort()
  const request = new AbortController()
  configRequest = request
  configError.value = ''
  loadingConfig.value = true
  try {
    const nextConfig = await api.aiDebugConfig(props.gateway.gatewayId, request.signal)
    if (!request.signal.aborted) config.value = nextConfig
  } catch (cause) {
    if (!request.signal.aborted) configError.value = errorText(cause)
  } finally {
    if (configRequest === request) loadingConfig.value = false
  }
}

async function scrollToLatest() {
  await nextTick()
  if (transcript.value) transcript.value.scrollTop = transcript.value.scrollHeight
}

async function send() {
  if (!canSend.value) return
  const text = prompt.value.trim()
  const question: AiDebugMessage = { role: 'user', text }
  const history = entries.value.filter((entry) => entry.text.trim()).slice(-19)
    .map(({ role, text }) => ({ role, text: text.slice(0, 4000) }))
  const request = new AbortController()
  chatRequest = request
  entries.value.push(question)
  prompt.value = ''
  error.value = ''
  sending.value = true
  void scrollToLatest()
  try {
    const turn = await api.aiDebugChat(props.gateway.gatewayId, apiKey.value.trim(), [...history, question], request.signal)
    if (!request.signal.aborted) {
      entries.value.push({ role: 'assistant', text: turn.reply, calls: turn.calls, error: turn.error })
      void scrollToLatest()
    }
  } catch (cause) {
    if (!request.signal.aborted) {
      entries.value.pop()
      prompt.value = text
      error.value = errorText(cause)
    }
  } finally {
    if (chatRequest === request) sending.value = false
  }
}

function handleEnter(event: Event) {
  if (event instanceof KeyboardEvent && !event.shiftKey && !event.isComposing) {
    event.preventDefault()
    void send()
  }
}

watch(() => props.gateway.gatewayId, () => {
  chatRequest?.abort()
  chatRequest = undefined
  apiKey.value = ''
  prompt.value = ''
  error.value = ''
  sending.value = false
  entries.value = []
  config.value = undefined
  void loadConfig()
}, { immediate: true })

onBeforeUnmount(() => {
  configRequest?.abort()
  chatRequest?.abort()
  apiKey.value = ''
})
</script>

<template>
  <ElDialog v-model="open" title="AI 工具调试" width="min(1040px, calc(100vw - 24px))" top="5vh">
    <div class="debug-config">
      <div class="debug-target">
        <strong>{{ gateway.gatewayName }}</strong>
        <p v-if="loadingConfig">正在读取模型配置…</p>
        <p v-else-if="config?.ready">模型 <code>{{ config.model }}</code></p>
        <p v-else>模型未就绪</p>
      </div>
      <div class="debug-key">
        <label for="ai-debug-mcp-key">MCP API Key</label>
        <ElInput id="ai-debug-mcp-key" v-model="apiKey" type="password" show-password
          autocomplete="off" :maxlength="256" :disabled="sending" placeholder="输入授权给当前网关的完整 Key" />
      </div>
    </div>
    <ElAlert v-if="configError || (!loadingConfig && !config?.ready)" type="warning" :closable="false"
      class="debug-alert" :title="configError || '请在后端配置模型和模型 API Key。'" />
    <ElButton v-if="configError || (!loadingConfig && !config?.ready)" class="config-refresh"
      text :icon="Refresh" :loading="loadingConfig" @click="loadConfig">重新读取模型配置</ElButton>

    <div class="debug-layout">
      <section class="debug-chat" aria-label="调试对话">
        <div ref="transcript" class="debug-messages" role="log" aria-live="polite">
          <div v-if="!entries.length" class="debug-empty">
            <strong>输入一个需要调用工具的问题</strong>
            <p>工具调用会使用当前 MCP API Key 实际执行。</p>
          </div>
          <article v-for="(entry, index) in entries" :key="index" class="debug-message" :class="entry.role">
            <small>{{ entry.role === 'user' ? '你' : '助手' }}</small>
            <p v-if="entry.text">{{ entry.text }}</p>
            <p v-if="entry.error" class="entry-error">{{ entry.error }}</p>
          </article>
          <p v-if="sending" class="debug-working" role="status">模型正在处理，可能会调用网关工具…</p>
        </div>
        <form class="debug-composer" aria-label="发送问题" @submit.prevent="send">
          <ElInput v-model="prompt" type="textarea" :rows="2" :maxlength="4000" resize="none"
            aria-label="问题" placeholder="输入问题，Shift + Enter 换行" :disabled="sending"
            @keydown.enter="handleEnter" />
          <ElButton type="primary" :icon="Promotion" native-type="submit" :loading="sending" :disabled="!canSend">
            发送
          </ElButton>
        </form>
        <ElAlert v-if="error" type="error" :closable="false" :title="error" />
      </section>

      <aside class="debug-traces" aria-label="工具调用明细">
        <h3>工具调用 <span v-if="calls.length">{{ calls.length }}</span></h3>
        <p v-if="!calls.length" class="debug-trace-empty">调用工具后，这里会显示参数、结果和耗时。</p>
        <details v-for="(call, index) in calls" :key="index" class="debug-call" :open="index === calls.length - 1">
          <summary>
            <code>{{ call.tool }}</code>
            <span :class="{ 'entry-error': call.isError }">{{ call.isError ? '失败' : '成功' }} · {{ call.elapsedMs }} ms</span>
          </summary>
          <dl class="debug-call-data">
            <dt>参数</dt><dd><pre>{{ call.arguments }}</pre></dd>
            <dt>结果</dt><dd><pre>{{ call.result }}</pre></dd>
            <template v-if="call.errorCode"><dt>错误码</dt><dd><code>{{ call.errorCode }}</code></dd></template>
          </dl>
        </details>
      </aside>
    </div>
  </ElDialog>
</template>

<style scoped>
.debug-config { display: grid; grid-template-columns: minmax(0, 1fr) minmax(235px, 42%); gap: 16px; align-items: center; }
.debug-target { min-width: 0; color: var(--ink); overflow-wrap: anywhere; }
.debug-target p { margin-top: 4px; color: var(--subtle); }
.debug-key { display: grid; gap: 5px; }
.debug-key label { color: var(--ink); font-weight: 650; }
.debug-alert { margin-top: 12px; }
.config-refresh { margin-top: 4px; padding-inline: 0; }
.debug-layout { display: grid; grid-template-columns: minmax(0, 1.3fr) minmax(0, 1fr); gap: 16px; margin-top: 16px; }
.debug-chat { min-width: 0; display: grid; gap: 10px; align-content: start; }
.debug-messages { height: min(42vh, 380px); min-height: 190px; overflow: auto; border: 1px solid var(--line); border-radius: 8px; padding: 14px; }
.debug-empty { display: grid; place-content: center; height: 100%; gap: 5px; color: var(--subtle); line-height: 1.55; }
.debug-empty strong, .debug-traces h3 { color: var(--ink); }
.debug-message { margin: 0 24px 14px 0; padding: 10px 12px; background: var(--canvas); border-left: 2px solid var(--line); line-height: 1.55; }
.debug-message.user { margin: 0 0 14px 24px; background: var(--accent-light); border-left-color: var(--accent); }
.debug-message small { font-weight: 650; color: var(--subtle); }
.debug-message p { white-space: pre-wrap; overflow-wrap: anywhere; }
.debug-composer { display: grid; grid-template-columns: minmax(0, 1fr) auto; align-items: end; gap: 8px; }
.debug-working, .debug-trace-empty { color: var(--subtle); line-height: 1.55; }
.debug-traces { min-width: 0; max-height: min(55vh, 465px); overflow: auto; border-left: 1px solid var(--line); padding-left: 14px; }
.debug-traces h3 { margin: 0 0 10px; font-size: .95rem; }
.debug-traces h3 span { color: var(--subtle); font-size: .8rem; margin-left: 4px; }
.debug-call { border-top: 1px solid var(--line); padding: 9px 0; }
.debug-call summary { cursor: pointer; overflow-wrap: anywhere; }
.debug-call summary code { color: var(--accent-ink); font-weight: 650; }
.debug-call summary span { color: var(--subtle); font-size: .78rem; margin-left: 6px; }
.entry-error, .debug-call summary .entry-error { color: #a52e3b; }
.debug-call-data { display: grid; gap: 5px; margin: 8px 0 0; }
.debug-call-data dt { color: var(--subtle); font-size: .78rem; }
.debug-call-data dd { min-width: 0; margin: 0 0 4px; overflow-wrap: anywhere; }
.debug-call-data pre { margin: 0; padding: 8px; max-height: 165px; overflow: auto; white-space: pre-wrap; font-family: var(--mono); font-size: .77rem; background: var(--canvas); }
@media (max-width: 720px) {
  .debug-config, .debug-layout { grid-template-columns: minmax(0, 1fr); gap: 10px; }
  .debug-traces { border-left: 0; border-top: 1px solid var(--line); padding: 12px 0 0; }
}
</style>
