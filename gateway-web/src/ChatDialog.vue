<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { ElAlert, ElButton, ElDialog, ElIcon, ElInput } from 'element-plus'
import { ArrowRight, ChatDotRound, Connection, Delete, Hide, Key, Monitor, Promotion, Refresh, View } from '@element-plus/icons-vue'
import { api, errorText } from './api'
import type { ChatCall, ChatConfig, ChatMessage, Gateway } from './api'
import DebugToolCall from './DebugToolCall.vue'
import { useCompactLayout } from './useCompactLayout'

type Entry = ChatMessage & { calls?: ChatCall[]; error?: string | null }

const props = defineProps<{ gateway: Gateway }>()
const open = defineModel<boolean>({ required: true })
const config = ref<ChatConfig>()
const configError = ref('')
const loadingConfig = ref(false)
const apiKey = ref('')
const prompt = ref('')
const error = ref('')
const sending = ref(false)
const entries = ref<Entry[]>([])
const compact = useCompactLayout('(max-width: 760px)')
const panel = ref<'chat' | 'traces'>('chat')
const showKey = ref(false)
const confirmingClear = ref(false)
const clearButton = ref<HTMLButtonElement>()
const cancelButton = ref<HTMLButtonElement>()
const selectedReply = ref(-1)
const traceHeading = ref<HTMLElement>()
const traceViewButton = ref<HTMLButtonElement>()
const composer = ref<InstanceType<typeof ElInput>>()
const transcript = ref<HTMLElement>()
let configRequest: AbortController | undefined
let chatRequest: AbortController | undefined

const calls = computed(() => entries.value[selectedReply.value]?.calls ?? [])
const canClear = computed(() => !sending.value && Boolean(entries.value.length || prompt.value))
const selectedRound = computed(() => (selectedReply.value + 1) / 2)
const canSend = computed(() => config.value?.ready && !loadingConfig.value && !sending.value
  && Boolean(apiKey.value.trim() && prompt.value.trim()))

