/**
 * ECharts 按需引入
 * 全量 import * as echarts from 'echarts' 会把所有图表与组件打进主包（实测 1MB+），
 * 而本系统只用到柱状图、饼图与坐标轴/提示框/图例，这里按需注册以缩小打包体积。
 */
import * as echarts from 'echarts/core'
import { BarChart, PieChart } from 'echarts/charts'
import { GridComponent, TooltipComponent, LegendComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'

echarts.use([BarChart, PieChart, GridComponent, TooltipComponent, LegendComponent, CanvasRenderer])

export default echarts
