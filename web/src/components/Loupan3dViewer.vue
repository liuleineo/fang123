<template>
  <div class="loupan3d-viewer relative w-full overflow-hidden bg-[#f5f6f8]" :style="{ height }">
    <div ref="container" class="absolute inset-0"></div>

    <div v-if="loading" class="absolute inset-0 flex items-center justify-center bg-white/60 z-10">
      <t-loading size="large" text="加载 3D 小区…" />
    </div>
    <div v-if="!loading && empty" class="absolute inset-0 flex flex-col items-center justify-center text-[var(--color-text-tertiary)] z-10">
      <Box class="w-12 h-12 text-gray-300 mb-3" />
      <p>该楼盘暂无 3D 沙盘数据</p>
    </div>

    <!-- 选中房源信息卡 -->
    <div v-if="selected" class="absolute bottom-4 left-1/2 -translate-x-1/2 w-[92%] max-w-md bg-white rounded-xl shadow-lg border border-gray-100 z-20">
      <!-- 成交房源 -->
      <template v-if="selected.mode === 'deal'">
        <div class="flex items-center justify-between px-4 py-2.5 border-b border-gray-50">
          <span class="text-sm font-bold text-[var(--color-text-primary)] flex items-center gap-1.5">
            <span class="px-1.5 py-0.5 rounded bg-orange-500 text-white text-[10px] font-medium">成交</span>
            {{ selected.buildingName || (selected.buildingNo ? selected.buildingNo + '号楼' : '') }}
            <span v-if="selected.deal.unitNo" class="text-xs font-normal text-[var(--color-text-secondary)]">{{ selected.deal.unitNo }}单元</span>
            <span class="text-[var(--color-primary)]">{{ selected.deal.roomNo || '-' }}</span>
          </span>
          <button class="text-gray-400 hover:text-gray-600" @click="closeSelected"><X class="w-4 h-4" /></button>
        </div>
        <div class="px-4 py-3 grid grid-cols-3 gap-2 text-center">
          <div>
            <p class="text-xs text-[var(--color-text-tertiary)]">成交日期</p>
            <p class="text-sm font-semibold">{{ selected.deal.dealDate || '-' }}</p>
          </div>
          <div>
            <p class="text-xs text-[var(--color-text-tertiary)]">成交总价</p>
            <p class="text-sm font-semibold text-[var(--color-danger)]">{{ selected.deal.dealPrice != null ? Number(selected.deal.dealPrice) + '万' : '-' }}</p>
          </div>
          <div>
            <p class="text-xs text-[var(--color-text-tertiary)]">成交单价</p>
            <p class="text-sm font-semibold text-[var(--color-danger)]">{{ dealUnitPrice(selected.deal) }}</p>
          </div>
          <div>
            <p class="text-xs text-[var(--color-text-tertiary)]">建筑面积</p>
            <p class="text-sm font-semibold">{{ selected.deal.houseArea != null ? Number(selected.deal.houseArea) + '㎡' : '-' }}</p>
          </div>
          <div>
            <p class="text-xs text-[var(--color-text-tertiary)]">一手买入价</p>
            <p class="text-sm font-semibold">{{ selected.deal.yfyj != null ? Number(selected.deal.yfyj) + '万' : '-' }}</p>
          </div>
          <div>
            <p class="text-xs text-[var(--color-text-tertiary)]">楼栋/单元</p>
            <p class="text-sm font-semibold">{{ (selected.deal.buildingNo || selected.buildingNo || '-') }} / {{ selected.deal.unitNo || '-' }}</p>
          </div>
          <div v-if="selected.deal.remark" class="col-span-3">
            <p class="text-xs text-[var(--color-text-tertiary)]">备注</p>
            <p class="text-sm font-semibold">{{ selected.deal.remark }}</p>
          </div>
        </div>
      </template>

      <!-- 普通房源（一房一价） -->
      <template v-else>
        <div class="flex items-center justify-between px-4 py-2.5 border-b border-gray-50">
          <span class="text-sm font-bold text-[var(--color-text-primary)]">
            {{ selected.buildingName || (selected.buildingNo ? selected.buildingNo + '号楼' : '') }}
            <span v-if="selected.roomNo" class="text-[var(--color-primary)] ml-1">{{ selected.roomNo }}室</span>
          </span>
          <button class="text-gray-400 hover:text-gray-600" @click="closeSelected"><X class="w-4 h-4" /></button>
        </div>
        <div v-if="selected.found" class="px-4 py-3 grid grid-cols-3 gap-2 text-center">
          <div>
            <p class="text-xs text-[var(--color-text-tertiary)]">面积</p>
            <p class="text-sm font-semibold">{{ selected.area ?? '-' }}㎡</p>
          </div>
          <div>
            <p class="text-xs text-[var(--color-text-tertiary)]">备案单价</p>
            <p class="text-sm font-semibold text-[var(--color-danger)]">{{ selected.recordUnitPrice ?? '-' }}元/㎡</p>
          </div>
          <div>
            <p class="text-xs text-[var(--color-text-tertiary)]">备案总价</p>
            <p class="text-sm font-semibold text-[var(--color-danger)]">{{ selected.recordTotalPrice ?? '-' }}元</p>
          </div>
          <div>
            <p class="text-xs text-[var(--color-text-tertiary)]">楼栋/单元</p>
            <p class="text-sm font-semibold">{{ selected.buildingNo || '-' }} / {{ selected.unitNo || '-' }}</p>
          </div>
          <div>
            <p class="text-xs text-[var(--color-text-tertiary)]">楼层</p>
            <p class="text-sm font-semibold">{{ selected.floor }}层</p>
          </div>
          <div>
            <p class="text-xs text-[var(--color-text-tertiary)]">状态</p>
            <p class="text-sm font-semibold" :style="{ color: statusColor(selected.houseStatus) }">{{ statusLabel(selected.houseStatus) }}</p>
          </div>
        </div>
        <div v-else class="px-4 py-4 text-sm text-[var(--color-text-tertiary)]">
          {{ selected.floor }}层第 {{ selected.houseIndex + 1 }} 户 · 暂无该房源一房一价数据
        </div>
      </template>
    </div>

    <!-- 指北针 -->
    <div class="absolute top-3 left-3 z-10 pointer-events-none flex flex-col items-center gap-1">
      <div class="w-11 h-11 rounded-full bg-white/85 shadow-sm border border-gray-200 flex items-center justify-center">
        <div ref="compassEl" class="w-full h-full flex items-center justify-center will-change-transform">
          <svg viewBox="0 0 24 24" class="w-5 h-5">
            <path d="M12 2 L17 18 L12 15 L7 18 Z" fill="#e26d61" />
          </svg>
        </div>
      </div>
      <span class="text-[10px] font-medium text-[var(--color-text-tertiary)]">北</span>
    </div>

    <!-- 操作提示 -->
    <div class="absolute top-3 left-1/2 -translate-x-1/2 text-xs text-[var(--color-text-tertiary)] bg-white/80 px-3 py-1.5 rounded-full z-10 pointer-events-none whitespace-nowrap max-w-[60%] truncate">
      {{ hint }}
    </div>

    <!-- 视角控制 -->
    <div class="absolute bottom-4 right-4 z-10 flex flex-col gap-2">
      <button class="px-3 py-1.5 rounded-lg bg-white/90 hover:bg-white text-xs font-medium text-[var(--color-text-secondary)] shadow-sm border border-gray-200 flex items-center gap-1"
        @click="toggleAutoRotate">
        <Pause v-if="autoRotate" class="w-3.5 h-3.5" />
        <Play v-else class="w-3.5 h-3.5" />
        {{ autoRotate ? '停止旋转' : '自动旋转' }}
      </button>
      <button class="px-3 py-1.5 rounded-lg bg-white/90 hover:bg-white text-xs font-medium text-[var(--color-text-secondary)] shadow-sm border border-gray-200 flex items-center gap-1"
        @click="resetView">
        <RotateCcw class="w-3.5 h-3.5" />重置视角
      </button>
    </div>
  </div>
