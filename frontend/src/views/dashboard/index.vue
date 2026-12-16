<template>
  <div class="dash">
    <!-- 顶部问候横幅 -->
    <div class="hero">
      <div class="hero-text">
        <h2>{{ greeting }}，{{ store.username || '访客' }}</h2>
        <p>今天是 {{ today }}，祝你工作顺利。</p>
        <div class="hero-tags">
          <el-tag size="small" effect="dark" round>数据范围：{{ scopeLabel }}</el-tag>
          <el-tag v-for="r in roleLabels" :key="r" size="small" effect="plain" round>{{ r }}</el-tag>
        </div>
      </div>
      <svg class="hero-art" viewBox="0 0 220 140" aria-hidden="true">
        <circle cx="176" cy="34" r="46" fill="rgba(255,255,255,.14)" />
        <circle cx="128" cy="96" r="26" fill="rgba(255,255,255,.10)" />
        <path d="M8 118 C54 66 92 118 138 62" fill="none" stroke="rgba(255,255,255,.35)"
              stroke-width="2.4" stroke-linecap="round" stroke-dasharray="7 9" />
        <path d="M142 58 l16-6 -8 14 -3-5 z" fill="rgba(255,255,255,.75)" />
      </svg>
    </div>

    <!-- 统计卡片 -->
    <div class="stat-grid">
      <div v-for="card in cards" :key="card.title" class="stat-card">
        <div class="stat-icon" :style="{ background: card.gradient }">
          <el-icon :size="22"><component :is="card.icon" /></el-icon>
        </div>
        <el-icon class="stat-water" :size="76"><component :is="card.icon" /></el-icon>
        <div class="stat-body">
          <div class="stat-value">{{ card.value }}<i class="stat-unit">个</i></div>
          <div class="stat-title">{{ card.title }}</div>
        </div>
        <span class="stat-bar" :style="{ background: card.gradient }"></span>
      </div>
    </div>

    <div class="panel-grid">
      <!-- 通知公告 -->
      <el-card class="panel" shadow="never">
        <template #header>
          <div class="panel-head">
            <span class="panel-title"><el-icon><Bell /></el-icon>通知公告</span>
            <el-button link type="primary" size="small" :icon="Refresh" @click="loadNotices">刷新</el-button>
          </div>
        </template>
        <el-empty v-if="!notices.length" description="暂无通知公告" :image-size="72" />
        <template v-else>
          <div v-for="n in notices" :key="n.id" class="notice-row">
            <div class="notice-line" @click="toggleNotice(n.id)">
              <el-tag :type="n.noticeType === 2 ? 'success' : 'info'" size="small" effect="light">
                {{ n.typeName || (n.noticeType === 2 ? '公告' : '通知') }}
              </el-tag>
              <el-tag v-if="n.isTop" type="warning" size="small" effect="light">置顶</el-tag>
              <span class="notice-row-title" @click="toggleNotice(n.id)">{{ n.title }}</span>
              <el-icon class="notice-caret" :class="{ open: expandedNotice === n.id }"><ArrowRight /></el-icon>
              <span class="notice-row-time">{{ fmt(n.publishTime || n.createdAt) }}</span>
            </div>
            <div v-show="expandedNotice === n.id" class="notice-row-body">
              <SafeMarkdown :content="n.content" />
            </div>
          </div>
        </template>
      </el-card>

      <!-- 快捷入口 -->
      <el-card class="panel" shadow="never">
        <template #header>
          <div class="panel-head">
            <span class="panel-title"><el-icon><Grid /></el-icon>快捷入口</span>
          </div>
        </template>
        <el-empty v-if="!shortcuts.length" description="暂无可用菜单" :image-size="72" />
        <div v-else class="shortcut-grid">
          <div v-for="s in shortcuts" :key="s.path" class="shortcut" @click="router.push(s.path)">
            <div class="shortcut-icon"><el-icon :size="19"><component :is="s.icon || 'Menu'" /></el-icon></div>
            <span>{{ s.name }}</span>
          </div>
        </div>
      </el-card>
    </div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowRight, Refresh } from '@element-plus/icons-vue'
