<template>
  <div class="page-stack dashboard">
    <header class="flex-between">
      <div>
        <h1 class="page-title">数据看板</h1>
        <p class="page-desc">查看工单趋势、AI 自助解决情况与服务质量</p>
      </div>
      <div class="knowledge">
        <el-icon><Collection /></el-icon>知识库
        <span><b>{{ format(knowledge.docCount) }}</b> 篇文档</span>
        <span><b>{{ format(knowledge.chunkCount) }}</b> 个向量块</span>
      </div>
    </header>

    <section class="metrics" aria-label="服务概览">
      <article class="page-card lift">
        <h2>工单总量 <el-icon><Tickets /></el-icon></h2>
        <strong>{{ format(overview.total) }}</strong>
        <p>未完成 <b>{{ format(overview.unfinished) }}</b> 单</p>
      </article>
      <article class="page-card lift ai">
        <h2>AI 自助解决率 <el-icon><MagicStick /></el-icon></h2>
        <strong>{{ format(overview.aiResolveRate) }}<small>%</small></strong>
        <p>AI 直接解决 <b>{{ format(overview.aiResolved) }}</b> 单</p>
      </article>
      <article class="page-card lift duration">
        <h2>平均处理时长 <el-icon><Timer /></el-icon></h2>
        <strong>{{ format(overview.avgHandleHours) }}<small>小时</small></strong>
        <p>从工单创建到解决</p>
      </article>
      <article class="page-card lift score">
        <h2>满意度评分 <el-icon><Star /></el-icon></h2>
        <strong>{{ format(overview.avgScore) }}<small>/ 5 分</small></strong>
        <p>已评价工单的平均分</p>
      </article>
    </section>

    <section v-loading="loading" class="charts" aria-label="工单分析">
      <article class="page-card">
        <header class="flex-between">
          <h2 class="card-title">新增工单趋势</h2>
          <span class="note"><el-icon><Calendar /></el-icon>近 7 天</span>
        </header>
        <div ref="trendRef" class="chart"></div>
      </article>
      <article class="page-card">
        <header class="flex-between">
          <h2 class="card-title">故障类型分布</h2>
          <span class="note">工单占比</span>
        </header>
        <div class="breakdown">
          <div ref="categoryRef" class="donut"></div>
          <ul v-if="categoryTotal" class="legend">
            <li v-for="(item, i) in categories" :key="item.name">
              <i :style="{ background: colors[i % colors.length] }"></i>
              {{ item.name }} <b>{{ format(item.value) }}</b>
              <span>{{ percent(item.value, categoryTotal) }}</span>
            </li>
          </ul>
        </div>
      </article>
      <article class="page-card">
        <header class="flex-between">
          <h2 class="card-title">工程师名下工单量</h2>
          <span class="note">含未完成工单</span>
        </header>
        <div ref="engineerRef" class="chart"></div>
      </article>
      <article class="page-card">
        <header class="flex-between">
          <h2 class="card-title">工单来源与状态</h2>
          <span class="note">单位：单</span>
        </header>
        <div class="sources">
          <div v-if="sourceTotal" class="source-bar">
            <i v-for="item in sources" :key="item.name"
               :style="{ flexGrow: item.value, background: sourceColor(item.name) }"></i>
          </div>
          <div v-if="sourceTotal" class="source-labels flex-between">
            <span v-for="item in sources" :key="item.name">
              <i :style="{ background: sourceColor(item.name) }"></i>
              {{ item.name }} <b>{{ format(item.value) }}</b> ({{ percent(item.value, sourceTotal) }})
            </span>
          </div>
          <span v-else-if="!loading" class="note">暂无来源数据</span>
        </div>
        <div ref="statusRef" class="status-chart"></div>
      </article>
    </section>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import { statsApi } from '../api'

const overview = ref({})
const knowledge = ref({})
const loading = ref(true)
const categories = ref([])
const sources = ref([])
const total = (items) => items.reduce((sum, item) => sum + Number(item.value), 0)
const categoryTotal = computed(() => total(categories.value))
const sourceTotal = computed(() => total(sources.value))
const format = (value) => value == null ? '—' : Number(value).toLocaleString('zh-CN')
const percent = (value, sum) => `${Math.round(value * 1000 / sum) / 10}%`

const trendRef = ref()
const categoryRef = ref()
const engineerRef = ref()
const statusRef = ref()
const charts = []
let observer
let disposed = false

