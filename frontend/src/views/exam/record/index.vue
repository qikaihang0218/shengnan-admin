<template>
  <div class="page-card">
    <el-tabs v-model="tab">
      <el-tab-pane label="成绩记录" name="list">
        <div class="toolbar">
          <el-select v-model="query.paperId" placeholder="考试" clearable filterable style="width:220px" @change="reload">
            <el-option v-for="p in papers" :key="p.id" :label="p.title" :value="p.id" />
          </el-select>
          <el-select v-model="query.status" placeholder="状态" clearable style="width:110px" @change="reload">
            <el-option label="进行中" :value="0" />
            <el-option label="已交卷" :value="1" />
          </el-select>
          <el-select v-model="query.passFlag" placeholder="结果" clearable style="width:110px" @change="reload">
            <el-option label="通过" :value="1" />
            <el-option label="未通过" :value="0" />
          </el-select>
          <el-input v-model="query.keyword" placeholder="姓名/账号/考试名称" clearable style="width:200px" @keyup.enter="reload" />
          <el-button @click="reload">查询</el-button>
          <el-button @click="load">刷新</el-button>
        </div>

        <div class="table-wrap">
          <el-table :data="list" v-loading="loading" border stripe size="small">
            <el-table-column prop="paperTitle" label="考试名称" min-width="190" show-overflow-tooltip />
            <el-table-column label="考生" width="150" show-overflow-tooltip>
              <template #default="{ row }">{{ row.displayName || row.accountName }}（{{ row.accountName }}）</template>
            </el-table-column>
            <el-table-column prop="deptName" label="部门" width="120" show-overflow-tooltip>
              <template #default="{ row }">{{ row.deptName || '-' }}</template>
            </el-table-column>
            <el-table-column prop="attemptNo" label="次" width="50" align="center" />
            <el-table-column label="得分" width="95" align="center">
              <template #default="{ row }">
                <b :class="passClass(row)">{{ row.status === 1 ? row.score : '-' }}</b>
                <span class="text-muted"> / {{ row.totalScore }}</span>
              </template>
            </el-table-column>
            <el-table-column label="结果" width="78" align="center">
              <template #default="{ row }">
                <el-tag v-if="row.status === 1" size="small" :type="row.passFlag === 1 ? 'success' : 'danger'">
                  {{ row.passFlag === 1 ? '通过' : '未通过' }}
                </el-tag>
                <el-tag v-else size="small" type="warning">进行中</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="正确率" width="110" align="center">
              <template #default="{ row }">
                <el-progress v-if="row.status === 1 && row.totalAnswered" :percentage="rate(row)" :stroke-width="10"
                             :status="rate(row) >= 60 ? 'success' : 'exception'" />
                <span v-else class="text-muted">-</span>
              </template>
            </el-table-column>
            <el-table-column label="用时" width="85" align="center">
              <template #default="{ row }">{{ usedText(row.usedSeconds) }}</template>
            </el-table-column>
            <el-table-column label="交卷方式" width="85" align="center">
              <template #default="{ row }">{{ submitText(row.submitType) }}</template>
            </el-table-column>
            <el-table-column label="交卷时间" width="150">
              <template #default="{ row }">{{ fmt(row.submitTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="120" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" size="small" :disabled="row.status !== 1" @click="openDetail(row)">解析</el-button>
                <el-button v-if="store.hasPerm('exam:record:delete')" link type="danger" size="small" @click="remove(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </div>
        <div class="pagination">
          <el-pagination background layout="total, prev, pager, next" :total="total"
                         v-model:current-page="pageNum" :page-size="10" @current-change="load" />
        </div>
      </el-tab-pane>

      <el-tab-pane v-if="store.hasPerm('exam:record:stat')" label="统计报表" name="stat">
        <div class="toolbar">
          <el-select v-model="statPaperId" placeholder="全部已交卷记录" clearable filterable style="width:240px" @change="loadStat">
            <el-option v-for="p in papers" :key="p.id" :label="p.title" :value="p.id" />
          </el-select>
          <el-button @click="loadStat">刷新</el-button>
        </div>
        <div v-loading="statLoading">
          <el-row :gutter="12">
            <el-col v-for="c in statCards" :key="c.label" :xs="12" :sm="8" :md="4">
              <div class="stat-card">
                <div class="stat-value">{{ c.value }}</div>
                <div class="text-muted">{{ c.label }}</div>
              </div>
            </el-col>
          </el-row>

          <div class="log-title">分数段分布</div>
          <div class="seg-wrap">
            <div v-for="s in stat.segments || []" :key="s.label" class="seg-item">
              <div class="seg-label">{{ s.label }}</div>
              <div class="seg-bar-wrap">
                <div class="seg-bar" :style="{ width: segWidth(s.count) + '%' }"></div>
              </div>
              <div class="seg-count">{{ s.count }} 人</div>
            </div>
            <el-empty v-if="!stat.segments || !stat.segments.length || !stat.attempts" description="暂无已交卷数据" />
          </div>

          <template v-if="statPaperId && (stat.questions || []).length">
            <div class="log-title">每题答对率</div>
            <el-table :data="questionStat" border stripe size="small">
              <el-table-column prop="sortNo" label="题号" width="60" align="center" />
              <el-table-column prop="content" label="题干" min-width="260" show-overflow-tooltip />
              <el-table-column label="题型" width="70" align="center">
                <template #default="{ row }">{{ typeLabel(row.type) }}</template>
              </el-table-column>
              <el-table-column prop="total" label="作答数" width="80" align="center" />
              <el-table-column prop="rightCount" label="答对数" width="80" align="center" />
              <el-table-column label="答对率" width="180" align="center">
                <template #default="{ row }">
                  <el-progress :percentage="row.percent" :stroke-width="12" :status="progressStatus(row.percent)" />
                </template>
              </el-table-column>
              <el-table-column prop="avgScore" label="平均分" width="85" align="center" />
            </el-table>
          </template>
        </div>
      </el-tab-pane>
    </el-tabs>

    <el-drawer v-model="detailVisible" :title="detailTitle" size="680px">
      <div v-if="detail.record">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="考生">{{ detail.record.displayName || detail.record.accountName }}</el-descriptions-item>
          <el-descriptions-item label="账号">{{ detail.record.accountName }}</el-descriptions-item>
          <el-descriptions-item label="部门">{{ detail.record.deptName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="第几次">{{ detail.record.attemptNo }}</el-descriptions-item>
          <el-descriptions-item label="得分">
            <b :class="passClass(detail.record)">{{ detail.record.score }}</b> / {{ detail.record.totalScore }}
          </el-descriptions-item>
          <el-descriptions-item label="结果">
            <el-tag size="small" :type="detail.record.passFlag === 1 ? 'success' : 'danger'">
              {{ detail.record.passFlag === 1 ? '通过' : '未通过' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="开始时间">{{ fmt(detail.record.startTime) }}</el-descriptions-item>
          <el-descriptions-item label="交卷时间">{{ fmt(detail.record.submitTime) }}</el-descriptions-item>
          <el-descriptions-item label="用时">{{ usedText(detail.record.usedSeconds) }}</el-descriptions-item>
          <el-descriptions-item label="交卷方式">{{ submitText(detail.record.submitType) }}</el-descriptions-item>
          <el-descriptions-item label="答对/总题数" :span="2">{{ detail.rightCount }} / {{ (detail.answers || []).length }}</el-descriptions-item>
        </el-descriptions>
        <div v-for="a in detail.answers || []" :key="a.sortNo" class="detail-q">
          <div class="detail-q-title">
            <el-tag size="small" :type="a.rightFlag === 1 ? 'success' : 'danger'">{{ a.rightFlag === 1 ? '正确' : '错误' }}</el-tag>
            <span class="q-no">{{ a.sortNo }}.</span>
            {{ a.content }}
            <el-tag size="small" effect="plain">{{ typeLabel(a.type) }} · 得分 {{ a.gotScore }}/{{ a.score }}</el-tag>
          </div>
          <div v-for="o in a.options" :key="o.key" class="detail-opt" :class="{ 'is-answer': isAnswer(a, o.key) }">
            {{ o.key }}. {{ o.text }}
          </div>
          <div class="text-muted">考生答案：{{ showAnswer(a, a.userAnswer) }}</div>
          <div class="text-muted">正确答案：{{ showAnswer(a, a.correctAnswer) }}</div>
          <div v-if="a.analysis" class="text-muted">解析：{{ a.analysis }}</div>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { reactive, ref, computed, watch, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../../../utils/request'
import { useUserStore } from '../../../store/user'

const store = useUserStore()
const TYPES = { 0: '单选', 1: '多选', 2: '判断', 3: '填空' }

const tab = ref('list')
const loading = ref(false), statLoading = ref(false)
const list = ref([]), total = ref(0), pageNum = ref(1)
const papers = ref([])
const query = reactive({ paperId: null, status: null, passFlag: null, keyword: '' })

const stat = ref({}), statPaperId = ref(null), questionStat = ref([])
const detailVisible = ref(false), detail = ref({}), detailTitle = ref('成绩解析')

const statCards = computed(() => [
  { label: '交卷人次', value: stat.value.attempts ?? 0 },
  { label: '参考人数', value: stat.value.people ?? 0 },
  { label: '平均分', value: stat.value.avgScore ?? 0 },
  { label: '最高分', value: stat.value.maxScore ?? 0 },
  { label: '最低分', value: stat.value.minScore ?? 0 },
  { label: '通过率', value: (stat.value.passRate ?? 0) + '%' }
])

function typeLabel(v) { return TYPES[v] || '-' }
function fmt(v) { return v ? String(v).replace('T', ' ').slice(0, 19) : '-' }
function submitText(v) { return v === 'timeout' ? '超时自动' : (v === 'manual' ? '手动' : '-') }
function usedText(v) {
  if (!v) return '-'
  const m = Math.floor(v / 60)
  return m >= 60 ? `${Math.floor(m / 60)} 时 ${m % 60} 分` : `${m} 分 ${v % 60} 秒`
}
function passClass(row) { return row.passFlag === 1 ? 'score-pass' : 'score-fail' }
function rate(row) {
  if (!row.totalAnswered) return 0
  return Math.round((row.rightCount || 0) * 100 / row.totalAnswered)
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
function segWidth(count) {
  const max = Math.max(1, ...(stat.value.segments || []).map(s => s.count))
  return Math.round(count * 100 / max)
}
function progressStatus(p) { return p >= 80 ? 'success' : (p < 40 ? 'exception' : '') }

async function loadPapers() {
  try {
    const r = await request.get('/exam/paper/options')
    papers.value = r.data || []
  } catch (e) {
    const r = await request.get('/exam/paper/list', { params: { pageNum: 1, pageSize: 200 } })
    papers.value = (r.data.records || []).map(p => ({ id: p.id, title: p.title }))
  }
}
async function load() {
  loading.value = true
  try {
    const res = await request.get('/exam/record/list', {
      params: { pageNum: pageNum.value, pageSize: 10, ...query }
    })
    list.value = res.data.records || []
    total.value = res.data.total || 0
  } finally { loading.value = false }
}
function reload() { pageNum.value = 1; load() }

async function loadStat() {
  statLoading.value = true
  try {
    const res = await request.get('/exam/record/stat', { params: { paperId: statPaperId.value } })
    stat.value = res.data || {}
    await buildQuestionStat()
  } finally { statLoading.value = false }
}
async function buildQuestionStat() {
  const rows = stat.value.questions || []
  if (!statPaperId.value || !rows.length) { questionStat.value = []; return }
  const res = await request.get('/exam/paper/' + statPaperId.value)
  const qs = res.data.questions || []
  questionStat.value = rows.map(r => {
    const idx = qs.findIndex(x => x.id === r.questionId)
    const q = idx >= 0 ? qs[idx] : {}
    const total = Number(r.total) || 0
    return {
      ...r,
      sortNo: idx >= 0 ? idx + 1 : 0,
      content: q.content || '(题目已删除)',
      type: q.type,
      total,
      rightCount: Number(r.rightCount) || 0,
      percent: total ? Math.round(Number(r.rightCount) * 100 / total) : 0,
      avgScore: r.avgScore
    }
  })
}
watch(tab, v => { if (v === 'stat' && !stat.value.attempts && stat.value.attempts !== 0) loadStat() })

async function openDetail(row) {
  const res = await request.get('/exam/record/' + row.id)
  detail.value = res.data
  detailTitle.value = '成绩解析 · ' + (row.displayName || row.accountName)
  detailVisible.value = true
}
async function remove(row) {
  await ElMessageBox.confirm('确认删除该考试记录？答题明细将一并删除', '提示', { type: 'warning' })
  await request.delete('/exam/record/' + row.id)
  ElMessage.success('已删除'); load()
}

onMounted(() => { load(); loadPapers() })
</script>

<style scoped>
.stat-card { background: var(--el-fill-color-light); border-radius: 10px; padding: 14px; text-align: center; margin-bottom: 12px; }
.stat-value { font-size: 22px; font-weight: 700; color: var(--el-color-primary); }
.log-title { font-size: 14px; font-weight: 600; margin: 16px 0 10px; }
.seg-wrap { display: flex; flex-direction: column; gap: 8px; max-width: 640px; }
.seg-item { display: flex; align-items: center; gap: 10px; }
.seg-label { width: 70px; font-size: 13px; color: var(--el-text-color-secondary); text-align: right; }
.seg-bar-wrap { flex: 1; background: var(--el-fill-color-light); border-radius: 4px; height: 16px; overflow: hidden; }
.seg-bar { height: 100%; background: var(--el-color-primary); transition: width .3s; }
.seg-count { width: 50px; font-size: 13px; }
.score-pass { color: var(--el-color-success); }
.score-fail { color: var(--el-color-danger); }
.detail-q { padding: 12px 0; border-bottom: 1px dashed var(--el-border-color-lighter); }
.detail-q-title { font-size: 13px; font-weight: 600; line-height: 1.7; margin-bottom: 6px; }
.q-no { margin-right: 4px; }
.detail-opt { font-size: 13px; color: var(--el-text-color-regular); line-height: 1.9; }
.detail-opt.is-answer { color: var(--el-color-success); font-weight: 600; }
</style>
