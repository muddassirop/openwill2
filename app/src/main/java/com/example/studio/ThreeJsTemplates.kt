package com.example.studio

enum class ThreePreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val accentHex: String
) {
    SAKURA_NIGHTFALL("sakura_nightfall", "Sakura Nightfall", "Anime crescent moon, aurora & drifting petals", "#FF7E9D"),
    MECHA_AURORA("mecha_aurora", "Mecha Aurora", "Spinning holographic rings & crystal core", "#67E8F9"),
    NEON_ORBIT("neon_orbit", "Neon Orbit Rings", "Rotating luminous torus knot & starfield", "#38E8B5"),
    CYBER_VORTEX("cyber_vortex", "Cyber Vortex", "Spiral particle tunnel in cobalt & cyan", "#75B4FF"),
    CRYSTAL_GRID("crystal_grid", "Crystal Matrix", "Floating isometric prism cubes with glow", "#B7A2FF"),
    WAVE_TERRAIN("wave_terrain", "Pulse Terrain", "Harmonic 3D wireframe synth wave", "#FFD08A")
}

object ThreeJsTemplates {

    fun starterSceneJs(preset: ThreePreset = ThreePreset.NEON_ORBIT): String = """
// Openwill Three.js Scene — ${preset.title}
// Render to MP4 on desktop with: pwsh ./render_threejs.ps1
import * as THREE from 'three';

export function createScene(width = 1920, height = 1080) {
  const scene = new THREE.Scene();
  scene.background = new THREE.Color('#070C17');

  const camera = new THREE.PerspectiveCamera(50, width / height, 0.1, 1000);
  camera.position.set(0, 1.4, 6.2);

  const renderer = new THREE.WebGLRenderer({ antialias: true, preserveDrawingBuffer: true });
  renderer.setSize(width, height);
  renderer.setPixelRatio(1);
  document.body.appendChild(renderer.domElement);

  // Lighting rig
  const key = new THREE.PointLight('${preset.accentHex}', 4.0, 25);
  key.position.set(4, 5, 5);
  scene.add(key);

  const rim = new THREE.PointLight('#75B4FF', 3.0, 25);
  rim.position.set(-5, -2, -4);
  scene.add(rim);

  scene.add(new THREE.AmbientLight(0x223355, 1.2));

  // Hero geometry
  const geo = new THREE.TorusKnotGeometry(1.35, 0.36, 180, 32);
  const mat = new THREE.MeshStandardMaterial({
    color: '${preset.accentHex}',
    metalness: 0.72,
    roughness: 0.2,
    wireframe: true
  });
  const mesh = new THREE.Mesh(geo, mat);
  scene.add(mesh);

  // Particle halo
  const starGeo = new THREE.BufferGeometry();
  const count = 900;
  const positions = new Float32Array(count * 3);
  for (let i = 0; i < count * 3; i++) {
    positions[i] = (Math.random() - 0.5) * 18;
  }
  starGeo.setAttribute('position', new THREE.BufferAttribute(positions, 3));
  const stars = new THREE.Points(
    starGeo,
    new THREE.PointsMaterial({ color: '#67E8F9', size: 0.045 })
  );
  scene.add(stars);

  function renderFrame(t) {
    mesh.rotation.x = t * 0.65;
    mesh.rotation.y = t * 0.9;
    stars.rotation.y = -t * 0.08;
    renderer.render(scene, camera);
  }

  return { scene, camera, renderer, renderFrame };
}
""".trimIndent()

    fun buildRenderHarnessHtml(sceneFileName: String = "scene.js", width: Int = 1920, height: Int = 1080): String = """
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <style>html, body { margin: 0; padding: 0; background: #070C17; overflow: hidden; }</style>
  <script type="importmap">
    { "imports": { "three": "./node_modules/three/build/three.module.js" } }
  </script>
</head>
<body>
<script type="module">
  import { createScene } from './$sceneFileName';
  const { renderFrame } = createScene($width, $height);
  renderFrame(0);
  window.__renderAt = (t) => renderFrame(t);
  window.__sceneReady = true;
</script>
</body>
</html>
""".trimIndent()

