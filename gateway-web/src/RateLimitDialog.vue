<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { ElAlert, ElButton, ElDialog, ElMessage } from 'element-plus'
import { api, errorText } from './api'
import RateLimitField from './RateLimitField.vue'
import { invalidRateLimit, parseRateLimit } from './rateLimits'

const props = defineProps<{
  name: string
  rateLimitPerHour: number | null
  save: (rateLimitPerHour: number | null) => Promise<void>
}>()
const open = defineModel<boolean>({ required: true })
const emit = defineEmits<{ closed: [] }>()
const draft = ref(props.rateLimitPerHour === null ? null : String(props.rateLimitPerHour))
const defaultLimit = ref<number>()
const loading = ref(false)
const saving = ref(false)
const error = ref('')
let defaultsRequest: AbortController | undefined

async function loadDefaults() {
  defaultsRequest?.abort()
  const controller = new AbortController()
  defaultsRequest = controller
  loading.value = true
  error.value = ''
  try {
    const defaults = await api.rateLimitDefaults(controller.signal)
    if (!controller.signal.aborted) defaultLimit.value = defaults.keyPerHour
  } catch (cause) {
    if (!controller.signal.aborted) error.value = errorText(cause)
  } finally {
    if (!controller.signal.aborted) loading.value = false
  }
}

onMounted(loadDefaults)
onBeforeUnmount(() => defaultsRequest?.abort())

async function saveQuota() {
  if (saving.value || defaultLimit.value === undefined) return
  const value = parseRateLimit(draft.value)
  if (value === undefined) {
    error.value = invalidRateLimit
    return
  }
  saving.value = true
  error.value = ''
  try {
    await props.save(value)
    ElMessage.success('限流配额已保存')
    open.value = false
  } catch (cause) {
    error.value = errorText(cause)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <ElDialog v-model="open" title="限流配额" width="min(460px, calc(100vw - 28px))"
    :show-close="!saving" :close-on-click-modal="false" :close-on-press-escape="!saving" @closed="emit('closed')">
    <form id="rate-limit-form" class="form-stack" @submit.prevent="saveQuota">
      <p class="form-context">API Key <strong>{{ name }}</strong></p>
      <ElAlert v-if="error" type="error" :title="error" :closable="false" show-icon />
      <p v-if="loading" class="cell-meta" role="status">正在读取默认配额…</p>
      <RateLimitField v-if="defaultLimit !== undefined" id="rate-limit-hourly" v-model="draft"
        :default-limit="defaultLimit" :disabled="saving" @update:model-value="error = ''" />
    </form>
    <template #footer>
      <ElButton :disabled="saving" @click="open = false">取消</ElButton>
      <ElButton v-if="!loading && defaultLimit === undefined" @click="loadDefaults">重新读取</ElButton>
      <ElButton v-else type="primary" native-type="submit" form="rate-limit-form" :disabled="loading" :loading="saving">保存配额</ElButton>
    </template>
  </ElDialog>
</template>
