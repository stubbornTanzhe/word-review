$ErrorActionPreference = "Stop"

$appDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$root = Split-Path -Parent $appDir
$app = Join-Path $appDir "app.py"
$bundledPython = Join-Path $HOME ".cache\codex-runtimes\codex-primary-runtime\dependencies\python\python.exe"

if (Test-Path -LiteralPath $bundledPython) {
    $python = $bundledPython
} elseif (Get-Command python -ErrorAction SilentlyContinue) {
    $python = "python"
} elseif (Get-Command py -ErrorAction SilentlyContinue) {
    $python = "py"
} else {
    Write-Host "Cannot find Python."
    Read-Host "Press Enter to close"
    exit 1
}

Set-Location -LiteralPath $root
Write-Host "Starting Story Vocabulary Review..."
Write-Host "Open http://127.0.0.1:8765 if the browser does not open."
Write-Host "Keep this window open while using the system."
Write-Host ""

& $python -u $app --host 127.0.0.1 --port 8765 --open

Write-Host ""
Write-Host "The review system stopped."
Read-Host "Press Enter to close"