import request from '../../utils/request'
import { useUserStore } from '../../store/user'
import SafeMarkdown from '../../components/SafeMarkdown.vue'

const store = useUserStore()
const router = useRouter()

const counts = ref({ accounts: 0, roles: 0, permissions: 0, files: 0 })
const notices = ref([])
const expandedNotice = ref(null)
function toggleNotice(id) { expandedNotice.value = expandedNotice.value === id ? null : id }

const reduced = typeof window.matchMedia === 'function'
  && window.matchMedia('(prefers-reduced-motion: reduce)').matches

const WEEK = ['星期日', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六']
const today = ref('')
const hour = ref(new Date().getHours())
let clock = 0
function tickDate() {
  const d = new Date()
  const p = n => String(n).padStart(2, '0')
  hour.value = d.getHours()
  today.value = `${d.getFullYear()} 年 ${d.getMonth() + 1} 月 ${d.getDate()} 日 ${WEEK[d.getDay()]} ${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
}

const greeting = computed(() => {
  const h = hour.value
  if (h < 6) return '夜深了'
  if (h < 11) return '早上好'
  if (h < 13) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
})

const ROLE_NAMES = {
  super_admin: '超级管理员', dept_admin: '部门管理员', developer: '开发者',
  hr: '人事', auditor: '审计员', guest: '访客'
}
const roleLabels = computed(() => store.roles.map(r => ROLE_NAMES[r] || r).slice(0, 3))

const scopeLabel = computed(() => ({
  all: '全部数据', dept: '本部门', dept_tree: '本部门及以下', self: '仅本人'
}[store.dataScope] || '仅本人'))

// 数字滚动：从上一次的值过渡到新值
const shown = reactive({ accounts: 0, roles: 0, permissions: 0, files: 0 })
const rafIds = {}
function animate(key, to) {
  const from = shown[key]
  if (from === to) return
  if (reduced) { shown[key] = to; return }
  cancelAnimationFrame(rafIds[key])
  const start = performance.now()
  const dur = 760
  const step = now => {
    const k = Math.min(1, (now - start) / dur)
    shown[key] = Math.round(from + (to - from) * (1 - Math.pow(1 - k, 3)))
    if (k < 1) rafIds[key] = requestAnimationFrame(step)
  }
  rafIds[key] = requestAnimationFrame(step)
}
watch(counts, v => Object.keys(v).forEach(k => animate(k, v[k])), { deep: true })

const cards = computed(() => [
  { title: '账号数', value: shown.accounts, icon: 'User', gradient: 'linear-gradient(135deg,#5b8cff,#3f6ae0)' },
  { title: '角色数', value: shown.roles, icon: 'UserFilled', gradient: 'linear-gradient(135deg,#4ecfa0,#22a06b)' },
  { title: '权限资源', value: shown.permissions, icon: 'Grid', gradient: 'linear-gradient(135deg,#ffc06b,#eb8f2c)' },
  { title: '文件数', value: shown.files, icon: 'FolderOpened', gradient: 'linear-gradient(135deg,#a68af0,#7355d6)' }
])

const shortcuts = computed(() => {
  const out = []
  const abs = p => (p ? (p.startsWith('/') ? p : '/' + p) : '')
  const walk = (nodes, base) => {
    for (const n of nodes || []) {
      if (n.type === 'action' || n.visible === false) continue
      if (n.children?.length) { walk(n.children, abs(n.path) || base); continue }
      // 拼接规则与侧栏 childIndex 保持一致，否则点击快捷入口会跳到 404
      const full = base ? base + '/' + (n.path || '').replace(/^\//, '') : abs(n.path)
      if (full && full !== '/' && n.name !== '工作台') out.push({ path: full, name: n.name, icon: n.icon })
    }
  }
  walk(store.routes, '')
  return out.slice(0, 8)
})

function countNodes(nodes) {
  return nodes.reduce((n, x) => n + 1 + countNodes(x.children || []), 0)
}

async function loadCounts() {
  try {
    const [a, r, p, f] = await Promise.all([
      request.get('/account/list', { params: { pageNum: 1, pageSize: 1 } }),
      request.get('/role/list'),
      request.get('/permission/tree'),
      request.get('/file/list')
    ])
    counts.value = {
      accounts: a.data.total || 0,
      roles: (r.data || []).length,
      permissions: countNodes(p.data || []),
      files: (f.data || []).length
    }
  } catch (e) { /* 统计加载失败不影响页面 */ }
}
async function loadNotices() {
  try { const res = await request.get('/notice/published'); notices.value = (res.data || []).slice(0, 5) }
  catch (e) { /* ignore */ }
}

const fmt = ts => (ts || '').replace('T', ' ').slice(0, 16)

onMounted(() => {
  loadCounts()
  loadNotices()
  tickDate()
  clock = setInterval(tickDate, 1000)
})
onBeforeUnmount(() => {
  clearInterval(clock)
  Object.values(rafIds).forEach(cancelAnimationFrame)
})
</script>

<style scoped>
.dash { display: flex; flex-direction: column; gap: 16px; }

/* ---------- 问候横幅 ---------- */
.hero {
  position: relative;
  overflow: hidden;
  border-radius: 14px;
  padding: 24px 26px;
  color: #fff;
  background: linear-gradient(120deg, var(--sn-brand-dark), var(--sn-brand));
  box-shadow: 0 8px 24px rgba(20, 40, 80, .16);
}
.hero-text { position: relative; z-index: 1; max-width: 68%; }
.hero-text h2 { font-size: 21px; font-weight: 600; letter-spacing: .5px; }
.hero-text p { margin-top: 7px; font-size: 13px; opacity: .86; }
.hero-tags { margin-top: 14px; display: flex; gap: 8px; flex-wrap: wrap; }
.hero-tags :deep(.el-tag) {
  border-color: rgba(255, 255, 255, .45);
  background: rgba(255, 255, 255, .16);
  color: #fff;
}
.hero-art {
  position: absolute;
  right: 6px; bottom: -6px;
  width: 240px; height: 152px;
  pointer-events: none;
}

/* ---------- 统计卡片 ---------- */
.stat-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(210px, 1fr));
  gap: 16px;
}
.stat-card {
  position: relative;
  overflow: hidden;
  min-width: 0;
  padding: 18px 18px 20px;
  background: var(--el-bg-color);
  border: 1px solid var(--el-border-color-lighter);
  border-radius: 14px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, .04);
  display: flex;
  align-items: center;
  gap: 14px;
  transition: transform .22s cubic-bezier(.22, .8, .3, 1), box-shadow .22s, border-color .22s;
}
.stat-card:hover {
  transform: translateY(-3px);
  box-shadow: 0 12px 26px rgba(20, 40, 80, .12);
  border-color: transparent;
}
.stat-icon {
  position: relative;
  z-index: 1;
  width: 50px; height: 50px; flex-shrink: 0;
  border-radius: 14px;
  display: flex; align-items: center; justify-content: center;
  color: #fff;
  box-shadow: 0 6px 14px rgba(20, 40, 80, .18);
}
.stat-water {
  position: absolute;
  right: -6px; bottom: -16px;
  color: var(--el-text-color-primary);
  opacity: .045;
  pointer-events: none;
}
.stat-body { position: relative; z-index: 1; min-width: 0; }
.stat-value {
  font-size: 27px;
  font-weight: 700;
  line-height: 1.1;
  font-variant-numeric: tabular-nums;
  letter-spacing: -.5px;
}
.stat-unit { margin-left: 3px; font-size: 12px; font-style: normal; font-weight: 400;
  color: var(--el-text-color-secondary); }
.stat-title { color: var(--el-text-color-secondary); font-size: 13px; margin-top: 4px; }
.stat-bar {
  position: absolute;
  left: 0; right: 0; bottom: 0;
  height: 3px;
  transform: scaleX(0);
  transform-origin: left;
  transition: transform .3s cubic-bezier(.22, .8, .3, 1);
}
.stat-card:hover .stat-bar { transform: scaleX(1); }

/* ---------- 下方双栏 ---------- */
.panel-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.55fr) minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}
.panel { border-radius: 14px; border: 1px solid var(--el-border-color-lighter); }
.panel :deep(.el-card__header) { padding: 14px 18px; border-bottom: 1px solid var(--el-border-color-lighter); }
.panel :deep(.el-card__body) { padding: 8px 18px 14px; }
.panel-head { display: flex; align-items: center; justify-content: space-between; }
.panel-title { display: inline-flex; align-items: center; gap: 7px; font-weight: 600; font-size: 15px; }
.panel-title .el-icon { color: var(--el-color-primary); }

.notice-row { border-bottom: 1px solid var(--el-border-color-lighter); }
.notice-row:last-child { border-bottom: none; }
.notice-line { display: flex; align-items: center; gap: 8px; padding: 11px 0; flex-wrap: wrap; }
.notice-row-title {
  color: var(--el-text-color-primary);
  cursor: pointer; min-width: 0; flex: 1 1 auto;
  overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
  transition: color .18s;
}
.notice-row-title:hover { color: var(--el-color-primary); }
.notice-caret { flex: 0 0 auto; color: var(--el-text-color-placeholder); transition: transform .2s; }
.notice-caret.open { transform: rotate(90deg); }
.notice-row-time { margin-left: auto; flex: 0 0 auto; font-size: 12px; color: var(--el-text-color-secondary); }
.notice-row-body {
  padding: 10px 14px; margin-bottom: 10px;
  border-radius: 9px;
  border-left: 3px solid var(--el-color-primary-light-5);
  background: var(--el-fill-color-light);
  font-size: 13px;
}

.shortcut-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(84px, 1fr));
  gap: 10px;
  padding: 6px 0 4px;
}
.shortcut {
  display: flex; flex-direction: column; align-items: center; gap: 7px;
  padding: 12px 4px;
  border-radius: 11px;
  cursor: pointer;
  font-size: 12.5px;
  color: var(--el-text-color-regular);
  border: 1px solid transparent;
  transition: background .2s, border-color .2s, transform .2s, color .2s;
}
.shortcut-icon {
  width: 38px; height: 38px; border-radius: 11px;
  display: flex; align-items: center; justify-content: center;
  /* 主色阶变量在暗夜主题下仍被 theme.js 写成浅色，这里改用半透明主色保证两种主题都协调 */
  background: color-mix(in srgb, var(--el-color-primary) 13%, transparent);
  color: var(--el-color-primary);
  transition: transform .2s, background .2s;
}
.shortcut:hover {
  background: color-mix(in srgb, var(--el-color-primary) 9%, transparent);
  border-color: color-mix(in srgb, var(--el-color-primary) 32%, transparent);
  color: var(--el-color-primary);
  transform: translateY(-2px);
}
.shortcut:hover .shortcut-icon { transform: scale(1.08); background: color-mix(in srgb, var(--el-color-primary) 20%, transparent); }

@media (max-width: 1100px) { .panel-grid { grid-template-columns: 1fr; } }
@media (max-width: 700px) {
  .hero { padding: 18px; }
  .hero-text { max-width: 100%; }
  .hero-art { display: none; }
  .stat-grid { grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 12px; }
  .stat-icon { width: 42px; height: 42px; border-radius: 12px; }
  .stat-value { font-size: 22px; }
  .notice-row-time { width: 100%; margin-left: 0; }
}
@media (prefers-reduced-motion: reduce) {
  .stat-card, .shortcut, .shortcut-icon { transition: none; }
  .stat-card:hover, .shortcut:hover { transform: none; }
}
</style>