const theme = getComputedStyle(document.documentElement)
const token = (name) => theme.getPropertyValue(`--${name}`).trim()
const colors = [token('primary'), '#14b8a6', '#8491f6', token('warning'), '#38bdf8', '#9cabc1']
const sourceColor = (name) => name === 'AI 自助' ? colors[1] : colors[0]
const axisLabel = { color: token('muted'), fontSize: 11, margin: 10, hideOverlap: true }
const valueAxis = {
  type: 'value', minInterval: 1, splitNumber: 4, axisLabel,
  splitLine: { lineStyle: { color: token('line'), type: 'dashed' } }
}
const categoryAxis = {
  type: 'category', axisLabel, axisTick: { show: false }, axisLine: { show: false }
}
const grid = { left: 4, right: 12, top: 26, bottom: 6, containLabel: true }

function initChart(el, rows, option) {
  const chart = echarts.init(el)
  charts.push(chart)
  observer.observe(el)
  chart.setOption({
    color: colors,
    textStyle: { fontFamily: token('font'), color: token('text') },
    animationDuration: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 0 : 450,
    tooltip: {
      trigger: option.series[0].type === 'pie' ? 'item' : 'axis',
      confine: true, borderColor: token('line'), padding: [8, 12],
      textStyle: { fontSize: 12, color: token('text') },
      extraCssText: 'border-radius: 8px; box-shadow: 0 6px 24px #101f3614;',
      valueFormatter: (value) => `${format(value)} 单`
    },
    ...(rows.length ? option : {
      title: {
        text: '暂无数据', left: 'center', top: 'middle',
        textStyle: { color: token('muted'), fontSize: 13, fontWeight: 'normal' }
      }
    })
  })
}

async function load() {
  let data
  try {
    data = await statsApi.dashboard()
  } finally {
    loading.value = false
  }
  if (disposed) return
  overview.value = data.overview || {}
  knowledge.value = data.knowledge || {}
  const chartData = data.charts || {}
  const trend = chartData.trend || []
  const category = chartData.category || []
  const engineers = chartData.engineers || []
  const status = chartData.status || []
  categories.value = category
  sources.value = chartData.source || []
  await nextTick()
  if (disposed) return

  initChart(trendRef.value, trend, {
    grid: { ...grid, right: 20 },
    xAxis: { ...categoryAxis, boundaryGap: false, data: trend.map((i) => i.day) },
    yAxis: valueAxis,
    series: [{
      type: 'line', name: '新增工单', smooth: 0.25, symbol: 'circle', symbolSize: 7,
      lineStyle: { width: 3, color: colors[0] },
      itemStyle: { color: '#fff', borderWidth: 2, borderColor: colors[0] },
      areaStyle: {
        color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
          { offset: 0, color: '#3b82f650' }, { offset: 1, color: '#3b82f602' }
        ])
      },
      data: trend.map((i) => i.value)
    }]
  })

  initChart(categoryRef.value, category, {
    title: {
      text: format(categoryTotal.value), subtext: '工单总量', left: 'center', top: 'center',
      itemGap: 3, textStyle: { fontSize: 21, fontWeight: 600, color: token('text') },
      subtextStyle: { color: token('muted') }
    },
    series: [{
      type: 'pie', radius: ['61%', '85%'], label: { show: false },
      itemStyle: { borderColor: '#fff', borderWidth: 2, borderRadius: 5 },
      data: category
    }]
  })

  const scrollable = engineers.length > 6
  initChart(engineerRef.value, engineers, {
    grid: { ...grid, top: 10, right: scrollable ? 56 : 40 },
    xAxis: valueAxis,
    yAxis: {
      ...categoryAxis, inverse: true, data: engineers.map((i) => i.name),
      axisLabel: { ...axisLabel, width: 76, overflow: 'truncate', fontSize: 12 }
    },
    dataZoom: scrollable ? [{
      type: 'slider', yAxisIndex: 0, right: 0, width: 9, startValue: 0, endValue: 5,
      zoomLock: true, showDetail: false, showDataShadow: false, brushSelect: false
    }] : [],
    series: [{
      type: 'bar', name: '名下工单', barMaxWidth: 15,
      showBackground: true, backgroundStyle: { color: token('bg'), borderRadius: 5 },
      itemStyle: { color: token('secondary'), borderRadius: 5 },
      label: { show: true, position: 'right', color: token('muted') },
      data: engineers.map((i) => i.value)
    }]
  })

  const order = ['待受理', '处理中', '已解决', '已关闭', '已取消']
  const states = [...status].sort((a, b) => order.indexOf(a.name) - order.indexOf(b.name))
  initChart(statusRef.value, states, {
    grid,
    xAxis: { ...categoryAxis, data: states.map((i) => i.name) },
    yAxis: valueAxis,
    series: [{
      type: 'bar', name: '工单量', barMaxWidth: 32,
      itemStyle: { color: token('secondary'), borderRadius: [5, 5, 0, 0] },
      label: { show: true, position: 'top', color: token('muted') },
      data: states.map((i) => i.value)
    }]
  })
}

