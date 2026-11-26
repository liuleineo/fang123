<template>
  <div>
    <div class="mb-6 flex flex-wrap items-center justify-between gap-x-3 gap-y-2">
      <div><h1 class="text-2xl font-bold">土拍地块</h1><p class="text-sm text-[var(--color-text-tertiary)] mt-1">管理土拍地块信息</p></div>
      <div class="flex gap-2">
        <t-button theme="primary" @click="openCreate"><Plus class="w-4 h-4 mr-1" />新建地块</t-button>
        <t-button theme="warning" variant="outline" @click="openAiDialog"><Sparkles class="w-4 h-4 mr-1" />AI新建地块</t-button>
        <t-button variant="outline" @click="openResourceDialog"><Download class="w-4 h-4 mr-1" />通过resourceId获取</t-button>
      </div>
    </div>

    <div class="bg-white rounded-xl border border-gray-100 overflow-hidden">
      <div class="flex flex-wrap gap-3 items-center p-4 border-b border-gray-50">
        <t-input v-model="keyword" placeholder="搜索地块名称/编号/竞得方" clearable class="w-[260px]" @enter="search" @clear="search">
          <template #prefix-icon><Search class="w-4 h-4" /></template>
        </t-input>
        <t-button theme="primary" @click="search"><Search class="w-4 h-4 mr-1" />搜索</t-button>
        <t-button variant="outline" @click="keyword='';search()">重置</t-button>
      </div>
      <t-table :data="data" :columns="cols" :loading="loading" :pagination="pg" row-key="id" hover stripe size="small" @page-change="onPg">
        <template #landStatus="{ row }">
          <t-tag :theme="row.landStatus===1?'success':row.landStatus===2?'danger':'default'" size="small">
            {{ row.landStatus===1?'已出让':row.landStatus===2?'流拍':'待出让' }}
          </t-tag>
        </template>
        <template #premiumRate="{ row }"><span>{{ row.premiumRate }}%</span></template>
        <template #createTime="{ row }"><span class="text-xs text-[var(--color-text-tertiary)]">{{ fmt(row.createTime) }}</span></template>
        <template #operation="{ row }">
          <t-space size="small">
            <a v-if="row.resourceId" :href="landDetailUrl(row)" target="_blank" rel="noopener noreferrer"
               class="text-xs text-[var(--color-primary)] hover:underline whitespace-nowrap">查看地块</a>
            <t-button v-if="row.resourceId" variant="text" theme="primary" size="small"
                      :loading="refreshingId === row.id" @click="refreshLand(row)">更新</t-button>
            <t-button variant="text" theme="primary" size="small" @click="openEdit(row)">编辑</t-button>
            <t-popconfirm content="确定删除？" @confirm="del(row.id)"><t-button variant="text" theme="danger" size="small">删除</t-button></t-popconfirm>
          </t-space>
        </template>
      </t-table>
    </div>

    <t-drawer v-model:visible="drawer" :header="isEdit?'编辑地块':'新建地块'" size="500px" :footer="false">
      <t-form :data="form" label-align="top">
        <t-form-item label="地块名称"><t-input v-model="form.landName" /></t-form-item>
        <t-form-item label="宗地编号"><t-input v-model="form.landNo" /></t-form-item>
        <div class="grid grid-cols-2 gap-3">
          <t-form-item label="行政区"><t-input v-model="form.district" /></t-form-item>
          <t-form-item label="板块"><t-input v-model="form.plate" /></t-form-item>
        </div>
        <t-form-item label="四至范围"><t-textarea v-model="form.landScope" :maxlength="500" /></t-form-item>
        <t-form-item label="地块状态">
          <t-select v-model="form.landStatus" :options="[{label:'待出让',value:0},{label:'已出让',value:1},{label:'流拍',value:2}]" />
        </t-form-item>
        <div class="grid grid-cols-2 gap-3">
          <t-form-item label="竞得方企业"><t-input v-model="form.winnerCompany" /></t-form-item>
          <t-form-item label="土地用途"><t-input v-model="form.landUseType" /></t-form-item>
        </div>
        <div class="grid grid-cols-2 gap-3">
          <t-form-item label="土地使用年限"><t-input-number v-model="form.landYear" :min="1" /></t-form-item>
          <t-form-item label="容积率"><t-input-number v-model="form.plotRatio" :min="0" :decimalPlaces="2" /></t-form-item>
        </div>
        <div class="grid grid-cols-2 gap-3">
          <t-form-item label="占地面积(㎡)"><t-input-number v-model="form.landArea" :min="0" :decimalPlaces="2" /></t-form-item>
          <t-form-item label="最大可建面积(㎡)"><t-input-number v-model="form.buildAreaLimit" :min="0" :decimalPlaces="2" /></t-form-item>
        </div>
        <div class="grid grid-cols-2 gap-3">
          <t-form-item label="起价(万元)"><t-input-number v-model="form.startPrice" :min="0" /></t-form-item>
          <t-form-item label="成交价(万元)"><t-input-number v-model="form.dealPrice" :min="0" /></t-form-item>
        </div>
        <div class="grid grid-cols-2 gap-3">
          <t-form-item label="楼面单价(元/㎡)"><t-input-number v-model="form.floorUnitPrice" :min="0" /></t-form-item>
          <t-form-item label="溢价率(%)"><t-input-number v-model="form.premiumRate" :min="0" :decimalPlaces="2" /></t-form-item>
        </div>
        <t-form-item label="成交日期">
          <t-date-picker v-model="form.dealDate" />
        </t-form-item>
        <t-form-item label="位置示意图">
          <div class="flex flex-col gap-2 w-full">
            <t-tabs>
              <t-tab-panel value="upload" label="上传图片">
                <t-upload v-model="tupaiFiles" :request-method="uploadTupaiImage" :max="1" accept="image/*" theme="image" @success="onTupaiSuccess" @fail="onTupaiFail" @remove="onTupaiRemove" />
              </t-tab-panel>
              <t-tab-panel value="paste" label="粘贴图片">
                <div class="border-2 border-dashed border-gray-200 rounded-lg p-8 text-center cursor-pointer hover:border-[var(--color-primary)] transition-colors" @paste.prevent="onTupaiPaste" tabindex="0">
                  <Image class="w-10 h-10 text-gray-300 mx-auto mb-2" />
                  <p class="text-sm text-[var(--color-text-tertiary)]">在此区域按 Ctrl+V 粘贴截图</p>
                </div>
                <div v-if="tupaiPasteFiles.length" class="flex flex-wrap gap-2 mt-3">
                  <div v-for="(f,i) in tupaiPasteFiles" :key="i" class="relative">
                    <img :src="f.url" class="w-20 h-20 object-cover rounded border" />
                    <span class="absolute -top-1 -right-1 w-5 h-5 bg-red-500 text-white rounded-full flex items-center justify-center text-xs cursor-pointer" @click="tupaiPasteFiles.splice(i,1)">×</span>
                  </div>
                </div>
                <t-button v-if="tupaiPasteFiles.length" variant="outline" size="small" class="mt-2" :loading="tupaiPasteUploading" @click="uploadTupaiPaste">上传并填入URL</t-button>
              </t-tab-panel>
            </t-tabs>
            <t-input v-model="form.locationImage" placeholder="上传后自动填入，也可手动输入URL" />
          </div>
        </t-form-item>
        <div class="grid grid-cols-2 gap-3">
          <t-form-item label="经度"><t-input v-model="form.longitude" placeholder="如 120.345678" /></t-form-item>
          <t-form-item label="纬度"><t-input v-model="form.latitude" placeholder="如 30.123456" /></t-form-item>
        </div>
        <t-form-item label="关联楼盘ID"><t-input-number v-model="form.loupanId" :min="0" /></t-form-item>
        <t-form-item label="排序"><t-input-number v-model="form.sort" :min="0" /></t-form-item>
        <t-button block theme="primary" :loading="saving" @click="save">保存</t-button>
      </t-form>
    </t-drawer>

    <t-dialog v-model:visible="aiVisible" header="AI 新建地块" width="640px" :footer="false" :close-on-overlay-click="false">
      <div class="space-y-4">
        <t-alert theme="info" message="上传土拍地块资料图片，AI 自动识别地块信息并填入表单。" />
        <t-tabs v-model="aiTab">
          <t-tab-panel value="upload" label="上传图片">
            <t-upload v-model="aiFiles" :request-method="aiUploadDummy" :max="5" multiple accept="image/*" theme="image" :auto-upload="false" tips="支持 JPG/PNG/WebP，最多 5 张" />
          </t-tab-panel>
          <t-tab-panel value="paste" label="粘贴图片">
            <div class="border-2 border-dashed border-gray-200 rounded-lg p-8 text-center cursor-pointer hover:border-[var(--color-primary)] transition-colors" @paste.prevent="onPaste" tabindex="0">
              <Image class="w-10 h-10 text-gray-300 mx-auto mb-2" />
              <p class="text-sm text-[var(--color-text-tertiary)]">在此区域按 Ctrl+V 粘贴截图</p>
            </div>
            <div v-if="aiPasteFiles.length" class="flex flex-wrap gap-2 mt-3">
              <div v-for="(f,i) in aiPasteFiles" :key="i" class="relative">
                <img :src="f.url" class="w-20 h-20 object-cover rounded border" />
                <span class="absolute -top-1 -right-1 w-5 h-5 bg-red-500 text-white rounded-full flex items-center justify-center text-xs cursor-pointer" @click="aiPasteFiles.splice(i,1)">×</span>
              </div>
            </div>
          </t-tab-panel>
        </t-tabs>
        <div class="flex justify-center"><t-button theme="primary" size="large" :loading="aiParsing" @click="startAiParse" :disabled="aiTab==='upload' ? aiFiles.length===0 : aiPasteFiles.length===0"><Sparkles class="w-4 h-4 mr-1" />{{ aiParsing?'识别中...':'开始识别' }}</t-button></div>
        <div v-if="aiResult" class="border rounded-lg p-4 bg-gray-50 max-h-[400px] overflow-y-auto">
          <h3 class="font-semibold mb-3">识别结果</h3>
          <t-collapse class="mb-3"><t-collapse-panel header="OCR 原始文本"><pre class="text-xs text-gray-600 whitespace-pre-wrap max-h-[200px] overflow-y-auto">{{ aiResult.ocrText }}</pre></t-collapse-panel></t-collapse>
          <div v-if="aiResult.fields" class="grid grid-cols-2 gap-2 text-sm">
            <div v-if="aiResult.fields.landName"><span class="text-gray-500">地块名称：</span><span class="font-medium">{{ aiResult.fields.landName }}</span></div>
            <div v-if="aiResult.fields.landNo"><span class="text-gray-500">宗地编号：</span><span class="font-medium">{{ aiResult.fields.landNo }}</span></div>
            <div v-if="aiResult.fields.district"><span class="text-gray-500">行政区：</span><span class="font-medium">{{ aiResult.fields.district }}</span></div>
            <div v-if="aiResult.fields.plate"><span class="text-gray-500">板块：</span><span class="font-medium">{{ aiResult.fields.plate }}</span></div>
            <div v-if="aiResult.fields.winnerCompany"><span class="text-gray-500">竞得方：</span><span class="font-medium">{{ aiResult.fields.winnerCompany }}</span></div>
            <div v-if="aiResult.fields.dealPrice"><span class="text-gray-500">成交价：</span><span class="font-medium">{{ aiResult.fields.dealPrice }}万</span></div>
          </div>
          <div class="flex justify-end gap-2 pt-2 border-t mt-3">
            <t-button variant="outline" @click="aiVisible=false">关闭</t-button>
            <t-button theme="primary" @click="fillFormFromAi">确认并填入表单</t-button>
          </div>
        </div>
      </div>
    </t-dialog>

    <!-- 通过 resourceId 获取地块 -->
    <t-dialog v-model:visible="resourceVisible" header="通过 resourceId 获取地块" width="500px" :footer="false" :close-on-overlay-click="false">
      <div class="space-y-4">
        <t-alert theme="info" message="输入 resourceId（每行一个），系统将从浙江自然资源交易平台拉取地块信息并录入数据库；每个新增地块会自动生成同名待售楼盘。" />
        <t-textarea v-model="resourceIdsText" placeholder="2062410551727882240&#10;2059919502480637952" :autosize="{minRows:4,maxRows:10}" />
        <div class="flex justify-between items-center text-xs text-[var(--color-text-tertiary)]">
          <span>共 {{ resourceIdsText.split('\n').filter(l=>l.trim()).length }} 个，预计耗时 {{ resourceIdsText.split('\n').filter(l=>l.trim()).length }} 秒</span>
        </div>
        <div v-if="resourceResult" class="border rounded-lg p-3 bg-gray-50 text-sm space-y-2 max-h-300 overflow-y-auto">
          <div class="flex gap-4 font-medium">
            <span class="text-green-600">成功 {{ resourceResult.created }}</span>
            <span class="text-red-600">失败 {{ resourceResult.failed }}</span>
          </div>
          <div v-if="resourceResult.errors?.length">
            <div v-for="(err,i) in resourceResult.errors" :key="i" class="text-red-500 text-xs">{{ err }}</div>
          </div>
        </div>
        <div class="flex justify-end gap-2">
          <t-button variant="outline" @click="resourceVisible=false">关闭</t-button>
          <t-button theme="primary" :loading="resourceLoading" @click="startResourceFetch">开始获取</t-button>
        </div>
      </div>
    </t-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import { Plus, Search, Sparkles, Download } from 'lucide-vue-next'
