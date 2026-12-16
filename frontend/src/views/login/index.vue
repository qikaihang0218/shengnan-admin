<template>
  <div class="login-page">
    <StarryBackdrop />

    <div class="clock">
      <div class="clock-time">{{ clock.time }}<span class="clock-sec">{{ clock.sec }}</span></div>
      <div class="clock-day">{{ clock.day }}</div>
      <div class="clock-date">{{ clock.date }}</div>
    </div>

    <div class="slogan">
      <span class="slogan-line" style="--d:.1s">愿所得</span>
      <span class="slogan-line indent" style="--d:.35s">皆所</span>
      <span class="slogan-line indent2" style="--d:.6s">愿</span>
      <span class="slogan-sub" style="--d:.95s">may all we get be what we wish</span>
    </div>

    <div class="login-box">
      <div class="brand">
        <div class="logo"><LeafLogo /></div>
        <h1>胜楠管理平台</h1>
        <p>SHENGNAN ADMIN PLATFORM</p>
      </div>
      <el-form ref="formRef" :model="form" :rules="rules" @keyup.enter="handleLogin">
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="请输入账号" size="large" prefix-icon="User" />
        </el-form-item>
        <el-form-item prop="password">
          <el-input v-model="form.password" type="password" placeholder="请输入密码" size="large"
                    prefix-icon="Lock" show-password />
        </el-form-item>
        <el-form-item prop="captchaCode">
          <div class="captcha-row">
            <el-input v-model="form.captchaCode" placeholder="验证码" size="large" prefix-icon="Key" />
            <img :src="captcha.image" class="captcha-img" @click="loadCaptcha" title="点击刷新" />
          </div>
        </el-form-item>
        <el-button type="primary" size="large" class="login-btn" :loading="loading" @click="handleLogin">
          登 录
        </el-button>
      </el-form>
      <div class="hint">默认账号 admin / admin123</div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import request from '../../utils/request'
import { useUserStore } from '../../store/user'
import LeafLogo from '../../components/LeafLogo.vue'
import StarryBackdrop from '../../components/StarryBackdrop.vue'

const router = useRouter()
const store = useUserStore()
const formRef = ref()
const loading = ref(false)
const captcha = reactive({ captchaId: '', image: '' })
const form = reactive({ username: '', password: '', captchaCode: '' })
const rules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
  captchaCode: [{ required: true, message: '请输入验证码', trigger: 'blur' }]
}

const DAYS = ['sunday', 'monday', 'tuesday', 'wednesday', 'thursday', 'friday', 'saturday']
const MONTHS = ['jan', 'feb', 'mar', 'apr', 'may', 'jun', 'jul', 'aug', 'sep', 'oct', 'nov', 'dec']
const clock = reactive({ time: '--:--', sec: '--', day: '', date: '' })
let timer = 0

function tick() {
  const d = new Date()
  const p = n => String(n).padStart(2, '0')
  clock.time = `${p(d.getHours())}:${p(d.getMinutes())}`
  clock.sec = `:${p(d.getSeconds())}`
  clock.day = DAYS[d.getDay()]
  clock.date = `${MONTHS[d.getMonth()]} ${d.getDate()}, ${d.getFullYear()}`
}

async function loadCaptcha() {
  const res = await request.get('/auth/captcha')
  captcha.captchaId = res.data.captchaId
  captcha.image = res.data.image
}

async function handleLogin() {
  await formRef.value.validate()
  loading.value = true
  try {
    await store.login(form.username, form.password, captcha.captchaId, form.captchaCode)
    ElMessage.success('登录成功')
    router.push('/dashboard')
  } catch (e) {
    loadCaptcha()
    form.captchaCode = ''
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  loadCaptcha()
  tick()
  timer = setInterval(tick, 1000)
})

onBeforeUnmount(() => clearInterval(timer))
</script>

<style scoped>
.login-page {
  position: relative;
  height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  background: #7fa9a4;
}

/* ---------- 右上角手写时钟 ---------- */
.clock {
  position: absolute;
  top: 6vh;
  right: 7vw;
  text-align: right;
  color: #fff;
  pointer-events: none;
  text-shadow: 0 2px 12px rgba(20, 60, 58, .22);
  animation: fade-down .9s cubic-bezier(.22, .8, .3, 1) both;
}
.clock-time {
  font-family: "Segoe Script", "Bradley Hand", "Comic Sans MS", cursive;
  font-size: 50px;
  font-weight: 300;
  letter-spacing: 2px;
  line-height: 1;
}
.clock-sec { font-size: 24px; opacity: .82; margin-left: 2px; }
.clock-day {
  margin-top: 6px;
  font-family: "Segoe Script", "Bradley Hand", "Comic Sans MS", cursive;
  font-size: 16px;
  letter-spacing: 3px;
  opacity: .95;
  border-top: 1px dashed rgba(255, 255, 255, .5);
  padding-top: 5px;
}
.clock-date {
  margin-top: 2px;
  font-size: 11px;
  letter-spacing: 2.5px;
  opacity: .68;
  text-transform: lowercase;
}

