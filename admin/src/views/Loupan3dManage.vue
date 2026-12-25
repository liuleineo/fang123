<template>
  <div>
    <div class="mb-6 flex flex-wrap items-center justify-between gap-x-3 gap-y-2">
      <div>
        <h1 class="text-2xl font-bold">3D 楼盘</h1>
        <p class="text-sm text-[var(--color-text-tertiary)] mt-1">上传小区平面图，AI 识别楼栋并校对后生成 3D 小区</p>
      </div>
      <div class="flex gap-2 items-center">
        <t-select v-model="loupanId" filterable clearable :options="loupanOpts" placeholder="选择关联楼盘" class="w-[240px]" @change="onLoupanChange" />
        <t-button theme="warning" variant="outline" @click="triggerUpload"><Sparkles class="w-4 h-4 mr-1" />AI 识别平面图</t-button>
        <t-button theme="primary" :loading="saving" @click="save" :disabled="!loupanId || !floorPlanImage"><Save class="w-4 h-4 mr-1" />保存</t-button>
      </div>
    </div>

    <input ref="fileInput" type="file" accept="image/*" class="hidden" @change="onFileChange" />

    <!-- AI 识别处理进度弹窗 -->
    <t-dialog v-model:visible="parsing" header="AI 识别平面图" width="440px" :footer="false"
      :close-on-overlay-click="false" :close-btn="false">
      <div class="py-2">
        <div class="flex items-center gap-2 mb-4">
          <Sparkles class="w-5 h-5 text-[#ED7B2F]" />
          <span class="text-sm font-medium">{{ parseStage }}</span>
        </div>
        <t-progress :percentage="parseProgress" :color="parseProgress >= 100 ? '#00A870' : '#0052D9'" />
        <p class="mt-3 text-xs text-[var(--color-text-tertiary)]">
          已等待 {{ parseElapsed }} 秒，AI 正在分析平面图中的楼栋轮廓，请勿关闭页面…
        </p>
      </div>
    </t-dialog>

    <t-alert v-if="!loupanId" theme="info" class="mb-4" message="请先在右上角选择要配置 3D 场景的楼盘。" />

    <div v-else class="grid grid-cols-1 lg:grid-cols-[1fr_360px] gap-4">
      <!-- 左：平面图 + 楼栋叠加 -->
      <div class="bg-white rounded-xl border border-gray-100 overflow-hidden">
        <div class="flex items-center justify-between px-4 py-3 border-b border-gray-50">
          <span class="text-sm font-semibold">平面图校对</span>
          <div class="flex gap-2">
            <t-button size="small" variant="outline" @click="addBuilding"><Plus class="w-4 h-4 mr-1" />加楼栋</t-button>
            <t-button size="small" variant="outline" theme="danger" :disabled="selectedIdx===null" @click="deleteBuilding"><Trash2 class="w-4 h-4 mr-1" />删除楼栋</t-button>
            <t-button size="small" variant="outline" @click="addRoad"><Route class="w-4 h-4 mr-1" />加道路</t-button>
            <t-button size="small" variant="outline" theme="danger" :disabled="selectedRoadIdx===null" @click="deleteRoad"><Trash2 class="w-4 h-4 mr-1" />删除道路</t-button>
          </div>
        </div>
        <div v-if="floorPlanImage" class="relative bg-gray-50 select-none" style="min-height:320px">
          <img ref="imgRef" :src="floorPlanImage" class="block w-full" draggable="false" @load="onImgLoad" />
          <svg ref="svgRef" class="absolute inset-0 w-full h-full" :viewBox="`0 0 ${imgW} ${imgH}`" preserveAspectRatio="none"
               @mousedown.self="selectNone">
            <!-- 道路（底层） -->
            <polygon v-for="(r, ri) in roads" :key="'road-' + ri"
              :points="roadPoints(r)" :fill="ri===selectedRoadIdx ? 'rgba(90,98,110,0.55)' : 'rgba(120,128,140,0.42)'"
              :stroke="ri===selectedRoadIdx ? '#374151' : '#9ca3af'" stroke-width="1.5" stroke-dasharray="6 3"
              class="cursor-move" @mousedown.prevent.stop="onRoadDown($event, ri)" />
            <g v-if="selectedRoadIdx!==null">
              <circle v-for="(p, pi) in roads[selectedRoadIdx].polygon" :key="'rv-' + pi"
                :cx="p.x*imgW" :cy="p.y*imgH" r="4" fill="#fff" stroke="#374151" stroke-width="2"
                class="cursor-crosshair" @mousedown.prevent.stop="onRoadVertexDown($event, pi)" />
            </g>
            <!-- 楼栋（上层） -->
            <polygon v-for="(b, bi) in buildings" :key="bi"
              :points="polyPoints(b)" :fill="bi===selectedIdx ? 'rgba(0,82,217,0.25)' : 'rgba(0,82,217,0.12)'"
              :stroke="bi===selectedIdx ? '#0052D9' : '#618DFF'" stroke-width="1.5"
              class="cursor-move" @mousedown.prevent.stop="onPolyDown($event, bi)" />
            <g v-if="selectedIdx!==null">
              <circle v-for="(p, pi) in buildings[selectedIdx].polygon" :key="pi"
                :cx="p.x*imgW" :cy="p.y*imgH" r="4" fill="#fff" stroke="#0052D9" stroke-width="2"
                class="cursor-crosshair" @mousedown.prevent.stop="onVertexDown($event, pi)" />
            </g>
          </svg>
        </div>
        <div v-else class="p-16 text-center text-[var(--color-text-tertiary)]">
          <Image class="w-12 h-12 mx-auto text-gray-300 mb-3" />
          <p>尚未上传平面图，点击右上角「AI 识别平面图」上传并自动识别楼栋</p>
        </div>
      </div>

      <!-- 右：楼栋列表 + 字段编辑 -->
      <div class="space-y-4">
        <div class="bg-white rounded-xl border border-gray-100 overflow-hidden">
          <div class="px-4 py-3 border-b border-gray-50 text-sm font-semibold">楼栋列表（{{ buildings.length }}）</div>
          <div class="max-h-64 overflow-y-auto divide-y divide-gray-50">
            <div v-for="(b, bi) in buildings" :key="bi"
              :class="['px-4 py-2.5 cursor-pointer text-sm flex items-center justify-between', bi===selectedIdx ? 'bg-[#E8F2FF]' : 'hover:bg-gray-50']"
              @click="selectedIdx=bi">
              <span><span class="font-semibold">{{ b.buildingName || (b.buildingNo ? b.buildingNo+'号楼' : '未命名') }}</span>
                <span class="text-gray-400 ml-2">{{ b.floorCount }}层 · {{ b.unitCount }}单元 · {{ b.housesPerFloor }}户/层</span></span>
              <span class="text-xs text-gray-400">楼栋号 {{ b.buildingNo || '-' }}</span>
            </div>
            <div v-if="!buildings.length" class="px-4 py-8 text-center text-sm text-[var(--color-text-tertiary)]">暂无楼栋</div>
          </div>
        </div>

        <div v-if="selectedIdx!==null" class="bg-white rounded-xl border border-gray-100 p-4">
          <h3 class="text-sm font-semibold mb-3">编辑楼栋</h3>
          <t-form label-align="top">
            <div class="grid grid-cols-2 gap-3">
              <t-form-item label="楼栋号"><t-input v-model="buildings[selectedIdx].buildingNo" /></t-form-item>
              <t-form-item label="显示名"><t-input v-model="buildings[selectedIdx].buildingName" placeholder="如 1号楼" /></t-form-item>
              <t-form-item label="层数"><t-input-number v-model="buildings[selectedIdx].floorCount" :min="1" /></t-form-item>
              <t-form-item label="单元数"><t-input-number v-model="buildings[selectedIdx].unitCount" :min="1" /></t-form-item>
              <t-form-item label="每层户数"><t-input-number v-model="buildings[selectedIdx].housesPerFloor" :min="1" /></t-form-item>
              <t-form-item label="层高(m)"><t-input-number v-model="buildings[selectedIdx].floorHeight" :min="2" :decimalPlaces="1" /></t-form-item>
            </div>
            <p class="text-xs text-[var(--color-text-tertiary)]">提示：在平面图上拖动楼栋多边形可调整位置，拖动顶点可调整轮廓。</p>
          </t-form>
        </div>
        <div v-else class="bg-white rounded-xl border border-gray-100 p-4 text-sm text-[var(--color-text-tertiary)]">
          在平面图上点击楼栋，或从左侧列表选择一栋楼进行编辑。
        </div>

        <!-- 道路列表 -->
        <div class="bg-white rounded-xl border border-gray-100 overflow-hidden">
          <div class="px-4 py-3 border-b border-gray-50 text-sm font-semibold">道路列表（{{ roads.length }}）</div>
          <div class="max-h-48 overflow-y-auto divide-y divide-gray-50">
            <div v-for="(r, ri) in roads" :key="ri"
              :class="['px-4 py-2.5 cursor-pointer text-sm flex items-center justify-between', ri===selectedRoadIdx ? 'bg-[#F1F3F5]' : 'hover:bg-gray-50']"
              @click="selectRoad(ri)">
              <span class="font-semibold">{{ r.roadName || '未命名道路' }}</span>
              <span class="text-xs text-gray-400">道路 {{ ri + 1 }}</span>
            </div>
            <div v-if="!roads.length" class="px-4 py-6 text-center text-sm text-[var(--color-text-tertiary)]">暂无道路，点击「加道路」在平面图上框出道路范围</div>
          </div>
        </div>

        <div v-if="selectedRoadIdx!==null" class="bg-white rounded-xl border border-gray-100 p-4">
          <h3 class="text-sm font-semibold mb-3">编辑道路</h3>
          <t-form label-align="top">
            <t-form-item label="道路名称"><t-input v-model="roads[selectedRoadIdx].roadName" placeholder="如 10号大街、恒仁巷" /></t-form-item>
            <p class="text-xs text-[var(--color-text-tertiary)]">提示：在平面图上拖动道路多边形可调整位置，拖动顶点可调整轮廓与宽度。</p>
          </t-form>
        </div>
        <div v-else class="bg-white rounded-xl border border-gray-100 p-4 text-sm text-[var(--color-text-tertiary)]">
          在平面图上点击道路，或从上方列表选择一条道路进行编辑。
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'
import { Sparkles, Save, Plus, Trash2, Image, Route } from 'lucide-vue-next'
import request from '@/utils/request'