    fun generatePowerShellRenderScript(
        sceneFileName: String = "scene.js",
        outputName: String = "openwill_render.mp4",
        fps: Int = 60,
        durationSeconds: Int = 8,
        width: Int = 1920,
        height: Int = 1080
    ): String {
        val totalFrames = fps * durationSeconds
        return """
#Requires -Version 7.0
<#
.SYNOPSIS
    Openwill Three.js -> MP4 Video Render Pipeline (PowerShell 7+)
.DESCRIPTION
    Serves scene.js locally, captures deterministic frames in headless Chromium via Puppeteer,
    and encodes them into a crisp H.264 MP4 video using FFmpeg.
.EXAMPLE
    pwsh ./render_threejs.ps1 -Fps $fps -Duration $durationSeconds
#>
param(
    [string]${'$'}SceneFile = "$sceneFileName",
    [string]${'$'}OutputFile = "$outputName",
    [int]${'$'}Fps = $fps,
    [int]${'$'}Duration = $durationSeconds,
    [int]${'$'}Width = $width,
    [int]${'$'}Height = $height,
    [string]${'$'}FramesDir = "./.render_frames"
)

${'$'}ErrorActionPreference = "Stop"
${'$'}TotalFrames = ${'$'}Fps * ${'$'}Duration

Write-Host "[Openwill] Preparing Three.js render (${'$'}Width x ${'$'}Height @ ${'$'}Fps fps, ${'$'}TotalFrames frames)..." -ForegroundColor Cyan

# 1. Verify required desktop tools
foreach (${'$'}tool in @("node", "npm", "ffmpeg")) {
    if (-not (Get-Command ${'$'}tool -ErrorAction SilentlyContinue)) {
        throw "Missing required tool: '${'$'}tool'. Install it and retry."
    }
}

# 2. Clean frames directory
if (Test-Path ${'$'}FramesDir) { Remove-Item ${'$'}FramesDir -Recurse -Force }
New-Item -ItemType Directory -Path ${'$'}FramesDir | Out-Null

# 3. Bootstrap Three.js + Puppeteer if missing
if (-not (Test-Path "./package.json")) {
    npm init -y | Out-Null
    npm install puppeteer three | Out-Null
}

# 4. Ensure preview.html harness exists (ES module importmap)
if (-not (Test-Path "./preview.html")) {
    ${'$'}html = @"
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <style>html, body { margin: 0; padding: 0; background: #070C17; overflow: hidden; }</style>
  <script type="importmap">
    { "imports": { "three": "./node_modules/three/build/three.module.js" } }
  </script>
</head>
<body>
<script type="module">
  import { createScene } from './${'$'}SceneFile';
  const { renderFrame } = createScene(${'$'}Width, ${'$'}Height);
  renderFrame(0);
  window.__renderAt = (t) => renderFrame(t);
  window.__sceneReady = true;
</script>
</body>
</html>
"@
    Set-Content -Path "./preview.html" -Value ${'$'}html -Encoding UTF8
}

# 5. Create local HTTP + Puppeteer capture script (required so ES modules load without CORS errors)
${'$'}captureJs = @"
import http from 'http';
import fs from 'fs';
import path from 'path';
import puppeteer from 'puppeteer';

const mime = { '.html': 'text/html', '.js': 'application/javascript', '.mjs': 'application/javascript', '.css': 'text/css' };
const server = http.createServer((req, res) => {
  const urlPath = (req.url || '/preview.html').split('?')[0];
  const filePath = path.join(process.cwd(), urlPath === '/' ? 'preview.html' : urlPath);
  if (!fs.existsSync(filePath)) { res.writeHead(404); res.end('Not found'); return; }
  res.writeHead(200, { 'Content-Type': mime[path.extname(filePath)] || 'application/octet-stream' });
  fs.createReadStream(filePath).pipe(res);
});
await new Promise((r) => server.listen(0, '127.0.0.1', r));
const port = server.address().port;

const browser = await puppeteer.launch({
  headless: 'new',
  args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--no-sandbox']
});
try {
  const page = await browser.newPage();
  await page.setViewport({ width: ${'$'}Width, height: ${'$'}Height, deviceScaleFactor: 1 });
  await page.goto('http://127.0.0.1:' + port + '/preview.html', { waitUntil: 'networkidle0' });
  await page.waitForFunction(() => window.__sceneReady === true, { timeout: 15000 });

  for (let frame = 0; frame < ${'$'}TotalFrames; frame++) {
    const t = frame / ${'$'}Fps;
    await page.evaluate((time) => window.__renderAt(time), t);
    const name = String(frame).padStart(5, '0') + '.png';
    await page.screenshot({ path: path.join('${'$'}FramesDir', name) });
    if (frame % ${'$'}Fps === 0) console.log('Captured frame', frame, '/', ${'$'}TotalFrames);
  }
} finally {
  await browser.close();
  server.close();
}
"@

Set-Content -Path "./.capture.mjs" -Value ${'$'}captureJs -Encoding UTF8

# 6. Run deterministic WebGL frame capture
Write-Host "[Openwill] Capturing WebGL frames from ${'$'}SceneFile..." -ForegroundColor Green
node ./.capture.mjs

# 7. Encode crisp H.264 MP4 via FFmpeg
Write-Host "[Openwill] Encoding MP4 -> ${'$'}OutputFile" -ForegroundColor Magenta
ffmpeg -y -framerate ${'$'}Fps -i "${'$'}FramesDir/%05d.png" `
    -c:v libx264 -pix_fmt yuv420p -crf 17 -preset medium `
    -movflags +faststart ${'$'}OutputFile

# 8. Cleanup temp frames
Remove-Item ${'$'}FramesDir -Recurse -Force
Write-Host "[Openwill] Done! Saved ${'$'}OutputFile ($totalFrames frames)." -ForegroundColor Cyan
""".trimIndent()
    }

