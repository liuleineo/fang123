<template>
  <div class="loupan-sub-page">
    <!-- 面包屑 -->
    <div class="section-container py-4">
      <t-breadcrumb>
        <t-breadcrumb-item :to="`/loupan/${route.params.id}`">楼盘详情</t-breadcrumb-item>
        <t-breadcrumb-item>{{ title }}</t-breadcrumb-item>
      </t-breadcrumb>
    </div>

    <!-- 渲染错误提示（便于排查白屏/空页） -->
    <div v-if="renderErr" class="mx-auto max-w-[1200px] px-4 mb-2 bg-red-50 border border-red-200 text-red-600 text-xs p-3 rounded">
      页面渲染出错：{{ renderErr }}
    </div>

    <!-- 标题 -->
    <section class="bg-white border-b border-gray-50">
      <div class="section-container py-5">
        <h1 class="text-xl sm:text-2xl font-bold text-[var(--color-text-primary)] flex items-center gap-2">
          <component :is="titleIcon" class="w-6 h-6 text-[var(--color-primary)]" />
          {{ title }}
        </h1>
        <p v-if="loupan?.projectName" class="text-sm text-[var(--color-text-tertiary)] mt-1">{{ loupan.projectName }}</p>
      </div>
    </section>

    <section class="py-6 bg-[#F8FAFE] min-h-[60vh]">
      <div class="section-container">
        <!-- 图库 -->
        <template v-if="subType === 'media'">
          <div v-if="mediaLoading" class="text-center py-16"><t-loading /></div>
          <div v-else-if="!medias.length" class="text-center py-16 text-[var(--color-text-tertiary)]">暂无图片素材</div>
          <div v-else class="space-y-6">
            <div v-for="group in mediaGroups" :key="group.label">
              <h4 class="text-base font-bold text-[var(--color-text-primary)] mb-3">{{ group.label }}（{{ group.items.length }}）</h4>
              <div class="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-4 gap-3">
                <div v-for="m in group.items" :key="m.id" class="aspect-[4/3] rounded-xl overflow-hidden" :class="m.mediaType===5?'bg-black':(m.mediaType===6?'bg-gray-100':'bg-gray-100 cursor-pointer hover:opacity-90 transition-opacity')" @click="previewMedia(group.items, m)">
                  <t-image v-if="m.mediaType!==5&&m.mediaType!==6" :src="m.mediaUrl" fit="cover" class="w-full h-full" />
                  <!-- 短视频：直接内嵌播放器 -->
                  <video v-else-if="m.mediaType===5" :src="m.mediaUrl" controls muted playsinline preload="metadata" class="w-full h-full object-cover" />
                  <div v-else class="w-full h-full flex items-center justify-center bg-gray-200 text-sm text-[var(--color-text-tertiary)]">
                    {{ m.mediaType===6?'VR全景':'短视频' }}
                  </div>
                </div>
              </div>
            </div>
          </div>
        </template>

        <!-- 户型 -->
        <template v-else-if="subType === 'huxing'">
          <div v-if="huxingLoading" class="text-center py-16"><t-loading /></div>
          <div v-else-if="!huxings.length" class="text-center py-16 text-[var(--color-text-tertiary)]">暂无户型信息</div>
          <div v-else class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-5">
            <div v-for="hx in huxings" :key="hx.id" class="border border-gray-100 rounded-xl overflow-hidden hover:shadow-md transition-all">
              <div class="p-5">
                <div class="flex items-start justify-between mb-3">
                  <h4 class="font-bold text-[var(--color-text-primary)]">{{ hx.huxingName }}</h4>
                  <span v-if="hx.isShowHouse" class="px-2 py-0.5 text-xs rounded bg-green-50 text-green-600 border border-green-100">有样板间</span>
                </div>
              </div>
              <div v-if="hx.huxingImage" class="aspect-[4/3] bg-gray-50 cursor-pointer hover:opacity-90 transition-opacity" @click="previewImages(hx.huxingImage, 0)">
                <t-image :src="hx.huxingImage" fit="cover" class="w-full h-full" />
              </div>
              <!-- 标准户型图 + 户型视频（如有） -->
              <div v-if="hxExtras(hx).length" class="px-5 py-3 flex items-center gap-3 bg-[#FAFBFD] border-t border-gray-100">
                <div v-for="(ex, i) in hxExtras(hx)" :key="i" class="flex flex-col items-center gap-1 cursor-pointer group" @click="previewHuxingExtra(hx, ex)">
                  <div class="relative w-20 h-20 rounded-lg overflow-hidden bg-gray-100 border border-gray-200 group-hover:opacity-80 transition-opacity">
                    <img v-if="ex.kind === 'image'" :src="ex.url" alt="" class="w-full h-full object-cover" />
                    <video v-else :src="ex.url" muted playsinline preload="metadata" class="w-full h-full object-cover" />
                    <div v-if="ex.kind === 'video'" class="absolute inset-0 flex items-center justify-center bg-black/30">
                      <Play class="w-6 h-6 text-white" />
                    </div>
                  </div>
                  <span class="text-xs text-[var(--color-text-tertiary)]">{{ ex.label }}</span>
                </div>
              </div>
              <div class="p-5 pt-0">
                <p class="text-2xl font-bold text-[var(--color-primary)] mb-1">{{ hx.area }}<span class="text-sm font-normal text-[var(--color-text-tertiary)]">㎡</span></p>
                <p class="text-sm text-[var(--color-text-secondary)] mb-3">{{ hx.roomNum }}室{{ hx.hallNum }}厅{{ hx.toiletNum }}卫
                  <span v-if="hx.balconyNum">· {{ hx.balconyNum }}阳台</span>
                </p>
                <div class="flex flex-wrap gap-1.5 text-xs">
                  <span class="px-2 py-0.5 rounded bg-blue-50 text-[var(--color-primary)]">{{ ['','高层','小高层','洋房','叠墅','排屋'][hx.floorType] }}</span>
                  <span v-if="hx.unitPrice" class="px-2 py-0.5 rounded bg-gray-50 text-[var(--color-text-secondary)]">{{ hx.unitPrice }}元/㎡</span>
                  <span v-if="hx.totalPriceStart" class="px-2 py-0.5 rounded bg-orange-50 text-orange-600">{{ hx.totalPriceStart }}-{{ hx.totalPriceEnd }}万</span>
                </div>
                <div v-if="hx.tag" class="mt-3 flex flex-wrap gap-1">
                  <span v-for="t in hx.tag.split(',')" :key="t" class="px-2 py-0.5 text-xs rounded-full bg-gray-50 text-[var(--color-text-tertiary)]">{{ t }}</span>
                </div>
              </div>
            </div>
          </div>
        </template>

        <!-- 一房一价 -->
        <template v-else-if="subType === 'yfyj'">
          <div v-if="yfyjLoading" class="text-center py-16"><t-loading /></div>
          <div v-else-if="!yfyjList.length" class="text-center py-16 text-[var(--color-text-tertiary)]">暂无一房一价信息</div>
          <div v-else>
            <!-- 楼栋切换 -->
            <div class="flex flex-wrap gap-2 mb-4">
              <t-button v-for="bd in yfyjBuildings" :key="bd" :theme="yfyjBuilding===bd?'primary':'default'" :variant="yfyjBuilding===bd?'base':'outline'" size="small" @click="yfyjBuilding=bd">{{ bd }}号楼</t-button>
            </div>
            <!-- 多个单元并排展示 -->
            <div class="overflow-x-auto bg-white rounded-lg border border-gray-100">
              <table class="w-full text-sm border-collapse table-fixed">
                <thead>
                  <tr class="bg-gray-50">
                    <th class="p-2 font-medium text-center text-[var(--color-text-secondary)] w-12">楼层</th>
                    <template v-for="unit in yfyjUnits" :key="unit">
                      <th v-for="pos in yfyjUnitPositions(unit)" :key="unit+'-'+pos" class="p-2 font-medium text-center text-[var(--color-text-secondary)] border-l border-gray-200">
                        <div class="text-xs text-[var(--color-text-tertiary)]">{{ unit }}单元</div>
                        <div>{{ pos }}室</div>
                      </th>
                    </template>
                  </tr>
                </thead>
                <tbody>
                  <tr v-for="floor in yfyjAllFloors" :key="floor" class="border-t border-gray-100">
                    <td class="p-1 text-center font-bold text-xs text-[var(--color-text-tertiary)] bg-gray-50 align-middle">{{ floor }}F</td>
                    <template v-for="unit in yfyjUnits" :key="unit">
                      <td v-for="pos in yfyjUnitPositions(unit)" :key="unit+'-'+pos" class="p-1 border-l border-gray-100">
                        <div v-if="yfyjUnitGrid(unit)[floor]?.[pos]" class="rounded p-2 text-center text-xs min-h-[64px] flex flex-col justify-center"
                             :class="{
                               'bg-gray-50 text-gray-500': yfyjUnitGrid(unit)[floor][pos].houseStatus===0,
                               'bg-orange-50 text-orange-700': yfyjUnitGrid(unit)[floor][pos].houseStatus===1,
                               'bg-red-50 text-red-700': yfyjUnitGrid(unit)[floor][pos].houseStatus===2,
                               'bg-purple-50 text-purple-700': yfyjUnitGrid(unit)[floor][pos].houseStatus===3,
                               'bg-blue-50 text-blue-700': yfyjUnitGrid(unit)[floor][pos].houseStatus===4
                             }">
                          <div class="font-bold">{{ yfyjUnitGrid(unit)[floor][pos].roomNo }}</div>
                          <div class="opacity-80">{{ yfyjUnitGrid(unit)[floor][pos].area }}㎡</div>
                          <div class="opacity-80" v-if="yfyjUnitGrid(unit)[floor][pos].recordUnitPrice">{{ yfyjUnitGrid(unit)[floor][pos].recordUnitPrice }}元/㎡</div>
                          <div class="opacity-80" v-if="yfyjUnitGrid(unit)[floor][pos].recordTotalPrice">{{ (yfyjUnitGrid(unit)[floor][pos].recordTotalPrice/10000).toFixed(2) }}万</div>
                          <div class="font-medium mt-0.5">{{ ['未售','认购','已售','抵押','保留'][yfyjUnitGrid(unit)[floor][pos].houseStatus] }}</div>
                        </div>
                        <div v-else class="rounded p-1.5 text-center text-xs text-gray-300 bg-gray-50">-</div>
                      </td>
                    </template>
                  </tr>
                </tbody>
              </table>
            </div>

            <!-- 生成海报：把当前楼栋的一房一价表导出为图片 -->
            <button type="button" class="poster-fab" @click="openPoster">
              <ImageIcon class="w-4 h-4" />
              生成海报
            </button>
          </div>
        </template>

        <!-- 楼盘动态 -->
        <template v-else-if="subType === 'dynamic'">
          <div v-if="dynamicLoading" class="text-center py-16"><t-loading /></div>
          <div v-else-if="!dynamics.length" class="text-center py-16 text-[var(--color-text-tertiary)]">暂无楼盘动态</div>
          <div v-else class="space-y-4">
            <div v-for="d in dynamics" :key="d.id" class="bg-white rounded-xl border border-gray-100 p-5">
              <div class="flex items-center gap-2 mb-2">
                <t-tag size="small" :theme="typeTheme[d.type]||'default'">{{ typeMap[d.type]||'动态' }}</t-tag>
                <span class="text-sm font-bold text-[var(--color-text-primary)]">{{ d.title }}</span>
              </div>
              <div v-if="d.images" class="grid grid-cols-3 sm:grid-cols-4 md:grid-cols-6 gap-2 mb-3">
                <img v-for="(url,i) in (d.images||'').split(',').filter(Boolean)" :key="i" :src="url" class="w-full aspect-[4/3] object-cover rounded-lg border border-gray-100 cursor-pointer hover:opacity-90 transition-opacity" @error="e=>e.target.style.display='none'" @click="previewImages(d.images, i)" />
              </div>
              <p class="text-sm leading-6 text-[var(--color-text-secondary)] whitespace-pre-wrap">{{ d.content }}</p>
              <p class="text-xs text-[var(--color-text-tertiary)] mt-3">{{ fmt(d.createTime) }}</p>
            </div>
          </div>
        </template>

        <!-- 真实成交（表格） -->
        <template v-else-if="subType === 'real-deal'">
          <!-- 3D 楼盘成交分布：高亮成交房号，点击显示成交信息 -->
          <div v-if="!viewerEmpty" class="mb-5 bg-white rounded-xl border border-gray-100 overflow-hidden">
            <div class="flex items-center justify-between gap-3 px-4 py-2.5 border-b border-gray-50 flex-wrap">
              <div class="flex items-center gap-2 flex-wrap">
                <h3 class="text-base font-bold text-[var(--color-text-primary)]">3D 楼盘成交分布</h3>
                <span class="text-xs text-[var(--color-text-tertiary)]">高亮房号为真实成交房源，点击查看成交信息</span>
              </div>
              <span class="flex items-center gap-1 text-xs text-[var(--color-text-secondary)]">
                <span class="inline-block w-3 h-3 rounded-sm" style="background:#ff5a1f"></span>真实成交
              </span>
            </div>
            <Loupan3dViewer
              ref="viewerRef"
              :key="String(route.params.id)"
              :loupan-id="String(route.params.id)"
              :deals="realDeals"
              height="clamp(340px, 56vh, 560px)"
              hint="拖拽旋转 · 滚轮缩放 · 点击高亮房源查看成交信息"
              @title="loupanName3d = $event"
              @empty="viewerEmpty = true"
              @select="onViewerSelect"
            />
          </div>
          <div v-if="realDealLoading" class="text-center py-16"><t-loading /></div>
          <div v-else-if="!realDeals.length" class="text-center py-16 text-[var(--color-text-tertiary)]">暂无真实成交信息</div>
          <div v-else class="overflow-x-auto bg-white rounded-xl border border-gray-100">
            <table class="w-full text-[13px] border-collapse deal-grid">
              <thead>
                <tr class="bg-gray-50 text-left text-[var(--color-text-secondary)]">
                  <th class="px-2.5 py-1.5 font-medium whitespace-nowrap">成交时间</th>
                  <th class="px-2.5 py-1.5 font-medium whitespace-nowrap">楼栋</th>
                  <th class="px-2.5 py-1.5 font-medium whitespace-nowrap">单元</th>
                  <th class="px-2.5 py-1.5 font-medium whitespace-nowrap">房号</th>
                  <th class="px-2.5 py-1.5 font-medium whitespace-nowrap text-right">面积(㎡)</th>
                  <th class="px-2.5 py-1.5 font-medium whitespace-nowrap text-right">成交单价</th>
                  <th class="px-2.5 py-1.5 font-medium whitespace-nowrap text-right">成交总价(万)</th>
                  <th class="px-2.5 py-1.5 font-medium whitespace-nowrap">备注</th>
                  <th class="px-2.5 py-1.5 font-medium whitespace-nowrap text-right">一手买入价(万)</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="r in realDeals" :key="r.id" class="hover:bg-gray-50 cursor-pointer transition-colors"
                    :class="selectedDealId === r.id ? 'bg-orange-50 ring-1 ring-inset ring-orange-300' : ''"
                    @click="openDealIn3d(r)">
                  <td class="px-2.5 py-1.5 text-[var(--color-text-secondary)] whitespace-nowrap tabular-nums">{{ r.dealDate||'-' }}</td>
                  <td class="px-2.5 py-1.5 text-[var(--color-text-secondary)] whitespace-nowrap">{{ r.buildingNo||'-' }}</td>
                  <td class="px-2.5 py-1.5 text-[var(--color-text-secondary)] whitespace-nowrap">{{ r.unitNo||'-' }}</td>
                  <td class="px-2.5 py-1.5 font-medium text-[var(--color-text-primary)] whitespace-nowrap">{{ r.roomNo||'-' }}</td>
                  <td class="px-2.5 py-1.5 text-right text-[var(--color-text-secondary)] whitespace-nowrap tabular-nums">{{ r.houseArea!=null?Number(r.houseArea):'-' }}</td>
                  <td class="px-2.5 py-1.5 text-right text-[var(--color-text-secondary)] whitespace-nowrap tabular-nums">{{ (r.dealPrice!=null&&r.houseArea) ? (Number(r.dealPrice)*10000/Number(r.houseArea)).toFixed(0)+'元/㎡' : '-' }}</td>
                  <td class="px-2.5 py-1.5 text-right font-bold text-[var(--color-danger)] whitespace-nowrap tabular-nums">{{ r.dealPrice!=null?Number(r.dealPrice):'-' }}</td>
                  <td class="px-2.5 py-1.5 text-[var(--color-text-secondary)] max-w-[200px] truncate">{{ r.remark||'-' }}</td>
                  <td class="px-2.5 py-1.5 text-right text-[var(--color-primary)] whitespace-nowrap tabular-nums">{{ r.yfyj!=null?Number(r.yfyj):'-' }}</td>
                </tr>
              </tbody>
            </table>
          </div>

          <!-- 成交均价走势：X 月 / Y 成交平均单价 -->
          <div class="mt-6 bg-white rounded-xl border border-gray-100 p-4">
            <div class="flex items-center justify-between mb-3">
              <h3 class="text-base font-bold text-[var(--color-text-primary)]">成交均价走势</h3>
              <span class="text-xs text-[var(--color-text-tertiary)]">按月平均单价（元/㎡）</span>
            </div>
            <!-- 无任何可统计月份 -->
            <div v-if="priceTrend.mode === 'none'" class="py-10 text-center text-sm text-[var(--color-text-tertiary)]">暂无足够数据绘制走势图</div>
            <!-- 仅 1 个月数据：展示当月均价统计，不画折线 -->
            <div v-else-if="priceTrend.mode === 'single'" class="py-5 flex flex-col items-center">
              <p class="text-xs text-[var(--color-text-tertiary)] mb-2">{{ priceTrend.single.month }} 月成交 {{ priceTrend.single.count }} 套，均价</p>
              <p class="text-3xl font-bold text-[var(--color-primary)]">{{ priceTrend.single.avg.toLocaleString() }}<span class="text-sm font-normal text-[var(--color-text-tertiary)] ml-1">元/㎡</span></p>
              <p class="text-xs text-[var(--color-text-tertiary)] mt-3">当前仅 1 个月成交数据，累计更多月份后自动展示走势曲线</p>
            </div>
            <!-- 2 个月及以上：折线图 -->
            <div v-else class="overflow-x-auto">
              <svg :viewBox="`0 0 ${CHART_W} ${CHART_H}`" width="720" class="block min-w-[560px] md:min-w-0">
                <!-- 横向网格线与 Y 轴刻度 -->
                <g v-for="g in priceTrend.grid" :key="g.val">
                  <line :x1="CHART_PL" :y1="g.y" :x2="CHART_W - CHART_PR" :y2="g.y" stroke="#EEF0F4" stroke-width="1" />
                  <text :x="CHART_PL - 8" :y="g.y + 3.5" text-anchor="end" font-size="11" fill="#9AA0A6">{{ g.val.toLocaleString() }}</text>
                </g>
                <!-- 面积填充 + 折线 -->
                <polygon :points="priceTrend.areaPoints" fill="#0052D9" opacity="0.05" />
                <polyline :points="priceTrend.linePoints" fill="none" stroke="#0052D9" stroke-width="2.5" stroke-linejoin="round" stroke-linecap="round" />
                <!-- 数据点（悬浮显示月份与均价） -->
                <g v-for="d in priceTrend.dots" :key="d.month">
                  <circle :cx="d.x" :cy="d.y" r="4" fill="#fff" stroke="#0052D9" stroke-width="2">
                    <title>{{ d.title }}</title>
                  </circle>
                </g>
                <!-- X 轴月份刻度 -->
                <g v-for="t in priceTrend.ticks" :key="t.x">
                  <text :x="t.x" :y="CHART_H - 12" text-anchor="middle" font-size="11" fill="#9AA0A6">{{ t.label }}</text>
                </g>
                <!-- 坐标轴 -->
                <line :x1="CHART_PL" :y1="CHART_H - CHART_PB + 6" :x2="CHART_W - CHART_PR" :y2="CHART_H - CHART_PB + 6" stroke="#E5E8EE" stroke-width="1" />
                <line :x1="CHART_PL" :y1="CHART_PT" :x2="CHART_PL" :y2="CHART_H - CHART_PB + 6" stroke="#E5E8EE" stroke-width="1" />
              </svg>
            </div>
          </div>

          <!-- 同板块真实成交（最近30条） -->
          <div v-if="plateLoaded" class="mt-8">
            <div v-if="plateName" class="flex items-center gap-2 mb-3 flex-wrap">
              <h2 class="text-lg font-bold text-[var(--color-text-primary)]">同板块真实成交</h2>
              <span class="px-1.5 py-0.5 rounded text-xs bg-blue-50 text-[var(--color-primary)]">{{ plateName }}</span>
              <span v-if="plateDeals.length" class="text-xs text-[var(--color-text-tertiary)]">最近 {{ plateDeals.length }} 条</span>
              <t-button v-if="plateDeals.length" class="ml-auto" size="small" variant="outline"
                        :theme="maskDealPrice ? 'primary' : 'default'"
                        @click="maskDealPrice = !maskDealPrice">
                <EyeOff v-if="!maskDealPrice" class="w-4 h-4 mr-1" />
                <Eye v-else class="w-4 h-4 mr-1" />
                {{ maskDealPrice ? '显示成交价' : '掩码成交价' }}
              </t-button>
              <t-button v-if="plateDeals.length" size="small" variant="outline"
                        :theme="watermarkText ? 'primary' : 'default'"
                        @click="openWatermark">
                <Droplet class="w-4 h-4 mr-1" />
                {{ watermarkText ? '修改水印' : '添加水印' }}
              </t-button>
            </div>
            <div v-if="plateName && !plateDeals.length" class="bg-white rounded-xl border border-gray-100 py-10 text-center text-[var(--color-text-tertiary)] text-sm">暂无同板块楼盘成交信息</div>
            <div v-else-if="plateDeals.length" class="relative">
              <div class="overflow-x-auto bg-white rounded-xl border border-gray-100">
                <table class="w-full text-[13px] border-collapse plate-grid">
                  <thead>
                    <tr class="bg-gray-50 text-left text-[var(--color-text-secondary)]">
                      <th class="px-2.5 py-1.5 font-medium whitespace-nowrap">成交时间</th>
                      <th class="px-2.5 py-1.5 font-medium whitespace-nowrap">小区</th>
                      <th class="px-2.5 py-1.5 font-medium whitespace-nowrap">楼栋</th>
                      <th class="px-2.5 py-1.5 font-medium whitespace-nowrap">单元</th>
                      <th class="px-2.5 py-1.5 font-medium whitespace-nowrap">房号</th>
                      <th class="px-2.5 py-1.5 font-medium whitespace-nowrap text-right">面积(㎡)</th>
                      <th v-if="!maskDealPrice" class="px-2.5 py-1.5 font-medium whitespace-nowrap text-right w-[130px]">成交单价</th>
                      <th class="px-2.5 py-1.5 font-medium whitespace-nowrap text-right w-[110px]">成交总价(万)</th>
                      <th class="px-2.5 py-1.5 font-medium whitespace-nowrap">备注</th>
                      <th class="px-2.5 py-1.5 font-medium whitespace-nowrap text-right">一手买入价(万)</th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr v-for="r in plateDeals" :key="r.id" class="hover:bg-gray-50">
                      <td class="px-2.5 py-1.5 text-[var(--color-text-secondary)] whitespace-nowrap tabular-nums">{{ r.dealDate||'-' }}</td>
                      <td class="px-2.5 py-1.5 font-medium text-[var(--color-text-primary)] whitespace-nowrap">{{ r.communityName||'-' }}</td>
                      <td class="px-2.5 py-1.5 text-[var(--color-text-secondary)] whitespace-nowrap">{{ r.buildingNo||'-' }}</td>
                      <td class="px-2.5 py-1.5 text-[var(--color-text-secondary)] whitespace-nowrap">{{ r.unitNo||'-' }}</td>
                      <td class="px-2.5 py-1.5 text-[var(--color-text-secondary)] whitespace-nowrap">{{ r.roomNo||'-' }}</td>
                      <td class="px-2.5 py-1.5 text-right text-[var(--color-text-secondary)] whitespace-nowrap tabular-nums">{{ r.houseArea!=null?Number(r.houseArea):'-' }}</td>
                      <td v-if="!maskDealPrice" class="px-2.5 py-1.5 text-right text-[var(--color-text-secondary)] whitespace-nowrap tabular-nums leading-5">{{ plateUnitPrice(r) }}</td>
                      <td class="px-2.5 py-1.5 text-right font-bold text-[var(--color-danger)] whitespace-nowrap tabular-nums leading-5">{{ plateTotalPrice(r) }}</td>
                      <td class="px-2.5 py-1.5 text-[var(--color-text-secondary)] max-w-[200px] truncate">{{ r.remark||'-' }}</td>
                      <td class="px-2.5 py-1.5 text-right text-[var(--color-primary)] whitespace-nowrap tabular-nums">{{ r.yfyj!=null?Number(r.yfyj):'-' }}</td>
                    </tr>
                  </tbody>
                </table>
              </div>
              <!-- 水印层：45° 斜向平铺，红色，透明度 30%；不拦截鼠标事件，避免影响表格交互 -->
              <div v-if="watermarkText" class="pointer-events-none absolute inset-0 z-20 rounded-xl" :style="watermarkStyle"></div>
            </div>
          </div>
        </template>
      </div>
    </section>

    <!-- 水印设置弹窗 -->
    <t-dialog v-model:visible="watermarkVisible" header="添加水印" width="440px"
              :confirm-btn="{ content: '应用水印', theme: 'primary' }" cancel-btn="取消"
              :close-on-overlay-click="false" @confirm="applyWatermark">
      <div class="space-y-3">
        <t-input v-model="watermarkInput" placeholder="请输入水印文字，如：仅供内部参考 请勿外传"
                 :maxlength="30" clearable @enter="applyWatermark" />
        <p class="text-xs text-[var(--color-text-tertiary)]">
          水印将以 45° 斜向平铺在成交数据上，红色，透明度 30%。留空并确认可移除水印。
        </p>
      </div>
    </t-dialog>

    <!-- 一房一价海报预览 -->
    <t-dialog v-model:visible="posterVisible" header="一房一价海报" width="420px" :footer="false" :close-on-overlay-click="false">
      <div v-if="posterGenerating" class="flex flex-col items-center justify-center gap-3 py-12">
        <t-loading />
        <p class="text-sm text-[var(--color-text-tertiary)]">正在生成海报…</p>
      </div>
      <div v-else-if="posterUrl" class="space-y-3">
        <img :src="posterUrl" class="poster-preview" alt="一房一价海报" />
        <p class="text-xs text-[var(--color-text-tertiary)]">手机端可长按图片保存到相册，或点击下方「保存图片」下载</p>
        <div class="flex gap-2">
          <t-button class="flex-1" variant="outline" @click="posterVisible = false">关闭</t-button>
          <t-button class="flex-1" theme="primary" @click="downloadPoster">保存图片</t-button>
        </div>
      </div>
    </t-dialog>

    <!-- 图片全屏预览 -->
    <t-image-viewer v-model:visible="viewerVisible" :images="viewerImages" v-model:index="viewerIndex" />

    <!-- 户型视频放大播放 -->
    <t-dialog v-model:visible="huxingVideoVisible" header="户型视频" width="720px" :footer="false" :close-on-overlay-click="true">
      <video v-if="huxingVideoUrl" :src="huxingVideoUrl" controls autoplay playsinline class="w-full rounded-lg bg-black" style="max-height:70vh" />
    </t-dialog>
  </div>
