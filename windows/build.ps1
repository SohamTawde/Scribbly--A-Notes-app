$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    $site = Join-Path $PSScriptRoot '../website'
    $ui = Join-Path $PSScriptRoot 'build/ui'
    New-Item -ItemType Directory -Path $ui -Force | Out-Null
    Copy-Item -LiteralPath "$site/app/index.html","$site/app/workspace.css","$site/app/backup.js","$site/app/workspace.js" -Destination $ui -Force
    Copy-Item -LiteralPath "$site/fonts" -Destination $ui -Recurse -Force
    Copy-Item -LiteralPath "$site/mark.svg","$site/grain.svg" -Destination $ui -Force
    Copy-Item -Path "$PSScriptRoot/../accounts/public/*.js","$PSScriptRoot/../accounts/public/account.css" -Destination $ui -Force
    $scripts='<link rel="stylesheet" href="account.css">
  <script defer src="panel.js" data-product="Scribbly"></script>
  <script defer src="sync.js"></script>
  <script defer src="product.js"></script>
  <script defer src="account.js"></script>'
    $html=(Get-Content "$ui/index.html" -Raw).Replace('<!-- optional-account -->',$scripts)
    Set-Content "$ui/index.html" $html -Encoding utf8
    go run ./internal/resources
    if ($LASTEXITCODE) { throw 'Icon generation failed' }
    go build -tags production -trimpath -ldflags '-H windowsgui' -o build/Scribbly.exe .
    if ($LASTEXITCODE) { throw 'Scribbly build failed' }
    Compress-Archive -LiteralPath build/Scribbly.exe -DestinationPath build/Scribbly-Windows.zip -Force
} finally {
    Pop-Location
}