</template>

<script setup>
import { ref, watch, onMounted, onUnmounted } from 'vue'
import { Box, X, Play, Pause, RotateCcw } from 'lucide-vue-next'
import * as THREE from 'three'
import { OrbitControls } from 'three/examples/jsm/controls/OrbitControls.js'
import request from '@/utils/request'

const props = defineProps({
  loupanId: { type: [String, Number], required: true },
  deals: { type: Array, default: () => [] },
  height: { type: String, default: '480px' },
  hint: { type: String, default: '左键旋转 · 滚轮缩放 · 右键平移 · 点击每户查看一房一价' }
})
const emit = defineEmits(['title', 'empty', 'select'])

const container = ref(null)
const compassEl = ref(null)
const loading = ref(true)
const empty = ref(false)
const selected = ref(null)
const autoRotate = ref(false)

const STATUS = {
  0: { label: '未售', color: '#3fbd7f' },
  1: { label: '认购', color: '#f0a93b' },
  2: { label: '已售', color: '#e26d61' },
  3: { label: '抵押', color: '#9b7bd4' },
  4: { label: '保留', color: '#9aa1ad' }
}
// 无数据的户用统一楼体暖米白，避免整栋楼显得灰暗
const BUILDING_COLOR = '#f2ede2'
const DEAL_COLOR = '#ff5a1f'
const DEAL_EMISSIVE = '#c21a00'
function statusColor(s) { return STATUS[s]?.color || BUILDING_COLOR }
function statusLabel(s) { return STATUS[s]?.label || '暂无' }

let renderer = null
let scene = null
let camera = null
let controls = null
let raycaster = null
let pointer = null
let animationId = null
let houseMeshes = []
let houseMap = {}
let hovered = null
let selectedMesh = null
let yfyjIndex = {}
let worldW = 100
let worldH = 100
let initialView = null
let siteBox = null
let siteCenter = { x: 0, z: 0 }
let buildingFoot = []
let roadFoot = []
let sceneReady = false
let currentDeals = []
let dealEntries = []

// 平面图约定上北下南（图面正上方为正北），与改图指北针一致时改此角度
// 世界坐标中 x 向右为东、z 向下为南，真北方向向量为 (sinθ, 0, -cosθ)
const NORTH_RAD = 0
const NORTH_VEC = new THREE.Vector3(Math.sin(NORTH_RAD), 0, -Math.cos(NORTH_RAD))

function digitsOf(s) { return String(s ?? '').replace(/\D/g, '') }

/** 房号末段解析楼层与户序号，如 1101 -> 11 层 1 号、602 -> 6 层 2 号 */
function parseRoomNo(roomNo) {
  const parts = String(roomNo || '').trim().split(/[-－—_\s]+/).filter(Boolean)
  const seg = parts.length ? parts[parts.length - 1] : ''
  const d = digitsOf(seg)
  if (!d) return { floor: 1, roomIdx: 0 }
  if (d.length <= 2) return { floor: 1, roomIdx: parseInt(d, 10) || 0 }
  return {
    floor: parseInt(d.slice(0, -2), 10) || 1,
    roomIdx: parseInt(d.slice(-2), 10) || 0
  }
}

function floorOf(roomNo) { return parseRoomNo(roomNo).floor }
function roomIdx(roomNo) { return parseRoomNo(roomNo).roomIdx }

function buildYfyjIndex(list) {
  const byBuilding = {}
  for (const r of list || []) {
    const bn = String(r.buildingNo ?? '')
    const floor = floorOf(r.roomNo)
    if (!byBuilding[bn]) byBuilding[bn] = {}
    if (!byBuilding[bn][floor]) byBuilding[bn][floor] = []
    byBuilding[bn][floor].push(r)
  }
  for (const bn in byBuilding) {
    for (const f in byBuilding[bn]) {
      byBuilding[bn][f].sort((a, b) => {
        const un = String(a.unitNo || '').localeCompare(String(b.unitNo || ''), undefined, { numeric: true })
        if (un !== 0) return un
        return roomIdx(a.roomNo) - roomIdx(b.roomNo)
      })
    }
  }
  return byBuilding
}

function findHouse(buildingNo, floor, houseIndex) {
  const recs = yfyjIndex[buildingNo]?.[floor]
  return recs ? recs[houseIndex] : null
}

/** 成交记录的楼栋号：优先取 buildingNo，缺失时尝试从房号「X幢X单元X室」首段解析 */
function dealBuildingNo(d) {
  if (d?.buildingNo != null && String(d.buildingNo).trim() !== '') return digitsOf(d.buildingNo) || String(d.buildingNo).trim()
  const parts = String(d?.roomNo || '').trim().split(/[-－—_\s]+/).filter(Boolean)
  if (parts.length >= 2) return digitsOf(parts[0]) || parts[0]
  return ''
}

