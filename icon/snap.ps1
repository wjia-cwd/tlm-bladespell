Add-Type -AssemblyName System.Drawing
$dir = 'C:\Users\29687\Doubao\chats\2026-12-14\new-chat-2\tlm-bladespell\icon'
$src = [System.Drawing.Bitmap]::new((Join-Path $dir 'ai-v7.png'))

# 估算块大小：沿中间几行统计同色连续长度
$runs = @{}
foreach ($yy in 700, 900, 1100, 1300) {
    $last = -1; $len = 0
    for ($xx = 200; $xx -lt 1850; $xx++) {
        $c = $src.GetPixel($xx, $yy).ToArgb()
        if ($c -eq $last) { $len++ } else { if ($len -gt 4) { $runs[$len] = 1 + [int]$runs[$len] }; $last = $c; $len = 1 }
    }
}
"run-length histogram:"
$runs.GetEnumerator() | Sort-Object -Property Value -Descending | Select-Object -First 12 | ForEach-Object { "  len=$($_.Key) count=$($_.Value)" }

function Snap-Image([int]$n, [string]$suffix) {
    $out = [System.Drawing.Bitmap]::new($n, $n, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $cell = $src.Width / $n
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
            $out.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(255, [int]$p[0], [int]$p[1], [int]$p[2]))
        }
    }
    $out.Save((Join-Path $dir ("snap_{0}.png" -f $suffix)), [System.Drawing.Imaging.ImageFormat]::Png)
    $prev = [System.Drawing.Bitmap]::new(512, 512)
    $g = [System.Drawing.Graphics]::FromImage($prev)
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
    $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::Half
    $g.Clear([System.Drawing.Color]::FromArgb(255, 26, 26, 30))
    $g.DrawImage($out, 16, 16, 480, 480)
    $g.Dispose()
    $prev.Save((Join-Path $dir ("snap_{0}_preview.png" -f $suffix)), [System.Drawing.Imaging.ImageFormat]::Png)
}
Snap-Image 32 '32'
Snap-Image 48 '48'
$src.Dispose()
'done'