const loupanId = ref(null)
const loupanOpts = ref([])
const fileInput = ref(null)
const imgRef = ref(null)
const svgRef = ref(null)

const floorPlanImage = ref('')
const imgW = ref(1000)
const imgH = ref(1000)
const buildings = ref([])
const selectedIdx = ref(null)
const roads = ref([])
const selectedRoadIdx = ref(null)
const parsing = ref(false)
const parseProgress = ref(0)
const parseStage = ref('')
const parseElapsed = ref(0)
let parseTimer = null
const saving = ref(false)

// AI 识别为一次长耗时请求，用进度弹窗展示估算进度与已等待时间
function stopParseProgress() {
  if (parseTimer) { clearInterval(parseTimer); parseTimer = null }
}

function startParseProgress() {
  stopParseProgress()
  parseProgress.value = 0
  parseStage.value = '正在上传平面图…'
  parseElapsed.value = 0
  const startAt = Date.now()
  parseTimer = setInterval(() => {
    const elapsed = (Date.now() - startAt) / 1000
    parseElapsed.value = Math.floor(elapsed)
    if (elapsed < 1.5) parseStage.value = '正在上传平面图…'
    else if (parseProgress.value < 82) parseStage.value = 'AI 正在识别楼栋轮廓与层数…'
    else parseStage.value = '仍在深度识别，请耐心等待…'
    // 进度平滑逼近 96%，请求成功后再置 100%
    const delta = Math.max(0.08, (96 - parseProgress.value) * 0.012)
    parseProgress.value = Math.min(96, +(parseProgress.value + delta).toFixed(1))
  }, 200)
}