/** 成交记录对应的楼层与户索引（按一房一价同层排序定位） */
function resolveDealHouse(deal) {
  const bn = dealBuildingNo(deal)
  if (!bn) return null
  const roomNo = String(deal.roomNo ?? '')
  const info = parseRoomNo(roomNo)
  let floor = info.floor
  let houseIndex = -1
  const recs = yfyjIndex?.[bn]?.[floor]
  if (recs && recs.length) {
    houseIndex = recs.findIndex(r => String(r.roomNo) === roomNo || (roomNo && digitsOf(r.roomNo) === digitsOf(roomNo)))
    if (houseIndex < 0 && info.roomIdx) houseIndex = recs.findIndex(r => roomIdx(r.roomNo) === info.roomIdx)
    if (houseIndex < 0) houseIndex = Math.max(0, info.roomIdx - 1)
  } else {
    houseIndex = Math.max(0, info.roomIdx - 1)
  }
  return { buildingNo: bn, floor, houseIndex }
}

function dealUnitPrice(d) {
  if (d?.dealPrice == null || !d?.houseArea) return '-'
  return (Number(d.dealPrice) * 10000 / Number(d.houseArea)).toFixed(0) + '元/㎡'
}

function clearDealHighlights() {
  for (const entry of dealEntries) {
    if (entry.sprite) {
      scene?.remove(entry.sprite)
      entry.sprite.material?.map?.dispose()
      entry.sprite.material?.dispose()
    }
    const mesh = entry.mesh
    if (mesh?.material) {
      mesh.material.color.set(entry.baseColor)
      if (mesh.material.emissive) {
        mesh.material.emissive.set(entry.baseEmissive)
        mesh.material.emissiveIntensity = 1
      }
      delete mesh.userData.deal
    }
  }
  dealEntries = []
}

function applyDealHighlights() {
  clearDealHighlights()
  if (!sceneReady || !scene) return
  const deals = (currentDeals || []).filter(Boolean)
  if (!deals.length) return
  scene.updateMatrixWorld(true)
  const tmp = new THREE.Vector3()
  const seen = new Set()
  deals.forEach((deal, i) => {
    const pos = resolveDealHouse(deal)
    if (!pos) return
    const key = `${pos.buildingNo}|${pos.floor}|${pos.houseIndex}`
    if (seen.has(key)) return
    const mesh = houseMap[key]
    if (!mesh) return
    seen.add(key)
    const mat = mesh.material
    const baseColor = '#' + mat.color.getHexString()
    const baseEmissive = mat.emissive ? mat.emissive.getHex() : 0
    mat.color.set(DEAL_COLOR)
    if (mat.emissive) {
      mat.emissive.set(DEAL_EMISSIVE)
      mat.emissiveIntensity = 0.7
    }
    mat.roughness = 0.7
    mesh.userData.deal = deal

    mesh.getWorldPosition(tmp)
    const label = `${pos.buildingNo}号楼 ${deal.roomNo || ''} 成交`
    const sprite = makeDealTag(label)
    sprite.position.set(tmp.x, tmp.y + 2.4, tmp.z)
    scene.add(sprite)

    dealEntries.push({ mesh, sprite, deal, phase: i * 1.3, baseColor, baseEmissive })
  })
}

/** 成交标签（橙红底白字） */
function makeDealTag(text) {
  const canvas = document.createElement('canvas')
  const w = 512, h = 112
  canvas.width = w
  canvas.height = h
  const ctx = canvas.getContext('2d')
  const r = 28
  ctx.fillStyle = 'rgba(234, 88, 12, 0.94)'
  ctx.beginPath()
  ctx.moveTo(r, 0)
  ctx.arcTo(w, 0, w, h, r)
  ctx.arcTo(w, h, 0, h, r)
  ctx.arcTo(0, h, 0, 0, r)
  ctx.arcTo(0, 0, w, 0, r)
  ctx.closePath()
  ctx.fill()
  ctx.fillStyle = '#ffffff'
  ctx.font = 'bold 40px "PingFang SC", "Microsoft YaHei", sans-serif'
  ctx.textAlign = 'center'
  ctx.textBaseline = 'middle'
  ctx.fillText(text, w / 2, h / 2 + 2)
  const tex = new THREE.CanvasTexture(canvas)
  tex.colorSpace = THREE.SRGBColorSpace
  tex.minFilter = THREE.LinearFilter
  const mat = new THREE.SpriteMaterial({ map: tex, depthTest: false, transparent: true })
  const sprite = new THREE.Sprite(mat)
  sprite.scale.set(7.6, 1.66, 1)
  sprite.renderOrder = 10
  return sprite
}

async function fetchData() {
  loading.value = true
  empty.value = false
  selected.value = null
  try {
    const id = props.loupanId
    const [sceneData, yfyjList, loupanDetail] = await Promise.all([
      request.get(`/public/loupans/${id}/3d`),
      request.get(`/public/loupans/${id}/yfyj`).catch(() => []),
      request.get(`/public/loupans/${id}`).catch(() => null)
    ])
    emit('title', loupanDetail?.projectName || '')
    yfyjIndex = buildYfyjIndex(yfyjList || [])
    const sceneInfo = sceneData?.scene
    const buildings = sceneData?.buildings || []
    const roads = sceneData?.roads || []
    if (!sceneInfo && !buildings.length) { empty.value = true; emit('empty'); return }
    initThree(sceneInfo, buildings, roads)
    sceneReady = true
    applyDealHighlights()
  } catch (e) {
    empty.value = true
    emit('empty')
  } finally {
    loading.value = false
  }
}

function worldX(nx) { return (nx - 0.5) * worldW }
function worldZ(ny) { return (ny - 0.5) * worldH }

