import { createApp, h } from 'vue'
import { createRouter, createWebHashHistory } from 'vue-router'
import { ElConfigProvider } from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'
import './style.css'
import App from './App.vue'
import GatewayView from './GatewayView.vue'
import KeysView from './KeysView.vue'

const router = createRouter({
  history: createWebHashHistory(),
  scrollBehavior(to, from) {
    if (to.name === 'tool-detail' || from.name === 'tool-detail') return { top: 0 }
  },
  routes: [
    { path: '/', redirect: '/gateways' },
    { path: '/gateways/:gatewayId?', name: 'gateways', component: GatewayView },
    {
      path: '/gateways/:gatewayId/tools/:toolId',
      name: 'tool-detail',
      component: () => import('./ToolDetailView.vue'),
      props: true,
    },
    { path: '/keys', name: 'keys', component: KeysView },
    { path: '/:pathMatch(.*)*', redirect: '/gateways' },
  ],
})

createApp({
  render: () => h(ElConfigProvider, { locale: zhCn }, { default: () => h(App) }),
})
  .use(router)
  .mount('#app')
