Add-Type -AssemblyName System.Drawing

$script:N = 32
$script:grid = New-Object 'char[][]' $script:N
for ($y = 0; $y -lt $script:N; $y++) { $script:grid[$y] = New-Object 'char[]' $script:N; for ($x = 0; $x -lt $script:N; $x++) { $script:grid[$y][$x] = '.' } }

function Set-Px([int]$x, [int]$y, [char]$c) {
    if ($x -ge 0 -and $x -lt $script:N -and $y -ge 0 -and $y -lt $script:N) { $script:grid[$y][$x] = $c }
}
function Get-GridChar([int]$x, [int]$y) {
    if ($x -ge 0 -and $x -lt $script:N -and $y -ge 0 -and $y -lt $script:N) { return [string]$script:grid[$y][$x] }
    return '.'
}

# ---------- 1. 菱形徽章 ----------
$cx = 15.5; $cy = 16.8; $rad = 11.8
for ($y = 0; $y -lt $script:N; $y++) {
    for ($x = 0; $x -lt $script:N; $x++) {
        $dx = $x + 0.5 - $cx
        $dy = $y + 0.5 - $cy
        $d = [Math]::Abs($dx) + [Math]::Abs($dy)
        if ($d -le $rad) {
            if ($d -ge $rad - 0.9) { $ch = 'K' }
            elseif ($dx + $dy -lt -3.2) { $ch = 'L' }
            else { $ch = 'p' }
            Set-Px $x $y $ch
        }
    }
}

# ---------- 2. 法杖（中轴，在双刀之后显示）----------
for ($y = 8; $y -lt 30; $y++) {
    Set-Px 15 $y 'w'
    Set-Px 16 $y 'r'
    if ($y % 7 -eq 4) { Set-Px 16 $y 'g' }
}
for ($x = 14; $x -le 17; $x++) { Set-Px $x 30 'G' }
for ($x = 14; $x -le 17; $x++) { Set-Px $x 31 'g' }

# ---------- 3. 杖顶宝石 ----------
$gx = 16.0; $gy = 4.6
for ($y = 0; $y -lt 11; $y++) {
    for ($x = 9; $x -lt 24; $x++) {
        $d = [Math]::Abs($x + 0.5 - $gx) * 0.9 + [Math]::Abs($y + 0.5 - $gy)
        if ($d -le 3.0) {
            if ($d -ge 2.4) { Set-Px $x $y 'K' }
            elseif (($x + 0.5 - $gx) + ($y + 0.5 - $gy) -lt -1.3) { Set-Px $x $y 'V' }
            elseif (($x + 0.5 - $gx) - ($y + 0.5 - $gy) -gt 1.3) { Set-Px $x $y 'c' }
            else { Set-Px $x $y 'C' }
        }
    }
}
for ($x = 14; $x -le 17; $x++) { Set-Px $x 7 'y' }
for ($x = 13; $x -le 18; $x++) { Set-Px $x 8 'G' }

# ---------- 4. 双刀 ----------
function Draw-Blade([double]$ax, [double]$ay, [double]$bx, [double]$by) {
    $dx = $bx - $ax; $dy = $by - $ay
    $len2 = $dx * $dx + $dy * $dy
    for ($y = 0; $y -lt $script:N; $y++) {
        for ($x = 0; $x -lt $script:N; $x++) {
            $px = $x + 0.5; $py = $y + 0.5
            $t = (($px - $ax) * $dx + ($py - $ay) * $dy) / $len2
            if ($t -lt 0) { $t = 0 } elseif ($t -gt 1) { $t = 1 }
            $qx = $ax + $t * $dx; $qy = $ay + $t * $dy
            $ddx = $px - $qx; $ddy = $py - $qy
            $dist = [Math]::Sqrt($ddx * $ddx + $ddy * $ddy)

            if ($t -lt 0.10) { $half = 0.5 }
            elseif ($t -lt 0.22) { $half = 1.0 }
            elseif ($t -lt 0.60) { $half = 1.30 }
            elseif ($t -lt 0.655) { $half = 1.85 }
            elseif ($t -lt 0.96) { $half = 1.05 }
            else { $half = 0.6 }

            if ($dist -le $half) {
                if ($t -lt 0.60) {
                    if ($dist -lt $half * 0.55) { Set-Px $x $y 'W' } else { Set-Px $x $y 's' }
                }
                elseif ($t -lt 0.655) {
                    if ($dist -lt 0.85) { Set-Px $x $y 'y' } else { Set-Px $x $y 'G' }
                }
                elseif ($t -lt 0.96) {
                    if ($dist -lt 0.45) { Set-Px $x $y 'r' } else { Set-Px $x $y 'w' }
                }
                else { Set-Px $x $y 'G' }
            }
            elseif ($dist -le $half + 0.6 -and $t -gt 0.03) {
                $cur = Get-GridChar $x $y
                if ($cur -eq 'p' -or $cur -eq 'L') { Set-Px $x $y 'd' }
            }
        }
    }
}
Draw-Blade 4.2 3.0 25.4 24.6
Draw-Blade 27.8 3.0 6.6 24.6