onUnmounted(stopParseProgress)

async function fetchLoupanOpts() {
  try {
    const list = await request.get('/admin/loupans/options', { params: {} })
    loupanOpts.value = (list || []).map(l => ({ label: `${l.id} · ${l.projectName}${l.district ? '（' + l.district + '）' : ''}`, value: l.id }))
  } catch {}
}

function triggerUpload() {
  if (!loupanId.value) { MessagePlugin.warning('请先选择楼盘'); return }
  fileInput.value?.click()
}

async function onFileChange(e) {
  const file = e.target.files?.[0]
  e.target.value = ''
  if (!file) return
  parsing.value = true
  startParseProgress()
  try {
    const fd = new FormData()
    fd.append('file', file)
    const res = await request.post('/admin/loupan3d/ai-parse', fd, {
      headers: { 'Content-Type': 'multipart/form-data' },
      timeout: 120000
    })
    stopParseProgress()
    parseProgress.value = 100
    parseStage.value = '识别完成'
    await new Promise(r => setTimeout(r, 300))
    if (!res?.buildings?.length) { MessagePlugin.warning('AI 未识别到楼栋，请更换更清晰的平面图'); return }
    floorPlanImage.value = res.floorPlanImage
    if (res.imageWidth) { imgW.value = res.imageWidth; imgH.value = res.imageHeight || res.imageWidth }
    buildings.value = (res.buildings || []).map((b, i) => ({
      id: null,
      buildingNo: b.buildingNo || '',
      buildingName: b.buildingName || (b.buildingNo ? b.buildingNo + '号楼' : ''),
      polygon: (b.polygon || []).map(p => ({ x: p.x ?? 0, y: p.y ?? 0 })),
      floorCount: b.floorCount || 18,
      unitCount: b.unitCount || 1,
      housesPerFloor: b.housesPerFloor || 4,
      floorHeight: 3,
      sort: i
    }))
    selectedIdx.value = 0
    roads.value = []
    selectedRoadIdx.value = null
    MessagePlugin.success(`识别到 ${buildings.value.length} 栋楼，可拖动校对`)
  } catch (err) {
    stopParseProgress()
    MessagePlugin.error('AI识别失败：' + (err.response?.data?.msg || err.message))
  } finally {
    stopParseProgress()
    parsing.value = false
  }
}