</template>

<script setup>
import { ref, computed, watch, onErrorCaptured } from 'vue'
import { useRoute } from 'vue-router'
import { Images, LayoutGrid, BadgeCent, Newspaper, HandCoins, Play, Eye, EyeOff, Droplet, Image as ImageIcon } from 'lucide-vue-next'
import { MessagePlugin } from 'tdesign-vue-next'
import request from '@/utils/request'
import Loupan3dViewer from '@/components/Loupan3dViewer.vue'

const route = useRoute()

// ===== 真实成交页：3D 楼盘成交分布 =====
const viewerRef = ref(null)
const viewerEmpty = ref(false)
const selectedDealId = ref(null)
const loupanName3d = ref('')
function onViewerSelect(deal) {
  selectedDealId.value = deal?.id ?? null
}
function openDealIn3d(r) {
  selectedDealId.value = r.id
  viewerRef.value?.selectDealById(r.id)
}
// 渲染错误捕获：出错时页面显示错误信息而非白屏，便于定位
const renderErr = ref('')
onErrorCaptured(e => {
  renderErr.value = (e && e.message) ? e.message : String(e)
  console.error('LoupanSubPage 渲染错误:', e)
  return false
})
const loupan = ref(null)
const huxings = ref([])
const medias = ref([])
const yfyjList = ref([])
const dynamics = ref([])
const realDeals = ref([])
const huxingLoading = ref(false)
const mediaLoading = ref(false)
const yfyjLoading = ref(false)
const dynamicLoading = ref(false)
const realDealLoading = ref(false)
// 兜底：加载状态异常卡死时 10s 后强制关闭，避免页面一直转圈
let realDealLoadTimer = null
watch(realDealLoading, v => {
  clearTimeout(realDealLoadTimer)
  if (v) realDealLoadTimer = setTimeout(() => { realDealLoading.value = false }, 10000)
})
const plateDeals = ref([])
const plateName = ref('')
const plateLoaded = ref(false)
// 掩码成交价：开启后整列隐藏成交单价，成交总价后两位以 ** 代替
const maskDealPrice = ref(false)
/** 同板块成交单价（仅未掩码时渲染该列） */
function plateUnitPrice(r) {
  return (r.dealPrice != null && r.houseArea) ? (Number(r.dealPrice) * 10000 / Number(r.houseArea)).toFixed(0) + '元/㎡' : '-'
}
/** 同板块成交总价(万)（掩码时后两位以 ** 代替） */
function plateTotalPrice(r) {
  if (r.dealPrice == null) return '-'
  if (!maskDealPrice.value) return Number(r.dealPrice)
  const s = String(Math.round(Number(r.dealPrice)))
  return s.length <= 2 ? '**' : s.slice(0, -2) + '**'
}