# ---------- 输出 ----------
$pal = [System.Collections.Generic.Dictionary[string, object]]::new([System.StringComparer]::Ordinal)
$pal['.'] = $null
$pal['K'] = @(11, 8, 15)
$pal['d'] = @(30, 16, 42)
$pal['p'] = @(78, 47, 106)
$pal['P'] = @(104, 65, 138)
$pal['L'] = @(124, 82, 164)
$pal['s'] = @(96, 101, 120)
$pal['S'] = @(172, 177, 188)
$pal['W'] = @(240, 243, 248)
$pal['g'] = @(112, 76, 32)
$pal['G'] = @(196, 146, 60)
$pal['y'] = @(246, 216, 138)
$pal['w'] = @(54, 33, 18)
$pal['r'] = @(136, 88, 48)
$pal['c'] = @(31, 120, 140)
$pal['C'] = @(64, 198, 214)
$pal['V'] = @(182, 248, 250)

$img = [System.Drawing.Bitmap]::new($script:N, $script:N, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
for ($y = 0; $y -lt $script:N; $y++) {
    for ($x = 0; $x -lt $script:N; $x++) {
        $c = $pal[[string]$script:grid[$y][$x]]
        if ($null -ne $c) { $img.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(255, $c[0], $c[1], $c[2])) }
    }
}

$outDir = 'C:\Users\29687\Doubao\chats\2026-12-14\new-chat-2\tlm-bladespell\icon'
$img.Save((Join-Path $outDir 'blade_spell_32.png'), [System.Drawing.Imaging.ImageFormat]::Png)

$prev = [System.Drawing.Bitmap]::new(512, 512)
$gp = [System.Drawing.Graphics]::FromImage($prev)
$gp.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
$gp.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::Half
$gp.Clear([System.Drawing.Color]::FromArgb(255, 26, 26, 30))
$gp.DrawImage($img, 16, 16, 480, 480)
$gp.Dispose()
$prev.Save((Join-Path $outDir 'preview_32.png'), [System.Drawing.Imaging.ImageFormat]::Png)

$img16 = [System.Drawing.Bitmap]::new(16, 16, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
for ($y = 0; $y -lt 16; $y++) {
    for ($x = 0; $x -lt 16; $x++) {
        $rr = 0; $gg = 0; $bb = 0; $ncnt = 0
        for ($dy = 0; $dy -lt 2; $dy++) {
            for ($dx = 0; $dx -lt 2; $dx++) {
                $pc = $img.GetPixel($x * 2 + $dx, $y * 2 + $dy)
                if ($pc.A -gt 0) { $rr += $pc.R; $gg += $pc.G; $bb += $pc.B; $ncnt++ }
            }
        }
        if ($ncnt -ge 3) { $img16.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(255, [int]($rr / $ncnt), [int]($gg / $ncnt), [int]($bb / $ncnt))) }
    }
}
$img16.Save((Join-Path $outDir 'blade_spell_16.png'), [System.Drawing.Imaging.ImageFormat]::Png)

$prev16 = [System.Drawing.Bitmap]::new(512, 512)
$g2 = [System.Drawing.Graphics]::FromImage($prev16)
$g2.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
$g2.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::Half
$g2.Clear([System.Drawing.Color]::FromArgb(255, 26, 26, 30))
$g2.DrawImage($img16, 64, 64, 384, 384)
$g2.Dispose()
$prev16.Save((Join-Path $outDir 'preview_16.png'), [System.Drawing.Imaging.ImageFormat]::Png)

for ($y = 0; $y -lt $script:N; $y++) { -join $script:grid[$y] }
'saved'