async function onLoupanChange(val) {
  buildings.value = []
  roads.value = []
  selectedIdx.value = null
  selectedRoadIdx.value = null
  floorPlanImage.value = ''
  if (!val) return
  try {
    const res = await request.get('/admin/loupan3d', { params: { loupanId: val } })
    const scene = res?.scene
    if (!scene) { MessagePlugin.info('该楼盘暂无 3D 场景，请上传平面图识别'); return }
    floorPlanImage.value = scene.floorPlanImage
    if (scene.floorPlanWidth) { imgW.value = scene.floorPlanWidth; imgH.value = scene.floorPlanHeight || scene.floorPlanWidth }
    buildings.value = (res.buildings || []).map(b => ({
      id: b.id,
      buildingNo: b.buildingNo || '',
      buildingName: b.buildingName || '',
      polygon: (b.polygonData || []).map(p => ({ x: p.x ?? 0, y: p.y ?? 0 })),
      floorCount: b.floorCount || 18,
      unitCount: b.unitCount || 1,
      housesPerFloor: b.housesPerFloor || 4,
      floorHeight: Number(b.floorHeight || 3),
      sort: b.sort || 0
    }))
    roads.value = (res.roads || []).map(r => ({
      id: r.id,
      roadName: r.roadName || '',
      polygon: (r.polygonData || []).map(p => ({ x: p.x ?? 0, y: p.y ?? 0 })),
      sort: r.sort || 0
    }))
    selectedIdx.value = buildings.value.length ? 0 : null
  } catch (err) {
    MessagePlugin.error(err.message || '加载失败')
  }
}

function onImgLoad() {
  const img = imgRef.value
  if (!img) return
  if (!imgW.value || !imgH.value || imgW.value === 1000) {
    imgW.value = img.naturalWidth
    imgH.value = img.naturalHeight
  }
}

function polyPoints(b) {
  return (b.polygon || []).map(p => `${p.x * imgW.value},${p.y * imgH.value}`).join(' ')
}
function roadPoints(r) {
  return (r.polygon || []).map(p => `${p.x * imgW.value},${p.y * imgH.value}`).join(' ')
}

function addBuilding() {
  selectedRoadIdx.value = null
  const b = { id: null, buildingNo: '', buildingName: '', polygon: [{ x: 0.4, y: 0.4 }, { x: 0.5, y: 0.4 }, { x: 0.5, y: 0.5 }, { x: 0.4, y: 0.5 }], floorCount: 18, unitCount: 1, housesPerFloor: 4, floorHeight: 3, sort: buildings.value.length }
  buildings.value.push(b)
  selectedIdx.value = buildings.value.length - 1
}

function deleteBuilding() {
  if (selectedIdx.value === null) return
  buildings.value.splice(selectedIdx.value, 1)
  selectedIdx.value = buildings.value.length ? 0 : null
}

function addRoad() {
  selectedIdx.value = null
  // 默认在平面图下方加一条横向道路条带，可拖动/拉顶点调整
  const r = {
    id: null,
    roadName: '',
    polygon: [{ x: 0.25, y: 0.78 }, { x: 0.75, y: 0.78 }, { x: 0.75, y: 0.84 }, { x: 0.25, y: 0.84 }],
    sort: roads.value.length
  }
  roads.value.push(r)
  selectedRoadIdx.value = roads.value.length - 1
}

function deleteRoad() {
  if (selectedRoadIdx.value === null) return
  roads.value.splice(selectedRoadIdx.value, 1)
  selectedRoadIdx.value = roads.value.length ? 0 : null
}

function selectRoad(ri) {
  selectedIdx.value = null
  selectedRoadIdx.value = ri
}

function selectNone() { selectedIdx.value = null; selectedRoadIdx.value = null }