// 固定种子随机数，保证每次打开树木分布一致
function makeRng(seed) {
  let s = seed >>> 0
  return () => {
    s = (Math.imul(s, 1664525) + 1013904223) >>> 0
    return s / 4294967296
  }
}
function pointInPoly(x, z, poly) {
  let inside = false
  for (let i = 0, j = poly.length - 1; i < poly.length; j = i++) {
    const xi = poly[i].x, zi = poly[i].z, xj = poly[j].x, zj = poly[j].z
    if (((zi > z) !== (zj > z)) && (x < (xj - xi) * (z - zi) / (zj - zi) + xi)) inside = !inside
  }
  return inside
}
function distPointSeg(px, pz, ax, az, bx, bz) {
  const dx = bx - ax, dz = bz - az
  const l2 = dx * dx + dz * dz
  let t = l2 > 0 ? ((px - ax) * dx + (pz - az) * dz) / l2 : 0
  t = Math.max(0, Math.min(1, t))
  return Math.hypot(px - (ax + dx * t), pz - (az + dz * t))
}
function polyClearance(x, z, poly) {
  if (pointInPoly(x, z, poly)) return 0
  let d = Infinity
  for (let i = 0; i < poly.length; i++) {
    const a = poly[i], b = poly[(i + 1) % poly.length]
    d = Math.min(d, distPointSeg(x, z, a.x, a.z, b.x, b.z))
  }
  return d
}
function footprintAxis(pts) {
  let bestLen = -1, theta = 0
  for (let i = 0; i < pts.length; i++) {
    const p = pts[i], q = pts[(i + 1) % pts.length]
    const d = Math.hypot(q.x - p.x, q.z - p.z)
    if (d > bestLen) { bestLen = d; theta = Math.atan2(q.z - p.z, q.x - p.x) }
  }
  const cos = Math.cos(theta), sin = Math.sin(theta)
  let minS = Infinity, maxS = -Infinity, sumX = 0, sumZ = 0
  for (const p of pts) {
    const s = -p.x * sin + p.z * cos
    if (s < minS) minS = s
    if (s > maxS) maxS = s
    sumX += p.x
    sumZ += p.z
  }
  return {
    len: Math.max(bestLen, 0.5), theta,
    ux: cos, uz: sin, px: -sin, pz: cos,
    wid: Math.max(maxS - minS, 0.4),
    cx: sumX / pts.length, cz: sumZ / pts.length
  }
}

function initThree(sceneInfo, buildings, roads = []) {
  const el = container.value
  const width = el.clientWidth
  const height = el.clientHeight

  renderer = new THREE.WebGLRenderer({ antialias: true })
  renderer.setSize(width, height)
  renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2))
  renderer.outputColorSpace = THREE.SRGBColorSpace
  renderer.shadowMap.enabled = true
  renderer.shadowMap.type = THREE.PCFSoftShadowMap
  renderer.toneMapping = THREE.ACESFilmicToneMapping
  renderer.toneMappingExposure = 1.05
  el.appendChild(renderer.domElement)

  scene = new THREE.Scene()
  // 天空渐变背景（上浅蓝 → 下暖白）
  const bgCanvas = document.createElement('canvas')
  bgCanvas.width = 16
  bgCanvas.height = 256
  const bctx = bgCanvas.getContext('2d')
  const bgGrad = bctx.createLinearGradient(0, 0, 0, 256)
  bgGrad.addColorStop(0, '#cfe0f2')
  bgGrad.addColorStop(0.55, '#e7edf4')
  bgGrad.addColorStop(1, '#f1f0ea')
  bctx.fillStyle = bgGrad
  bctx.fillRect(0, 0, 16, 256)
  const bgTex = new THREE.CanvasTexture(bgCanvas)
  bgTex.colorSpace = THREE.SRGBColorSpace
  scene.background = bgTex

  // 世界尺寸：按平面图宽高比，长边映射到 150（拉开楼栋间距，避免拥挤）
  const W = sceneInfo?.floorPlanWidth || 1000
  const H = sceneInfo?.floorPlanHeight || 1000
  const maxDim = Math.max(W, H, 1)
  worldW = W / maxDim * 150
  worldH = H / maxDim * 150
  const span = Math.max(worldW, worldH)

  camera = new THREE.PerspectiveCamera(45, width / height, 0.1, 2000)

  // 以楼栋+道路实际范围自动取景：聚焦小区主体，避免楼群只占画面中间一小块
  let minX = Infinity, maxX = -Infinity, minZ = Infinity, maxZ = -Infinity
  const extendBox = (poly) => {
    for (const p of poly || []) {
      const x = worldX(p.x), z = worldZ(p.y)
      if (x < minX) minX = x
      if (x > maxX) maxX = x
      if (z < minZ) minZ = z
      if (z > maxZ) maxZ = z
    }
  }
  for (const b of buildings) extendBox(b.polygonData || b.polygon)
  for (const r of roads) extendBox(r.polygonData || r.polygon)
  if (!isFinite(minX)) { minX = -worldW / 2; maxX = worldW / 2; minZ = -worldH / 2; maxZ = worldH / 2 }
  // 外扩少量取景边距
  const fitPad = 2
  minX -= fitPad; maxX += fitPad; minZ -= fitPad; maxZ += fitPad
  const focusX = (minX + maxX) / 2
  const focusZ = (minZ + maxZ) / 2
  siteBox = { minX, maxX, minZ, maxZ }
  siteCenter = { x: focusX, z: focusZ }
  const focusSpan = Math.max(maxX - minX, maxZ - minZ, 20)
  const maxTotalH = Math.max(6, ...buildings.map(b => Math.max(1, b.floorCount || 1) * ((Number(b.floorHeight) || 3) / 2.5)))
  const targetY = maxTotalH * 0.3
  const focusRadius = Math.hypot(focusSpan * 0.56, maxTotalH * 0.55)

  // 相机抬高俯角：接近鸟瞰视角，减少前后排楼栋互相遮挡，清晰呈现楼栋分布
  // 默认上北下南：相机位于正南方向（+Z）朝正北（-Z）俯视
  const dir = new THREE.Vector3(-Math.sin(NORTH_RAD), 1.3, Math.cos(NORTH_RAD)).normalize()
  const vFov = 45 * Math.PI / 180
  const hFov = 2 * Math.atan(Math.tan(vFov / 2) * Math.max(width / Math.max(height, 1), 0.4))
  const fitFov = Math.min(vFov, hFov)
  const camDist = focusRadius / Math.sin(fitFov / 2) * 0.72
  camera.position.set(focusX + dir.x * camDist, targetY + dir.y * camDist, focusZ + dir.z * camDist)
  initialView = {
    pos: camera.position.clone(),
    target: new THREE.Vector3(focusX, targetY, focusZ)
  }

  controls = new OrbitControls(camera, renderer.domElement)
  controls.target.set(focusX, targetY, focusZ)
  controls.enableDamping = true
  controls.dampingFactor = 0.08
  controls.maxPolarAngle = Math.PI / 2 - 0.03
  controls.minDistance = 10
  controls.maxDistance = span * 3

  // 光照：环境光 + 半球光（天光/地光）+ 方向光（投影）
  scene.add(new THREE.AmbientLight(0xffffff, 0.35))
  const hemi = new THREE.HemisphereLight(0xffffff, 0xd8dfe6, 0.45)
  scene.add(hemi)
  const sun = new THREE.DirectionalLight(0xfff2e0, 2.3)
  sun.position.set(span * 0.7, span * 1.2, span * 0.5)
  sun.castShadow = true
  sun.shadow.mapSize.width = 4096
  sun.shadow.mapSize.height = 4096
  const sc = span * 0.72
  sun.shadow.camera.left = -sc
  sun.shadow.camera.right = sc
  sun.shadow.camera.top = sc
  sun.shadow.camera.bottom = -sc
  sun.shadow.camera.near = 1
  sun.shadow.camera.far = span * 3
  sun.shadow.bias = -0.0003
  sun.shadow.normalBias = 0.01
  sun.shadow.radius = 6
  scene.add(sun)

  // 地面：浅草绿 + 接收阴影
  const ground = new THREE.Mesh(
    new THREE.PlaneGeometry(span * 4, span * 4),
    new THREE.MeshStandardMaterial({ color: 0xd8e3c9, roughness: 1, metalness: 0 })
  )
  ground.rotation.x = -Math.PI / 2
  ground.receiveShadow = true
  scene.add(ground)

  // 淡网格，增强空间感
  const grid = new THREE.GridHelper(span * 4, 48, 0xd2dac6, 0xdadfce)
  grid.position.y = 0.01
  grid.material.transparent = true
  grid.material.opacity = 0.12
  scene.add(grid)

  // 道路（在楼栋之前绘制，贴地放置）
  renderRoads(roads)

  // 景观细节：绿化树木、路灯
  renderLandscape(buildings, roads)

  // 楼栋（每户一个方块）
  houseMeshes = []
  houseMap = {}
  for (const b of buildings) renderBuilding(b)

  raycaster = new THREE.Raycaster()
  pointer = new THREE.Vector2()

  renderer.domElement.addEventListener('pointermove', onPointerMove)
  renderer.domElement.addEventListener('click', onClick)
  window.addEventListener('resize', onResize)

  animate()
}