import request from '@/utils/request'

const drawer = ref(false); const isEdit = ref(false); const editId = ref(null); const saving = ref(false)
const data = ref([]); const loading = ref(false); const keyword = ref('')
const pg = reactive({current:1,pageSize:10,total:0})

const initForm = () => ({ landName:'',landNo:'',district:'',plate:'',landScope:'',landStatus:0,winnerCompany:'',landUseType:'',landYear:70,landArea:null,buildAreaLimit:null,plotRatio:null,startPrice:0,dealPrice:0,floorUnitPrice:0,premiumRate:0,dealDate:'',locationImage:'',longitude:'',latitude:'',loupanId:null,sort:0 })
const form = reactive(initForm())

const cols = [
  {colKey:'id',title:'ID',width:60},
  {colKey:'landName',title:'地块名称',width:180,ellipsis:true},
  {colKey:'landNo',title:'宗地编号',width:160},
  {colKey:'loupanId',title:'关联楼盘ID',width:90},
  {colKey:'district',title:'行政区',width:80},
  {colKey:'plate',title:'板块',width:80},
  {colKey:'landStatus',title:'状态',width:80},
  {colKey:'winnerCompany',title:'竞得方',width:80},
  {colKey:'dealPrice',title:'成交价(万)',width:100},
  {colKey:'floorUnitPrice',title:'楼面价(元/㎡)',width:110},
  {colKey:'premiumRate',title:'溢价率',width:80},
  {colKey:'dealDate',title:'成交日期',width:110},
  {colKey:'createTime',title:'创建时间',width:160},
  {colKey:'operation',title:'操作',width:210,fixed:'right'},
]

