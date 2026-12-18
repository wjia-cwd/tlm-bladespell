# 用本机 Minecraft 运行时自带的 JDK 17 + 已缓存的 Gradle 8.8 构建
# 用法：.\build.ps1            -> gradle build
#       .\build.ps1 runClient  -> gradle runClient

param(
    [Parameter(ValueFromRemainingArguments = $true)]
    [string[]]$Tasks
)

$ErrorActionPreference = 'Stop'

if (-not $Tasks -or $Tasks.Count -eq 0) {
    $Tasks = @('build')
}

$env:JAVA_HOME = 'C:\Users\29687\AppData\Roaming\.minecraft\runtime\java-runtime-beta'

$gradle = 'C:\Users\29687\.gradle\wrapper\dists\gradle-8.8-bin\rjimvpy5n4loeuv6cnojwm02\gradle-8.8\bin\gradle.bat'
if (-not (Test-Path -LiteralPath $gradle)) {
    $gradle = (Get-Command gradle -ErrorAction SilentlyContinue).Source
}
if (-not $gradle) {
    throw '找不到 Gradle 8.8：请先安装 Gradle，或修改本脚本里的 $gradle 路径'
}

& $gradle -p $PSScriptRoot $Tasks --no-daemon --console=plain
exit $LASTEXITCODE