onMounted(() => {
  observer = new ResizeObserver((entries) => {
    for (const { target } of entries) echarts.getInstanceByDom(target)?.resize()
  })
  return load()
})

onBeforeUnmount(() => {
  disposed = true
  observer?.disconnect()
  charts.forEach((chart) => chart.dispose())
})
</script>

<style scoped>
.dashboard {
  container-type: inline-size;
  font-variant-numeric: tabular-nums;
}
.knowledge, .note, .source-labels span {
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--muted);
  font-size: 12px;
}
.knowledge { gap: 12px; flex-wrap: wrap; }
.knowledge .el-icon { font-size: 17px; color: var(--primary); margin-right: -6px; }
.knowledge span { padding-left: 12px; border-left: 1px solid #d9e1ee; }
b { font-weight: 600; color: var(--text); }
.metrics, .charts {
  display: grid;
  gap: var(--gap);
}
.metrics { grid-template-columns: repeat(4, minmax(0, 1fr)); }
.metrics h2 {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 4px;
  color: var(--muted);
  font-size: 14px;
  font-weight: 500;
}
.metrics .el-icon {
  width: 34px;
  height: 34px;
  flex-shrink: 0;
  border-radius: 10px;
  color: var(--primary);
  background: var(--soft);
  font-size: 18px;
}
.metrics strong {
  display: block;
  margin: 5px 0;
  font-size: 30px;
  line-height: 1.3;
  font-weight: 600;
  overflow-wrap: anywhere;
}
.metrics small { font-size: 14px; font-weight: 500; margin-left: 5px; }
.metrics p { color: var(--muted); font-size: 12px; }
.ai { background: linear-gradient(110deg, var(--surface) 30%, var(--soft)); }
.ai strong { color: var(--primary); }
.ai .el-icon { color: #fff; background: var(--primary); }
.duration .el-icon { color: #0d9488; background: #e6faf6; }
.score .el-icon { color: #db870b; background: #fff6e3; }
.charts { grid-template-columns: minmax(0, 1.12fr) minmax(0, 1fr); }
.charts article { container-type: inline-size; }
.charts header { margin-bottom: 12px; }
.note .el-icon { font-size: 14px; }
.chart, .breakdown { min-height: 232px; }
.chart, .donut, .status-chart { width: 100%; min-width: 0; }
.chart { height: 232px; }
.breakdown {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(166px, .94fr);
  align-items: center;
  gap: 14px;
}
.donut { height: 222px; }
.donut:only-child { grid-column: 1 / -1; }
.legend { padding: 0; margin: 0; list-style: none; }
.legend li {
  display: grid;
  align-items: center;
  grid-template-columns: 8px 1fr auto 46px;
  gap: 8px;
  font-size: 12px;
  padding: 6px 0;
}
.legend span { color: var(--muted); text-align: right; }
.legend i, .source-labels i { width: 8px; height: 8px; border-radius: 50%; }
.sources { min-height: 48px; padding-top: 4px; }
.source-bar {
  display: flex;
  gap: 2px;
  height: 8px;
  overflow: hidden;
  border-radius: 8px;
  margin-bottom: 8px;
}
.source-labels { row-gap: 4px; }
.status-chart { height: 184px; }
@container (max-width: 840px) {
  .metrics { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .charts { grid-template-columns: minmax(0, 1fr); }
}
@container (max-width: 440px) {
  .metrics .page-card { padding: 12px; }
  .metrics .el-icon { width: 24px; height: 24px; font-size: 14px; border-radius: 7px; }
  .metrics h2 { font-size: 13px; }
  .metrics strong { font-size: 25px; }
  .metrics small { font-size: 12px; }
  .knowledge { gap: 9px; }
  .knowledge span { padding-left: 9px; }
}
@container (max-width: 345px) {
  .breakdown { grid-template-columns: minmax(0, 1fr); gap: 0; }
  .donut { height: 180px; }
  .legend li { padding: 4px 0; }
}
</style>