/** 渲染道路：按归一化多边形生成贴地灰色路面 + 白色虚线中线 + 道路名称 */
function renderRoads(roads) {
  for (const r of roads || []) {
    const pts = (r.polygonData || r.polygon || []).map(p => ({ x: worldX(p.x), z: worldZ(p.y) }))
    if (pts.length < 3) continue

    // 用 ShapeGeometry 生成路面（Shape 在 XY 平面，旋转 -90° 平铺到 XZ 平面）
    const shape = new THREE.Shape()
    shape.moveTo(pts[0].x, -pts[0].z)
    for (let i = 1; i < pts.length; i++) shape.lineTo(pts[i].x, -pts[i].z)
    shape.closePath()
    const mesh = new THREE.Mesh(
      new THREE.ShapeGeometry(shape),
      new THREE.MeshStandardMaterial({ color: 0x6f767e, roughness: 0.95, metalness: 0, side: THREE.DoubleSide })
    )
    mesh.rotation.x = -Math.PI / 2
    mesh.position.y = 0.06
    mesh.receiveShadow = true
    scene.add(mesh)

    // 路缘白线
    const curbPts = pts.map(p => new THREE.Vector3(p.x, 0.085, p.z))
    curbPts.push(new THREE.Vector3(pts[0].x, 0.085, pts[0].z))
    scene.add(new THREE.Line(
      new THREE.BufferGeometry().setFromPoints(curbPts),
      new THREE.LineBasicMaterial({ color: 0xe9ece7, transparent: true, opacity: 0.8 })
    ))

    // 中线：沿最长边方向的白色虚线
    let bestLen = 0, theta = 0
    for (let i = 0; i < pts.length; i++) {
      const p = pts[i], q = pts[(i + 1) % pts.length]
      const d = Math.hypot(q.x - p.x, q.z - p.z)
      if (d > bestLen) { bestLen = d; theta = Math.atan2(q.z - p.z, q.x - p.x) }
    }
    const cx = pts.reduce((s, p) => s + p.x, 0) / pts.length
    const cz = pts.reduce((s, p) => s + p.z, 0) / pts.length
    const ux = Math.cos(theta), uz = Math.sin(theta)
    const half = Math.max(bestLen / 2 - 0.8, 0)
    if (half > 0.5) {
      const dashGeo = new THREE.BufferGeometry().setFromPoints([
        new THREE.Vector3(cx - ux * half, 0.1, cz - uz * half),
        new THREE.Vector3(cx + ux * half, 0.1, cz + uz * half)
      ])
      const dash = new THREE.Line(dashGeo, new THREE.LineDashedMaterial({
        color: 0xffffff, dashSize: 1.3, gapSize: 1.5, transparent: true, opacity: 0.6
      }))
      dash.computeLineDistances()
      scene.add(dash)
    }

    // 道路名称标签
    if (r.roadName) {
      const sprite = makeRoadLabel(r.roadName)
      sprite.position.set(cx, 2.6, cz)
      scene.add(sprite)
    }
  }
}

/** 道路名称标签（浅色底深色字） */
function makeRoadLabel(text) {
  const canvas = document.createElement('canvas')
  const w = 512, h = 128
  canvas.width = w
  canvas.height = h
  const ctx = canvas.getContext('2d')
  const r = 28
  ctx.fillStyle = 'rgba(255, 255, 255, 0.9)'
  ctx.beginPath()
  ctx.moveTo(r, 0)
  ctx.arcTo(w, 0, w, h, r)
  ctx.arcTo(w, h, 0, h, r)
  ctx.arcTo(0, h, 0, 0, r)
  ctx.arcTo(0, 0, w, 0, r)
  ctx.closePath()
  ctx.fill()
  ctx.fillStyle = '#374151'
  ctx.font = 'bold 56px "PingFang SC", "Microsoft YaHei", sans-serif'
  ctx.textAlign = 'center'
  ctx.textBaseline = 'middle'
  ctx.fillText(text, w / 2, h / 2 + 2)
  const tex = new THREE.CanvasTexture(canvas)
  tex.colorSpace = THREE.SRGBColorSpace
  tex.minFilter = THREE.LinearFilter
  const mat = new THREE.SpriteMaterial({ map: tex, depthTest: false, transparent: true })
  const sprite = new THREE.Sprite(mat)
  sprite.scale.set(9.5, 2.4, 1)
  return sprite
}

/** 兼容多材质数组的发光设置（hover/选中高亮） */
function setMeshEmissive(mesh, hex) {
  if (!mesh) return
  const mats = Array.isArray(mesh.material) ? mesh.material : [mesh.material]
  for (const m of mats) if (m.emissive) m.emissive.setHex(hex)
}

