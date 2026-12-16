<template>
  <div class="page-card">
    <div class="toolbar">
      <el-button v-if="store.hasPerm('exam:paper:create')" type="primary" @click="openCreate">新建试卷</el-button>
      <el-select v-model="query.status" placeholder="状态" clearable style="width:110px" @change="reload">
        <el-option label="草稿" :value="0" />
        <el-option label="已发布" :value="1" />
        <el-option label="已结束" :value="2" />
      </el-select>
      <el-select v-model="query.category" placeholder="科目" clearable style="width:140px" @change="reload">
        <el-option v-for="c in categories" :key="c.itemValue" :label="c.itemLabel" :value="c.itemValue" />
      </el-select>
      <el-input v-model="query.keyword" placeholder="搜索试卷名称" clearable style="width:200px" @keyup.enter="reload" />
      <el-button @click="reload">查询</el-button>
      <el-button @click="load">刷新</el-button>
    </div>

    <div class="table-wrap">
      <el-table :data="list" v-loading="loading" border stripe size="small">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="title" label="试卷名称" min-width="200" show-overflow-tooltip />
        <el-table-column label="科目" width="100" align="center">
          <template #default="{ row }">{{ categoryLabel(row.category) }}</template>
        </el-table-column>
        <el-table-column label="题数/总分" width="95" align="center">
          <template #default="{ row }">{{ row.questionCount }} 题 / {{ row.totalScore }} 分</template>
        </el-table-column>
        <el-table-column prop="passScore" label="及格分" width="70" align="center" />
        <el-table-column label="时长" width="70" align="center">
          <template #default="{ row }">{{ row.duration }} 分</template>
        </el-table-column>
        <el-table-column prop="allowAttempts" label="次数" width="60" align="center" />
        <el-table-column label="考试窗口" width="290">
          <template #default="{ row }">{{ fmt(row.startTime) }} ~ {{ fmt(row.endTime) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="statusTag(row.status)">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row)">详情</el-button>
            <el-dropdown trigger="click" style="margin-left:8px">
              <el-button link type="primary" size="small">更多</el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item v-if="canEdit(row)" @click="openEdit(row)">编辑</el-dropdown-item>
                  <el-dropdown-item v-if="store.hasPerm('exam:paper:publish') && row.status !== 1" @click="doPublish(row)">发布</el-dropdown-item>
                  <el-dropdown-item v-if="store.hasPerm('exam:paper:publish') && row.status === 1" @click="doRevoke(row)">撤回</el-dropdown-item>
                  <el-dropdown-item v-if="store.hasPerm('exam:paper:publish') && row.status === 1" @click="doFinish(row)">结束考试</el-dropdown-item>
                  <el-dropdown-item v-if="store.hasPerm('exam:paper:delete')" divided @click="remove(row)">删除</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
        </el-table-column>
      </el-table>
    </div>
    <div class="pagination">
      <el-pagination background layout="total, prev, pager, next" :total="total"
                     v-model:current-page="pageNum" :page-size="10" @current-change="load" />
    </div>

    <!-- 新建 / 编辑 -->
    <el-dialog v-model="dialogVisible" :title="editId ? '编辑试卷' : '新建试卷'" width="920px" top="6vh">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="试卷名称" prop="title">
              <el-input v-model="form.title" placeholder="如：2026 年安全生产知识考试" maxlength="200" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="科目">
              <el-select v-model="form.category" placeholder="请选择" clearable style="width:100%">
                <el-option v-for="c in categories" :key="c.itemValue" :label="c.itemLabel" :value="c.itemValue" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="及格分" prop="passScore">
              <el-input-number v-model="form.passScore" :min="0" :max="1000" style="width:100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="16">
          <el-col :span="6">
            <el-form-item label="时长(分)">
              <el-input-number v-model="form.duration" :min="1" :max="600" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="允许次数">
              <el-input-number v-model="form.allowAttempts" :min="1" :max="10" style="width:100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="考试窗口">
              <el-date-picker v-model="timeRange" type="datetimerange" value-format="YYYY-MM-DD HH:mm:ss"
                              start-placeholder="开始时间" end-placeholder="结束时间" style="width:100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="试卷说明">
          <el-input v-model="form.description" type="textarea" :rows="2" placeholder="选填，考生端会展示" />
        </el-form-item>

        <el-form-item label="参考范围">
          <div style="width:100%">
            <div class="section-tip">选择部门（含下级部门）或直接指定人员，发布后范围内账号才能参加考试</div>
            <el-row :gutter="12">
              <el-col :span="12">
                <div class="box-title">部门</div>
                <div class="tree-box">
                  <el-tree ref="deptTreeRef" :data="deptTree" show-checkbox node-key="id"
                           :props="{ label: 'deptName', children: 'children' }"
                           :default-checked-keys="deptIds" @check="syncTargets" />
                </div>
              </el-col>
              <el-col :span="12">
                <div class="box-title">人员</div>
                <el-select v-model="accountIds" multiple filterable placeholder="可多选人员"
                           style="width:100%" @change="syncTargets">
                  <el-option v-for="a in accounts" :key="a.id"
                             :label="(a.displayName || a.username) + ' (' + a.username + ')'" :value="a.id" />
                </el-select>
              </el-col>
            </el-row>
          </div>
        </el-form-item>

        <el-form-item label="选题" prop="questionIds">
          <div style="width:100%">
            <div class="picker-bar">
              <el-select v-model="pickCategory" placeholder="科目" clearable size="small" style="width:130px" @change="loadQuestions">
                <el-option v-for="c in categories" :key="c.itemValue" :label="c.itemLabel" :value="c.itemValue" />
              </el-select>
              <el-select v-model="pickType" placeholder="题型" clearable size="small" style="width:110px" @change="loadQuestions">
                <el-option v-for="t in TYPES" :key="t.value" :label="t.label" :value="t.value" />
              </el-select>
              <el-input v-model="pickKeyword" placeholder="搜索题干" clearable size="small" style="width:180px" @keyup.enter="loadQuestions" />
              <el-button size="small" @click="loadQuestions">查询</el-button>
              <span class="text-muted">已选 {{ selected.length }} 题，总分 {{ totalScore }}</span>
            </div>
            <el-table ref="questionTableRef" :data="questions" v-loading="questionLoading" border stripe
                      size="small" height="240" @selection-change="onSelectChange">
              <el-table-column type="selection" width="42" />
              <el-table-column prop="content" label="题干" min-width="240" show-overflow-tooltip />
              <el-table-column label="题型" width="70" align="center">
                <template #default="{ row }">{{ typeLabel(row.type) }}</template>
              </el-table-column>
              <el-table-column label="难度" width="70" align="center">
                <template #default="{ row }">{{ diffLabel(row.difficulty) }}</template>
              </el-table-column>
              <el-table-column prop="score" label="默认分值" width="80" align="center" />
            </el-table>
            <div v-if="selected.length" class="score-box">
              <div class="box-title">单题分值（可覆盖题库默认分值）</div>
              <el-table :data="selected" border size="small" height="150">
                <el-table-column type="index" label="#" width="50" />
                <el-table-column prop="content" label="题干" min-width="240" show-overflow-tooltip />
                <el-table-column label="分值" width="120" align="center">
                  <template #default="{ row }">
                    <el-input-number v-model="scores[row.id]" :min="1" :max="100" size="small" controls-position="right" />
                  </template>
                </el-table-column>
              </el-table>
            </div>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存草稿</el-button>
        <el-button v-if="store.hasPerm('exam:paper:publish')" type="success" :loading="saving" @click="submit(true)">保存并发布</el-button>
      </template>
    </el-dialog>

    <!-- 详情 -->
    <el-drawer v-model="detailVisible" :title="detailTitle" size="640px">
      <div v-if="detail.paper">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="科目">{{ categoryLabel(detail.paper.category) }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag size="small" :type="statusTag(detail.paper.status)">{{ statusLabel(detail.paper.status) }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="总分">{{ detail.paper.totalScore }}</el-descriptions-item>
          <el-descriptions-item label="及格分">{{ detail.paper.passScore }}</el-descriptions-item>
          <el-descriptions-item label="时长">{{ detail.paper.duration }} 分钟</el-descriptions-item>
          <el-descriptions-item label="允许次数">{{ detail.paper.allowAttempts }}</el-descriptions-item>
          <el-descriptions-item label="开始时间">{{ fmt(detail.paper.startTime) }}</el-descriptions-item>
          <el-descriptions-item label="结束时间">{{ fmt(detail.paper.endTime) }}</el-descriptions-item>
          <el-descriptions-item label="参考范围" :span="2">
            <el-tag v-for="t in detail.targets" :key="t.type + '-' + t.id" size="small" style="margin-right:6px">
              {{ t.type === 'dept' ? '部门' : '人员' }}：{{ t.name }}
            </el-tag>
            <span v-if="!detail.targets || !detail.targets.length" class="text-muted">未设置</span>
          </el-descriptions-item>
          <el-descriptions-item label="试卷说明" :span="2">{{ detail.paper.description || '-' }}</el-descriptions-item>
        </el-descriptions>
        <div class="log-title">题目（{{ detail.questions ? detail.questions.length : 0 }} 题）</div>
        <div v-for="(q, i) in detail.questions" :key="q.id" class="detail-q">
          <div class="detail-q-title">{{ i + 1 }}. {{ q.content }}
            <el-tag size="small" effect="plain">{{ typeLabel(q.type) }} · {{ q.score }} 分</el-tag>
          </div>
          <div v-for="o in optionsOf(q)" :key="o.key" class="detail-opt" :class="{ 'is-answer': isAnswer(q, o.key) }">
            {{ o.key }}. {{ o.text }}
          </div>
          <div class="text-muted">答案：{{ q.type === 2 ? (q.answer === 'T' ? '正确' : '错误') : q.answer }}</div>
        </div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { reactive, ref, computed, onMounted, nextTick } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../../../utils/request'
import { useUserStore } from '../../../store/user'

const store = useUserStore()
const TYPES = [{ value: 0, label: '单选' }, { value: 1, label: '多选' }, { value: 2, label: '判断' }, { value: 3, label: '填空' }]
const DIFFICULTIES = ['简单', '中等', '困难']

const loading = ref(false), saving = ref(false)
const list = ref([]), total = ref(0), pageNum = ref(1)
const categories = ref([])
const query = reactive({ status: null, category: '', keyword: '' })

const dialogVisible = ref(false), editId = ref(null), formRef = ref()
const rules = {
  title: [{ required: true, message: '请输入试卷名称', trigger: 'blur' }],
  questionIds: [{
    validator: (rule, value, callback) => (selected.value.length ? callback() : callback(new Error('请至少选择一道题目'))),
    trigger: 'change'
  }]
}
function emptyForm() {
  return { title: '', description: '', category: '', passScore: 60, duration: 60, allowAttempts: 1 }
}
const form = reactive(emptyForm())
const timeRange = ref([])
const deptTree = ref([]), accounts = ref([])
const deptTreeRef = ref(), questionTableRef = ref()
const deptIds = ref([]), accountIds = ref([])
const targets = ref([])

const questions = ref([]), questionLoading = ref(false)
const pickCategory = ref(''), pickType = ref(null), pickKeyword = ref('')
const selected = ref([]), scores = reactive({})

const detailVisible = ref(false), detail = ref({}), detailTitle = ref('试卷详情')

const totalScore = computed(() => selected.value.reduce((sum, q) => sum + (scores[q.id] || 0), 0))

function typeLabel(v) { return TYPES.find(t => t.value === v)?.label || '-' }
function diffLabel(v) { return DIFFICULTIES[v] || '-' }
function categoryLabel(v) { return categories.value.find(c => c.itemValue === v)?.itemLabel || v || '-' }
function statusLabel(v) { return ['草稿', '已发布', '已结束'][v] || '-' }
function statusTag(v) { return ['info', 'success', 'warning'][v] || 'info' }
function fmt(v) { return v ? String(v).replace('T', ' ').slice(0, 19) : '-' }
function optionsOf(q) {
  if (!q.options) return []
  try { return JSON.parse(q.options) || [] } catch (e) { return [] }
}
function isAnswer(q, key) {
  if (q.type === 2 || q.type === 3) return false
  return String(q.answer || '').toUpperCase().includes(key.toUpperCase())
}
function canEdit(row) { return store.hasPerm('exam:paper:update') && row.status !== 2 }

async function load() {
  loading.value = true
  try {
    const res = await request.get('/exam/paper/list', {
      params: { pageNum: pageNum.value, pageSize: 10, ...query }
    })
    list.value = res.data.records || []
    total.value = res.data.total || 0
  } finally { loading.value = false }
}
function reload() { pageNum.value = 1; load() }

async function loadCategories() {
  try { const r = await request.get('/exam/take/categories'); categories.value = r.data || [] }
  catch (e) { categories.value = [] }
}
async function loadScope() {
  try { const r = await request.get('/department/tree'); deptTree.value = r.data || [] }
  catch (e) { deptTree.value = [] }
  try {
    const r = await request.get('/account/list', { params: { pageNum: 1, pageSize: 500 } })
    accounts.value = r.data.records || []
  } catch (e) { accounts.value = [] }
}
async function loadQuestions() {
  questionLoading.value = true
  try {
    const res = await request.get('/exam/question/list', {
      params: { pageNum: 1, pageSize: 200, isEnabled: 1, category: pickCategory.value, type: pickType.value, keyword: pickKeyword.value }
    })
    questions.value = res.data.records || []
    await nextTick()
    questions.value.forEach(q => {
      const hit = selected.value.find(s => s.id === q.id)
      if (hit) questionTableRef.value?.toggleRowSelection(q, true)
    })
  } finally { questionLoading.value = false }
}
function onSelectChange(rows) {
  const visible = questions.value.map(q => q.id)
  const kept = selected.value.filter(q => !visible.includes(q.id))
  selected.value = [...kept, ...rows]
  rows.forEach(q => { if (!scores[q.id]) scores[q.id] = q.score || 5 })
}
function syncTargets() {
  const checked = deptTreeRef.value ? deptTreeRef.value.getCheckedKeys() : []
  deptIds.value = checked
  targets.value = [
    ...checked.map(id => ({ type: 'dept', id })),
    ...accountIds.value.map(id => ({ type: 'account', id }))
  ]
}

function resetForm() {
  Object.assign(form, emptyForm())
  timeRange.value = []
  deptIds.value = []
  accountIds.value = []
  targets.value = []
  selected.value = []
  Object.keys(scores).forEach(k => delete scores[k])
  editId.value = null
  nextTick(() => {
    deptTreeRef.value?.setCheckedKeys([])
    questionTableRef.value?.clearSelection()
    formRef.value?.clearValidate()
  })
}
function openCreate() {
  resetForm()
  dialogVisible.value = true
  loadQuestions()
}
async function openEdit(row) {
  resetForm()
  const res = await request.get('/exam/paper/' + row.id)
  const p = res.data.paper
  Object.assign(form, {
    title: p.title, description: p.description || '', category: p.category || '',
    passScore: p.passScore, duration: p.duration, allowAttempts: p.allowAttempts
  })
  timeRange.value = p.startTime && p.endTime ? [fmt(p.startTime), fmt(p.endTime)] : []
  const ts = res.data.targets || []
  deptIds.value = ts.filter(t => t.type === 'dept').map(t => t.id)
  accountIds.value = ts.filter(t => t.type === 'account').map(t => t.id)
  const qs = res.data.questions || []
  const paperScores = (p.questionScores || '').split(',').map(s => parseInt(s, 10))
  qs.forEach((q, i) => { scores[q.id] = paperScores[i] || q.score || 5 })
  selected.value = qs
  editId.value = row.id
  dialogVisible.value = true
  await loadQuestions()
  await nextTick()
  deptTreeRef.value?.setCheckedKeys(deptIds.value)
  questions.value.forEach(q => {
    if (selected.value.find(s => s.id === q.id)) questionTableRef.value?.toggleRowSelection(q, true)
  })
}

async function submit(publish = false) {
  await formRef.value.validate()
  if (!selected.value.length) { ElMessage.warning('请至少选择一道题目'); return }
  syncTargets()
  saving.value = true
  try {
    const payload = {
      id: editId.value || undefined,
      title: form.title,
      description: form.description,
      category: form.category || null,
      passScore: form.passScore,
      duration: form.duration,
      allowAttempts: form.allowAttempts,
      startTime: timeRange.value?.[0] || null,
      endTime: timeRange.value?.[1] || null,
      questionIds: selected.value.map(q => q.id),
      questionScores: selected.value.reduce((acc, q) => {
        acc[q.id] = scores[q.id] || q.score || 5
        return acc
      }, {}),
      targets: targets.value
    }
    let id = editId.value
    if (editId.value) await request.put('/exam/paper', payload)
    else id = (await request.post('/exam/paper', payload)).data
    if (publish) {
      if (!targets.value.length) { ElMessage.warning('发布前请指定参考部门或人员'); return }
      await request.post(`/exam/paper/${id}/publish`, { targets: targets.value })
      ElMessage.success('已发布')
    } else {
      ElMessage.success('保存成功')
    }
    dialogVisible.value = false
    load()
  } finally { saving.value = false }
}

async function doPublish(row) {
  await ElMessageBox.confirm('确认发布该试卷？发布后范围内账号即可参加考试', '提示', { type: 'warning' })
  await request.post(`/exam/paper/${row.id}/publish`)
  ElMessage.success('已发布'); load()
}
async function doRevoke(row) {
  await ElMessageBox.confirm('确认撤回？撤回后考生将无法进入本场考试', '提示', { type: 'warning' })
  await request.post(`/exam/paper/${row.id}/revoke`)
  ElMessage.success('已撤回'); load()
}
async function doFinish(row) {
  await ElMessageBox.confirm('确认结束该考试？结束后不可再作答、不可编辑', '提示', { type: 'warning' })
  await request.post(`/exam/paper/${row.id}/finish`)
  ElMessage.success('已结束'); load()
}
async function remove(row) {
  await ElMessageBox.confirm('确认删除试卷「' + row.title + '」？', '提示', { type: 'warning' })
  await request.delete('/exam/paper/' + row.id)
  ElMessage.success('已删除'); load()
}
async function openDetail(row) {
  const res = await request.get('/exam/paper/' + row.id)
  detail.value = res.data
  detailTitle.value = row.title
  detailVisible.value = true
}

onMounted(() => { load(); loadCategories(); loadScope() })
</script>

<style scoped>
.picker-bar { display: flex; gap: 8px; align-items: center; flex-wrap: wrap; margin-bottom: 8px; }
.section-tip { font-size: 12px; color: var(--el-text-color-secondary); margin-bottom: 6px; }
.box-title { font-size: 13px; font-weight: 600; margin-bottom: 6px; }
.tree-box { height: 180px; overflow: auto; border: 1px solid var(--el-border-color); border-radius: 6px; padding: 6px; }
.score-box { margin-top: 12px; }
.detail-q { padding: 10px 0; border-bottom: 1px dashed var(--el-border-color-lighter); }
.detail-q-title { font-weight: 600; font-size: 13px; margin-bottom: 6px; }
.detail-opt { font-size: 13px; color: var(--el-text-color-regular); line-height: 1.9; }
.detail-opt.is-answer { color: var(--el-color-success); font-weight: 600; }
</style>
