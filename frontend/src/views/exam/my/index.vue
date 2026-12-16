<template>
  <div class="page-card">
    <!-- 作答界面 -->
    <div v-if="exam" class="exam-wrap">
      <div class="exam-head">
        <div>
          <div class="exam-title">{{ exam.title }}</div>
          <div class="text-muted">
            第 {{ exam.attemptNo }} 次作答 · 共 {{ exam.questions.length }} 题 / {{ exam.totalScore }} 分 · 及格 {{ exam.passScore }} 分
          </div>
        </div>
        <div class="exam-head-right">
          <div class="count-down" :class="{ 'is-danger': remainSeconds <= 60 }">
            <el-icon><Clock /></el-icon>
            {{ clock }}
          </div>
          <div class="text-muted">已答 {{ answeredCount }} / {{ exam.questions.length }}</div>
          <el-button :loading="saving" @click="saveNow">暂存</el-button>
          <el-button type="primary" :loading="saving" @click="confirmSubmit">交卷</el-button>
        </div>
      </div>
      <div v-if="exam.description" class="exam-desc">{{ exam.description }}</div>

      <div v-for="q in exam.questions" :key="q.id" class="exam-q">
        <div class="exam-q-title">
          <span class="q-no">{{ q.sortNo }}.</span>
          {{ q.content }}
          <el-tag size="small" effect="plain">{{ typeLabel(q.type) }} · {{ q.score }} 分</el-tag>
        </div>
        <el-radio-group v-if="q.type === 0" v-model="answers[q.id]" class="opt-group">
          <el-radio v-for="o in q.options" :key="o.key" :value="o.key" class="opt-item">{{ o.key }}. {{ o.text }}</el-radio>
        </el-radio-group>
        <el-checkbox-group v-else-if="q.type === 1" v-model="multi[q.id]" class="opt-group" @change="syncMulti(q.id)">
          <el-checkbox v-for="o in q.options" :key="o.key" :value="o.key" class="opt-item">{{ o.key }}. {{ o.text }}</el-checkbox>
        </el-checkbox-group>
        <el-radio-group v-else-if="q.type === 2" v-model="answers[q.id]" class="opt-group">
          <el-radio value="T" class="opt-item">正确</el-radio>
          <el-radio value="F" class="opt-item">错误</el-radio>
        </el-radio-group>
        <el-input v-else v-model="answers[q.id]" placeholder="多个空请用 || 分隔，如：北京||上海" />
      </div>

      <div class="exam-foot">
        <el-button @click="backToList">返回列表</el-button>
        <el-button type="primary" :loading="saving" @click="confirmSubmit">交卷</el-button>
      </div>
    </div>

    <!-- 成绩解析 -->
    <el-drawer v-model="resultVisible" title="成绩解析" size="680px">
      <div v-if="result.record">
        <div class="score-banner" :class="result.record.passFlag === 1 ? 'is-pass' : 'is-fail'">
          <div class="score-num">{{ result.record.score }}<span class="score-total"> / {{ result.record.totalScore }}</span></div>
          <div class="score-tag">
            <el-tag :type="result.record.passFlag === 1 ? 'success' : 'danger'" size="small">
              {{ result.record.passFlag === 1 ? '通过' : '未通过' }}
            </el-tag>
            <span class="text-muted">答对 {{ result.rightCount }} 题，答错 {{ result.wrongCount }} 题</span>
          </div>
        </div>
        <div v-for="a in result.answers" :key="a.sortNo" class="exam-q">
          <div class="exam-q-title">
            <el-tag size="small" :type="a.rightFlag === 1 ? 'success' : 'danger'">{{ a.rightFlag === 1 ? '正确' : '错误' }}</el-tag>
            <span class="q-no">{{ a.sortNo }}.</span>
            {{ a.content }}
            <el-tag size="small" effect="plain">{{ typeLabel(a.type) }} · 得分 {{ a.gotScore }}/{{ a.score }}</el-tag>
          </div>
          <div v-for="o in a.options" :key="o.key" class="detail-opt" :class="{ 'is-answer': isAnswer(a, o.key) }">
            {{ o.key }}. {{ o.text }}
          </div>
          <div class="text-muted">你的答案：{{ showAnswer(a, a.userAnswer) }}</div>
          <div class="text-muted">正确答案：{{ showAnswer(a, a.correctAnswer) }}</div>
          <div v-if="a.analysis" class="text-muted">解析：{{ a.analysis }}</div>
        </div>
      </div>
    </el-drawer>

    <!-- 列表 -->
    <el-tabs v-if="!exam" v-model="tab" @tab-change="onTabChange">
      <el-tab-pane label="可参加的考试" name="take">
        <div class="toolbar">
          <el-button @click="loadTake">刷新</el-button>
          <span class="text-muted">仅展示发布到你所在部门（含下级）或指定给你的考试</span>
        </div>
        <div v-loading="loading" class="take-grid">
          <el-card v-for="p in takeList" :key="p.id" shadow="hover" class="take-card">
            <template #header>
              <div class="take-head">
                <span class="take-title">{{ p.title }}</span>
                <el-tag size="small" :type="categoryTag(p)">{{ takeState(p) }}</el-tag>
              </div>
            </template>
            <div class="take-meta">
              <div>{{ categoryLabel(p.category) }} · {{ p.questionCount }} 题 · {{ p.totalScore }} 分 · 及格 {{ p.passScore }} 分</div>
              <div>时长 {{ p.duration }} 分钟 · 可考 {{ p.allowAttempts }} 次 · 已考 {{ p.attempted }} 次</div>
              <div class="text-muted">{{ fmt(p.startTime) }} ~ {{ fmt(p.endTime) }}</div>
              <div v-if="p.description" class="text-muted take-desc">{{ p.description }}</div>
              <div v-if="p.bestScore != null" class="take-best">
                最高分 <b>{{ p.bestScore }}</b>
                <el-tag size="small" :type="p.bestPass === 1 ? 'success' : 'danger'">{{ p.bestPass === 1 ? '已通过' : '未通过' }}</el-tag>
              </div>
            </div>
            <template #footer>
              <el-button v-if="p.ongoingRecordId" type="warning" @click="resume(p)">继续作答</el-button>
              <el-button v-else type="primary" :disabled="!canStart(p)" :loading="starting" @click="start(p)">开始考试</el-button>
              <span v-if="!p.ongoingRecordId && !canStart(p)" class="text-muted" style="margin-left:8px">{{ startHint(p) }}</span>
            </template>
          </el-card>
          <el-empty v-if="!loading && !takeList.length" description="暂无可参加的考试" style="grid-column:1/-1" />
        </div>
      </el-tab-pane>

      <el-tab-pane label="我的成绩" name="record">
        <div class="toolbar">
          <el-select v-model="recStatus" placeholder="状态" clearable style="width:120px" @change="recPageNum = 1; loadRecords()">
            <el-option label="进行中" :value="0" />
            <el-option label="已交卷" :value="1" />
          </el-select>
          <el-button @click="loadRecords">刷新</el-button>
        </div>
        <el-table :data="records" v-loading="recLoading" border stripe size="small">
          <el-table-column prop="paperTitle" label="考试名称" min-width="200" show-overflow-tooltip />
          <el-table-column prop="attemptNo" label="次" width="55" align="center" />
          <el-table-column label="得分" width="100" align="center">
            <template #default="{ row }">
              <b v-if="row.status === 1">{{ row.score }}</b>
              <span v-else class="text-muted">-</span>
              <span class="text-muted"> / {{ row.totalScore }}</span>
            </template>
          </el-table-column>
          <el-table-column label="结果" width="80" align="center">
            <template #default="{ row }">
              <el-tag v-if="row.status === 1" size="small" :type="row.passFlag === 1 ? 'success' : 'danger'">
                {{ row.passFlag === 1 ? '通过' : '未通过' }}
              </el-tag>
              <el-tag v-else size="small" type="warning">进行中</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="用时" width="85" align="center">
            <template #default="{ row }">{{ usedText(row.usedSeconds) }}</template>
          </el-table-column>
          <el-table-column label="交卷方式" width="85" align="center">
            <template #default="{ row }">{{ row.submitType === 'timeout' ? '超时自动' : (row.submitType === 'manual' ? '手动' : '-') }}</template>
          </el-table-column>
          <el-table-column label="开始时间" width="150">
            <template #default="{ row }">{{ fmt(row.startTime) }}</template>
          </el-table-column>
          <el-table-column label="交卷时间" width="150">
            <template #default="{ row }">{{ fmt(row.submitTime) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="90" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" :disabled="row.status !== 1" @click="openResult(row.id)">查看解析</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div class="pagination">
          <el-pagination background layout="total, prev, pager, next" :total="recTotal"
                         v-model:current-page="recPageNum" :page-size="10" @current-change="loadRecords" />
        </div>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { reactive, ref, computed, onMounted, onUnmounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Clock } from '@element-plus/icons-vue'
