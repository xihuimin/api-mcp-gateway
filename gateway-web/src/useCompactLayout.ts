import { onBeforeUnmount, onMounted, ref } from 'vue'

export function useCompactLayout(query = '(max-width: 540px)') {
  const media = window.matchMedia(query)
  const compact = ref(media.matches)
  const update = (event: MediaQueryListEvent) => { compact.value = event.matches }
  onMounted(() => media.addEventListener('change', update))
  onBeforeUnmount(() => media.removeEventListener('change', update))
  return compact
}
