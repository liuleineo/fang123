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
    <div class="relative flex-1 min-h-0">
      <Loupan3dViewer
        :key="String(route.params.id)"
        :loupan-id="String(route.params.id)"
        height="100%"
        @title="loupanName = $event"
      />
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft } from 'lucide-vue-next'
import Loupan3dViewer from '@/components/Loupan3dViewer.vue'

const route = useRoute()
const loupanName = ref('')

const STATUS = {
  0: { label: '未售', color: '#3fbd7f' },
  1: { label: '认购', color: '#f0a93b' },
  2: { label: '已售', color: '#e26d61' },
  3: { label: '抵押', color: '#9b7bd4' },
  4: { label: '保留', color: '#9aa1ad' }
}
</script>