// ===== 同板块成交数据水印（弹窗输入文字，45° 斜向平铺、红色、透明度 30%）=====
const WATERMARK_COLOR = 'rgba(255, 0, 0, 0.30)'
const watermarkText = ref('')
const watermarkInput = ref('')
const watermarkVisible = ref(false)
const watermarkUrl = ref('')

/** 生成水印平铺底图：文字旋转 -45°，画布尺寸按文字长度自适应，避免长文本被裁切 */
function buildWatermarkUrl(text) {
  const fontSize = 18
  const gap = 70
  const font = `bold ${fontSize}px "PingFang SC", "Microsoft YaHei", -apple-system, sans-serif`
  const probe = document.createElement('canvas').getContext('2d')
  probe.font = font
  // 旋转 45° 后文字外接盒边长 ≈ (文字宽 + 字高) / √2，正方形画布加间距即可完整容纳
  const size = Math.max(160, Math.ceil((probe.measureText(text).width + fontSize) / Math.SQRT2) + gap)
  const dpr = Math.min(window.devicePixelRatio || 1, 2)
  const canvas = document.createElement('canvas')
  canvas.width = size * dpr
  canvas.height = size * dpr
  const ctx = canvas.getContext('2d')
  ctx.scale(dpr, dpr)
  ctx.translate(size / 2, size / 2)
  ctx.rotate(-Math.PI / 4)
  ctx.font = font
  ctx.fillStyle = WATERMARK_COLOR
  ctx.textAlign = 'center'
  ctx.textBaseline = 'middle'
  ctx.fillText(text, 0, 0)
  return canvas.toDataURL('image/png')
}