/** 恢复房源方块原始发光/颜色（成交高亮房保持橙色底） */
function restoreMeshVisual(mesh) {
  if (!mesh?.material) return
  if (mesh.userData.deal) {
    mesh.material.color.set(DEAL_COLOR)
    if (mesh.material.emissive) {
      mesh.material.emissive.set(DEAL_EMISSIVE)
      mesh.material.emissiveIntensity = 0.7
    }
  } else {
    setMeshEmissive(mesh, 0x000000)
  }
}

/** 景观细节：道路两侧行道树、路灯 */
function renderLandscape(buildings, roads) {
  const rng = makeRng(20261225)
  buildingFoot = buildings
    .map(b => (b.polygonData || b.polygon || []).map(p => ({ x: worldX(p.x), z: worldZ(p.y) })))
    .filter(p => p.length >= 3)
  roadFoot = (roads || []).map(r => {
    const pts = (r.polygonData || r.polygon || []).map(p => ({ x: worldX(p.x), z: worldZ(p.y) }))
    if (pts.length < 3) return null
    const ax = footprintAxis(pts)
    return { pts, cx: ax.cx, cz: ax.cz, len: ax.len, ux: ax.ux, uz: ax.uz, px: ax.px, pz: ax.pz, halfW: ax.wid / 2 }
  }).filter(Boolean)

  renderTrees(rng)
  renderStreetLights()
}

/** 绿化树木：道路两侧行道树，用 InstancedMesh 合并渲染 */
function renderTrees(rng) {
  const trees = []
  const canPlace = (x, z) => {
    if (!siteBox) return false
    if (x < siteBox.minX - 14 || x > siteBox.maxX + 14 || z < siteBox.minZ - 14 || z > siteBox.maxZ + 14) return false
    for (const poly of buildingFoot) if (polyClearance(x, z, poly) < 1.5) return false
    for (const r of roadFoot) if (polyClearance(x, z, r.pts) < 0.9) return false
    return true
  }
  const tryAdd = (x, z, gap = 1.7) => {
    if (trees.length >= 210) return
    if (!canPlace(x, z)) return
    for (const t of trees) if (Math.hypot(t.x - x, t.z - z) < gap) return
    trees.push({ x, z, s: 0.8 + rng() * 0.55, rot: rng() * Math.PI * 2 })
  }

  // 道路两侧行道树
  for (const r of roadFoot) {
    for (let s = -r.len / 2 + 2.5; s <= r.len / 2 - 2.5; s += 4.4) {
      for (const side of [-1, 1]) {
        if (rng() < 0.18) continue
        const off = r.halfW + 1.7
        tryAdd(
          r.cx + r.ux * s + r.px * side * off + (rng() - 0.5) * 0.6,
          r.cz + r.uz * s + r.pz * side * off + (rng() - 0.5) * 0.6,
          1.6
        )
      }
    }
  }

  if (!trees.length) return

  const trunkGeo = new THREE.CylinderGeometry(0.11, 0.16, 1.15, 5)
  trunkGeo.translate(0, 0.575, 0)
  const trunks = new THREE.InstancedMesh(
    trunkGeo,
    new THREE.MeshStandardMaterial({ color: 0x8a6c4e, roughness: 1 }),
    trees.length
  )
  const crownGeo = new THREE.IcosahedronGeometry(1, 1)
  const crowns = new THREE.InstancedMesh(
    crownGeo,
    new THREE.MeshStandardMaterial({ color: 0xffffff, roughness: 0.95, flatShading: true }),
    trees.length * 2
  )
  const dummy = new THREE.Object3D()
  const palette = [0x7eae5b, 0x6a9e54, 0x8fbd6c, 0x5f9450, 0x9ac37b, 0x74a85f]
  trees.forEach((t, i) => {
    const s = t.s
    dummy.position.set(t.x, 0, t.z)
    dummy.rotation.set(0, t.rot, 0)
    dummy.scale.set(s, s, s)
    dummy.updateMatrix()
    trunks.setMatrixAt(i, dummy.matrix)

    const c = new THREE.Color(palette[Math.floor(rng() * palette.length) % palette.length])
    dummy.position.set(t.x, 1.05 * s + 0.9 * s, t.z)
    dummy.rotation.set((rng() - 0.5) * 0.4, t.rot, (rng() - 0.5) * 0.4)
    dummy.scale.set(1.15 * s, 1.35 * s, 1.15 * s)
    dummy.updateMatrix()
    crowns.setMatrixAt(i * 2, dummy.matrix)
    crowns.setColorAt(i * 2, c)

    dummy.position.set(t.x + 0.55 * s, 1.05 * s + 1.5 * s, t.z - 0.35 * s)
    dummy.rotation.set(0, rng() * Math.PI * 2, 0)
    dummy.scale.set(0.8 * s, 0.85 * s, 0.8 * s)
    dummy.updateMatrix()
    crowns.setMatrixAt(i * 2 + 1, dummy.matrix)
    crowns.setColorAt(i * 2 + 1, c.clone().offsetHSL(0, 0, 0.05))
  })
  trunks.castShadow = true
  trunks.receiveShadow = true
  crowns.castShadow = true
  crowns.receiveShadow = true
  trunks.instanceMatrix.needsUpdate = true
  crowns.instanceMatrix.needsUpdate = true
  if (crowns.instanceColor) crowns.instanceColor.needsUpdate = true
  scene.add(trunks)
  scene.add(crowns)
}

/** 道路路灯：灯杆 + 暖色灯头 */
function renderStreetLights() {
  const poleGeo = new THREE.CylinderGeometry(0.055, 0.075, 2.3, 6)
  poleGeo.translate(0, 1.15, 0)
  const lampGeo = new THREE.SphereGeometry(0.16, 10, 8)
  const poleMat = new THREE.MeshStandardMaterial({ color: 0x4b5563, roughness: 0.6, metalness: 0.4 })
  const lampMat = new THREE.MeshStandardMaterial({ color: 0xfff6d8, emissive: 0xffe9a8, emissiveIntensity: 1.4, roughness: 0.4 })
  for (const r of roadFoot) {
    let idx = 0
    for (let s = -r.len / 2 + 4; s <= r.len / 2 - 4; s += 11, idx++) {
      const side = idx % 2 === 0 ? 1 : -1
      const off = r.halfW + 0.45
      const x = r.cx + r.ux * s + r.px * side * off
      const z = r.cz + r.uz * s + r.pz * side * off
      let blocked = false
      for (const poly of buildingFoot) {
        if (polyClearance(x, z, poly) < 0.5) { blocked = true; break }
      }
      if (blocked) continue
      const pole = new THREE.Mesh(poleGeo, poleMat)
      pole.position.set(x, 0.05, z)
      pole.castShadow = true
      scene.add(pole)
      const lamp = new THREE.Mesh(lampGeo, lampMat)
      lamp.position.set(x, 2.52, z)
      scene.add(lamp)
    }
  }
}

