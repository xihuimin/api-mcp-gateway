<script setup lang="ts">
import { computed, ref } from 'vue'
import { ElButton, ElDialog, ElMessage } from 'element-plus'
import { CopyDocument } from '@element-plus/icons-vue'

const open = defineModel<boolean>({ required: true })
const props = defineProps<{ gatewayId: string; url: string }>()
const preview = ref<HTMLTextAreaElement>()
const template = computed(() => JSON.stringify({
  mcpServers: {
    [props.gatewayId]: {
      type: 'http',
      url: props.url,
      headers: { Authorization: 'Bearer YOUR_API_KEY' },
    },
  },
}, null, 2))

async function copyTemplate() {
  try {
    await navigator.clipboard.writeText(template.value)
    ElMessage.success('模板已复制')
  } catch {
    preview.value?.focus()
    preview.value?.select()
    ElMessage.info('模板已选中，请手动复制。')
  }
}
</script>

<template>
  <ElDialog v-model="open" title="MCP 配置" width="min(580px, calc(100vw - 28px))">
    <div class="form-stack">
      <p>将 YOUR_API_KEY 替换为已获当前网关授权的 API Key。</p>
      <textarea ref="preview" class="config-preview" :value="template" rows="11"
        aria-label="MCP 配置 JSON 模板" readonly spellcheck="false" />
    </div>
    <template #footer>
      <ElButton type="primary" :icon="CopyDocument" @click="copyTemplate">复制模板</ElButton>
    </template>
  </ElDialog>
</template>

<style scoped>
.config-preview {
  box-sizing: border-box;
  width: 100%;
  padding: 12px 16px;
  border: 1px solid var(--line);
  border-radius: 6px;
  background: var(--canvas);
  color: var(--el-text-color-primary);
  font: .875rem/1.55 var(--mono);
  resize: vertical;
}
</style>