const watermarkStyle = computed(() => watermarkUrl.value
  ? { backgroundImage: `url(${watermarkUrl.value})`, backgroundRepeat: 'repeat' }
  : {})

function openWatermark() {
  watermarkInput.value = watermarkText.value
  watermarkVisible.value = true
}

function applyWatermark() {
  const text = String(watermarkInput.value || '').trim()
  if (!text) {
    watermarkText.value = ''
    watermarkUrl.value = ''
    MessagePlugin.success('已移除水印')
    return
  }
  watermarkUrl.value = buildWatermarkUrl(text)
  watermarkText.value = text
  MessagePlugin.success('已添加水印')
}
const yfyjBuilding = ref('')

const typeMap = { 1: '建设动态', 2: '销售动态', 3: '优惠动态' }
const typeTheme = { 1: 'primary', 2: 'success', 3: 'warning' }

// 根据路由 name 判断子页面类型
const subType = computed(() => {
  if (route.name === 'LoupanMedia') return 'media'
  if (route.name === 'LoupanHuxing') return 'huxing'
  if (route.name === 'LoupanYfyj') return 'yfyj'
  if (route.name === 'LoupanDynamic') return 'dynamic'
  if (route.name === 'LoupanRealDeal') return 'real-deal'
  return ''
})

const titleMap = {
  media: '楼盘图库',
  huxing: '楼盘户型',
  yfyj: '一房一价',
  dynamic: '楼盘动态',
  'real-deal': '真实成交'
}
const title = computed(() => titleMap[subType.value] || '')

