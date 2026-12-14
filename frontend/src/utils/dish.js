/**
 * 菜品图标工具
 * 本项目菜品图片统一用 emoji + 渐变色块渲染（public/img 下的 SVG 仅作素材保留），
 * 三处页面（店铺详情 / 购物车 / 商家菜品管理）共用同一张映射表，避免同一道菜显示不同图标。
 */
const EMOJIS = [
  '🍛', '🌭', '🍗', '🍟', '🥒', '🥤', '🍋', '🧋', '🥛', '🍹', '🍊', '🥭',
  '🍮', '🍜', '🍅', '🍝', '🥜', '🥗', '🍢', '🍗', '🥓', '🍄', '🍆', '🍺'
]

const COLORS = [
  'linear-gradient(135deg, #ffd9a8, #ffb066)',
  'linear-gradient(135deg, #ffe0b2, #ffb74d)',
  'linear-gradient(135deg, #f8d7c4, #f0a882)',
  'linear-gradient(135deg, #ffcfd2, #ff9aa2)',
  'linear-gradient(135deg, #d4f0dc, #8fd9a8)',
  'linear-gradient(135deg, #d6e4ff, #94b8ff)'
]

/** 按菜品 id 取 emoji 图标 */
export function dishEmoji(id) {
  return EMOJIS[(id - 1) % EMOJIS.length] || '🍽️'
}

/** 按菜品 id 取渐变色背景 */
export function dishBg(id) {
  return COLORS[(id - 1) % COLORS.length]
}