/** 浙江自然资源交易平台的地块详情页（按 resourceId 跳转） */
const LAND_DETAIL_BASE = 'https://www.zjzrzyjy.com/landView/land-bidding/source-detail?resourceId='
function landDetailUrl(row) {
  return LAND_DETAIL_BASE + encodeURIComponent(row?.resourceId || '')
}

function fmt(t){if(!t)return'';const d=new Date(t);return `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')} ${String(d.getHours()).padStart(2,'0')}:${String(d.getMinutes()).padStart(2,'0')}`}

async function fetchData() {
  loading.value=true
  try{const p={page:pg.current,size:pg.pageSize};if(keyword.value)p.keyword=keyword.value;const r=await request.get('/admin/tupai-lands',{params:p});data.value=r.records||[];pg.total=r.total||0}catch(e){}finally{loading.value=false}
}
function search(){pg.current=1;fetchData()}
function onPg(p){pg.current=p.current;pg.pageSize=p.pageSize;fetchData()}
const tupaiFiles = ref([])
async function uploadTupaiImage(file) {
  const fd = new FormData(); fd.append('file', file.raw)
  const res = await request.post('/admin/medias/upload', fd, { headers: { 'Content-Type': 'multipart/form-data' } })
  return { status: 'success', response: { url: res.url } }
}
function onTupaiSuccess({ file }) { form.locationImage = file.response?.url || ''; MessagePlugin.success('上传成功'); tupaiFiles.value = [] }
function onTupaiFail() { MessagePlugin.error('上传失败'); tupaiFiles.value = [] }
function onTupaiRemove() { tupaiFiles.value = [] }