/* ---------- 左侧手写标语 ---------- */
.slogan {
  position: absolute;
  left: 11vw;
  top: 50%;
  transform: translateY(-50%);
  display: flex;
  flex-direction: column;
  gap: 4px;
  pointer-events: none;
  user-select: none;
}
.slogan-line {
  color: #17504d;
  font-family: "STXingkai", "华文行楷", "KaiTi", "楷体", "Segoe Script", cursive;
  font-size: clamp(40px, 5.4vw, 78px);
  line-height: 1.18;
  text-shadow: 0 1px 0 rgba(255, 255, 255, .3), 0 6px 22px rgba(20, 60, 58, .12);
  animation: brush-in 1s cubic-bezier(.22, .8, .3, 1) both;
  animation-delay: var(--d, 0s);
}
.indent { margin-left: 1.05em; }
.indent2 { margin-left: 2.1em; }
.slogan-sub {
  margin-top: 14px;
  margin-left: .3em;
  font-family: "Segoe Script", "Bradley Hand", "Comic Sans MS", cursive;
  font-size: 12px;
  letter-spacing: 2.5px;
  color: rgba(23, 80, 77, .6);
  animation: fade-up 1s ease both;
  animation-delay: var(--d, 0s);
}

/* ---------- 登录卡片 ---------- */
.login-box {
  position: relative;
  z-index: 1;
  width: 404px;
  background: rgba(255, 255, 255, .95);
  border: 1px solid rgba(255, 255, 255, .75);
  border-radius: 18px;
  padding: 38px 40px 30px;
  box-shadow: 0 24px 64px rgba(21, 58, 56, .3), 0 2px 6px rgba(21, 58, 56, .12);
  backdrop-filter: blur(8px);
  animation: fade-up .8s cubic-bezier(.22, .8, .3, 1) both;
  animation-delay: .12s;
  /* 卡片固定为浅色，需覆盖暗夜主题下继承到的 Element Plus 暗色变量 */
  --el-bg-color: #ffffff;
  --el-bg-color-overlay: #ffffff;
  --el-fill-color-blank: #ffffff;
  --el-fill-color-light: #f5f7fa;
  --el-text-color-primary: #303133;
  --el-text-color-regular: #606266;
  --el-text-color-secondary: #909399;
  --el-text-color-placeholder: #a8abb2;
  --el-border-color: #dcdfe6;
  --el-border-color-hover: #c0c4cc;
  --el-border-color-lighter: #ebeef5;
}

.brand { text-align: center; margin-bottom: 26px; }
.logo {
  width: 58px; height: 58px; padding: 11px;
  margin: 0 auto 14px;
  border-radius: 16px;
  background: linear-gradient(180deg, rgba(255, 255, 255, .18), rgba(0, 0, 0, .14)), var(--sn-brand);
  color: #fff;
  box-shadow: 0 8px 20px rgba(21, 58, 56, .22);
}
.brand h1 { font-size: 22px; letter-spacing: 1px; color: #2b3648; }
.brand p { font-size: 10px; color: #9aa4b3; letter-spacing: 2.4px; margin-top: 5px; }

:deep(.el-input__wrapper) { box-shadow: 0 0 0 1px var(--el-border-color) inset; transition: box-shadow .2s; }
:deep(.el-input__wrapper.is-focus) {
  box-shadow: 0 0 0 1px var(--sn-brand) inset, 0 0 0 3px color-mix(in srgb, var(--sn-brand) 14%, transparent);
}

.captcha-row { display: flex; gap: 10px; width: 100%; }
.captcha-img {
  height: 40px; width: 120px; cursor: pointer;
  border: 1px solid var(--el-border-color); border-radius: 7px;
  transition: border-color .2s, transform .2s;
}
.captcha-img:hover { border-color: var(--sn-brand); transform: translateY(-1px); }

.login-btn {
  width: 100%;
  margin-top: 10px;
  height: 44px;
  font-size: 15px;
  letter-spacing: 6px;
  border: none;
  border-radius: 9px;
  background: linear-gradient(180deg, rgba(255, 255, 255, .16), rgba(0, 0, 0, .12)), var(--sn-brand);
  box-shadow: 0 8px 20px rgba(21, 58, 56, .22);
}
.login-btn:hover { filter: brightness(1.06); box-shadow: 0 10px 26px rgba(21, 58, 56, .28); }
.hint { text-align: center; color: #a8b0bc; font-size: 12px; margin-top: 18px; letter-spacing: .5px; }

@keyframes fade-up {
  from { opacity: 0; transform: translateY(18px); }
  to { opacity: 1; transform: translateY(0); }
}
@keyframes fade-down {
  from { opacity: 0; transform: translateY(-14px); }
  to { opacity: 1; transform: translateY(0); }
}
@keyframes brush-in {
  from { opacity: 0; transform: translateX(-26px) rotate(-2deg); filter: blur(3px); }
  to { opacity: 1; transform: translateX(0) rotate(0); filter: blur(0); }
}

@media (max-width: 1180px) {
  .slogan { display: none; }
}
@media (max-width: 720px) {
  .clock { top: 4vh; right: 6vw; }
  .clock-time { font-size: 32px; }
  .clock-sec { font-size: 18px; }
  .clock-date { display: none; }
  .login-box { width: calc(100vw - 32px); padding: 28px 22px 24px; }
}
@media (prefers-reduced-motion: reduce) {
  .clock, .slogan-line, .slogan-sub, .login-box { animation: none; }
}
</style>