function renderBuilding(b) {
  const pts = (b.polygonData || b.polygon || []).map(p => ({ x: worldX(p.x), z: worldZ(p.y) }))
  if (!pts.length) return

  // 长轴方向：取最长边（楼栋真实朝向），避免用对角线把楼栋撑大
  let bestLen = -1, theta = 0
  for (let i = 0; i < pts.length; i++) {
    const p = pts[i], q = pts[(i + 1) % pts.length]
    const d = Math.hypot(q.x - p.x, q.z - p.z)
    if (d > bestLen) { bestLen = d; theta = Math.atan2(q.z - p.z, q.x - p.x) }
  }
  const len = Math.max(bestLen, 0.5)
  const cos = Math.cos(theta), sin = Math.sin(theta)

  // 楼栋厚度 = 顶点在垂直方向上的投影宽度；中心取顶点均值
  let minS = Infinity, maxS = -Infinity, sumX = 0, sumZ = 0
  for (const p of pts) {
    const s = -p.x * sin + p.z * cos
    if (s < minS) minS = s
    if (s > maxS) maxS = s
    sumX += p.x
    sumZ += p.z
  }
  const centerX = sumX / pts.length
  const centerZ = sumZ / pts.length
  // polygon 已是按屋顶轮廓校正的真实楼栋占地（长轴朝东西向偏南），进深无需再压缩
  const wid = Math.max(maxS - minS, 0.4)

  const floorCount = Math.max(1, b.floorCount || 1)
  const housesPerFloor = Math.max(1, b.housesPerFloor || 1)
  // 世界比例约 1 单位 ≈ 2.5m（平面图长边映射到 150），层高米数需换算为世界单位，避免楼栋被拉高一倍
  const floorHeight = (Number(b.floorHeight) || 3) / 2.5
  const totalH = floorCount * floorHeight
  const cellLen = len / housesPerFloor

  // 用 group 统一旋转到楼栋朝向，方块沿局部 X 轴（长轴）排布
  const group = new THREE.Group()
  group.position.set(centerX, 0, centerZ)
  group.rotation.y = -theta

  for (let f = 0; f < floorCount; f++) {
    for (let h = 0; h < housesPerFloor; h++) {
      const rec = findHouse(b.buildingNo, f + 1, h)
      const lx = -len / 2 + cellLen * (h + 0.5)
      const geo = new THREE.BoxGeometry(cellLen * 0.998, floorHeight * 0.998, wid * 0.998)
      const mat = new THREE.MeshStandardMaterial({ color: statusColor(rec?.houseStatus), roughness: 0.92, metalness: 0.02 })
      const mesh = new THREE.Mesh(geo, mat)
      mesh.position.set(lx, f * floorHeight + floorHeight / 2, 0)
      mesh.castShadow = true
      mesh.receiveShadow = true
      mesh.userData = {
        type: 'house',
        buildingNo: b.buildingNo,
        buildingName: b.buildingName,
        floor: f + 1,
        houseIndex: h,
        record: rec
      }
      group.add(mesh)
      houseMeshes.push(mesh)
      houseMap[`${b.buildingNo}|${f + 1}|${h}`] = mesh
    }
  }

  // 整栋楼轮廓线，强化建筑整体感
  const outline = new THREE.LineSegments(
    new THREE.EdgesGeometry(new THREE.BoxGeometry(len, totalH, wid)),
    new THREE.LineBasicMaterial({ color: 0x8f8a7e, transparent: true, opacity: 0.5 })
  )
  outline.position.y = totalH / 2
  group.add(outline)

  // 楼层分隔线：每两层一条淡色水平线，增强住宅楼体感
  const floorLineMat = new THREE.LineBasicMaterial({ color: 0xb0aa9c, transparent: true, opacity: 0.3 })
  for (let f = 2; f < floorCount; f += 2) {
    const y = f * floorHeight
    const ring = new THREE.BufferGeometry().setFromPoints([
      new THREE.Vector3(-len / 2, y, -wid / 2),
      new THREE.Vector3(len / 2, y, -wid / 2),
      new THREE.Vector3(len / 2, y, wid / 2),
      new THREE.Vector3(-len / 2, y, wid / 2),
      new THREE.Vector3(-len / 2, y, -wid / 2)
    ])
    group.add(new THREE.Line(ring, floorLineMat))
  }

  scene.add(group)

  // 楼栋标签（楼顶上方悬浮文字）
  const labelText = b.buildingName || (b.buildingNo ? b.buildingNo + '号楼' : '')
  if (labelText) {
    const sprite = makeLabel(labelText)
    sprite.position.set(centerX, totalH + 1.2, centerZ)
    scene.add(sprite)
  }
}

/** 用 Canvas 生成楼栋文字标签（始终面向相机） */
function makeLabel(text) {
  const canvas = document.createElement('canvas')
  const w = 288, h = 80
  canvas.width = w
  canvas.height = h
  const ctx = canvas.getContext('2d')
  ctx.clearRect(0, 0, w, h)
  // 半透明深色圆角背景
  ctx.fillStyle = 'rgba(30, 40, 55, 0.78)'
  const r = 18
  ctx.beginPath()
  ctx.moveTo(r, 0)
  ctx.arcTo(w, 0, w, h, r)
  ctx.arcTo(w, h, 0, h, r)
  ctx.arcTo(0, h, 0, 0, r)
  ctx.arcTo(0, 0, w, 0, r)
  ctx.closePath()
  ctx.fill()
  ctx.fillStyle = '#ffffff'
  ctx.font = 'bold 34px "PingFang SC", "Microsoft YaHei", sans-serif'
  ctx.textAlign = 'center'
  ctx.textBaseline = 'middle'
  ctx.fillText(text, w / 2, h / 2 + 2)

  const tex = new THREE.CanvasTexture(canvas)
  tex.colorSpace = THREE.SRGBColorSpace
  tex.minFilter = THREE.LinearFilter
  const mat = new THREE.SpriteMaterial({ map: tex, depthTest: false, transparent: true })
  const sprite = new THREE.Sprite(mat)
  sprite.scale.set(9, 2.5, 1)
  return sprite
}