const tupaiUploadTab = ref('upload')
const tupaiPasteFiles = ref([])
const tupaiPasteUploading = ref(false)
function onTupaiPaste(e) {
  const items = e.clipboardData?.items; if (!items) return
  for (const item of items) {
    if (item.type.startsWith('image/')) { const blob = item.getAsFile(); tupaiPasteFiles.value = [{ blob, url: URL.createObjectURL(blob) }] }
  }
}
async function uploadTupaiPaste() {
  if (!tupaiPasteFiles.value.length) return
  tupaiPasteUploading.value = true
  try {
    const fd = new FormData(); fd.append('file', tupaiPasteFiles.value[0].blob, 'location.png')
    const res = await request.post('/admin/medias/upload', fd, { headers: { 'Content-Type': 'multipart/form-data' } })
    form.locationImage = res.url; tupaiPasteFiles.value = []
    MessagePlugin.success('上传成功')
  } catch { MessagePlugin.error('上传失败') }
  finally { tupaiPasteUploading.value = false }
}

function openCreate(){isEdit.value=false;editId.value=null;tupaiFiles.value=[];tupaiPasteFiles.value=[];Object.assign(form,initForm());drawer.value=true}
function openEdit(row){isEdit.value=true;editId.value=row.id;tupaiFiles.value=[];tupaiPasteFiles.value=[];Object.assign(form,row);drawer.value=true}
async function save(){
  saving.value=true
  try{
    if(isEdit.value){
      await request.put(`/admin/tupai-lands/${editId.value}`,form)
      MessagePlugin.success('已更新')
    }else{
      const res = await request.post('/admin/tupai-lands',form)
      MessagePlugin.success(res?.loupanId ? '已创建，并自动生成同名待售楼盘' : '已创建')
    }
    drawer.value=false
    fetchData()
  }catch(e){}finally{saving.value=false}
}
async function del(id){await request.delete(`/admin/tupai-lands/${id}`);MessagePlugin.success('已删除');fetchData()}

