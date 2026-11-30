<script setup lang="ts">
import { ElCheckbox, ElInput } from 'element-plus'

defineProps<{ id: string; defaultLimit: number; disabled?: boolean }>()
const value = defineModel<string | null>({ required: true })
</script>

<template>
  <div class="form-field">
    <label :for="id">每小时调用上限</label>
    <ElCheckbox :model-value="value === null" :disabled="disabled" @change="value = $event ? null : String(defaultLimit)">
      使用默认值
    </ElCheckbox>
    <ElInput :id="id" :model-value="value ?? String(defaultLimit)" inputmode="numeric"
      :disabled="disabled || value === null" :aria-describedby="`${id}-help`" @update:model-value="value = String($event)">
      <template #append>次/小时</template>
    </ElInput>
    <small :id="`${id}-help`">默认 {{ defaultLimit.toLocaleString('zh-CN') }} 次/小时。同一 Key 的工具调用共享额度，设为 0 时禁止调用。</small>
  </div>
</template>
