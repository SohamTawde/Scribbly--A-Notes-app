$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    $site = Join-Path $PSScriptRoot '../website'
    $ui = Join-Path $PSScriptRoot 'build/ui'
    New-Item -ItemType Directory -Path $ui -Force | Out-Null
    Copy-Item -LiteralPath "$site/app/index.html","$site/app/workspace.css","$site/app/backup.js","$site/app/workspace.js" -Destination $ui -Force
    Copy-Item -LiteralPath "$site/fonts" -Destination $ui -Recurse -Force
    Copy-Item -LiteralPath "$site/mark.svg","$site/grain.svg" -Destination $ui -Force
    go run ./internal/resources
    if ($LASTEXITCODE) { throw 'Icon generation failed' }
    go build -tags production -trimpath -ldflags '-H windowsgui' -o build/Scribbly.exe .
    if ($LASTEXITCODE) { throw 'Scribbly build failed' }
    Compress-Archive -LiteralPath build/Scribbly.exe -DestinationPath build/Scribbly-Windows.zip -Force
} finally {
    Pop-Location
}