import request from '../../../utils/request'

const TYPES = { 0: '单选', 1: '多选', 2: '判断', 3: '填空' }

const tab = ref('take')
const loading = ref(false), recLoading = ref(false), saving = ref(false), starting = ref(false)
const takeList = ref([])
const categories = ref([])

const records = ref([]), recTotal = ref(0), recPageNum = ref(1), recStatus = ref(null)

const exam = ref(null), answers = reactive({}), multi = reactive({})
const remainSeconds = ref(0)
const resultVisible = ref(false), result = ref({})
let timer = null, autoSave = null

const clock = computed(() => {
  const s = Math.max(0, remainSeconds.value)
  const h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), sec = s % 60
  const pad = n => String(n).padStart(2, '0')
  return h > 0 ? `${pad(h)}:${pad(m)}:${pad(sec)}` : `${pad(m)}:${pad(sec)}`
})
const answeredCount = computed(() => {
  if (!exam.value) return 0
  return exam.value.questions.filter(q => String(answers[q.id] || '').trim()).length
})

function typeLabel(v) { return TYPES[v] || '-' }
function categoryLabel(v) { return categories.value.find(c => c.itemValue === v)?.itemLabel || v || '未分类' }
function fmt(v) { return v ? String(v).replace('T', ' ').slice(0, 16) : '-' }
function usedText(v) {
  if (!v) return '-'
  const m = Math.floor(v / 60)
  return m >= 60 ? `${Math.floor(m / 60)} 时 ${m % 60} 分` : `${m} 分 ${v % 60} 秒`
}
function takeState(p) {
  if (p.ongoingRecordId) return '进行中'
  if (p.notStarted) return '未开始'
  if (p.expired) return '已结束'
  return p.remain > 0 ? '可参加' : '次数用完'
}
function categoryTag(p) {
  const s = takeState(p)
  return s === '可参加' ? 'success' : (s === '进行中' ? 'warning' : 'info')
}
function canStart(p) { return !p.notStarted && !p.expired && p.remain > 0 }
function startHint(p) {
  if (p.notStarted) return '考试尚未开始：' + fmt(p.startTime)
  if (p.expired) return '考试已结束'
  return '考试次数已用完'
}
function isAnswer(a, key) {
  if (a.type === 2 || a.type === 3) return false
  return String(a.correctAnswer || '').toUpperCase().includes(key.toUpperCase())
}
function showAnswer(a, raw) {
  if (!raw) return '未作答'
  if (a.type === 2) return raw === 'T' ? '正确' : '错误'
  return raw
}

