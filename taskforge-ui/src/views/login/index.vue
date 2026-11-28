<template>
  <div class="login-page" :class="{ 'is-dark': themeStore.isDark }">
    <div
      class="bg-layer bg-light"
      :style="{ backgroundImage: `url(${loginBgLight})` }"
      aria-hidden="true"
    />
    <div
      class="bg-layer bg-dark"
      :style="{ backgroundImage: `url(${loginBgDark})` }"
      aria-hidden="true"
    />
    <button class="theme-fab" type="button" :title="themeStore.isDark ? '切换浅色' : '切换深色'" @click="themeStore.toggleTheme()">
      <el-icon :size="18"><Moon v-if="!themeStore.isDark" /><Sunny v-else /></el-icon>
    </button>

    <el-card class="login-card" shadow="never">
      <div class="brand-row">
        <img :src="brandLogo" alt="TaskForge" class="brand-logo" />
        <h1>{{ title }}</h1>
      </div>
      <p class="hint">专注协同的项目与任务工作台</p>
      <el-form ref="formRef" :model="form" :rules="rules" @keyup.enter="onSubmit">
        <el-form-item prop="username">
          <el-input
            ref="usernameInputRef"
            v-model="form.username"
            placeholder="用户名"
            prefix-icon="User"
            size="large"
            autocomplete="username"
          />
        </el-form-item>
        <el-form-item prop="password">
          <el-input
            ref="passwordInputRef"
            v-model="form.password"
            type="password"
            placeholder="密码"
            show-password
            prefix-icon="Lock"
            size="large"
            autocomplete="current-password"
          />
        </el-form-item>
        <el-form-item v-if="captchaEnabled" prop="code">
          <div class="captcha-row">
            <el-input v-model="form.code" placeholder="验证码" maxlength="8" size="large" />
            <img
              v-if="captchaImg"
              class="captcha-img"
              :src="captchaImg"
              alt="验证码"
              title="点击刷新"
              @click="loadCaptcha"
            />
            <el-button v-else link type="primary" @click="loadCaptcha">刷新</el-button>
          </div>
        </el-form-item>
        <el-button type="primary" size="large" :loading="loading" class="submit-btn" @click="onSubmit">
          登录
        </el-button>
        <div class="reg-row">
          <el-button link type="primary" @click="openRegister">注册账号</el-button>
        </div>
      </el-form>
    </el-card>

    <el-dialog v-model="regVisible" title="注册" width="400px" destroy-on-close>
      <el-form ref="regFormRef" :model="regForm" :rules="regRules" label-width="80px">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="regForm.username" />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input v-model="regForm.password" type="password" show-password />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input v-model="regForm.confirmPassword" type="password" show-password />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="regVisible = false">取消</el-button>
        <el-button type="primary" :loading="regLoading" @click="onRegister">注册</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getCaptchaImage, register } from '@/api/auth'
import { useUserStore } from '@/stores/user'
import { useThemeStore } from '@/stores/theme'
import brandLogo from '@/assets/brand-logo.png'
import loginBgLight from '@/assets/login-bg-light.jpg'
import loginBgDark from '@/assets/login-bg-dark.jpg'

const title = import.meta.env.VITE_APP_TITLE
const router = useRouter()
const route = useRoute()
const userStore = useUserStore()
const themeStore = useThemeStore()

const formRef = ref()
const usernameInputRef = ref()
const passwordInputRef = ref()
const loading = ref(false)
const captchaEnabled = ref(false)
const captchaUuid = ref('')
const captchaRawImg = ref('')

const form = reactive({
  username: 'admin',
  password: '',
  code: '',
})

/** 浏览器自动填充经常只改 DOM、不触发 v-model，提交前从原生 input 再读一次 */
function syncAutofillFromDom() {
  const userEl = usernameInputRef.value?.input
  const pwdEl = passwordInputRef.value?.input
  if (userEl?.value != null && userEl.value !== form.username) {
    form.username = userEl.value
  }
  if (pwdEl?.value != null && pwdEl.value !== form.password) {
    form.password = pwdEl.value
  }
}

const captchaImg = computed(() => {
  const raw = captchaRawImg.value
  if (!raw) return ''
  if (raw.startsWith('data:')) return raw
  return `data:image/png;base64,${raw}`
})

const rules = computed(() => {
  const base = {
    username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
    password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
  }
  if (captchaEnabled.value) {
    base.code = [{ required: true, message: '请输入验证码', trigger: 'blur' }]
  }
  return base
})

const regVisible = ref(false)
const regLoading = ref(false)
const regFormRef = ref()
const regForm = reactive({
  username: '',
  password: '',
  confirmPassword: '',
})

const regRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 5, max: 20, message: '密码长度 5～20', trigger: 'blur' },
  ],
  confirmPassword: [
    { required: true, message: '请确认密码', trigger: 'blur' },
    {
      validator: (_r, v, cb) => {
        if (v !== regForm.password) cb(new Error('两次密码不一致'))
        else cb()
      },
      trigger: 'blur',
    },
  ],
}