const iconMap = {
  media: Images,
  huxing: LayoutGrid,
  yfyj: BadgeCent,
  dynamic: Newspaper,
  'real-deal': HandCoins
}
const titleIcon = computed(() => iconMap[subType.value] || Images)

const mediaGroups = computed(() => {
  const types = { 1: '实景图', 2: '样板间', 3: '户型图', 4: '航拍', 5: '短视频', 6: 'VR全景', 7: '设计图', 8: '区位图', 9: '效果图', 10: '施工进度', 11: '周边配套' }
  const map = {}
  medias.value.forEach(m => {
    const key = types[m.mediaType] || '其他'
    if (!map[key]) map[key] = []
    map[key].push(m)
  })
  return Object.entries(map).map(([label, items]) => ({ label, items }))
})

const yfyjBuildings = computed(() => [...new Set(yfyjList.value.map(i=>i.buildingNo))].sort((a,b)=>Number(a)-Number(b)))
const yfyjUnits = computed(() => [...new Set(yfyjList.value.filter(i=>i.buildingNo===yfyjBuilding.value).map(i=>i.unitNo))].filter(Boolean).sort())

const yfyjAllGrids = computed(() => {
  const all = {}
  yfyjUnits.value.forEach(unit => {
    const grid = {}
    yfyjList.value.filter(i=>i.buildingNo===yfyjBuilding.value && i.unitNo===unit).forEach(item => {
      const rn = String(item.roomNo)
      const floor = parseInt(rn.slice(0, -2)) || 0
      const suffix = rn.slice(-2)
      if (!grid[floor]) grid[floor] = {}
      grid[floor][suffix] = item
    })
    all[unit] = grid
  })
  return all
})

function yfyjUnitGrid(unit) { return yfyjAllGrids.value[unit] || {} }
function yfyjUnitPositions(unit) {
  const set = new Set()
  Object.values(yfyjUnitGrid(unit)).forEach(row => Object.keys(row).forEach(k => set.add(k)))
  return [...set].sort()
}
const yfyjAllFloors = computed(() => {
  const set = new Set()
  yfyjUnits.value.forEach(unit => Object.keys(yfyjUnitGrid(unit)).forEach(f => set.add(Number(f))))
  return [...set].sort((a,b)=>b-a)
})

// ===== 一房一价海报：用 Canvas 把当前楼栋的表格画成图片（不依赖截图库，文字更清晰）=====
const posterVisible = ref(false)
const posterGenerating = ref(false)
const posterUrl = ref('')

/** 房态配色：与页面表格保持一致 */
const POSTER_STATUS = [
  { label: '未售', bg: '#F3F4F6', color: '#6B7280' },
  { label: '认购', bg: '#FFF3E6', color: '#D46B08' },
  { label: '已售', bg: '#FFECEC', color: '#D4380D' },
  { label: '抵押', bg: '#F4EEFF', color: '#722ED1' },
  { label: '保留', bg: '#EAF2FF', color: '#1D4ED8' }
]
const POSTER_FONT = '"PingFang SC","Hiragino Sans GB","Microsoft YaHei","Helvetica Neue",Arial,sans-serif'
function posterFont(size, weight = 'normal') { return `${weight} ${size}px ${POSTER_FONT}` }

