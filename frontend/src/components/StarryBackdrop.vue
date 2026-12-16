<template>
  <canvas ref="el" class="starry-bg"></canvas>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'

const el = ref()
let ctx = null, raf = 0, ro = null, w = 0, h = 0, dpr = 1, t0 = 0

const reduced = typeof window.matchMedia === 'function'
  && window.matchMedia('(prefers-reduced-motion: reduce)').matches

const YELLOWS = ['#f7d97e', '#f2c94c', '#fbe69a', '#eecf6b', '#f9e3a0']
const KINDS = ['moon', 'hex', 'star', 'hex', 'moon', 'star', 'puff']
const INK = 'rgba(28,86,82,'

let ornaments = [], sparkles = [], chunky = [], doodles = [], blobs = [], plane = null
let px = 0, py = 0, tx = 0, ty = 0

function rand(a, b) { return a + Math.random() * (b - a) }
function pick(arr) { return arr[(Math.random() * arr.length) | 0] }

function build() {
  const cols = Math.max(7, Math.round(w / 140))
  const wide = w >= 1180
  ornaments = Array.from({ length: cols }, (_, i) => {
    const sides = 6 + ((Math.random() * 3) | 0)
    const x = (i + 0.5) * (w / cols) + rand(-18, 18)
    // 右上角留给时钟，该区域的吊饰收短，避免与时间文字叠在一起
    const nearClock = w >= 900 && x > w * 0.7
    const maxLen = nearClock ? h * 0.13 : Math.min(250, h * 0.32)
    return {
      x,
      len: rand(34, maxLen),
      size: nearClock ? rand(8, 14) : rand(8, 19),
      kind: pick(KINDS),
      color: pick(YELLOWS),
      amp: rand(0.028, 0.07),
      speed: rand(0.22, 0.52),
      phase: rand(0, Math.PI * 2),
      rot: rand(0, Math.PI * 2),
      spin: rand(-0.18, 0.18),
      bow: rand(-14, 14),
      jitter: Array.from({ length: sides }, () => rand(-0.1, 0.1)),
      sides
    }
  })

  const density = Math.max(30, Math.round(w * h / 17000))
  sparkles = Array.from({ length: density }, () => ({
    x: rand(0, w), y: rand(0, h), r: rand(1, 3.6),
    tw: rand(0.4, 1.5), ph: rand(0, Math.PI * 2),
    vy: rand(-3.2, -0.5), vx: rand(-0.5, 0.5),
    color: Math.random() < 0.22 ? '#fff6d6' : '#ffffff',
    cross: Math.random() < 0.18
  }))

  const unit = Math.min(w, h)
  chunky = [
    { x: w * 0.072, y: h * 0.795, r: unit * 0.062, color: '#f4835a', mid: '#ec6c3d', dark: '#cf5528', speed: 0.5, phase: 0.2, spin: 0.14 },
    { x: w * 0.172, y: h * 0.868, r: unit * 0.047, color: '#f9ec96', mid: '#f2df7c', dark: '#dcc45c', speed: 0.68, phase: 1.9, spin: -0.11 }
  ]

  const DOODLE_TYPES = ['circle', 'plus', 'cross', 'dot', 'circle', 'plus']
  doodles = wide ? Array.from({ length: 9 }, () => ({
    x: rand(w * 0.11, w * 0.34), y: rand(h * 0.18, h * 0.82),
    r: rand(4, 11), type: pick(DOODLE_TYPES),
    rot: rand(-0.5, 0.5), spin: rand(-0.25, 0.25),
    speed: rand(0.3, 0.8), phase: rand(0, 6.28)
  })) : []

  blobs = [
    { x: w * 0.24, y: h * 0.28, r: Math.max(w, h) * 0.42, color: 'rgba(255,255,255,.10)', sx: 0.021, sy: 0.014, ph: 0 },
    { x: w * 0.82, y: h * 0.74, r: Math.max(w, h) * 0.38, color: 'rgba(46,96,92,.16)', sx: -0.017, sy: -0.011, ph: 2.1 }
  ]

  plane = { t: 0.18, trail: [] }
}

function resize() {
  if (!el.value) return
  dpr = Math.min(2, window.devicePixelRatio || 1)
  w = el.value.clientWidth
  h = el.value.clientHeight
  el.value.width = Math.round(w * dpr)
  el.value.height = Math.round(h * dpr)
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
  build()
  if (reduced) draw(0, 0)
}

function onPointer(e) {
  tx = (e.clientX / window.innerWidth - 0.5) * 2
  ty = (e.clientY / window.innerHeight - 0.5) * 2
}

