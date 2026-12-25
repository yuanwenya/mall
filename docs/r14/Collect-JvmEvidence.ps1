param([string]$JavaHome = 'D:\java\jdk', [switch]$HeapDump)
$ErrorActionPreference = 'Stop'
$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$resultDir = Join-Path $projectRoot ('mall-admin/target/verification/r14-jvm/' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
New-Item -ItemType Directory -Path $resultDir -Force | Out-Null
$classes = Join-Path $resultDir 'classes'
New-Item -ItemType Directory -Path $classes | Out-Null
& (Join-Path $JavaHome 'bin/javac.exe') -encoding UTF-8 -d $classes (Join-Path $PSScriptRoot 'lab/R14JvmLab.java')
if ($LASTEXITCODE -ne 0) { throw 'Lab compilation failed' }
$info = New-Object System.Diagnostics.ProcessStartInfo
$info.FileName = Join-Path $JavaHome 'bin/java.exe'
$info.Arguments = '-Xms64m -Xmx96m -Xlog:gc*:file=gc.log:time,level,tags -cp "' + $classes + '" R14JvmLab'
$info.WorkingDirectory = $resultDir
$info.UseShellExecute = $false
$info.CreateNoWindow = $true
$info.WindowStyle = [System.Diagnostics.ProcessWindowStyle]::Hidden
$info.RedirectStandardInput = $true
$info.RedirectStandardOutput = $true
$info.RedirectStandardError = $true
$lab = New-Object System.Diagnostics.Process
$lab.StartInfo = $info
function Save-Jcmd([string]$Name, [string[]]$Arguments) {
    $output = & (Join-Path $JavaHome 'bin/jcmd.exe') $lab.Id @Arguments 2>&1
    $output | Set-Content -LiteralPath (Join-Path $resultDir $Name) -Encoding utf8
    if ($LASTEXITCODE -ne 0) { throw ('jcmd failed: ' + $Name) }
}
try {
    if (!$lab.Start()) { throw 'Cannot start isolated lab' }
    $ready = $lab.StandardOutput.ReadLine()
    if ($ready -notmatch '^READY ') { throw ('Lab not ready: ' + $ready) }
    $ready | Set-Content -LiteralPath (Join-Path $resultDir 'events.txt') -Encoding utf8
    Save-Jcmd 'vm-flags.txt' @('VM.flags')
    Save-Jcmd 'threads-before.txt' @('Thread.print', '-l')
    Save-Jcmd 'heap-before.txt' @('GC.heap_info')
    Save-Jcmd 'histogram-before.txt' @('GC.class_histogram')
    $lab.StandardInput.WriteLine('RETAIN'); $lab.StandardInput.Flush()
    $lab.StandardOutput.ReadLine() | Add-Content -LiteralPath (Join-Path $resultDir 'events.txt') -Encoding utf8
    Save-Jcmd 'histogram-retained.txt' @('GC.class_histogram')
    if ($HeapDump) { Save-Jcmd 'heap-dump-command.txt' @('GC.heap_dump', (Join-Path $resultDir 'lab-retained.hprof')) }
    $lab.StandardInput.WriteLine('RELEASE'); $lab.StandardInput.Flush()
    $lab.StandardOutput.ReadLine() | Add-Content -LiteralPath (Join-Path $resultDir 'events.txt') -Encoding utf8
    Save-Jcmd 'threads-after.txt' @('Thread.print', '-l')
    Save-Jcmd 'histogram-after.txt' @('GC.class_histogram')
    Save-Jcmd 'heap-after.txt' @('GC.heap_info')
    $lab.StandardInput.WriteLine('EXIT'); $lab.StandardInput.Flush()
    if (!$lab.WaitForExit(5000)) { throw 'Lab did not exit' }
    $lab.StandardError.ReadToEnd() | Set-Content -LiteralPath (Join-Path $resultDir 'stderr.txt') -Encoding utf8
    @{scope='standalone bounded lab, not a mall runtime benchmark';pid=$lab.Id;exitCode=$lab.ExitCode;heapDump=[bool]$HeapDump} |
        ConvertTo-Json | Set-Content -LiteralPath (Join-Path $resultDir 'run.json') -Encoding utf8
    if ($lab.ExitCode -ne 0) { throw 'Lab failed' }
    Write-Output $resultDir
} finally {
    # Only the exact child process started above is eligible for termination.
    if ($lab.Id -and !$lab.HasExited) { $lab.Kill(); $lab.WaitForExit() }
    $lab.Dispose()
}
