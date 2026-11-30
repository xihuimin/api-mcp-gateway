<script setup lang="ts">
import { ref, watch } from 'vue'
import { ElAlert, ElButton, ElDialog, ElIcon, ElInput, ElRadioButton, ElRadioGroup } from 'element-plus'
import { Upload } from '@element-plus/icons-vue'
import { api, errorText } from './api'
import type { Gateway, Source } from './api'

const open = defineModel<boolean>({ required: true })
const props = defineProps<{ gateway: Gateway; source: Source | null }>()
const emit = defineEmits<{ published: [gatewayId: string, count: number] }>()
const code = ref('')
const name = ref('')
const baseUrl = ref('')
const importMode = ref<'file' | 'url'>('file')
const documentUrl = ref('')
const file = ref<File | null>(null)
const fileInput = ref<HTMLInputElement>()
const pending = ref(false)
const error = ref('')

watch(open, (visible) => {
  if (!visible) return
  code.value = props.source?.code ?? ''
  name.value = props.source?.name ?? ''
  baseUrl.value = ''
  importMode.value = 'file'
  documentUrl.value = ''
  file.value = null
  if (fileInput.value) fileInput.value.value = ''
  error.value = ''
}, { immediate: true })

watch(importMode, () => { error.value = '' })

function chooseFile(event: Event) {
  const input = event.target as HTMLInputElement
  const selected = input.files?.[0]
  file.value = null
  error.value = ''
  if (!selected) return
  if (!/\.(json|yaml|yml)$/i.test(selected.name) || !selected.size) {
    input.value = ''
    error.value = '请选择一个非空的 JSON 或 YAML 文件。'
    return
  }
  file.value = selected
}

async function publish() {
  if (pending.value) return
  const sourceCode = code.value.trim()
  if (!/^[A-Za-z0-9_-]{1,64}$/.test(sourceCode)) {
    error.value = '请填写有效的来源标识。'
    return
  }
  const document = importMode.value === 'url' ? documentUrl.value.trim() : file.value
  if (!document) {
    error.value = importMode.value === 'url' ? '请输入 OpenAPI 文档地址。' : '请选择 OpenAPI 规范文件。'
    return
  }
  const gatewayId = props.gateway.gatewayId
  pending.value = true
  error.value = ''
  try {
    const result = await api.importSource(gatewayId, sourceCode, name.value.trim(), baseUrl.value.trim(), document)
    open.value = false
    emit('published', gatewayId, result.toolCount)
  } catch (cause) {
    error.value = errorText(cause)
  } finally {
    pending.value = false
  }
}
</script>

<template>
  <ElDialog
    v-model="open"
    :title="source ? '重新导入 OpenAPI' : '导入 OpenAPI'"
    width="min(560px, calc(100vw - 28px))"
    :show-close="!pending"
    :close-on-click-modal="false"
    :close-on-press-escape="!pending"
  >
    <form id="import-form" class="form-stack" @submit.prevent="publish">
      <p class="form-context">目标网关 <strong>{{ gateway.gatewayName }}</strong></p>
      <ElAlert v-if="error" type="error" :title="error" :closable="false" show-icon />
      <div class="form-field">
        <label for="source-code">来源标识</label>
        <ElInput id="source-code" v-model="code" :disabled="!!source || pending" :maxlength="64" placeholder="例如 inventory-api" required />
        <small>可使用字母、数字、下划线和连字符。同一标识会更新已有来源。</small>
      </div>
      <div class="form-field">
        <label for="source-name">来源名称 <small>选填</small></label>
        <ElInput id="source-name" v-model="name" :disabled="pending" :maxlength="128" placeholder="例如 库存服务" />
      </div>
      <ElRadioGroup v-model="importMode" :disabled="pending" aria-label="导入方式">
        <ElRadioButton value="file">上传文件</ElRadioButton>
        <ElRadioButton value="url">通过 URL 导入</ElRadioButton>
      </ElRadioGroup>
      <div v-show="importMode === 'file'" class="form-field">
        <label for="source-file" class="file-control">
          <ElIcon><Upload /></ElIcon>
          <span><strong>{{ file?.name || '选择 OpenAPI 规范文件' }}</strong><small>OpenAPI 3.x · JSON 或 YAML</small></span>
          <input id="source-file" ref="fileInput" type="file" accept=".json,.yaml,.yml,application/json,application/yaml" :disabled="pending" @change="chooseFile" />
        </label>
      </div>
      <div v-if="importMode === 'url'" class="form-field">
        <label for="document-url">OpenAPI 文档地址</label>
        <ElInput id="document-url" v-model="documentUrl" :disabled="pending" type="url" maxlength="4096" placeholder="https://api.example.com/openapi.json" required />
        <small>请输入可直接访问的公网 HTTP 或 HTTPS 文档地址。</small>
      </div>
      <div class="form-field">
        <label for="source-url">覆盖服务地址 <small>选填</small></label>
        <ElInput id="source-url" v-model="baseUrl" :disabled="pending" type="url" placeholder="https://api.example.com" />
        <small>留空时使用规范中声明的地址或网关的默认地址。</small>
      </div>
    </form>
    <template #footer>
      <ElButton :disabled="pending" @click="open = false">取消</ElButton>
      <ElButton type="primary" native-type="submit" form="import-form" :loading="pending">导入规范</ElButton>
    </template>
  </ElDialog>
</template>