async function loadCategories() {
  try { const r = await request.get('/exam/take/categories'); categories.value = r.data || [] }
  catch (e) { categories.value = [] }
}
async function loadTake() {
  loading.value = true
  try {
    const res = await request.get('/exam/take/list')
    takeList.value = res.data || []
  } finally { loading.value = false }
}
async function loadRecords() {
  recLoading.value = true
  try {
    const res = await request.get('/exam/take/records', {
      params: { pageNum: recPageNum.value, pageSize: 10, status: recStatus.value }
    })
    records.value = res.data.records || []
    recTotal.value = res.data.total || 0
  } finally { recLoading.value = false }
}
function onTabChange(name) { if (name === 'record') loadRecords(); else loadTake() }

function fillAnswers(questions) {
  Object.keys(answers).forEach(k => delete answers[k])
  Object.keys(multi).forEach(k => delete multi[k])
  questions.forEach(q => {
    const raw = q.userAnswer || ''
    if (q.type === 1) {
      multi[q.id] = raw.toUpperCase().split('').filter(Boolean)
      answers[q.id] = raw.toUpperCase()
    } else {
      answers[q.id] = raw
    }
  })
}
function syncMulti(id) {
  answers[id] = [...(multi[id] || [])].map(k => k.toUpperCase()).sort().join('')
}
function payload() {
  const out = {}
  if (!exam.value) return out
  exam.value.questions.forEach(q => {
    if (q.type === 1) syncMulti(q.id)
    out[q.id] = answers[q.id] || ''
  })
  return out
}

function startTimer() {
  stopTimer()
  timer = setInterval(() => {
    remainSeconds.value -= 1
    if (remainSeconds.value <= 0) {
      stopTimer()
      ElMessage.warning('考试时间已到，系统自动交卷')
      doSubmit('timeout')
    }
  }, 1000)
  autoSave = setInterval(() => { saveNow(true) }, 30000)
}
function stopTimer() {
  if (timer) { clearInterval(timer); timer = null }
  if (autoSave) { clearInterval(autoSave); autoSave = null }
}