function openRegister() {
  regForm.username = ''
  regForm.password = ''
  regForm.confirmPassword = ''
  regVisible.value = true
}

async function onRegister() {
  await regFormRef.value?.validate()
  regLoading.value = true
  try {
    await register({
      username: regForm.username,
      password: regForm.password,
    })
    ElMessage.success('注册成功，请登录')
    regVisible.value = false
    form.username = regForm.username
    form.password = ''
  } catch {
    // 拦截器已提示「未开放注册」等
  } finally {
    regLoading.value = false
  }
}

async function loadCaptcha() {
  try {
    const { data: res } = await getCaptchaImage()
    const data = res.data || {}
    captchaEnabled.value = !!data.captchaEnabled
    captchaUuid.value = data.uuid || ''
    captchaRawImg.value = data.img || ''
    form.code = ''
  } catch {
    captchaEnabled.value = false
    captchaUuid.value = ''
    captchaRawImg.value = ''
  }
}

async function onSubmit() {
  if (loading.value) return
  syncAutofillFromDom()
  await formRef.value?.validate()
  loading.value = true
  try {
    const payload = {
      username: form.username,
      password: form.password,
    }
    if (captchaEnabled.value) {
      payload.code = form.code
      payload.uuid = captchaUuid.value
    }
    await userStore.login(payload)
    // 先拉用户信息，避免进首页后并行请求踩到空态
    await userStore.fetchUserInfo()
    ElMessage.success('登录成功')
    const redirect = typeof route.query.redirect === 'string' && route.query.redirect
      ? route.query.redirect
      : '/'
    await router.replace(redirect)
  } catch {
    if (captchaEnabled.value) {
      await loadCaptcha()
    }
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  loadCaptcha()
})
</script>

<style scoped lang="scss">
.login-page {
  position: relative;
  min-height: 100vh;
  overflow: hidden;
  display: grid;
  place-items: center;
  padding: 24px;
  background: var(--tf-bg-page);
}

.bg-layer {
  position: absolute;
  inset: 0;
  background-size: cover;
  background-position: center;
  background-repeat: no-repeat;
  transition: opacity 0.45s var(--tf-ease), transform 0.6s var(--tf-ease);
  pointer-events: none;
  z-index: 0;
}

.bg-light {
  opacity: 1;
}

.bg-dark {
  opacity: 0;
}

.login-page.is-dark {
  .bg-light {
    opacity: 0;
  }

  .bg-dark {
    opacity: 1;
  }
}

.theme-fab {
  position: absolute;
  top: 20px;
  right: 20px;
  z-index: 2;
  width: 40px;
  height: 40px;
  border: 1px solid var(--tf-border);
  border-radius: 999px;
  background: var(--tf-bg-glass);
  backdrop-filter: saturate(180%) blur(16px);
  -webkit-backdrop-filter: saturate(180%) blur(16px);
  color: var(--tf-text-secondary);
  cursor: pointer;
  display: grid;
  place-items: center;
  transition: color 0.2s var(--tf-ease), background-color 0.2s var(--tf-ease);

  &:hover {
    color: var(--tf-primary);
    background: var(--tf-primary-soft);
  }
}

.login-card {
  position: relative;
  z-index: 1;
  width: min(420px, 92vw);
  border: 1px solid var(--tf-border) !important;
  border-radius: var(--tf-radius-lg) !important;
  background: var(--tf-bg-glass) !important;
  backdrop-filter: saturate(180%) blur(24px);
  -webkit-backdrop-filter: saturate(180%) blur(24px);
  box-shadow: var(--tf-shadow-md);
  padding: 12px 8px 8px;

  .brand-row {
    display: flex;
    align-items: center;
    gap: 12px;
    margin-bottom: 8px;
  }

  .brand-logo {
    width: 40px;
    height: 40px;
    border-radius: 10px;
    object-fit: cover;
    box-shadow: 0 4px 14px rgba(0, 113, 227, 0.28);
  }

  h1 {
    margin: 0;
    font-size: 28px;
    font-weight: 700;
    letter-spacing: -0.03em;
    color: var(--tf-text-primary);
  }

  .hint {
    margin: 0 0 28px;
    color: var(--tf-text-secondary);
    font-size: 14px;
  }
}

.submit-btn {
  width: 100%;
  height: 44px;
  font-size: 15px;
  border-radius: 12px !important;
}

.reg-row {
  margin-top: 14px;
  text-align: center;
}

.captcha-row {
  display: flex;
  align-items: stretch;
  gap: 10px;
  width: 100%;

  .el-input {
    flex: 1;
  }
}

.captcha-img {
  height: 40px;
  width: 108px;
  border-radius: var(--tf-radius-sm);
  border: 1px solid var(--tf-border);
  cursor: pointer;
  object-fit: contain;
  background: var(--tf-bg-subtle);
  flex-shrink: 0;
  box-sizing: border-box;
  transition: border-color 0.15s var(--tf-ease), box-shadow 0.15s var(--tf-ease);

  &:hover {
    border-color: var(--tf-primary);
    box-shadow: 0 0 0 3px var(--tf-primary-soft);
  }
}
</style>
