Add-Type -AssemblyName System.Drawing
$dir = 'C:\Users\29687\Doubao\chats\2026-12-14\new-chat-2\tlm-bladespell\icon'
$src = [System.Drawing.Bitmap]::new((Join-Path $dir 'ai-v7.png'))
$n = 64
$cell = $src.Width / $n

# ---- 1. 块采样到 64x64 ----
$raw = [System.Drawing.Bitmap]::new($n, $n, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
for ($y = 0; $y -lt $n; $y++) {
    for ($x = 0; $x -lt $n; $x++) {
        $cnt = @{}
        for ($sy = 0; $sy -lt 5; $sy++) {
            for ($sx = 0; $sx -lt 5; $sx++) {
                $px = [int]($x * $cell + $cell * 0.3 + $cell * 0.1 * $sx)
                $py = [int]($y * $cell + $cell * 0.3 + $cell * 0.1 * $sy)
                if ($px -ge $src.Width) { $px = $src.Width - 1 }
                if ($py -ge $src.Height) { $py = $src.Height - 1 }
                $cc = $src.GetPixel($px, $py)
                $key = "{0},{1},{2}" -f $cc.R, $cc.G, $cc.B
                $cnt[$key] = 1 + [int]$cnt[$key]
            }
        }
        $best = $cnt.GetEnumerator() | Sort-Object -Property Value -Descending | Select-Object -First 1
        $p = $best.Key -split ','
        $col = [System.Drawing.Color]::FromArgb(255, [int]$p[0], [int]$p[1], [int]$p[2])
        # 外圈 1px 直接置透明，避免黑边
        if ($x -eq 0 -or $y -eq 0 -or $x -eq $n - 1 -or $y -eq $n - 1) { $col = [System.Drawing.Color]::FromArgb(0, 0, 0, 0) }
        $raw.SetPixel($x, $y, $col)
    }
}

# ---- 2. 从边缘泛洪去黑底 ----
$visited = New-Object 'bool[][]' $n
for ($y = 0; $y -lt $n; $y++) { $visited[$y] = New-Object 'bool[]' $n }
$stack = New-Object 'System.Collections.Generic.Stack[int[]]'
for ($i = 0; $i -lt $n; $i++) {
    $stack.Push(@(0, $i)); $stack.Push(@(($n - 1), $i)); $stack.Push(@($i, 0)); $stack.Push(@($i, ($n - 1)))
}
while ($stack.Count -gt 0) {
    $pt = $stack.Pop()
    $x = $pt[0]; $y = $pt[1]
    if ($x -lt 0 -or $y -lt 0 -or $x -ge $n -or $y -ge $n) { continue }
    if ($visited[$y][$x]) { continue }
    $c = $raw.GetPixel($x, $y)
    $sum = $c.R + $c.G + $c.B
    if ($sum -gt 42) { continue }
    $visited[$y][$x] = $true
    $raw.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(0, 0, 0, 0))
    $stack.Push(@(($x + 1), $y)); $stack.Push(@(($x - 1), $y)); $stack.Push(@($x, ($y + 1))); $stack.Push(@($x, ($y - 1)))
}
# 半透明边缘清理：与透明相邻且很暗的像素也置透明
for ($pass = 0; $pass -lt 2; $pass++) {
    for ($y = 0; $y -lt $n; $y++) {
        for ($x = 0; $x -lt $n; $x++) {
            $c = $raw.GetPixel($x, $y)
            if ($c.A -eq 0) { continue }
            $nb = 0
            foreach ($d in @(@(1, 0), @(-1, 0), @(0, 1), @(0, -1))) {
                $nx = $x + $d[0]; $ny = $y + $d[1]
                if ($nx -ge 0 -and $ny -ge 0 -and $nx -lt $n -and $ny -lt $n -and $raw.GetPixel($nx, $ny).A -eq 0) { $nb++ }
            }
            if ($nb -ge 2 -and ($c.R + $c.G + $c.B) -lt 70) { $raw.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(0, 0, 0, 0)) }
        }
    }
}

$raw.Save((Join-Path $dir 'icon_64.png'), [System.Drawing.Imaging.ImageFormat]::Png)

# ---- 2.5 裁掉徽章下方伸出画面的刀柄碎线 ----
for ($y = 36; $y -lt $n; $y++) {
    for ($x = 0; $x -lt $n; $x++) {
        $ddx = [Math]::Abs($x + 0.5 - 32.0)
        $ddy = [Math]::Abs($y + 0.5 - 32.0)
        if (($ddx + $ddy) -gt 25.5) { $raw.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(0, 0, 0, 0)) }
    }
}

function Save-Preview([System.Drawing.Bitmap]$img, [string]$path) {
    $prev = [System.Drawing.Bitmap]::new(512, 512)
    $g = [System.Drawing.Graphics]::FromImage($prev)
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
    $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::Half
    $g.Clear([System.Drawing.Color]::FromArgb(255, 26, 26, 30))
    $g.DrawImage($img, 16, 16, 480, 480)
    $g.Dispose()
    $prev.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    $prev.Dispose()
}
Save-Preview $raw (Join-Path $dir 'icon_64_preview.png')

# ---- 3. 最近邻降到 32x32 ----
$b32 = [System.Drawing.Bitmap]::new(32, 32, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
for ($y = 0; $y -lt 32; $y++) {
    for ($x = 0; $x -lt 32; $x++) {
        $b32.SetPixel($x, $y, $raw.GetPixel($x * 2, $y * 2))
    }
}
$b32.Save((Join-Path $dir 'icon_32.png'), [System.Drawing.Imaging.ImageFormat]::Png)
Save-Preview $b32 (Join-Path $dir 'icon_32_preview.png')

$raw.Dispose(); $b32.Dispose(); $src.Dispose()
'saved icon_64 / icon_32'