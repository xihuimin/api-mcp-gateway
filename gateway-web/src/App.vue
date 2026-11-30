<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { RouterLink, RouterView, useRoute } from 'vue-router'
import { ElAlert, ElButton, ElIcon, ElInput, ElMessage } from 'element-plus'
import { Connection, Document, Grid, Key, Loading, Lock, SwitchButton, User } from '@element-plus/icons-vue'
import { advanceSession, api, ApiError, errorText } from './api'
import type { Gateway } from './api'

const route = useRoute()
const gatewayNavState = computed(() => route.name === 'tool-detail' ? 'location' : route.name === 'gateways' ? 'page' : undefined)
const phase = ref<'checking' | 'login' | 'ready'>('checking')
const gateways = ref<Gateway[]>([])
const username = ref('')
const password = ref('')
const loginError = ref('')
const signingIn = ref(false)
const signingOut = ref(false)
let gatewayLoad = 0

function endSession(message = '') {
  advanceSession()
  gatewayLoad++
  gateways.value = []
  password.value = ''
  loginError.value = message
  phase.value = 'login'
}

function expired() {
  if (phase.value !== 'login') {
    endSession(phase.value === 'ready' && !signingOut.value ? '会话已过期，请重新登录。' : '')
  }
}

async function refreshGateways() {
  const load = ++gatewayLoad
  const list = await api.gateways()
  if (load === gatewayLoad) gateways.value = list
}

async function checkSession() {
  try {
    await refreshGateways()
    if (phase.value === 'checking') phase.value = 'ready'
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      expired()
    } else {
      endSession(errorText(error))
    }
  }
}

async function login() {
  if (signingIn.value || !username.value.trim() || !password.value) return
  signingIn.value = true
  loginError.value = ''
  try {
    await api.login(username.value.trim(), password.value)
    advanceSession()
    password.value = ''
    phase.value = 'checking'
    await checkSession()
  } catch (error) {
    loginError.value = errorText(error)
  } finally {
    signingIn.value = false
  }
}

async function logout() {
  if (signingOut.value) return
  signingOut.value = true
  try {
    await api.logout()
    endSession()
  } catch (error) {
    if (phase.value === 'ready') ElMessage.error(errorText(error))
  } finally {
    signingOut.value = false
  }
}

onMounted(() => {
  window.addEventListener('gateway:unauthenticated', expired)
  void checkSession()
})
onBeforeUnmount(() => window.removeEventListener('gateway:unauthenticated', expired))
</script>

<template>
  <main v-if="phase !== 'ready'" class="entry">
    <section class="entry-access" aria-labelledby="signin-title">
      <div class="wordmark entry-brand">
        <span class="brand-mark"><ElIcon><Connection /></ElIcon></span>
        <span>MCP Gateway</span>
      </div>
      <div class="entry-form">
        <div class="signin">
          <div class="signin-heading">
            <h1 id="signin-title">登录控制台</h1>
            <p>使用网关的管理员账号登录。</p>
          </div>
          <div v-if="phase === 'checking'" class="signin-progress" role="status">
            <ElIcon class="is-loading"><Loading /></ElIcon>正在检查登录会话…
          </div>
          <form v-else class="signin-fields" aria-labelledby="signin-title" @submit.prevent="login">
            <ElAlert v-if="loginError" type="error" :title="loginError" :closable="false" show-icon />
            <div class="form-field">
              <label for="admin-username">用户名</label>
              <ElInput
                id="admin-username"
                v-model="username"
                :prefix-icon="User"
                autocomplete="username"
                :maxlength="64"
                required
                size="large"
              />
            </div>
            <div class="form-field">
              <label for="admin-password">密码</label>
              <ElInput
                id="admin-password"
                v-model="password"
                :prefix-icon="Lock"
                type="password"
                autocomplete="current-password"
                :maxlength="1024"
                required
                show-password
                size="large"
              />
            </div>
            <ElButton type="primary" native-type="submit" size="large" :loading="signingIn">
              登录
            </ElButton>
          </form>
        </div>
      </div>
    </section>
    <section class="entry-story" aria-labelledby="entry-story-title">
      <div class="entry-intro">
        <h2 id="entry-story-title">从 OpenAPI 规范<br />到 MCP 工具</h2>
        <p>导入 API 规范，发布 AI 客户端可调用的工具。按网关管理工具启停，并通过 API Key 授权访问。</p>
        <figure class="entry-diagram" aria-label="订单 API 规范经网关发布为查询、查看和创建订单的 MCP 工具">
          <div class="diagram-flow" aria-hidden="true">
            <div class="diagram-source">
              <span class="diagram-source-icon"><ElIcon><Document /></ElIcon></span>
              <strong>订单 API</strong>
              <code>orders.yaml</code>
            </div>
            <span class="diagram-line"></span>
            <div class="diagram-hub"><ElIcon><Connection /></ElIcon></div>
            <span class="diagram-branches"></span>
            <div class="diagram-tools">
              <span><ElIcon><Grid /></ElIcon><code>list_orders</code></span>
              <span><ElIcon><Grid /></ElIcon><code>get_order</code></span>
              <span><ElIcon><Grid /></ElIcon><code>create_order</code></span>
            </div>
          </div>
          <figcaption>发布示例</figcaption>
        </figure>
      </div>
    </section>
  </main>

  <div v-else class="console">
    <aside class="sidebar">
      <div class="sidebar-inner">
        <RouterLink class="wordmark" to="/gateways" aria-label="MCP Gateway 首页">
          <span class="brand-mark"><ElIcon><Connection /></ElIcon></span>
          <span>MCP Gateway</span>
        </RouterLink>
        <nav aria-label="管理台导航">
          <RouterLink class="nav-link" :class="{ current: gatewayNavState }" to="/gateways" :aria-current="gatewayNavState">
            <ElIcon><Grid /></ElIcon>网关工作区
          </RouterLink>
          <RouterLink class="nav-link" to="/keys">
            <ElIcon><Key /></ElIcon>API Key
          </RouterLink>
        </nav>
        <ElButton class="signout" text :icon="SwitchButton" :loading="signingOut" @click="logout">退出登录</ElButton>
      </div>
    </aside>
    <main id="content" class="workspace">
      <RouterView :gateways="gateways" :refresh-gateways="refreshGateways" />
    </main>
  </div>
</template>

<style src="./entry.css"></style>