function toViewBox(e) {
  const rect = svgRef.value.getBoundingClientRect()
  const x = (e.clientX - rect.left) / rect.width * imgW.value
  const y = (e.clientY - rect.top) / rect.height * imgH.value
  return { x, y }
}

// 拖动整栋楼
function onPolyDown(e, bi) {
  selectedRoadIdx.value = null
  selectedIdx.value = bi
  const b = buildings.value[bi]
  const start = toViewBox(e)
  const orig = b.polygon.map(p => ({ ...p }))
  function move(ev) {
    const cur = toViewBox(ev)
    const dx = (cur.x - start.x) / imgW.value
    const dy = (cur.y - start.y) / imgH.value
    b.polygon.forEach((p, i) => { p.x = clamp01(orig[i].x + dx); p.y = clamp01(orig[i].y + dy) })
  }
  function up() {
    window.removeEventListener('mousemove', move)
    window.removeEventListener('mouseup', up)
  }
  window.addEventListener('mousemove', move)
  window.addEventListener('mouseup', up)
}

// 拖动单个顶点
function onVertexDown(e, pi) {
  const b = buildings.value[selectedIdx.value]
  function move(ev) {
    const cur = toViewBox(ev)
    b.polygon[pi].x = clamp01(cur.x / imgW.value)
    b.polygon[pi].y = clamp01(cur.y / imgH.value)
  }
  function up() {
    window.removeEventListener('mousemove', move)
    window.removeEventListener('mouseup', up)
  }
  window.addEventListener('mousemove', move)
  window.addEventListener('mouseup', up)
}

function clamp01(v) { return Math.max(0, Math.min(1, v)) }

// 拖动整条道路
function onRoadDown(e, ri) {
  selectedIdx.value = null
  selectedRoadIdx.value = ri
  const r = roads.value[ri]
  const start = toViewBox(e)
  const orig = r.polygon.map(p => ({ ...p }))
  function move(ev) {
    const cur = toViewBox(ev)
    const dx = (cur.x - start.x) / imgW.value
    const dy = (cur.y - start.y) / imgH.value
    r.polygon.forEach((p, i) => { p.x = clamp01(orig[i].x + dx); p.y = clamp01(orig[i].y + dy) })
  }
  function up() {
    window.removeEventListener('mousemove', move)
    window.removeEventListener('mouseup', up)
  }
  window.addEventListener('mousemove', move)
  window.addEventListener('mouseup', up)
}

// 拖动道路顶点
function onRoadVertexDown(e, pi) {
  const r = roads.value[selectedRoadIdx.value]
  function move(ev) {
    const cur = toViewBox(ev)
    r.polygon[pi].x = clamp01(cur.x / imgW.value)
    r.polygon[pi].y = clamp01(cur.y / imgH.value)
  }
  function up() {
    window.removeEventListener('mousemove', move)
    window.removeEventListener('mouseup', up)
  }
  window.addEventListener('mousemove', move)
  window.addEventListener('mouseup', up)
}

async function save() {
  if (!loupanId.value) { MessagePlugin.warning('请选择楼盘'); return }
  if (!floorPlanImage.value) { MessagePlugin.warning('请先上传平面图'); return }
  if (!buildings.value.length) { MessagePlugin.warning('请至少保留一栋楼'); return }
  saving.value = true
  try {
    const payload = {
      loupanId: loupanId.value,
      floorPlanImage: floorPlanImage.value,
      floorPlanWidth: imgW.value,
      floorPlanHeight: imgH.value,
      scale: null,
      buildings: buildings.value.map(b => ({
        id: b.id,
        buildingNo: b.buildingNo,
        buildingName: b.buildingName,
        polygon: b.polygon.map(p => ({ x: p.x, y: p.y })),
        floorCount: b.floorCount,
        unitCount: b.unitCount,
        housesPerFloor: b.housesPerFloor,
        floorHeight: b.floorHeight,
        sort: b.sort
      })),
      roads: roads.value.map(r => ({
        id: r.id,
        roadName: r.roadName,
        polygon: r.polygon.map(p => ({ x: p.x, y: p.y })),
        sort: r.sort
      }))
    }
    const r = await request.post('/admin/loupan3d/save', payload)
    MessagePlugin.success(`保存成功，共 ${r?.buildings ?? 0} 栋楼、${r?.roads ?? 0} 条道路`)
  } catch (err) {
    MessagePlugin.error(err.message || '保存失败')
  } finally {
    saving.value = false
  }
}

onMounted(fetchLoupanOpts)
</script>