function layer(off, fn) {
  ctx.save()
  if (!reduced) ctx.translate(px * off, py * off)
  fn()
  ctx.restore()
}

function starPath(r, points, inner) {
  ctx.beginPath()
  for (let i = 0; i < points * 2; i++) {
    const rad = i % 2 ? r * inner : r
    const a = (Math.PI / points) * i - Math.PI / 2
    const x = Math.cos(a) * rad
    const y = Math.sin(a) * rad
    if (i) ctx.lineTo(x, y)
    else ctx.moveTo(x, y)
  }
  ctx.closePath()
}

function moonPath(r) {
  ctx.beginPath()
  ctx.arc(0, 0, r, Math.PI / 2, Math.PI * 1.5, false)
  ctx.quadraticCurveTo(r * 0.66, 0, 0, r)
  ctx.closePath()
}

function polyPath(r, sides, jitter) {
  ctx.beginPath()
  for (let i = 0; i < sides; i++) {
    const a = (Math.PI * 2 / sides) * i - Math.PI / 2
    const rr = r * (1 + jitter[i])
    const x = Math.cos(a) * rr
    const y = Math.sin(a) * rr
    if (i) ctx.lineTo(x, y)
    else ctx.moveTo(x, y)
  }
  ctx.closePath()
}

/** 填充 + 同色圆角描边，得到手绘纸片式的圆润边缘 */
function paint(fill, lw) {
  ctx.fillStyle = fill
  ctx.fill()
  if (!lw) return
  ctx.strokeStyle = fill
  ctx.lineJoin = 'round'
  ctx.lineCap = 'round'
  ctx.lineWidth = lw
  ctx.stroke()
}

function drawBackground() {
  const g = ctx.createRadialGradient(w * 0.46, h * 0.34, 0, w * 0.5, h * 0.5, Math.max(w, h) * 0.82)
  g.addColorStop(0, '#95beb7')
  g.addColorStop(0.48, '#82aca6')
  g.addColorStop(1, '#67928e')
  ctx.fillStyle = g
  ctx.fillRect(0, 0, w, h)

  for (const b of blobs) {
    const k = reduced ? 0 : Math.sin(b.ph)
    const rg = ctx.createRadialGradient(b.x + k * 40, b.y + k * 26, 0, b.x + k * 40, b.y + k * 26, b.r)
    rg.addColorStop(0, b.color)
    rg.addColorStop(1, 'rgba(0,0,0,0)')
    ctx.fillStyle = rg
    ctx.fillRect(0, 0, w, h)
  }

  const v = ctx.createRadialGradient(w / 2, h / 2, Math.min(w, h) * 0.34, w / 2, h / 2, Math.max(w, h) * 0.78)
  v.addColorStop(0, 'rgba(0,0,0,0)')
  v.addColorStop(1, 'rgba(24,58,56,.22)')
  ctx.fillStyle = v
  ctx.fillRect(0, 0, w, h)
}

function drawSparkles(t) {
  for (const s of sparkles) {
    const k = reduced ? 0.55 : 0.3 + 0.7 * Math.abs(Math.sin(t * s.tw + s.ph))
    const x = reduced ? s.x : ((s.x + t * s.vx) % w + w) % w
    const y = reduced ? s.y : ((s.y + t * s.vy) % (h + 24) + h + 24) % (h + 24) - 12
    const r = s.r * (0.72 + k * 0.5)
    ctx.save()
    ctx.translate(x, y)
    ctx.globalAlpha = k * 0.9
    ctx.shadowColor = s.color
    ctx.shadowBlur = s.r > 2.4 ? 9 : 0
    if (s.cross) {
      ctx.strokeStyle = s.color
      ctx.lineCap = 'round'
      ctx.lineWidth = Math.max(0.9, r * 0.34)
      ctx.beginPath()
      ctx.moveTo(-r * 2.1, 0)
      ctx.lineTo(r * 2.1, 0)
      ctx.moveTo(0, -r * 2.1)
      ctx.lineTo(0, r * 2.1)
      ctx.stroke()
      ctx.fillStyle = s.color
      ctx.beginPath()
      ctx.arc(0, 0, r * 0.5, 0, Math.PI * 2)
      ctx.fill()
    } else {
      ctx.fillStyle = s.color
      starPath(r, 4, 0.24)
      ctx.fill()
    }
    ctx.restore()
  }
  ctx.globalAlpha = 1
}

