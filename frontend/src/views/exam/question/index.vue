<template>
  <div class="page-card">
    <div class="toolbar">
      <el-button v-if="store.hasPerm('exam:question:create')" type="primary" @click="openCreate">新增题目</el-button>
      <el-select v-model="query.type" placeholder="题型" clearable style="width:110px" @change="reload">
        <el-option v-for="t in TYPES" :key="t.value" :label="t.label" :value="t.value" />
      </el-select>
      <el-select v-model="query.difficulty" placeholder="难度" clearable style="width:110px" @change="reload">
        <el-option v-for="d in DIFFICULTIES" :key="d.value" :label="d.label" :value="d.value" />
      </el-select>
      <el-select v-model="query.category" placeholder="科目" clearable style="width:140px" @change="reload">
        <el-option v-for="c in categories" :key="c.itemValue" :label="c.itemLabel" :value="c.itemValue" />
      </el-select>
      <el-select v-model="query.isEnabled" placeholder="状态" clearable style="width:100px" @change="reload">
        <el-option label="启用" :value="1" />
        <el-option label="停用" :value="0" />
      </el-select>
      <el-input v-model="query.keyword" placeholder="搜索题干" clearable style="width:200px" @keyup.enter="reload" />
      <el-button @click="reload">查询</el-button>
      <el-button @click="load">刷新</el-button>
    </div>

    <div class="table-wrap">
      <el-table :data="list" v-loading="loading" border stripe size="small">
        <el-table-column type="expand">
          <template #default="{ row }">
            <div class="expand-box">
              <div v-if="optionsOf(row).length" class="expand-opts">
                <div v-for="o in optionsOf(row)" :key="o.key" class="expand-opt"
                     :class="{ 'is-answer': answerKeys(row).includes(o.key) }">
                  {{ o.key }}. {{ o.text }}
                </div>
              </div>
              <div class="text-muted">答案：{{ answerText(row) }}</div>
              <div v-if="row.analysis" class="text-muted">解析：{{ row.analysis }}</div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="content" label="题干" min-width="260" show-overflow-tooltip />
        <el-table-column label="题型" width="80" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="typeTag(row.type)">{{ typeLabel(row.type) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="难度" width="75" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="diffTag(row.difficulty)" effect="plain">{{ diffLabel(row.difficulty) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="科目" width="100" align="center">
          <template #default="{ row }">{{ categoryLabel(row.category) }}</template>
        </el-table-column>
        <el-table-column prop="score" label="分值" width="65" align="center" />
        <el-table-column label="答案" width="110" show-overflow-tooltip>
          <template #default="{ row }">{{ answerText(row) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="75" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="row.isEnabled ? 'success' : 'info'">{{ row.isEnabled ? '启用' : '停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button v-if="store.hasPerm('exam:question:update')" link type="primary" size="small" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="store.hasPerm('exam:question:delete')" link type="danger" size="small" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
    <div class="pagination">
      <el-pagination background layout="total, prev, pager, next" :total="total"
                     v-model:current-page="pageNum" :page-size="10" @current-change="load" />
    </div>

    <el-dialog v-model="dialogVisible" :title="editId ? '编辑题目' : '新增题目'" width="700px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="80px">
        <el-form-item label="题型">
          <el-radio-group v-model="form.type" @change="onTypeChange">
            <el-radio v-for="t in TYPES" :key="t.value" :value="t.value">{{ t.label }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="题干" prop="content">
          <el-input v-model="form.content" type="textarea" :rows="3" placeholder="请输入题干" maxlength="1000" show-word-limit />
        </el-form-item>

        <el-form-item v-if="form.type === 0 || form.type === 1" label="选项">
          <div style="width:100%">
            <div v-for="(opt, idx) in form.options" :key="idx" class="opt-row">
              <el-input v-model="opt.key" style="width:64px" placeholder="A" maxlength="2" />
              <el-input v-model="opt.text" placeholder="选项内容" />
              <el-button link type="danger" @click="form.options.splice(idx, 1)">删除</el-button>
            </div>
            <el-button link type="primary" @click="addOption">添加选项</el-button>
          </div>
        </el-form-item>

        <el-form-item label="正确答案" prop="answer">
          <el-radio-group v-if="form.type === 0" v-model="form.answer">
            <el-radio v-for="o in form.options" :key="o.key" :value="o.key">{{ o.key }}</el-radio>
          </el-radio-group>
          <el-checkbox-group v-else-if="form.type === 1" v-model="form.multiAnswer">
            <el-checkbox v-for="o in form.options" :key="o.key" :value="o.key">{{ o.key }}</el-checkbox>
          </el-checkbox-group>
          <el-radio-group v-else-if="form.type === 2" v-model="form.answer">
            <el-radio value="T">正确</el-radio>
            <el-radio value="F">错误</el-radio>
          </el-radio-group>
          <el-input v-else v-model="form.answer" placeholder="多空用 || 分隔，同义答案用 / 分隔，如：北京||上海/沪" />
        </el-form-item>

        <el-form-item label="答案解析">
          <el-input v-model="form.analysis" type="textarea" :rows="2" placeholder="选填，交卷后随成绩展示给考生" />
        </el-form-item>
        <el-form-item label="分值">
          <el-input-number v-model="form.score" :min="1" :max="100" />
          <span class="text-muted" style="margin-left:10px">组卷时可再调整单题分值</span>
        </el-form-item>
        <el-form-item label="难度">
          <el-radio-group v-model="form.difficulty">
            <el-radio v-for="d in DIFFICULTIES" :key="d.value" :value="d.value">{{ d.label }}</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="科目">
          <el-select v-model="form.category" placeholder="请选择科目" clearable style="width:220px">
            <el-option v-for="c in categories" :key="c.itemValue" :label="c.itemLabel" :value="c.itemValue" />
          </el-select>
        </el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="form.isEnabled" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../../../utils/request'
import { useUserStore } from '../../../store/user'

const store = useUserStore()
const TYPES = [{ value: 0, label: '单选' }, { value: 1, label: '多选' }, { value: 2, label: '判断' }, { value: 3, label: '填空' }]
const DIFFICULTIES = [{ value: 0, label: '简单' }, { value: 1, label: '中等' }, { value: 2, label: '困难' }]

const loading = ref(false), saving = ref(false)
const list = ref([]), total = ref(0), pageNum = ref(1)
const categories = ref([])
const query = reactive({ type: null, difficulty: null, category: '', isEnabled: null, keyword: '' })

const dialogVisible = ref(false), editId = ref(null), formRef = ref()
const rules = {
  content: [{ required: true, message: '请输入题干', trigger: 'blur' }],
  answer: [{
    validator: (rule, value, callback) => {
      if (form.type === 1) return form.multiAnswer.length ? callback() : callback(new Error('请勾选正确答案'))
      return value && String(value).trim() ? callback() : callback(new Error('请填写正确答案'))
    },
    trigger: ['change', 'blur']
  }]
}
function emptyForm() {
  return {
    content: '', type: 0, options: [{ key: 'A', text: '' }, { key: 'B', text: '' }],
    answer: '', multiAnswer: [], analysis: '', score: 5, difficulty: 1, category: '', isEnabled: true
  }
}
const form = reactive(emptyForm())

function typeLabel(v) { return TYPES.find(t => t.value === v)?.label || '-' }
function typeTag(v) { return ['info', 'warning', 'success', 'primary'][v] || 'info' }
function diffLabel(v) { return DIFFICULTIES.find(d => d.value === v)?.label || '-' }
function diffTag(v) { return ['success', 'warning', 'danger'][v] || 'info' }
function categoryLabel(v) { return categories.value.find(c => c.itemValue === v)?.itemLabel || v || '-' }
function optionsOf(row) {
  if (!row.options) return []
  try { return JSON.parse(row.options) || [] } catch (e) { return [] }
}
function answerKeys(row) {
  if (row.type === 2 || row.type === 3) return []
  return String(row.answer || '').toUpperCase().split('')
}
function answerText(row) {
  if (row.type === 2) return row.answer === 'T' ? '正确' : '错误'
  return row.answer || '-'
}

async function load() {
  loading.value = true
  try {
    const res = await request.get('/exam/question/list', {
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

function nextKey() {
  const used = form.options.map(o => (o.key || '').toUpperCase())
  for (let i = 0; i < 26; i++) {
    const k = String.fromCharCode(65 + i)
    if (!used.includes(k)) return k
  }
  return ''
}
function addOption() { form.options.push({ key: nextKey(), text: '' }) }
function onTypeChange() {
  form.answer = form.type === 1 ? '' : (form.type === 2 ? 'T' : '')
  form.multiAnswer = []
}

function resetForm() {
  Object.assign(form, emptyForm())
  editId.value = null
  formRef.value?.clearValidate()
}
function openCreate() { resetForm(); dialogVisible.value = true }
function openEdit(row) {
  resetForm()
  Object.assign(form, {
    content: row.content, type: row.type, analysis: row.analysis || '',
    score: row.score || 5, difficulty: row.difficulty ?? 1, category: row.category || '',
    isEnabled: row.isEnabled !== false,
    options: optionsOf(row).length ? optionsOf(row).map(o => ({ key: o.key, text: o.text })) : emptyForm().options,
    answer: row.type === 1 ? '' : (row.answer || ''),
    multiAnswer: row.type === 1 ? answerKeys(row) : []
  })
  editId.value = row.id
  dialogVisible.value = true
}

async function submit() {
  await formRef.value.validate()
  const opts = (form.type === 0 || form.type === 1)
    ? form.options.map(o => ({ key: (o.key || '').trim().toUpperCase(), text: (o.text || '').trim() }))
        .filter(o => o.key && o.text)
    : []
  if ((form.type === 0 || form.type === 1) && opts.length < 2) {
    ElMessage.warning('选择题至少需要 2 个完整选项'); return
  }
  const answer = form.type === 1
    ? [...form.multiAnswer].map(k => k.toUpperCase()).sort().join('')
    : form.answer
  saving.value = true
  try {
    const payload = {
      id: editId.value || undefined,
      content: form.content,
      type: form.type,
      options: opts.length ? JSON.stringify(opts) : null,
      answer,
      analysis: form.analysis || null,
      score: form.score,
      difficulty: form.difficulty,
      category: form.category || null,
      isEnabled: form.isEnabled
    }
    if (editId.value) await request.put('/exam/question', payload)
    else await request.post('/exam/question', payload)
    ElMessage.success('保存成功'); dialogVisible.value = false; load()
  } finally { saving.value = false }
}

async function remove(row) {
  await ElMessageBox.confirm('确认删除该题目？已被已发布试卷引用的题目需先撤回试卷', '提示', { type: 'warning' })
  await request.delete('/exam/question/' + row.id)
  ElMessage.success('已删除'); load()
}

onMounted(() => { load(); loadCategories() })
</script>

<style scoped>
.expand-box { padding: 8px 16px; display: flex; flex-direction: column; gap: 6px; }
.expand-opts { display: flex; flex-wrap: wrap; gap: 8px 20px; }
.expand-opt { font-size: 13px; color: var(--el-text-color-regular); }
.expand-opt.is-answer { color: var(--el-color-success); font-weight: 600; }
.opt-row { display: flex; gap: 8px; align-items: center; margin-bottom: 8px; }
</style>
