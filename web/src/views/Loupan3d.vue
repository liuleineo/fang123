<template>
  <div class="loupan3d-page flex flex-col h-[calc(100vh-64px)]">
    <!-- 顶栏 -->
    <div class="flex items-center gap-3 px-4 py-3 bg-white border-b border-gray-100">
      <button class="p-1.5 rounded-lg hover:bg-gray-100 text-[var(--color-text-secondary)]" @click="$router.back()">
        <ArrowLeft class="w-5 h-5" />
      </button>
      <h1 class="text-base sm:text-lg font-bold text-[var(--color-text-primary)] truncate">{{ loupanName || '3D 沙盘' }}</h1>
      <div class="ml-auto flex items-center gap-2 text-xs flex-wrap">
        <span v-for="(s, k) in STATUS" :key="k" class="flex items-center gap-1 text-[var(--color-text-secondary)]">
          <span class="inline-block w-3 h-3 rounded-sm" :style="{ background: s.color }"></span>{{ s.label }}
        </span>
      </div>
    </div>

    <!-- 3D 画布 -->
    <div ref="container" class="relative flex-1 bg-[#f5f6f8]">
      <div v-if="loading" class="absolute inset-0 flex items-center justify-center bg-white/60 z-10">
        <t-loading size="large" text="加载 3D 小区…" />
      </div>
      <div v-if="!loading && empty" class="absolute inset-0 flex flex-col items-center justify-center text-[var(--color-text-tertiary)] z-10">
        <Box class="w-12 h-12 text-gray-300 mb-3" />
        <p>该楼盘暂无 3D 沙盘数据</p>
      </div>

      <!-- 选中房源信息卡 -->
      <div v-if="selected" class="absolute bottom-4 left-1/2 -translate-x-1/2 w-[92%] max-w-md bg-white rounded-xl shadow-lg border border-gray-100 z-20">
        <div class="flex items-center justify-between px-4 py-2.5 border-b border-gray-50">
          <span class="text-sm font-bold text-[var(--color-text-primary)]">
            {{ selected.buildingName || (selected.buildingNo ? selected.buildingNo + '号楼' : '') }}
            <span v-if="selected.roomNo" class="text-[var(--color-primary)] ml-1">{{ selected.roomNo }}室</span>
          </span>
          <button class="text-gray-400 hover:text-gray-600" @click="selected = null"><X class="w-4 h-4" /></button>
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
      </div>

      <!-- 操作提示 -->
      <div class="absolute top-3 left-1/2 -translate-x-1/2 text-xs text-[var(--color-text-tertiary)] bg-white/80 px-3 py-1.5 rounded-full z-10 pointer-events-none">
        左键旋转 · 滚轮缩放 · 右键平移 · 点击每户查看一房一价
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft, Box, X } from 'lucide-vue-next'
import * as THREE from 'three'
import { OrbitControls } from 'three/examples/jsm/controls/OrbitControls.js'
import request from '@/utils/request'

const route = useRoute()
const container = ref(null)
const loading = ref(true)
const empty = ref(false)
const loupanName = ref('')
const selected = ref(null)

const STATUS = {
  0: { label: '未售', color: '#22c55e' },
  1: { label: '认购', color: '#f59e0b' },
  2: { label: '已售', color: '#ef4444' },
  3: { label: '抵押', color: '#8b5cf6' },
  4: { label: '保留', color: '#6b7280' }
}
function statusColor(s) { return STATUS[s]?.color || '#d1d5db' }
function statusLabel(s) { return STATUS[s]?.label || '暂无' }

let renderer = null
let scene = null
let camera = null
let controls = null
let raycaster = null
let pointer = null
let animationId = null
let houseMeshes = []
let hovered = null
let selectedMesh = null
let yfyjIndex = {}
let worldW = 100
let worldH = 100

function floorOf(roomNo) {
  const d = String(roomNo || '').replace(/\D/g, '')
  if (!d) return 1
  if (d.length <= 2) return 1
  return parseInt(d.slice(0, -2), 10) || 1
}
function roomIdx(roomNo) {
  const d = String(roomNo || '').replace(/\D/g, '')
  if (!d) return 0
  if (d.length <= 2) return parseInt(d, 10) || 0
  return parseInt(d.slice(-2), 10) || 0
}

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

async function fetchData() {
  try {
    const id = route.params.id
    const [sceneData, yfyjList, loupanDetail] = await Promise.all([
      request.get(`/public/loupans/${id}/3d`),
      request.get(`/public/loupans/${id}/yfyj`),
      request.get(`/public/loupans/${id}`)
    ])
    loupanName.value = loupanDetail?.projectName || ''
    yfyjIndex = buildYfyjIndex(yfyjList)
    const sceneInfo = sceneData?.scene
    const buildings = sceneData?.buildings || []
    if (!sceneInfo && !buildings.length) { empty.value = true; return }
    initThree(sceneInfo, buildings)
  } catch (e) {
    empty.value = true
  } finally {
    loading.value = false
  }
}

function worldX(nx) { return (nx - 0.5) * worldW }
function worldZ(ny) { return (ny - 0.5) * worldH }