function drawOrnaments(t) {
  for (const o of ornaments) {
    const ang = reduced ? 0 : Math.sin(t * o.speed + o.phase) * o.amp
    const bx = o.x + Math.sin(ang) * o.len
    const by = o.len * Math.cos(ang)

    ctx.strokeStyle = 'rgba(118,72,64,.5)'
    ctx.lineWidth = 1.3
    ctx.beginPath()
    ctx.moveTo(o.x, -6)
    ctx.quadraticCurveTo(o.x + o.bow * 0.4 + Math.sin(ang) * o.len * 0.5, by * 0.5, bx, by)
    ctx.stroke()

    ctx.save()
    ctx.translate(bx, by)
    ctx.rotate(ang * 1.7 + o.rot + (reduced ? 0 : Math.sin(t * o.speed * 0.8 + o.phase) * o.spin))

    const halo = ctx.createRadialGradient(0, 0, 0, 0, 0, o.size * 2.9)
    halo.addColorStop(0, 'rgba(255,236,170,.22)')
    halo.addColorStop(0.55, 'rgba(255,236,170,.09)')
    halo.addColorStop(1, 'rgba(255,236,170,0)')
    ctx.fillStyle = halo
    ctx.beginPath()
    ctx.arc(0, 0, o.size * 2.9, 0, Math.PI * 2)
    ctx.fill()

    const shape = o.kind === 'moon' ? () => moonPath(o.size)
      : o.kind === 'hex' ? () => polyPath(o.size, o.sides, o.jitter)
      : o.kind === 'puff' ? () => polyPath(o.size * 0.95, 8, o.jitter)
      : () => starPath(o.size, 5, 0.47)

    ctx.save()
    ctx.translate(o.size * 0.1, o.size * 0.16)
    shape()
    paint('rgba(198,150,58,.3)', o.size * 0.4)
    ctx.restore()

    shape()
    paint(o.color, o.size * 0.42)

    ctx.save()
    ctx.globalAlpha = 0.4
    ctx.translate(-o.size * 0.22, -o.size * 0.24)
    ctx.scale(0.5, 0.5)
    shape()
    paint('#fff8de', 0)
    ctx.restore()

    ctx.restore()
  }
}

function drawDoodles(t) {
  ctx.lineCap = 'round'
  for (const d of doodles) {
    const a = reduced ? 0.45 : 0.3 + 0.35 * Math.abs(Math.sin(t * d.speed + d.phase))
    ctx.save()
    ctx.translate(d.x, d.y)
    ctx.rotate(d.rot + (reduced ? 0 : Math.sin(t * d.speed * 0.6 + d.phase) * 0.25))
    ctx.globalAlpha = a
    ctx.strokeStyle = INK + '0.55)'
    ctx.lineWidth = 1.8
    if (d.type === 'circle') {
      ctx.beginPath()
      ctx.arc(0, 0, d.r, 0.5, Math.PI * 2.05)
      ctx.stroke()
    } else if (d.type === 'plus') {
      ctx.beginPath()
      ctx.moveTo(-d.r, 0)
      ctx.lineTo(d.r, 0)
      ctx.moveTo(0, -d.r)
      ctx.lineTo(0, d.r)
      ctx.stroke()
    } else if (d.type === 'cross') {
      ctx.beginPath()
      ctx.moveTo(-d.r * 0.75, -d.r * 0.75)
      ctx.lineTo(d.r * 0.75, d.r * 0.75)
      ctx.moveTo(d.r * 0.75, -d.r * 0.75)
      ctx.lineTo(-d.r * 0.75, d.r * 0.75)
      ctx.stroke()
    } else {
      ctx.fillStyle = INK + '0.5)'
      ctx.beginPath()
      ctx.arc(0, 0, d.r * 0.42, 0, Math.PI * 2)
      ctx.fill()
    }
    ctx.restore()
  }
  ctx.globalAlpha = 1
}

function drawChunky(t) {
  for (const c of chunky) {
    const bob = reduced ? 0 : Math.sin(t * c.speed + c.phase) * c.r * 0.12
    const spin = reduced ? 0 : Math.sin(t * c.speed * 0.55 + c.phase) * 0.14
    ctx.save()
    ctx.translate(c.x, c.y + bob)
    ctx.rotate(spin)

    ctx.save()
    ctx.shadowColor = 'rgba(28,66,64,.32)'
    ctx.shadowBlur = c.r * 0.9
    ctx.shadowOffsetY = c.r * 0.22
    starPath(c.r, 5, 0.47)
    paint(c.dark, c.r * 0.24)
    ctx.restore()

    const g = ctx.createLinearGradient(-c.r, -c.r, c.r, c.r)
    g.addColorStop(0, c.color)
    g.addColorStop(0.6, c.mid)
    g.addColorStop(1, c.dark)
    starPath(c.r, 5, 0.47)
    paint(g, c.r * 0.24)

    ctx.save()
    ctx.globalAlpha = 0.42
    ctx.translate(-c.r * 0.2, -c.r * 0.26)
    ctx.scale(0.42, 0.42)
    starPath(c.r, 5, 0.47)
    paint('#ffffff', 0)
    ctx.restore()

    ctx.restore()
  }
}