// ===== 通过 resourceId 从交易平台更新地块 =====
const refreshingId = ref(null)
async function refreshLand(row){
  if(!row.resourceId){ MessagePlugin.warning('该地块没有 resourceId，无法更新'); return }
  refreshingId.value = row.id
  try{
    await request.post(`/admin/tupai-lands/${row.id}/refresh`, null, { timeout: 60000 })
    MessagePlugin.success('已从交易平台更新地块数据')
    fetchData()
  }catch(e){
    MessagePlugin.error('更新失败：' + (e.response?.data?.msg || e.message || '请稍后重试'))
  }finally{ refreshingId.value = null }
}

// ===== AI 新建地块 =====
const aiVisible = ref(false); const aiTab = ref('upload')
const aiFiles = ref([]); const aiPasteFiles = ref([]); const aiParsing = ref(false); const aiResult = ref(null)
function openAiDialog(){ aiFiles.value=[]; aiPasteFiles.value=[]; aiResult.value=null; aiTab.value='upload'; aiVisible.value=true }
function aiUploadDummy(){ return Promise.resolve({status:'success',response:{}}) }
function onPaste(e){ const items=e.clipboardData?.items; if(!items)return; for(const item of items){ if(item.type.startsWith('image/')){ const blob=item.getAsFile(); aiPasteFiles.value.push({blob,url:URL.createObjectURL(blob)}) } } }
async function startAiParse(){
  const fd=new FormData()
  if(aiTab.value==='upload'){
    if(!aiFiles.value.length){ MessagePlugin.warning('请先上传图片'); return }
    aiFiles.value.forEach(f=>fd.append('files',f.raw))
  }else{
    if(!aiPasteFiles.value.length){ MessagePlugin.warning('请先粘贴图片'); return }
    aiPasteFiles.value.forEach(f=>fd.append('files',f.blob,'paste.png'))
  }
  aiParsing.value=true; aiResult.value=null
  try{
    aiResult.value=await request.post('/admin/tupai-lands/ai-parse',fd,{headers:{'Content-Type':'multipart/form-data'},timeout:120000})
    MessagePlugin.success('识别成功')
  }catch(e){ MessagePlugin.error('AI识别失败：'+(e.response?.data?.msg||e.message)) }
  finally{ aiParsing.value=false }
}
// ===== 通过 resourceId 获取地块 =====
const resourceVisible = ref(false)
const resourceIdsText = ref('')
const resourceLoading = ref(false)
const resourceResult = ref(null)

function openResourceDialog() { resourceVisible.value = true; resourceResult.value = null; resourceIdsText.value = '' }
async function startResourceFetch() {
  const ids = resourceIdsText.value.split('\n').map(l => l.trim()).filter(Boolean)
  if (!ids.length) { MessagePlugin.warning('请至少输入一个resourceId'); return }
  resourceLoading.value = true; resourceResult.value = null
  try {
    resourceResult.value = await request.post('/admin/tupai-lands/fetch-by-resource', { resourceIds: ids }, { timeout: 300000 })
    MessagePlugin.success(`完成：成功${resourceResult.value.created}，失败${resourceResult.value.failed}`)
    fetchData()
  } catch (e) {
    MessagePlugin.error('请求失败：' + (e.response?.data?.msg || e.message))
  } finally { resourceLoading.value = false }
}

function fillFormFromAi(){
  if(!aiResult.value?.fields) return
  Object.assign(form, initForm())
  const f=aiResult.value.fields
  Object.keys(f).forEach(k=>{ if(f[k]!==null&&f[k]!==undefined) form[k]=f[k] })
  aiVisible.value=false; drawer.value=true; isEdit.value=false
  MessagePlugin.success('已填入AI识别字段，请核对后保存')
}

onMounted(fetchData)
</script>