function initThree(sceneInfo, buildings) {
  const el = container.value
  const width = el.clientWidth
  const height = el.clientHeight

  renderer = new THREE.WebGLRenderer({ antialias: true })
  renderer.setSize(width, height)
  renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2))
  renderer.outputColorSpace = THREE.SRGBColorSpace
  el.appendChild(renderer.domElement)

  scene = new THREE.Scene()
  scene.background = new THREE.Color(0xf5f6f8)

  // 世界尺寸：按平面图宽高比，长边映射到 120
  const W = sceneInfo?.floorPlanWidth || 1000
  const H = sceneInfo?.floorPlanHeight || 1000
  const maxDim = Math.max(W, H, 1)
  worldW = W / maxDim * 120
  worldH = H / maxDim * 120

  camera = new THREE.PerspectiveCamera(45, width / height, 0.1, 2000)
  camera.position.set(worldW * 0.8, Math.max(worldW, worldH) * 0.9, Math.max(worldW, worldH) * 1.1)

  controls = new OrbitControls(camera, renderer.domElement)
  controls.target.set(0, 0, 0)
  controls.enableDamping = true
  controls.maxPolarAngle = Math.PI / 2 - 0.05

  scene.add(new THREE.AmbientLight(0xffffff, 0.7))
  const dir = new THREE.DirectionalLight(0xffffff, 1.2)
  dir.position.set(80, 120, 60)
  scene.add(dir)

  // 地面（带平面图贴图）
  const groundGeo = new THREE.PlaneGeometry(worldW, worldH)
  let ground
  if (sceneInfo?.floorPlanImage) {
    const tex = new THREE.TextureLoader().load(sceneInfo.floorPlanImage)
    tex.colorSpace = THREE.SRGBColorSpace
    ground = new THREE.Mesh(groundGeo, new THREE.MeshLambertMaterial({ map: tex }))
  } else {
    ground = new THREE.Mesh(groundGeo, new THREE.MeshLambertMaterial({ color: 0xe8eaed }))
  }
  ground.rotation.x = -Math.PI / 2
  ground.position.y = -0.02
  scene.add(ground)

  // 楼栋（每户一个方块）
  houseMeshes = []
  for (const b of buildings) renderBuilding(b)

  raycaster = new THREE.Raycaster()
  pointer = new THREE.Vector2()

  renderer.domElement.addEventListener('pointermove', onPointerMove)
  renderer.domElement.addEventListener('click', onClick)
  window.addEventListener('resize', onResize)

  animate()
}

function renderBuilding(b) {
  const pts = (b.polygonData || b.polygon || []).map(p => ({ x: p.x, y: p.y }))
  let minX = Infinity, maxX = -Infinity, minZ = Infinity, maxZ = -Infinity
  for (const p of pts) {
    const x = worldX(p.x), z = worldZ(p.y)
    if (x < minX) minX = x
    if (x > maxX) maxX = x
    if (z < minZ) minZ = z
    if (z > maxZ) maxZ = z
  }
  if (!isFinite(minX)) { minX = -2; maxX = 2; minZ = -2; maxZ = 2 }
  const sx = maxX - minX
  const sz = maxZ - minZ
  const cx = (minX + maxX) / 2
  const cz = (minZ + maxZ) / 2

  const floorCount = Math.max(1, b.floorCount || 1)
  const housesPerFloor = Math.max(1, b.housesPerFloor || 1)
  const floorHeight = Number(b.floorHeight) || 3
  const alongX = sx >= sz
  const cellLen = (alongX ? sx : sz) / housesPerFloor
  const cellW = alongX ? cellLen : Math.max(sx, 1)
  const cellD = alongX ? Math.max(sz, 1) : cellLen

  for (let f = 0; f < floorCount; f++) {
    for (let h = 0; h < housesPerFloor; h++) {
      const rec = findHouse(b.buildingNo, f + 1, h)
      const x = alongX ? minX + cellLen * (h + 0.5) : cx
      const z = alongX ? cz : minZ + cellLen * (h + 0.5)
      const geo = new THREE.BoxGeometry(cellW * 0.96, floorHeight, cellD * 0.96)
      const mat = new THREE.MeshLambertMaterial({ color: statusColor(rec?.houseStatus) })
      const mesh = new THREE.Mesh(geo, mat)
      mesh.position.set(x, f * floorHeight + floorHeight / 2, z)
      mesh.userData = {
        type: 'house',
        buildingNo: b.buildingNo,
        buildingName: b.buildingName,
        floor: f + 1,
        houseIndex: h,
        record: rec
      }
      scene.add(mesh)
      houseMeshes.push(mesh)
    }
  }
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
  if (hovered && hovered !== selectedMesh) hovered.material.emissive.setHex(0x000000)
  hovered = m
  if (m && m !== selectedMesh) m.material.emissive.setHex(0x222222)
  renderer.domElement.style.cursor = m ? 'pointer' : 'grab'
}

function onClick(e) {
  const m = pick(e)
  if (!m) { selected.value = null; if (selectedMesh) { selectedMesh.material.emissive.setHex(0x000000); selectedMesh = null } return }
  const u = m.userData
  const rec = u.record
  if (selectedMesh) selectedMesh.material.emissive.setHex(0x000000)
  selectedMesh = m
  m.material.emissive.setHex(0x1155cc)
  selected.value = {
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
  renderer.render(scene, camera)
}

function dispose() {
  cancelAnimationFrame(animationId)
  window.removeEventListener('resize', onResize)
  if (renderer) {
    renderer.domElement.removeEventListener('pointermove', onPointerMove)
    renderer.domElement.removeEventListener('click', onClick)
    renderer.dispose()
    renderer.domElement.remove()
    renderer = null
  }
}

onMounted(fetchData)
onUnmounted(dispose)
</script>