function planePos(k) {
  return {
    x: w * (1.14 - 1.32 * k),
    y: h * (0.645 + 0.1 * Math.sin(k * Math.PI * 2.4))
  }
}

function drawPlane(t, dt) {
  if (!reduced) {
    const prev = plane.t
    plane.t = (plane.t + dt * 0.038) % 1
    // 循环回到起点时清空轨迹，否则会画出一条横跨屏幕的直线
    if (plane.t < prev) plane.trail.length = 0
  }
  const here = planePos(plane.t)
  const next = planePos((plane.t + 0.004) % 1)
  const ang = Math.atan2(next.y - here.y, next.x - here.x)

  plane.trail.push({ x: here.x, y: here.y })
  if (plane.trail.length > 52) plane.trail.shift()

  const head = plane.trail[plane.trail.length - 1]
  const tail = plane.trail[0]
  if (plane.trail.length > 2) {
    const g = ctx.createLinearGradient(tail.x, tail.y, head.x, head.y)
    g.addColorStop(0, 'rgba(244,213,81,0)')
    g.addColorStop(0.55, 'rgba(244,213,81,.45)')
    g.addColorStop(1, 'rgba(244,213,81,.95)')
    ctx.save()
    ctx.strokeStyle = g
    ctx.lineWidth = 3
    ctx.lineCap = 'round'
    ctx.lineJoin = 'round'
    ctx.setLineDash([9, 11])
    ctx.beginPath()
    plane.trail.forEach((p, i) => (i ? ctx.lineTo(p.x, p.y) : ctx.moveTo(p.x, p.y)))
    ctx.stroke()
    ctx.restore()
  }

  const s = Math.min(w, h) / 900 * 1.5
  ctx.save()
  ctx.translate(here.x, here.y)
  ctx.rotate(ang)
  ctx.scale(s, s)
  ctx.shadowColor = 'rgba(28,66,64,.28)'
  ctx.shadowBlur = 10
  ctx.beginPath()
  ctx.moveTo(22, 0)
  ctx.lineTo(-17, -13)
  ctx.lineTo(-7, 0)
  ctx.lineTo(-17, 13)
  ctx.closePath()
  paint('#a9baf2', 2.4)
  ctx.shadowBlur = 0
  ctx.beginPath()
  ctx.moveTo(22, 0)
  ctx.lineTo(-7, 0)
  ctx.lineTo(-17, 13)
  ctx.closePath()
  paint('#7d93e6', 2)
  ctx.globalAlpha = 0.5
  ctx.beginPath()
  ctx.moveTo(22, 0)
  ctx.lineTo(-17, -13)
  ctx.lineTo(-9, -6)
  ctx.closePath()
  paint('#d6defb', 0)
  ctx.restore()
  ctx.globalAlpha = 1
}

function draw(t, dt) {
  drawBackground()
  layer(11, () => drawSparkles(t))
  layer(6, () => drawOrnaments(t))
  layer(8, () => drawDoodles(t))
  layer(4, () => drawChunky(t))
  drawPlane(t, dt)
}

function frame(now) {
  const t = (now - t0) / 1000
  for (const b of blobs) {
    b.x += b.sx
    b.y += b.sy
    b.ph += 0.004
    if (b.x < -b.r * 0.4 || b.x > w + b.r * 0.4) b.sx *= -1
    if (b.y < -b.r * 0.4 || b.y > h + b.r * 0.4) b.sy *= -1
  }
  px += (tx - px) * 0.045
  py += (ty - py) * 0.045
  draw(t, Math.min(0.05, 1 / 60))
  raf = requestAnimationFrame(frame)
}

onMounted(() => {
  ctx = el.value.getContext('2d')
  ro = new ResizeObserver(resize)
  ro.observe(el.value)
  resize()
  if (!reduced) {
    window.addEventListener('pointermove', onPointer, { passive: true })
    t0 = performance.now()
    raf = requestAnimationFrame(frame)
  }
})

onBeforeUnmount(() => {
  if (raf) cancelAnimationFrame(raf)
  if (ro) ro.disconnect()
  window.removeEventListener('pointermove', onPointer)
})
</script>

<style scoped>
.starry-bg {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  display: block;
}
</style>