function posterPad2(n) { return String(n).padStart(2, '0') }
function posterDate() {
  const d = new Date()
  return `${d.getFullYear()}-${posterPad2(d.getMonth() + 1)}-${posterPad2(d.getDate())}`
}
function posterDateTime() {
  const d = new Date()
  return `${posterDate()} ${posterPad2(d.getHours())}:${posterPad2(d.getMinutes())}`
}

/** 圆角矩形路径（不依赖 ctx.roundRect，兼容旧版 Safari） */
function posterRoundRect(ctx, x, y, w, h, r) {
  const radius = Math.max(0, Math.min(r, w / 2, h / 2))
  ctx.beginPath()
  ctx.moveTo(x + radius, y)
  ctx.arcTo(x + w, y, x + w, y + h, radius)
  ctx.arcTo(x + w, y + h, x, y + h, radius)
  ctx.arcTo(x, y + h, x, y, radius)
  ctx.arcTo(x, y, x + w, y, radius)
  ctx.closePath()
}

/** 超长文本截断为「…」，避免小区名压到右上角日期 */
function posterFitText(ctx, text, font, maxWidth) {
  const str = String(text || '')
  ctx.font = font
  if (ctx.measureText(str).width <= maxWidth) return str
  let s = str
  while (s.length > 1 && ctx.measureText(s + '…').width > maxWidth) s = s.slice(0, -1)
  return s + '…'
}

function posterCentered(ctx, text, x, y, font, color) {
  ctx.font = font
  ctx.fillStyle = color
  ctx.textAlign = 'center'
  ctx.fillText(text, x, y)
}

/** 取出当前楼栋的列定义：每个单元 × 每个户室位置 = 一列 */
function posterColumns() {
  const cols = []
  yfyjUnits.value.forEach(unit => {
    const grid = yfyjUnitGrid(unit)
    yfyjUnitPositions(unit).forEach(pos => cols.push({ unit, pos, grid }))
  })
  return cols
}

/** 生成海报 dataURL */
function buildYfyjPoster() {
  const projectName = String(loupan.value?.projectName || '楼盘').trim()
  const buildingNo = String(yfyjBuilding.value || '').trim()
  const cols = posterColumns()
  const floors = yfyjAllFloors.value
  if (!cols.length || !floors.length) throw new Error('当前楼栋没有可展示的房号')

  const PAD = 32
  const TITLE_H = 148
  const HEAD_H = 56
  const CELL_W = 132
  const CELL_H = 96
  const FLOOR_W = 64
  const LEGEND_H = 52
  const FOOTER_H = 62

  const tableW = FLOOR_W + cols.length * CELL_W
  const W = Math.max(760, tableW + PAD * 2)
  const tableX = Math.round((W - tableW) / 2)
  const tableY = TITLE_H + 26
  const tableH = HEAD_H + floors.length * CELL_H
  const legendY = tableY + tableH + 20
  const H = legendY + LEGEND_H + FOOTER_H

  // iOS Safari 单个画布面积上限约 1670 万像素，超了会得到空白图，这里按面积收敛倍率
  let scale = 2
  const MAX_AREA = 12000000
  while (scale > 1 && W * H * scale * scale > MAX_AREA) scale = Math.max(1, scale - 0.25)

  const canvas = document.createElement('canvas')
  canvas.width = Math.round(W * scale)
  canvas.height = Math.round(H * scale)
  const ctx = canvas.getContext('2d')
  if (!ctx) throw new Error('当前浏览器不支持 Canvas')
  ctx.scale(scale, scale)
  ctx.textBaseline = 'middle'

  // 背景
  ctx.fillStyle = '#FFFFFF'
  ctx.fillRect(0, 0, W, H)

  // 顶部标题区
  const grad = ctx.createLinearGradient(0, 0, W, TITLE_H)
  grad.addColorStop(0, '#0052D9')
  grad.addColorStop(1, '#3C7BFF')
  ctx.fillStyle = grad
  ctx.fillRect(0, 0, W, TITLE_H)

  const titleFont = posterFont(36, 'bold')
  const title = posterFitText(ctx, projectName, titleFont, W - PAD * 2 - 190)
  ctx.font = titleFont
  ctx.fillStyle = '#FFFFFF'
  ctx.textAlign = 'left'
  ctx.fillText(title, PAD, 60)

  // 副标题：楼栋号 + 一房一价
  ctx.font = posterFont(20)
  ctx.fillStyle = 'rgba(255,255,255,0.94)'
  ctx.fillText(`${buildingNo ? buildingNo + '号楼 · ' : ''}一房一价`, PAD, 104)

  // 右上角：日期与站点
  ctx.textAlign = 'right'
  ctx.font = posterFont(14)
  ctx.fillStyle = 'rgba(255,255,255,0.9)'
  ctx.fillText(posterDate(), W - PAD, 60)
  ctx.font = posterFont(12)
  ctx.fillStyle = 'rgba(255,255,255,0.78)'
  ctx.fillText('杭房一二三 · hangfang123.com', W - PAD, 88)

  // 表头
  ctx.fillStyle = '#F5F7FB'
  ctx.fillRect(tableX, tableY, tableW, HEAD_H)
  posterCentered(ctx, '楼层', tableX + FLOOR_W / 2, tableY + HEAD_H / 2, posterFont(13, '500'), '#6B7280')
  cols.forEach((c, i) => {
    const cx = tableX + FLOOR_W + i * CELL_W + CELL_W / 2
    posterCentered(ctx, `${c.unit}单元`, cx, tableY + 18, posterFont(11), '#8A94A6')
    posterCentered(ctx, `${c.pos}室`, cx, tableY + 38, posterFont(14, 'bold'), '#4B5563')
  })

  // 房号单元格
  let houseCount = 0
  floors.forEach((floor, ri) => {
    const rowY = tableY + HEAD_H + ri * CELL_H
    ctx.fillStyle = '#FAFBFD'
    ctx.fillRect(tableX, rowY, FLOOR_W, CELL_H)
    posterCentered(ctx, `${floor}F`, tableX + FLOOR_W / 2, rowY + CELL_H / 2, posterFont(13, 'bold'), '#6B7280')

    cols.forEach((c, ci) => {
      const x = tableX + FLOOR_W + ci * CELL_W
      const item = c.grid?.[floor]?.[c.pos]
      const status = item ? (POSTER_STATUS[item.houseStatus] || POSTER_STATUS[0]) : null
      ctx.fillStyle = status ? status.bg : '#FBFCFD'
      ctx.fillRect(x + 2, rowY + 2, CELL_W - 4, CELL_H - 4)
      if (!item) {
        posterCentered(ctx, '-', x + CELL_W / 2, rowY + CELL_H / 2, posterFont(13), '#C8CDD6')
        return
      }
      houseCount += 1
      const lines = []
      if (item.roomNo) lines.push({ t: String(item.roomNo), size: 15, weight: 'bold', color: status.color })
      if (item.area != null && item.area !== '') lines.push({ t: `${item.area}㎡`, size: 12, color: '#5B6472' })
      if (item.recordUnitPrice) lines.push({ t: `${item.recordUnitPrice}元/㎡`, size: 12, color: '#5B6472' })
      if (item.recordTotalPrice) lines.push({ t: `${(Number(item.recordTotalPrice) / 10000).toFixed(2)}万`, size: 12, color: '#5B6472' })
      lines.push({ t: status.label, size: 11, weight: '500', color: status.color })

      // 按行高铺满单元格高度，再整体垂直居中
      const heights = lines.map(l => l.size * 1.38)
      const totalH = heights.reduce((a, b) => a + b, 0)
      let cy = rowY + (CELL_H - totalH) / 2
      lines.forEach((l, li) => {
        const h = heights[li]
        posterCentered(ctx, l.t, x + CELL_W / 2, cy + h / 2, posterFont(l.size, l.weight || 'normal'), l.color)
        cy += h
      })
    })
  })

  // 表格网格线
  ctx.strokeStyle = '#E9EDF3'
  ctx.lineWidth = 1
  ctx.beginPath()
  for (let r = 0; r <= floors.length; r++) {
    const y = tableY + HEAD_H + r * CELL_H + 0.5
    ctx.moveTo(tableX, y)
    ctx.lineTo(tableX + tableW, y)
  }
  for (let i = 0; i <= cols.length; i++) {
    const x = tableX + FLOOR_W + i * CELL_W + 0.5
    ctx.moveTo(x, tableY)
    ctx.lineTo(x, tableY + tableH)
  }
  ctx.moveTo(tableX + FLOOR_W + 0.5, tableY)
  ctx.lineTo(tableX + FLOOR_W + 0.5, tableY + tableH)
  ctx.moveTo(tableX + 0.5, tableY)
  ctx.lineTo(tableX + 0.5, tableY + tableH)
  ctx.moveTo(tableX + tableW - 0.5, tableY)
  ctx.lineTo(tableX + tableW - 0.5, tableY + tableH)
  // 表头底边加深一点，和页面表格观感一致
  ctx.moveTo(tableX, tableY + HEAD_H + 0.5)
  ctx.lineTo(tableX + tableW, tableY + HEAD_H + 0.5)
  ctx.strokeStyle = '#DDE3EC'
  ctx.stroke()

  // 图例
  let lx = tableX
  const ly = legendY + 10
  POSTER_STATUS.forEach(s => {
    ctx.fillStyle = s.bg
    posterRoundRect(ctx, lx, ly, 14, 14, 3)
    ctx.fill()
    ctx.fillStyle = '#6B7280'
    ctx.font = posterFont(12)
    ctx.textAlign = 'left'
    ctx.fillText(s.label, lx + 20, ly + 7)
    lx += 20 + ctx.measureText(s.label).width + 20
  })
  ctx.textAlign = 'right'
  ctx.font = posterFont(12)
  ctx.fillStyle = '#6B7280'
  ctx.fillText(`${buildingNo ? buildingNo + '号楼 · ' : ''}共 ${houseCount} 套`, tableX + tableW, ly + 7)

  // 页脚
  ctx.textAlign = 'left'
  ctx.font = posterFont(11)
  ctx.fillStyle = '#9AA3B2'
  ctx.fillText('数据来源：杭房一二三 · hangfang123.com', PAD, H - 40)
  ctx.fillText('本图为房管局备案价，最终成交价以售楼处网签备案价为准', PAD, H - 22)
  ctx.textAlign = 'right'
  ctx.fillText(`生成时间 ${posterDateTime()}`, W - PAD, H - 40)

  return canvas.toDataURL('image/png')
}