async function start(p) {
  starting.value = true
  try {
    const res = await request.post(`/exam/take/${p.id}/start`)
    applyExam(res.data)
  } finally { starting.value = false }
}
async function resume(p) {
  const res = await request.post(`/exam/take/${p.id}/start`)
  applyExam(res.data)
}
function applyExam(view) {
  exam.value = view
  fillAnswers(view.questions || [])
  remainSeconds.value = view.remainSeconds || 0
  startTimer()
  window.scrollTo({ top: 0 })
}

async function saveNow(silent = false) {
  if (!exam.value) return
  saving.value = true
  try {
    await request.post(`/exam/take/${exam.value.recordId}/save`, { answers: payload() })
    if (!silent) ElMessage.success('已暂存')
  } finally { saving.value = false }
}
async function confirmSubmit() {
  const unanswered = exam.value.questions.length - answeredCount.value
  const tip = unanswered > 0 ? `还有 ${unanswered} 题未作答，确认交卷？` : '确认交卷？交卷后不可修改'
  await ElMessageBox.confirm(tip, '交卷确认', { type: 'warning' })
  await doSubmit('manual')
}
async function doSubmit() {
  saving.value = true
  try {
    stopTimer()
    const res = await request.post(`/exam/take/${exam.value.recordId}/submit`, { answers: payload() })
    exam.value = null
    result.value = res.data
    resultVisible.value = true
    ElMessage.success('交卷成功')
    loadTake(); loadRecords()
  } finally { saving.value = false }
}
async function openResult(recordId) {
  const res = await request.get('/exam/take/records/' + recordId)
  result.value = res.data
  resultVisible.value = true
}
function backToList() {
  ElMessageBox.confirm('交卷前离开不会提交本次答案（已暂存部分会保留），确认返回？', '提示', { type: 'warning' })
    .then(() => { stopTimer(); exam.value = null; loadTake() })
    .catch(() => {})
}

onMounted(() => { loadTake(); loadCategories(); loadRecords() })
onUnmounted(stopTimer)
</script>

<style scoped>
.take-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(340px, 1fr)); gap: 14px; }
.take-card :deep(.el-card__header) { padding: 12px 16px; }
.take-head { display: flex; justify-content: space-between; align-items: center; gap: 10px; }
.take-title { font-weight: 600; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.take-meta { font-size: 13px; line-height: 1.9; color: var(--el-text-color-regular); }
.take-desc { overflow: hidden; text-overflow: ellipsis; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; }
.take-best { margin-top: 4px; }
.take-best b { color: var(--el-color-primary); font-size: 16px; }

.exam-wrap { max-width: 900px; margin: 0 auto; }
.exam-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 16px;
  padding-bottom: 12px; border-bottom: 1px solid var(--el-border-color-lighter); flex-wrap: wrap; }
.exam-title { font-size: 18px; font-weight: 700; }
.exam-head-right { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; }
.count-down { display: flex; align-items: center; gap: 6px; font-size: 20px; font-weight: 700;
  color: var(--el-color-primary); font-variant-numeric: tabular-nums; }
.count-down.is-danger { color: var(--el-color-danger); }
.exam-desc { margin: 12px 0; padding: 10px 12px; background: var(--el-fill-color-light);
  border-radius: 8px; font-size: 13px; color: var(--el-text-color-regular); }
.exam-q { padding: 14px 0; border-bottom: 1px dashed var(--el-border-color-lighter); }
.exam-q-title { font-size: 14px; font-weight: 600; line-height: 1.7; margin-bottom: 10px; }
.q-no { margin-right: 4px; }
.opt-group { display: flex; flex-direction: column; gap: 6px; }
.opt-item { height: auto; margin-right: 0; white-space: normal; line-height: 1.6; }
.exam-foot { display: flex; justify-content: center; gap: 16px; padding: 20px 0 8px; }

.score-banner { display: flex; align-items: center; gap: 20px; padding: 16px; border-radius: 10px; margin-bottom: 12px; }
.score-banner.is-pass { background: var(--el-color-success-light-9); }
.score-banner.is-fail { background: var(--el-color-danger-light-9); }
.score-num { font-size: 32px; font-weight: 700; color: var(--el-color-primary); }
.score-total { font-size: 15px; color: var(--el-text-color-secondary); font-weight: 400; }
.score-tag { display: flex; flex-direction: column; gap: 6px; }
.detail-opt { font-size: 13px; color: var(--el-text-color-regular); line-height: 1.9; }
.detail-opt.is-answer { color: var(--el-color-success); font-weight: 600; }
</style>
