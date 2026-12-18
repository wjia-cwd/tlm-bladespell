param(
    [string]$Src = 'C:\Users\29687\Doubao\chats\2026-12-14\new-chat-2\tlm-bladespell\icon\src-32.png',
    [string]$OutDir = 'C:\Users\29687\Doubao\chats\2026-12-14\new-chat-2\tlm-bladespell\icon'
)
Add-Type -AssemblyName System.Drawing

$bmp = [System.Drawing.Bitmap]::FromFile($Src)
$w = $bmp.Width; $h = $bmp.Height

# --- 1. alpha bounding box
$minX = $w; $minY = $h; $maxX = -1; $maxY = -1
$rect = New-Object System.Drawing.Rectangle 0,0,$w,$h
$data = $bmp.LockBits($rect, [System.Drawing.Imaging.ImageLockMode]::ReadOnly, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
$stride = $data.Stride
$bytes = New-Object byte[] ($stride * $h)
[System.Runtime.InteropServices.Marshal]::Copy($data.Scan0, $bytes, 0, $bytes.Length)
$bmp.UnlockBits($data)

for ($y = 0; $y -lt $h; $y++) {
    $row = $y * $stride
    for ($x = 0; $x -lt $w; $x++) {
        $a = $bytes[$row + $x * 4 + 3]
        if ($a -gt 8) {
            if ($x -lt $minX) { $minX = $x }
            if ($x -gt $maxX) { $maxX = $x }
            if ($y -lt $minY) { $minY = $y }
            if ($y -gt $maxY) { $maxY = $y }
        }
    }
}
if ($maxX -lt 0) { throw 'image is fully transparent' }
$cw = $maxX - $minX + 1; $ch = $maxY - $minY + 1
"bbox = $minX,$minY ${cw}x${ch}"

# --- 2. make square crop (centered), keep aspect
$side = [Math]::Max($cw, $ch)
$ox = $minX - [int](($side - $cw) / 2)
$oy = $minY - [int](($side - $ch) / 2)

# --- 3. box-average down to N x N
$N = 32
$cell = $side / [double]$N
$small = New-Object 'double[]' ($N * $N * 4)   # premultiplied accumulators

for ($sy = 0; $sy -lt $N; $sy++) {
    for ($sx = 0; $sx -lt $N; $sx++) {
        $x0 = [int][Math]::Floor($ox + $sx * $cell); $x1 = [int][Math]::Floor($ox + ($sx + 1) * $cell)
        $y0 = [int][Math]::Floor($oy + $sy * $cell); $y1 = [int][Math]::Floor($oy + ($sy + 1) * $cell)
        if ($x1 -le $x0) { $x1 = $x0 + 1 }
        if ($y1 -le $y0) { $y1 = $y0 + 1 }
        $r = 0.0; $g = 0.0; $b = 0.0; $a = 0.0; $cnt = 0
        for ($y = $y0; $y -lt $y1; $y++) {
            if ($y -lt 0 -or $y -ge $h) { continue }
            $row = $y * $stride
            for ($x = $x0; $x -lt $x1; $x++) {
                if ($x -lt 0 -or $x -ge $w) { continue }
                $i = $row + $x * 4
                $aa = $bytes[$i + 3] / 255.0
                $r += $bytes[$i + 2] * $aa      # BGRA
                $g += $bytes[$i + 1] * $aa
                $b += $bytes[$i] * $aa
                $a += $aa
                $cnt++
            }
        }
        $idx = ($sy * $N + $sx) * 4
        if ($cnt -gt 0) {
            $small[$idx]     = $r / $cnt
            $small[$idx + 1] = $g / $cnt
            $small[$idx + 2] = $b / $cnt
            $small[$idx + 3] = ($a / $cnt) * 255.0
        }
    }
}

# --- 4. palette quantize
$palette = @(
    @(0,   0,   0),      # 0 outline black
    @(26,  16,  38),     # 1 dark purple shadow
    @(45,  28,  66),     # 2 purple base
    @(64,  40,  92),     # 3 purple light
    @(86,  56,  120),    # 4 purple highlight
    @(150, 150, 160),    # 5 steel dark
    @(198, 199, 206),    # 6 steel mid
    @(238, 240, 246),    # 7 steel light
    @(120, 82,  36),     # 8 gold dark
    @(196, 150, 60),     # 9 gold
    @(240, 206, 120),    # 10 gold light
    @(74,  46,  28),     # 11 wood dark
    @(112, 72,  44),     # 12 wood light
    @(32,  120, 140),    # 13 gem dark
    @(64,  198, 214),    # 14 gem
    @(168, 244, 246)     # 15 gem light
)
$out = New-Object byte[] ($N * $N * 4)
for ($i = 0; $i -lt $N * $N; $i++) {
    $k = $i * 4
    $a = $small[$k + 3]
    if ($a -lt 96) { continue }   # 透明
    $r = $small[$k]; $g = $small[$k + 1]; $b = $small[$k + 2]
    $best = -1; $bestD = [double]::MaxValue
    for ($p = 0; $p -lt $palette.Count; $p++) {
        $pr = $palette[$p][0]; $pg = $palette[$p][1]; $pb = $palette[$p][2]
        $d = 2.0 * ($r - $pr) * ($r - $pr) + 4.0 * ($g - $pg) * ($g - $pg) + 3.0 * ($b - $pb) * ($b - $pb)
        if ($d -lt $bestD) { $bestD = $d; $best = $p }
    }
    $out[$k]     = [byte]$palette[$best][2]
    $out[$k + 1] = [byte]$palette[$best][1]
    $out[$k + 2] = [byte]$palette[$best][0]
    $out[$k + 3] = 255
}

# --- 5. write 32x32
$img32 = [System.Drawing.Bitmap]::new([int]$N, [int]$N, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
$r32 = New-Object System.Drawing.Rectangle 0,0,$N,$N
$d32 = $img32.LockBits($r32, [System.Drawing.Imaging.ImageLockMode]::WriteOnly, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
[System.Runtime.InteropServices.Marshal]::Copy($out, 0, $d32.Scan0, $out.Length)
$img32.UnlockBits($d32)
$p32 = Join-Path $OutDir 'blade_spell_32.png'
$img32.Save($p32, [System.Drawing.Imaging.ImageFormat]::Png)

# --- 6. preview 512 nearest
$prev = [System.Drawing.Bitmap]::new(512, 512)
$gfx = [System.Drawing.Graphics]::FromImage($prev)
$gfx.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
$gfx.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::Half
$gfx.Clear([System.Drawing.Color]::FromArgb(255, 30, 30, 34))
$gfx.DrawImage($img32, 16, 16, 480, 480)
$gfx.Dispose()
$pprev = Join-Path $OutDir 'preview_32.png'
$prev.Save($pprev, [System.Drawing.Imaging.ImageFormat]::Png)
$prev.Dispose()

# --- 7. 16x16 downscale for item texture
$img16 = [System.Drawing.Bitmap]::new(16, 16, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
for ($y = 0; $y -lt 16; $y++) {
    for ($x = 0; $x -lt 16; $x++) {
        $acc = @(0,0,0,0)
        for ($dy = 0; $dy -lt 2; $dy++) {
            for ($dx = 0; $dx -lt 2; $dx++) {
                $c = $img32.GetPixel($x * 2 + $dx, $y * 2 + $dy)
                if ($c.A -gt 0) { $acc[0] += $c.R; $acc[1] += $c.G; $acc[2] += $c.B; $acc[3]++ }
            }
        }
        if ($acc[3] -ge 2) {
            $img16.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(255, [int]($acc[0] / $acc[3]), [int]($acc[1] / $acc[3]), [int]($acc[2] / $acc[3])))
        }
    }
}
$p16 = Join-Path $OutDir 'blade_spell_16.png'
$img16.Save($p16, [System.Drawing.Imaging.ImageFormat]::Png)

$prev16 = [System.Drawing.Bitmap]::new(512, 512)
$gfx16 = [System.Drawing.Graphics]::FromImage($prev16)
$gfx16.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
$gfx16.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::Half
$gfx16.Clear([System.Drawing.Color]::FromArgb(255, 30, 30, 34))
$gfx16.DrawImage($img16, 64, 64, 384, 384)
$gfx16.Dispose()
$pprev16 = Join-Path $OutDir 'preview_16.png'
$prev16.Save($pprev16, [System.Drawing.Imaging.ImageFormat]::Png)
$prev16.Dispose()

$img32.Dispose(); $img16.Dispose(); $bmp.Dispose()
"saved: $p32 / $p16 / $pprev / $pprev16"