    /**
     * Self-contained HTML5 animated 3D preview engine.
     * Renders smoothly inside Android WebView even offline (zero external CDN blocking!)
     * and exposes window.__togglePlay(), window.__recordClip(seconds), and window.__renderAt(t).
     */
    fun buildInteractivePreviewHtml(
        preset: ThreePreset,
        playing: Boolean,
        fps: Int,
        durationSeconds: Int
    ): String {
        val accent = preset.accentHex
        val mode = preset.id
        return """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no" />
<style>
  * { margin: 0; padding: 0; box-sizing: border-box; }
  html, body { width: 100%; height: 100%; background: #090D16; overflow: hidden; font-family: monospace; }
  canvas { width: 100%; height: 100%; display: block; }
  .hud {
    position: fixed; left: 10px; bottom: 10px; right: 10px;
    display: flex; justify-content: space-between; align-items: center;
    color: rgba(234,240,250,0.8); font-size: 11px; pointer-events: none;
    text-shadow: 0 1px 4px rgba(0,0,0,0.85);
  }
  .badge {
    background: rgba(19,26,43,0.72); border: 1px solid rgba(42,54,82,0.85);
    padding: 4px 8px; border-radius: 999px;
  }
</style>
</head>
<body>
<canvas id="stage"></canvas>
<div class="hud">
  <span class="badge" id="label">${preset.title}</span>
  <span class="badge" id="stats">$fps FPS • ${durationSeconds}s</span>
</div>
<script>
const canvas = document.getElementById('stage');
const ctx = canvas.getContext('2d');
const statsEl = document.getElementById('stats');
const MODE = "$mode";
const ACCENT = "$accent";
let isPlaying = $playing;
let elapsed = 0;
let lastTs = performance.now();
let recorder = null;
let recordedChunks = [];

function resize() {
  const dpr = Math.min(window.devicePixelRatio || 1, 2);
  canvas.width = Math.max(1, Math.floor(window.innerWidth * dpr));
  canvas.height = Math.max(1, Math.floor(window.innerHeight * dpr));
}
window.addEventListener('resize', resize);
resize();

function project(x, y, z, w, h, fov = 420) {
  const scale = fov / (fov + z + 5.2);
  return { x: w * 0.5 + x * scale * 92, y: h * 0.5 + y * scale * 92, s: scale, z };
}

function rotXY(x, y, z, ax, ay) {
  const cy = Math.cos(ay), sy = Math.sin(ay);
  const x1 = x * cy - z * sy;
  const z1 = x * sy + z * cy;
  const cx = Math.cos(ax), sx = Math.sin(ax);
  const y2 = y * cx - z1 * sx;
  const z2 = y * sx + z1 * cx;
  return [x1, y2, z2];
}

// Precompute particle ring / stars
const stars = Array.from({ length: 180 }, (_, i) => ({
  a: (i * 2.39996) % (Math.PI * 2),
  r: 1.5 + (i % 45) * 0.14,
  z: ((i * 7) % 200) * 0.04 - 4
}));

function drawFrame(t) {
  const w = canvas.width;
  const h = canvas.height;
  const bg = ctx.createRadialGradient(w * 0.5, h * 0.45, 20, w * 0.5, h * 0.5, Math.max(w, h) * 0.7);
  bg.addColorStop(0, '#142038');
  bg.addColorStop(1, '#070A12');
  ctx.fillStyle = bg;
  ctx.fillRect(0, 0, w, h);

  // Subtle horizon glow
  ctx.save();
  ctx.globalAlpha = 0.25;
  ctx.fillStyle = ACCENT;
  ctx.beginPath();
  ctx.ellipse(w * 0.5, h * 0.5, w * 0.26, h * 0.18, 0, 0, Math.PI * 2);
  ctx.filter = 'blur(42px)';
  ctx.fill();
  ctx.restore();

  // Starfield
  for (const st of stars) {
    const ang = st.a + t * 0.18;
    const x = Math.cos(ang) * st.r * 2.2;
    const y = Math.sin(ang) * st.r * 1.4;
    const p = project(x, y, st.z, w, h);
    const alpha = Math.max(0.12, Math.min(0.85, p.s * 0.015));
    ctx.fillStyle = 'rgba(139,233,253,' + alpha.toFixed(2) + ')';
    ctx.beginPath();
    ctx.arc(p.x, p.y, Math.max(1.2, p.s * 0.025), 0, Math.PI * 2);
    ctx.fill();
  }

  if (MODE === 'sakura_nightfall') {
    const cx = w * 0.5, cy = h * 0.42, moonR = Math.min(w, h) * 0.16;
    ctx.fillStyle = 'rgba(255,224,236,0.9)';
    ctx.beginPath(); ctx.arc(cx, cy, moonR, 0, Math.PI * 2); ctx.fill();
    ctx.fillStyle = '#0D172B';
    ctx.beginPath(); ctx.arc(cx + moonR * 0.32, cy - moonR * 0.18, moonR * 0.88, 0, Math.PI * 2); ctx.fill();
    for (let b = 0; b < 3; b++) {
      ctx.strokeStyle = b === 0 ? 'rgba(56,232,181,0.65)' : (b === 1 ? 'rgba(255,126,157,0.58)' : 'rgba(117,180,255,0.5)');
      ctx.lineWidth = Math.max(2, h * 0.012);
      ctx.beginPath();
      for (let i = 0; i <= 48; i++) {
        const f = i / 48, x = f * w, y = h * (0.28 + b * 0.07) + Math.sin(f * Math.PI * 3 + t * 1.4 + b * 1.5) * h * 0.06;
        if (i === 0) ctx.moveTo(x, y); else ctx.lineTo(x, y);
      }
      ctx.stroke();
    }
    for (let i = 0; i < 24; i++) {
      const px = ((i * 0.137 + Math.sin(t + i) * 0.04) % 1 + 1) % 1 * w;
      const py = ((i * 0.21 + t * (0.1 + (i % 5) * 0.02)) % 1) * h;
      ctx.fillStyle = 'rgba(255,165,200,0.75)';
      ctx.beginPath(); ctx.ellipse(px, py, 5, 2.8, t + i, 0, Math.PI * 2); ctx.fill();
    }
  } else if (MODE === 'mecha_aurora') {
    const cx = w * 0.5, cy = h * 0.5;
    for (let ring = 0; ring < 4; ring++) {
      const r = Math.min(w, h) * (0.14 + ring * 0.075);
      ctx.strokeStyle = ring % 2 === 0 ? 'rgba(103,232,249,0.85)' : 'rgba(183,162,255,0.78)';
      ctx.lineWidth = Math.max(2, h * 0.009);
      const s = t * (0.8 + ring * 0.45) * (ring % 2 === 0 ? 1 : -1);
      ctx.beginPath(); ctx.arc(cx, cy, r, s, s + Math.PI * 1.15); ctx.stroke();
    }
    const d = Math.min(w, h) * (0.09 + 0.015 * Math.sin(t * 3.2));
    ctx.fillStyle = 'rgba(56,232,181,0.88)';
    ctx.beginPath(); ctx.moveTo(cx, cy - d); ctx.lineTo(cx + d * 0.8, cy); ctx.lineTo(cx, cy + d); ctx.lineTo(cx - d * 0.8, cy); ctx.closePath(); ctx.fill();
  } else if (MODE === 'neon_orbit') {
    // 3D Torus Knot wireframe
    ctx.lineWidth = Math.max(1.5, w / 420);
    const segs = 220;
    let prev = null;
    for (let i = 0; i <= segs; i++) {
      const u = (i / segs) * Math.PI * 2;
      const pVal = 2, qVal = 3;
      const r = (2 + Math.cos(qVal * u)) * 0.62;
      let x = r * Math.cos(pVal * u);
      let y = r * Math.sin(pVal * u);
      let z = -Math.sin(qVal * u) * 0.85;
      [x, y, z] = rotXY(x, y, z, t * 0.55, t * 0.85);
      const pt = project(x, y, z, w, h);
      if (prev) {
        const hue = (158 + (i / segs) * 65) % 360;
        ctx.strokeStyle = 'hsla(' + hue + ', 85%, 64%, 0.88)';
        ctx.beginPath();
        ctx.moveTo(prev.x, prev.y);
        ctx.lineTo(pt.x, pt.y);
        ctx.stroke();
      }
      prev = pt;
    }
  } else if (MODE === 'cyber_vortex') {
    for (let ring = 0; ring < 14; ring++) {
      const depth = ((ring * 0.65 - t * 2.1) % 9.1 + 9.1) % 9.1 - 4.0;
      const radius = 0.85 + ring * 0.14;
      ctx.strokeStyle = ring % 2 === 0 ? 'rgba(91,155,255,0.75)' : 'rgba(34,227,164,0.68)';
      ctx.lineWidth = Math.max(1.2, w / 480);
      ctx.beginPath();
      for (let i = 0; i <= 48; i++) {
        const a = (i / 48) * Math.PI * 2 + t * 0.4 + ring * 0.15;
        const p = project(Math.cos(a) * radius, Math.sin(a) * radius, depth, w, h);
        if (i === 0) ctx.moveTo(p.x, p.y); else ctx.lineTo(p.x, p.y);
      }
      ctx.stroke();
    }
  } else if (MODE === 'crystal_grid') {
    const verts = [
      [-1,-1,-1],[1,-1,-1],[1,1,-1],[-1,1,-1],
      [-1,-1,1],[1,-1,1],[1,1,1],[-1,1,1]
    ];
    const edges = [[0,1],[1,2],[2,3],[3,0],[4,5],[5,6],[6,7],[7,4],[0,4],[1,5],[2,6],[3,7]];
    for (let k = -1; k <= 1; k++) {
      const size = k === 0 ? 1.15 : 0.6;
      const ox = k * 1.95;
      const oy = Math.sin(t * 1.7 + k * 1.3) * 0.35;
      const pts = verts.map(v => {
        const r = rotXY(v[0] * size, v[1] * size, v[2] * size, t * (0.5 + k * 0.2), t * 0.75);
        return project(r[0] + ox, r[1] + oy, r[2], w, h);
      });
      ctx.strokeStyle = k === 0 ? '#A78BFA' : (k < 0 ? '#22E3A4' : '#5B9BFF');
      ctx.lineWidth = Math.max(1.4, w / 420);
      for (const [a, b] of edges) {
        ctx.beginPath();
        ctx.moveTo(pts[a].x, pts[a].y);
        ctx.lineTo(pts[b].x, pts[b].y);
        ctx.stroke();
      }
    }
  } else {
    // Harmonic pulse terrain
    const cols = 16, rows = 12;
    ctx.lineWidth = Math.max(1.1, w / 520);
    for (let r = 0; r < rows; r++) {
      ctx.beginPath();
      ctx.strokeStyle = 'hsla(' + (28 + r * 6) + ', 92%, 68%, ' + (0.28 + r / rows * 0.68).toFixed(2) + ')';
      for (let c = 0; c < cols; c++) {
        const gx = (c - cols / 2) * 0.42;
        const gz = (r - rows / 2) * 0.42;
        const gy = Math.sin(gx * 1.4 + t * 2.2) * Math.cos(gz * 1.4 - t * 1.5) * 0.65 + 0.45;
        const rot = rotXY(gx, gy, gz, 0.38, Math.sin(t * 0.3) * 0.25);
        const pt = project(rot[0], rot[1], rot[2], w, h);
        if (c === 0) ctx.moveTo(pt.x, pt.y); else ctx.lineTo(pt.x, pt.y);
      }
      ctx.stroke();
    }
  }

  const loopT = (t % $durationSeconds).toFixed(1);
  statsEl.textContent = "$fps FPS • " + loopT + "s / ${durationSeconds}s";
}

function tick(ts) {
  const dt = Math.min(0.05, (ts - lastTs) / 1000);
  lastTs = ts;
  if (isPlaying) elapsed += dt;
  drawFrame(elapsed);
  requestAnimationFrame(tick);
}
requestAnimationFrame(tick);

window.__renderAt = function(t) { elapsed = t; drawFrame(t); };
window.__setPlaying = function(p) { isPlaying = p; };
window.__recordClip = function(seconds) {
  if (!canvas.captureStream || typeof MediaRecorder === 'undefined') {
    if (window.VeloBridge) window.VeloBridge.onRecordStatus('WebM recording not supported on this WebView — use the PowerShell script.');
    return;
  }
  try {
    const stream = canvas.captureStream($fps);
    recordedChunks = [];
    recorder = new MediaRecorder(stream, { mimeType: 'video/webm' });
    recorder.ondataavailable = (e) => { if (e.data.size > 0) recordedChunks.push(e.data); };
    recorder.onstop = () => {
      const totalBytes = recordedChunks.reduce((acc, b) => acc + b.size, 0);
      const kb = Math.round(totalBytes / 1024);
      if (window.VeloBridge) window.VeloBridge.onRecordStatus('Captured ' + seconds + 's WebM preview (' + kb + ' KB). Run render_threejs.ps1 for 60fps MP4.');
    };
    recorder.start();
    if (window.VeloBridge) window.VeloBridge.onRecordStatus('Recording ' + seconds + 's preview clip...');
    setTimeout(() => { if (recorder && recorder.state === 'recording') recorder.stop(); }, seconds * 1000);
  } catch (err) {
    if (window.VeloBridge) window.VeloBridge.onRecordStatus('Preview recorder unavailable: ' + err.message);
  }
};
</script>
</body>
</html>
""".trimIndent()
    }
}