function setPointer(e) {
  const rect = renderer.domElement.getBoundingClientRect()
  pointer.x = ((e.clientX - rect.left) / rect.width) * 2 - 1
  pointer.y = -((e.clientY - rect.top) / rect.height) * 2 + 1
}

function pick(e) {
  setPointer(e)
  raycaster.setFromCamera(pointer, camera)
  const hits = raycaster.intersectObjects(houseMeshes, false)
  return hits.length ? hits[0].object : null
}

function onPointerMove(e) {
  const m = pick(e)
  if (hovered === m) return
  if (hovered && hovered !== selectedMesh) restoreMeshVisual(hovered)
  hovered = m
  if (m && m !== selectedMesh) setMeshEmissive(m, 0x222222)
  renderer.domElement.style.cursor = m ? 'pointer' : 'grab'
}

function closeSelected() {
  if (selectedMesh) { restoreMeshVisual(selectedMesh); selectedMesh = null }
  selected.value = null
  emit('select', null)
}

function onClick(e) {
  const m = pick(e)
  if (!m) { closeSelected(); return }
  const u = m.userData
  if (selectedMesh && selectedMesh !== m) restoreMeshVisual(selectedMesh)
  selectedMesh = m
  setMeshEmissive(m, 0x1155cc)
  if (u.deal) {
    selected.value = {
      mode: 'deal',
      deal: u.deal,
      buildingNo: u.buildingNo,
      buildingName: u.buildingName,
      floor: u.floor,
      houseIndex: u.houseIndex
    }
    emit('select', u.deal)
    return
  }
  const rec = u.record
  selected.value = {
    mode: 'yfyj',
    buildingNo: u.buildingNo,
    buildingName: u.buildingName,
    floor: u.floor,
    houseIndex: u.houseIndex,
    roomNo: rec?.roomNo ?? null,
    unitNo: rec?.unitNo ?? null,
    area: rec?.area ?? null,
    recordUnitPrice: rec?.recordUnitPrice ?? null,
    recordTotalPrice: rec?.recordTotalPrice ?? null,
    houseStatus: rec?.houseStatus ?? null,
    found: !!rec
  }
  emit('select', null)
}

/** 外部选中指定成交记录（如点击成交表格行） */
function selectDealById(id) {
  const entry = dealEntries.find(en => String(en.deal?.id) === String(id))
  if (!entry) {
    const deal = (currentDeals || []).find(d => String(d?.id) === String(id))
    if (deal) {
      const pos = resolveDealHouse(deal) || {}
      selected.value = {
        mode: 'deal',
        deal,
        buildingNo: pos.buildingNo || deal.buildingNo,
        buildingName: '',
        floor: pos.floor || 1,
        houseIndex: pos.houseIndex || 0
      }
      emit('select', deal)
    }
    return
  }
  if (selectedMesh && selectedMesh !== entry.mesh) restoreMeshVisual(selectedMesh)
  selectedMesh = entry.mesh
  setMeshEmissive(entry.mesh, 0x1155cc)
  selected.value = {
    mode: 'deal',
    deal: entry.deal,
    buildingNo: entry.mesh.userData.buildingNo,
    buildingName: entry.mesh.userData.buildingName,
    floor: entry.mesh.userData.floor,
    houseIndex: entry.mesh.userData.houseIndex
  }
  emit('select', entry.deal)
}

function onResize() {
  if (!renderer || !container.value) return
  const w = container.value.clientWidth
  const h = container.value.clientHeight
  camera.aspect = w / h
  camera.updateProjectionMatrix()
  renderer.setSize(w, h)
}

function animate() {
  animationId = requestAnimationFrame(animate)
  controls.update()
  // 成交房源脉冲发光，便于在整栋楼中快速定位
  const t = performance.now() * 0.001
  for (const en of dealEntries) {
    if (en.mesh === selectedMesh || en.mesh === hovered) continue
    const mat = en.mesh.material
    if (mat?.emissive) mat.emissiveIntensity = 0.55 + 0.3 * (0.5 + 0.5 * Math.sin(t * 3 + en.phase))
  }
  renderer.render(scene, camera)
  updateCompass()
}

// 指北针随相机方位旋转：把真北方向投影到相机屏幕坐标，算出偏转角
const _forward = new THREE.Vector3()
const _right = new THREE.Vector3()
const _up = new THREE.Vector3()
const _worldUp = new THREE.Vector3(0, 1, 0)
let lastCompassDeg = null
function updateCompass() {
  if (!compassEl.value || !camera || !controls) return
  _forward.subVectors(controls.target, camera.position).normalize()
  _right.crossVectors(_forward, _worldUp).normalize()
  _up.crossVectors(_right, _forward).normalize()
  const deg = Math.round(Math.atan2(NORTH_VEC.dot(_right), NORTH_VEC.dot(_up)) * 180 / Math.PI)
  if (deg !== lastCompassDeg) {
    lastCompassDeg = deg
    compassEl.value.style.transform = `rotate(${deg}deg)`
  }
}

/** 重置到默认视角 */
function resetView() {
  if (!camera || !controls || !initialView) return
  camera.position.copy(initialView.pos)
  controls.target.copy(initialView.target)
  controls.update()
}

/** 自动旋转开关 */
function toggleAutoRotate() {
  if (!controls) return
  autoRotate.value = !autoRotate.value
  controls.autoRotate = autoRotate.value
  controls.autoRotateSpeed = 0.9
}

function dispose() {
  cancelAnimationFrame(animationId)
  autoRotate.value = false
  sceneReady = false
  initialView = null
  lastCompassDeg = null
  clearDealHighlights()
  houseMeshes = []
  houseMap = {}
  hovered = null
  selectedMesh = null
  window.removeEventListener('resize', onResize)
  if (renderer) {
    renderer.domElement.removeEventListener('pointermove', onPointerMove)
    renderer.domElement.removeEventListener('click', onClick)
    renderer.dispose()
    renderer.domElement.remove()
    renderer = null
  }
  if (controls) { controls.dispose(); controls = null }
  scene = null
  camera = null
  raycaster = null
  pointer = null
}

watch(() => props.deals, (list) => {
  currentDeals = Array.isArray(list) ? list : []
  if (sceneReady) applyDealHighlights()
}, { immediate: true, deep: true })

watch(() => props.loupanId, () => {
  dispose()
  loading.value = true
  empty.value = false
  fetchData()
})

onMounted(fetchData)
onUnmounted(dispose)

defineExpose({ selectDealById, resetView, closeSelected })
</script>
