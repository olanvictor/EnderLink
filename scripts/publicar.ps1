$ErrorActionPreference = 'Stop'
Set-Location (Join-Path $PSScriptRoot '..')
if (!(Get-Command git -ErrorAction SilentlyContinue)) { throw 'Instale o Git.' }
if (!(Get-Command gh -ErrorAction SilentlyContinue)) { throw 'Instale o GitHub CLI: winget install --id GitHub.cli -e; reabra o terminal.' }
gh auth status
if ($LASTEXITCODE -ne 0) { gh auth login; if ($LASTEXITCODE -ne 0) { throw 'Login falhou.' } }
$owner = (gh api user --jq .login).Trim()
if ($owner -ne 'olanvictor') { throw "Conta atual $owner diferente de olanvictor. Ajuste UpdateRules.REPO antes de prosseguir." }
if (Test-Path .git) { throw 'Este script destina-se a uma pasta nova, sem .git.' }
gh repo view olanvictor/EnderLink *> $null
if ($LASTEXITCODE -eq 0) { throw 'O repositório já existe. Não sobrescrever; use Git normalmente.' }
git init -b main
if ($LASTEXITCODE -ne 0) { throw 'git init falhou' }
git add .
git commit -m 'EnderLink: initial experimental Android source'
if ($LASTEXITCODE -ne 0) { throw 'Configure git user.name e user.email e faça o commit.' }
gh repo create olanvictor/EnderLink --public --source . --remote origin --push
if ($LASTEXITCODE -ne 0) { throw 'Publicação falhou; revise a saída.' }
Write-Host 'Repositório publicado. Abra Actions > Android alpha para acompanhar o APK experimental.'
