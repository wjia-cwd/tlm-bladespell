Add-Type -AssemblyName System.Drawing
$dir = 'C:\Users\29687\Doubao\chats\2026-12-14\new-chat-2\tlm-bladespell\icon'
$b = [System.Drawing.Bitmap]::new((Join-Path $dir 'icon_64.png'))
for ($y = 36; $y -lt 60; $y++) {
    $line = "{0,2}: " -f $y
    for ($x = 26; $x -lt 40; $x++) {
        $c = $b.GetPixel($x, $y)
        if ($c.A -eq 0) { $line += ' . ' } else { $line += ("{0:X2}{1:X2}{2:X2} " -f $c.R, $c.G, $c.B) }
    }
    $line
}
$b.Dispose()