async function openPoster() {
  if (!yfyjList.value.length) { MessagePlugin.warning('暂无一房一价数据'); return }
  posterVisible.value = true
  posterGenerating.value = true
  posterUrl.value = ''
  // 先让弹窗渲染出 loading，再执行同步绘制，避免点击后界面无反馈
  await new Promise(r => setTimeout(r, 30))
  try {
    posterUrl.value = buildYfyjPoster()
  } catch (e) {
    console.error('[一房一价海报] 生成失败:', e)
    MessagePlugin.error('海报生成失败：' + (e?.message || '请稍后重试'))
    posterVisible.value = false
  } finally {
    posterGenerating.value = false
  }
}

// 关闭弹窗后释放大图（dataURL 可能几 MB），延迟到关闭动画结束
watch(posterVisible, v => {
  if (v) return
  setTimeout(() => { if (!posterVisible.value) posterUrl.value = '' }, 300)
})

function downloadPoster() {
  if (!posterUrl.value) return
  const projectName = String(loupan.value?.projectName || '楼盘').trim()
  const building = yfyjBuilding.value ? `${yfyjBuilding.value}号楼-` : ''
  const a = document.createElement('a')
  a.href = posterUrl.value
  a.download = `${projectName}-${building}一房一价-${posterDate()}.png`
  document.body.appendChild(a)
  a.click()
  a.remove()
}

const id = computed(() => route.params.id)

async function fetchDetail() {
  try {
    loupan.value = await request.get(`/public/loupans/${id.value}`)
  } catch {}
}

async function fetchHuxings() {
  huxingLoading.value = true
  try {
    huxings.value = await request.get(`/public/loupans/${id.value}/huxings`) || []
  } catch {} finally { huxingLoading.value = false }
}

async function fetchMedias() {
  mediaLoading.value = true
  try {
    medias.value = await request.get(`/public/loupans/${id.value}/medias`) || []
  } catch {} finally { mediaLoading.value = false }
}

async function fetchYfyj() {
  yfyjLoading.value = true
  try {
    yfyjList.value = await request.get(`/public/loupans/${id.value}/yfyj`) || []
    if (yfyjBuildings.value.length) yfyjBuilding.value = yfyjBuildings.value[0]
  } catch {} finally { yfyjLoading.value = false }
}

async function fetchDynamics() {
  dynamicLoading.value = true
  try {
    dynamics.value = await request.get(`/public/loupans/${id.value}/dynamics`) || []
  } catch {} finally { dynamicLoading.value = false }
}

async function fetchRealDeals() {
  realDealLoading.value = true
  try {
    realDeals.value = await request.get(`/public/loupans/${id.value}/real-deals`) || []
  } catch (e) {
    console.error('真实成交加载失败:', e)
  } finally { realDealLoading.value = false }
}

// ===== 成交均价走势（按月平均单价）=====
const CHART_W = 720
const CHART_H = 300
const CHART_PL = 56
const CHART_PR = 20
const CHART_PT = 22
const CHART_PB = 36

/** 按成交月份聚合：当月成交均价 = 当月总成交金额(元)之和 / 总面积(㎡)之和，升序排列 */
const monthAvg = computed(() => {
  const map = new Map()
  for (const r of realDeals.value) {
    if (r.dealPrice == null || !r.houseArea) continue
    const m = /^(\d{4})[-/年](\d{1,2})/.exec(String(r.dealDate || ''))
    if (!m) continue
    const key = `${m[1]}-${m[2].padStart(2, '0')}`
    const amount = Number(r.dealPrice) * 10000
    const area = Number(r.houseArea)
    const e = map.get(key) || { amount: 0, area: 0, count: 0 }
    e.amount += amount
    e.area += area
    e.count++
    map.set(key, e)
  }
  return [...map.entries()]
    .filter(([, e]) => e.area > 0)
    .map(([month, e]) => ({ month, avg: Math.round(e.amount / e.area), count: e.count }))
    .sort((a, b) => (a.month < b.month ? -1 : 1))
})

/**
 * 走势图统一状态源：mode = none(无数据) / single(仅1个月) / multi(≥2个月)
 * 模板只依据 priceTrend 一个 computed 分支，避免多 computed 状态撕裂导致渲染崩溃
 */