async function loadConfig() {
  configRequest?.abort()
  const request = new AbortController()
  configRequest = request
  configError.value = ''
  loadingConfig.value = true
  try {
    const nextConfig = await api.chatConfig(props.gateway.gatewayId, request.signal)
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
  const question: ChatMessage = { role: 'user', text }
  const history = entries.value.filter((entry) => entry.text.trim()).slice(-19)
    .map(({ role, text }) => ({ role, text: text.slice(0, 4000) }))
  const request = new AbortController()
  chatRequest = request
  const previousReply = selectedReply.value
  confirmingClear.value = false
  entries.value.push(question)
  const pendingReply = entries.value.length
  selectedReply.value = pendingReply
  prompt.value = ''
  error.value = ''
  sending.value = true
  void scrollToLatest()
  try {
    const turn = await api.chat(props.gateway.gatewayId, apiKey.value.trim(), [...history, question], request.signal)
    if (!request.signal.aborted) {
      entries.value.push({ role: 'assistant', text: turn.reply, calls: turn.calls, error: turn.error })
      void scrollToLatest()
    }
  } catch (cause) {
    if (!request.signal.aborted) {
      entries.value.pop()
      if (selectedReply.value === pendingReply) selectedReply.value = previousReply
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

async function inspectReply(index: number) {
  selectedReply.value = index
  panel.value = 'traces'
  await nextTick()
  const target = compact.value ? traceViewButton.value : traceHeading.value
  target?.focus()
}

function useExample() {
  prompt.value = '列出当前网关有哪些 API 来源。'
  composer.value?.focus()
}

async function toggleClearConfirmation(show: boolean) {
  confirmingClear.value = show
  await nextTick()
  const target = show ? cancelButton : clearButton
  target.value?.focus()
}

function clearConversation() {
  confirmingClear.value = false
  entries.value = []
  prompt.value = ''
  error.value = ''
  selectedReply.value = -1
  panel.value = 'chat'
}

function confirmClear() {
  clearConversation()
  composer.value?.focus()
}

watch(() => props.gateway.gatewayId, () => {
  chatRequest?.abort()
  chatRequest = undefined
  apiKey.value = ''
  showKey.value = false
  sending.value = false
  clearConversation()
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
  <ElDialog v-model="open" title="AI 工具调试" class="ai-debug-dialog" width="min(1080px, calc(100vw - 24px))" align-center
    :close-on-click-modal="false">
    <template #header="{ titleId }">
      <div class="debug-heading">
        <span class="debug-brand"><ElIcon aria-hidden="true"><Monitor /></ElIcon></span>
        <h2 :id="titleId">AI 工具调试</h2>
        <span class="debug-gateway"><ElIcon aria-hidden="true"><Connection /></ElIcon>{{ gateway.gatewayName }}</span>
      </div>
    </template>

    <div class="debug-layout">
      <section class="debug-config" aria-labelledby="debug-config-title">
        <header class="debug-section-heading">
          <h3 id="debug-config-title">连接配置</h3>
          <span class="debug-model" role="status">
            <i aria-hidden="true" :class="{ ready: config?.ready && !loadingConfig && !configError }"></i>
            <template v-if="config?.ready && !loadingConfig && !configError">模型 <code>{{ config.model }}</code></template>
            <template v-else>{{ loadingConfig ? '正在读取模型…' : '模型未就绪' }}</template>
          </span>
        </header>
        <div v-if="configError || (!loadingConfig && !config?.ready)" class="debug-config-error">
          <p role="alert">{{ configError || '请在后端配置模型和模型 API Key。' }}</p>
          <ElButton link type="primary" :icon="Refresh" @click="loadConfig">重新读取模型配置</ElButton>
        </div>
        <label class="debug-key-label" for="ai-debug-mcp-key">MCP API Key</label>
        <ElInput id="ai-debug-mcp-key" v-model="apiKey" :type="showKey ? 'text' : 'password'" :prefix-icon="Key"
          autocomplete="off" :maxlength="256" :disabled="sending" placeholder="输入已获当前网关授权的 Key">
          <template #suffix>
            <button v-if="apiKey" type="button" class="debug-key-toggle" :aria-label="showKey ? '隐藏 API Key' : '显示 API Key'"
              @click="showKey = !showKey"><ElIcon aria-hidden="true"><Hide v-if="showKey" /><View v-else /></ElIcon></button>
          </template>
        </ElInput>
      </section>

      <div v-if="compact" class="debug-switch" role="group" aria-label="调试视图">
        <button type="button" aria-controls="debug-chat" :aria-pressed="panel === 'chat'" @click="panel = 'chat'">调试对话</button>
        <button ref="traceViewButton" type="button" aria-controls="debug-traces" :aria-pressed="panel === 'traces'" @click="panel = 'traces'">工具调用</button>
      </div>
      <section v-show="!compact || panel === 'chat'" id="debug-chat" class="debug-chat" aria-label="调试对话">
        <header v-if="!compact || canClear || entries.length" class="debug-section-heading">
          <h3 v-if="!compact">调试对话</h3>
          <div v-if="confirmingClear" class="debug-clear-confirm" role="group" aria-label="确认清空会话"
            @keydown.esc.stop.prevent="toggleClearConfirmation(false)">
            <span>清空对话、草稿和调用明细？</span>
            <button ref="cancelButton" type="button" @click="toggleClearConfirmation(false)">取消</button>
            <button type="button" class="confirm" @click="confirmClear">清空</button>
          </div>
          <button v-else ref="clearButton" type="button" class="debug-clear" :disabled="!canClear" @click="toggleClearConfirmation(true)">
            <ElIcon aria-hidden="true"><Delete /></ElIcon>清空会话
          </button>
        </header>
        <div ref="transcript" class="debug-messages" role="log" aria-label="对话内容">
          <div v-if="!entries.length" class="debug-empty">
            <span class="debug-chat-icon"><ElIcon aria-hidden="true"><ChatDotRound /></ElIcon></span>
            <h4>想测试哪个工具？</h4>
            <p>发送问题后，模型可使用当前 Key 实际调用网关工具。</p>
            <button v-if="!prompt" type="button" class="debug-example" @click="useExample">
              列出当前网关的 API 来源 <ElIcon aria-hidden="true"><ArrowRight /></ElIcon>
            </button>
          </div>
          <article v-for="(entry, index) in entries" :key="index" class="debug-message" :class="entry.role">
            <span class="debug-author">{{ entry.role === 'user' ? '你' : '助手' }}</span>
            <p v-if="entry.text">{{ entry.text }}</p>
            <p v-if="entry.error" class="debug-error-text">{{ entry.error }}</p>
            <button v-if="entry.calls?.length" type="button" class="debug-inspect" aria-controls="debug-traces"
              :aria-label="`查看第 ${(index + 1) / 2} 轮的 ${entry.calls.length} 次工具调用`" @click="inspectReply(index)">
              查看 {{ entry.calls.length }} 次工具调用 <ElIcon aria-hidden="true"><ArrowRight /></ElIcon>
            </button>
          </article>
          <p v-if="sending" class="debug-working">正在等待模型回复…</p>
        </div>
        <div class="debug-compose-area">
          <ElAlert v-if="error" type="error" :closable="false" :title="error" />
          <form class="debug-composer" aria-label="发送问题" @submit.prevent="send">
            <ElInput ref="composer" v-model="prompt" type="textarea" :rows="2" :maxlength="4000" resize="none"
              aria-label="问题" placeholder="输入要调试的问题…" :readonly="sending" @keydown.enter="handleEnter" />
            <div class="debug-compose-actions">
              <span v-if="!apiKey.trim()">填写 MCP API Key 后可发送</span>
              <span v-else-if="!compact"><kbd>Enter</kbd> 发送 · <kbd>Shift + Enter</kbd> 换行</span>
              <ElButton type="primary" :icon="Promotion" native-type="submit" :loading="sending" :disabled="!canSend">发送</ElButton>
            </div>
          </form>
        </div>
      </section>

      <section v-show="!compact || panel === 'traces'" id="debug-traces" class="debug-traces" aria-label="工具调用">
        <header v-if="!compact || selectedRound" class="debug-section-heading">
          <h3 v-if="!compact" id="debug-trace-title" ref="traceHeading" tabindex="-1">工具调用</h3>
          <span v-if="selectedRound" class="debug-turn">第 {{ selectedRound }} 轮<template v-if="entries[selectedReply]"> · {{ calls.length }} 次调用</template></span>
        </header>
        <div :key="selectedReply" class="debug-trace-body">
          <p v-if="!calls.length" class="debug-trace-empty">
            {{ !selectedRound ? '工具执行后，可在这里查看参数、结果和耗时。' : !entries[selectedReply] ? '等待本轮调用结果…' : '本轮没有调用工具。' }}
          </p>
          <DebugToolCall v-for="(call, index) in calls" :key="index" :call="call" :expanded="index === calls.length - 1" />
        </div>
      </section>
    </div>
  </ElDialog>
</template>

<style>
.ai-debug-dialog.el-dialog { padding: 0; border: 1px solid var(--line); border-radius: 16px; }
.ai-debug-dialog > .el-dialog__header { padding: 16px 60px 16px 24px; border-bottom: 1px solid var(--line); }
.ai-debug-dialog .el-dialog__headerbtn { inset: 12px 12px auto auto; width: 44px; height: 44px; border-radius: 7px; }
.ai-debug-dialog .el-dialog__headerbtn:focus-visible { outline: 2px solid var(--accent); }
</style>

<style scoped>
.debug-heading, .debug-section-heading, .debug-compose-actions { display: flex; align-items: center; gap: 12px; }
.debug-heading { flex-wrap: wrap; gap: 6px 12px; }
.debug-brand, .debug-chat-icon { display: grid; flex: none; place-items: center; }
.debug-brand { width: 36px; height: 36px; border-radius: 9px; background: var(--accent); color: white; font-size: 20px; }
.debug-heading h2 { color: var(--ink); font-size: 1.2rem; line-height: 1.35; }
.debug-gateway { display: inline-flex; align-items: center; gap: 6px; padding-inline-start: 12px; border-inline-start: 1px solid var(--line); color: var(--subtle); overflow-wrap: anywhere; }
.debug-layout { display: grid; grid-template-columns: minmax(0, 1.65fr) minmax(0, 1fr); grid-template-rows: auto minmax(0, 1fr); grid-template-areas: "chat config" "chat traces"; height: clamp(400px, 68dvh, 620px); }
.debug-layout h3 { margin: 0; color: var(--ink); font-size: .9375rem; font-weight: 650; line-height: 1.5; }
.debug-section-heading { justify-content: space-between; flex-wrap: wrap; gap: 4px 12px; }
.debug-chat, .debug-config, .debug-traces { min-width: 0; min-height: 0; }
.debug-config, .debug-traces { padding: 20px; background: var(--canvas); border-inline-start: 1px solid var(--line); }
.debug-config { grid-area: config; border-bottom: 1px solid var(--line); }
.debug-model { display: inline-flex; align-items: center; flex-wrap: wrap; gap: 5px; font-size: .8125rem; color: var(--subtle); overflow-wrap: anywhere; }
.debug-model i { width: 7px; height: 7px; border-radius: 50%; background: var(--subtle); }
.debug-model i.ready { background: #247651; }
.debug-key-label { display: block; margin: 16px 0 6px; color: var(--ink); font-size: .8125rem; font-weight: 650; }
.debug-config :deep(.el-input__wrapper) { min-height: 38px; }
.debug-key-toggle { display: grid; place-items: center; width: 32px; align-self: stretch; border: 0; border-radius: 4px; background: transparent; color: var(--subtle); }
.debug-config-error { display: grid; justify-items: start; gap: 6px; margin-top: 10px; color: var(--subtle); overflow-wrap: anywhere; }
.debug-chat { grid-area: chat; display: flex; flex-direction: column; }
.debug-chat > header { padding: 14px 20px 6px 24px; }
.debug-clear, .debug-clear-confirm, .debug-clear-confirm button { display: inline-flex; align-items: center; gap: 6px; }
.debug-clear, .debug-clear-confirm button { min-height: 32px; border: 0; padding: 4px 8px; border-radius: 6px; background: transparent; font-size: .8125rem; color: var(--subtle); }
.debug-clear:disabled { color: #9198a9; cursor: default; }
.debug-clear-confirm { flex-wrap: wrap; gap: 4px; color: var(--subtle); font-size: .8125rem; }
.debug-clear-confirm .confirm { background: #fce8ea; color: #96333d; }
.debug-messages, .debug-trace-body { min-height: 0; overflow: auto; overscroll-behavior: contain; }
.debug-messages { flex: 1; padding: 6px 24px; }
.debug-empty { display: grid; align-content: center; justify-items: center; min-height: 100%; padding: 8px 0; text-align: center; }
.debug-chat-icon { width: 48px; height: 48px; margin-bottom: 12px; border-radius: 14px; color: var(--accent); background: var(--accent-light); font-size: 26px; }
.debug-empty h4 { margin: 0; color: var(--ink); font-size: 1.15rem; }
.debug-empty p, .debug-trace-empty, .debug-working { color: var(--subtle); font-size: .875rem; line-height: 1.65; }
.debug-empty p { margin-block: 6px 10px; }
.debug-example, .debug-inspect { display: inline-flex; align-items: center; justify-content: center; gap: 6px; border-radius: 6px; color: var(--accent-ink); font-size: .8125rem; }
.debug-example { min-height: 34px; padding: 4px 10px; background: white; border: 1px solid var(--el-border-color); }
.debug-inspect { padding: 4px 6px; margin-top: 3px; margin-inline-start: -6px; min-height: 28px; border: 0; background: transparent; }
.debug-message { width: fit-content; max-width: 94%; margin: 10px 0 18px; }
.debug-message.user { margin-inline-start: auto; }
.debug-author { display: block; margin-bottom: 3px; color: var(--subtle); font-size: .8125rem; font-weight: 650; }
.user .debug-author { text-align: end; }
.debug-message p { color: var(--ink); font-size: .9375rem; white-space: pre-wrap; overflow-wrap: anywhere; line-height: 1.65; }
.user p { padding: 8px 13px; border-radius: 12px 4px 12px 12px; background: var(--accent-light); }
.debug-message .debug-error-text { color: #96333d; }
.debug-compose-area { display: grid; gap: 8px; padding: 10px 22px 20px; }
.debug-composer { border: 1px solid #8993a8; border-radius: 10px; padding: 8px 10px; }
.debug-composer:focus-within { border-color: var(--accent); outline: 2px solid var(--accent-light); }
.debug-composer :deep(.el-textarea__inner) { padding: 3px; background: transparent; box-shadow: none; line-height: 1.5; }
.debug-compose-actions { justify-content: space-between; margin-top: 4px; color: var(--subtle); font-size: .75rem; }
.debug-compose-actions kbd { font: inherit; }
.debug-compose-actions .el-button { margin-inline-start: auto; }
.debug-traces { grid-area: traces; display: flex; flex-direction: column; gap: 12px; padding-inline: 0; border-end-end-radius: 16px; }
.debug-traces > header { padding-inline: 20px; }
.debug-trace-body { display: grid; align-content: start; gap: 8px; padding: 2px 20px; }
.debug-turn { font-size: .8125rem; color: var(--subtle); font-variant-numeric: tabular-nums; }
@media (hover: hover) {
  .debug-clear:enabled:hover, .debug-example:hover, .debug-inspect:hover, .debug-key-toggle:hover { background: var(--accent-light); color: var(--accent-ink); }
}
@media (max-width: 760px) {
  .debug-layout { grid-template-columns: minmax(0, 1fr); grid-template-rows: auto auto minmax(0, 1fr); grid-template-areas: "config" "switch" "content"; height: clamp(455px, calc(100dvh - 140px), 660px); }
  .debug-config, .debug-traces { border-inline-start: 0; }
  .debug-config { padding: 12px 16px; }
  .debug-key-label { margin-top: 8px; }
  .debug-switch { grid-area: switch; display: flex; gap: 8px; padding: 6px 16px 0; border-bottom: 1px solid var(--line); }
  .debug-switch button { flex: 1; padding: 0 8px; min-height: 44px; color: var(--subtle); border: 0; border-bottom: 2px solid transparent; background: transparent; }
  .debug-switch button[aria-pressed="true"] { color: var(--accent-ink); border-bottom-color: var(--accent); font-weight: 650; }
  .debug-chat, .debug-traces { grid-area: content; }
  .debug-chat > header { justify-content: flex-end; padding: 4px 12px 0 16px; }
  .debug-clear, .debug-clear-confirm button, .debug-compose-actions .el-button, .debug-key-toggle, .debug-example, .debug-inspect { min-height: 44px; }
  .debug-messages { padding: 4px 16px; }
  .debug-compose-area { padding: 8px 12px 12px; }
  .debug-compose-area :deep(textarea), .debug-config :deep(input) { font-size: 1rem; }
  .debug-traces { border-end-start-radius: 16px; }
  .debug-traces > header, .debug-trace-body { padding-inline: 16px; }
}
@media (max-width: 520px) {
  .debug-heading { display: grid; grid-template-columns: auto minmax(0, 1fr); gap: 2px 10px; }
  .debug-brand { grid-row: span 2; }
  .debug-gateway { border: 0; padding: 0; font-size: .8125rem; }
}
</style>
