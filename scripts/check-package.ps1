param([string]$App = "$PSScriptRoot\..\target\windows\BLACKOUT\BLACKOUT.exe")
$ErrorActionPreference = 'Stop'
$process = Start-Process -FilePath $App -ArgumentList '--smoke' -WindowStyle Hidden -PassThru
if (!$process.WaitForExit(60000)) {
    Stop-Process -Id $process.Id
    throw "The packaged application did not exit its smoke test within one minute."
}
if ($process.ExitCode -ne 0) { throw "Packaged smoke check failed with $($process.ExitCode)." }
Write-Output "Packaged JavaFX app passed the grid, builder, theme switching, G1, Apply and JSON smoke checks."