const priceTrend = computed(() => {
  try {
    const pts = monthAvg.value
    if (!pts.length) return { mode: 'none' }
    if (pts.length === 1) return { mode: 'single', single: pts[0] }
    const innerW = CHART_W - CHART_PL - CHART_PR
    const innerH = CHART_H - CHART_PT - CHART_PB
    const vs = pts.map(p => p.avg)
    let minV = Math.min(...vs)
    let maxV = Math.max(...vs)
    // 数值异常兜底，避免 NaN 污染坐标
    if (!isFinite(minV) || !isFinite(maxV)) { minV = 0; maxV = 1 }
    if (minV === maxV) {
      const pad = Math.max(Math.round(minV * 0.1), 1000)
      minV = Math.max(0, minV - pad)
      maxV += pad
    } else {
      const pad = (maxV - minV) * 0.12
      maxV += pad
      minV = Math.max(0, minV - pad)
    }
    const span = maxV - minV || 1
    const n = pts.length
    const xAt = i => CHART_PL + (i / (n - 1)) * innerW
    const yAt = v => CHART_PT + ((maxV - v) / span) * innerH
    const yBase = CHART_PT + innerH
    const line = pts.map((p, i) => ({ x: xAt(i), y: yAt(p.avg), month: p.month, avg: p.avg }))
    const dots = line.map(p => ({
      ...p,
      label: p.month.slice(2).replace('-', '/'),
      title: `${p.month} 月均价 ${p.avg.toLocaleString()} 元/㎡`
    }))
    const grid = Array.from({ length: 5 }, (_, k) => ({
      y: CHART_PT + innerH - (innerH * k) / 4,
      val: Math.round(minV + (span * k) / 4)
    }))
    const maxTicks = 6
    const tickIdxs = n <= maxTicks
      ? pts.map((_, i) => i)
      : [...new Set([0, ...[...Array(maxTicks - 2)].map((_, k) => Math.round(((n - 1) * (k + 1)) / (maxTicks - 1))), n - 1])]
    return {
      mode: 'multi',
      grid,
      dots,
      linePoints: line.map(p => `${p.x},${p.y}`).join(' '),
      areaPoints: `${line.map(p => `${p.x},${p.y}`).join(' ')} ${CHART_W - CHART_PR},${yBase} ${CHART_PL},${yBase}`,
      ticks: tickIdxs.map(i => ({ x: line[i].x, label: dots[i].label }))
    }
  } catch (e) {
    console.error('成交均价走势计算失败:', e)
    return { mode: 'none' }
  }
})

/** 同板块真实成交（最近30条，含本小区） */
async function fetchPlateDeals() {
  plateLoaded.value = false
  try {
    const res = await request.get(`/public/loupans/${id.value}/real-deals/plate`) || {}
    plateName.value = res?.plate || ''
    plateDeals.value = res?.records || []
  } catch {
    plateName.value = ''
    plateDeals.value = []
  } finally { plateLoaded.value = true }
}

function fmt(t) { if (!t) return ''; const d = new Date(t); return `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}` }

// ===== 户型页：标准户型图 + 关联的视频素材 =====
/** 汇总单个户型的补充素材：标准户型图 + 素材库中 huxingId 匹配的短视频 */
function hxExtras(hx) {
  const list = []
  if (hx.standardHuxingImage) list.push({ kind: 'image', label: '标准户型图', url: hx.standardHuxingImage })
  medias.value
    .filter(m => m.huxingId === hx.id && m.mediaType === 5)
    .forEach(m => list.push({ kind: 'video', label: '户型视频', url: m.mediaUrl }))
  return list
}
const huxingVideoVisible = ref(false)
const huxingVideoUrl = ref('')
/** 点击补充素材：图片走全屏预览，视频走弹窗播放 */
function previewHuxingExtra(hx, ex) {
  if (ex.kind === 'video') {
    huxingVideoUrl.value = ex.url
    huxingVideoVisible.value = true
  } else {
    viewerImages.value = [ex.url]
    viewerIndex.value = 0
    viewerVisible.value = true
  }
}

// ===== 图片全屏预览 =====
const viewerVisible = ref(false)
const viewerImages = ref([])
const viewerIndex = ref(0)
function previewImages(images, index) {
  viewerImages.value = (images || '').split(',').filter(Boolean)
  viewerIndex.value = index || 0
  viewerVisible.value = true
}

// 图库图片预览：收集分组内可预览的图片，定位到点击的那张
function previewMedia(items, current) {
  if (current.mediaType === 5 || current.mediaType === 6) return
  const urls = items.filter(m => m.mediaType !== 5 && m.mediaType !== 6).map(m => m.mediaUrl)
  viewerImages.value = urls
  viewerIndex.value = urls.indexOf(current.mediaUrl)
  viewerVisible.value = true
}

/** 按当前子页面类型加载数据（先清空旧数据避免残留） */
function loadCurrent() {
  loupan.value = null
  medias.value = []
  huxings.value = []
  yfyjList.value = []
  dynamics.value = []
  realDeals.value = []
  plateDeals.value = []
  plateName.value = ''
  yfyjBuilding.value = ''
  viewerEmpty.value = false
  selectedDealId.value = null
  loupanName3d.value = ''
  if (subType.value === 'media' || subType.value === 'huxing') fetchMedias()
  if (subType.value === 'huxing') fetchHuxings()
  else if (subType.value === 'yfyj') fetchYfyj()
  else if (subType.value === 'dynamic') fetchDynamics()
  else if (subType.value === 'real-deal') { fetchRealDeals(); fetchPlateDeals() }
}

// 监听路由变化（首次进入 immediate + 子页面/楼盘切换时重新加载），避免 SPA 内切换组件复用导致空白
watch([id, subType], () => {
  fetchDetail()
  loadCurrent()
}, { immediate: true })
</script>

<style scoped>
/* Excel 风格网格线（两张成交表样式统一，常驻显示）：
   .deal-grid  真实成交表格
   .plate-grid 同板块真实成交表格（掩码成交价仅隐藏单价列，不影响网格线）
   注意：项目关闭了 Tailwind preflight，border-style 初始值为 none，
   因此这里必须使用 border 简写显式声明 line-style，仅靠 border-width 不会显示边框。 */
.plate-grid th,
.plate-grid td,
.deal-grid th,
.deal-grid td {
  border: 1px solid #dcdcdc;
  vertical-align: middle;
}
.plate-grid th,
.deal-grid th {
  background-color: #f5f5f5;
}

/* 一房一价：右下角悬浮「生成海报」按钮 */
.poster-fab {
  position: fixed;
  right: 16px;
  bottom: calc(24px + env(safe-area-inset-bottom, 0px));
  z-index: 40;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 10px 16px;
  border: 0;
  outline: none;
  border-radius: 9999px;
  background: linear-gradient(135deg, #0052d9, #3c7bff);
  color: #fff;
  font-size: 14px;
  font-weight: 600;
  line-height: 1;
  cursor: pointer;
  box-shadow: 0 8px 20px rgba(0, 82, 217, 0.35);
  transition: transform 0.15s ease, box-shadow 0.15s ease;
}
.poster-fab:hover {
  transform: translateY(-1px);
  box-shadow: 0 10px 24px rgba(0, 82, 217, 0.42);
}
.poster-fab:active {
  transform: translateY(0);
}

/* 海报预览：等比缩放，长图可滚动查看 */
.poster-preview {
  display: block;
  width: 100%;
  max-height: 60vh;
  object-fit: contain;
  border-radius: 8px;
  border: 1px solid #eef0f4;
  background: #f7f8fa;
}
</style>
