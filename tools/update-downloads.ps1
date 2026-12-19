# Refresh the local preview site from the two app builds. No files are uploaded.
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$target = Join-Path $root 'website/downloads'
$windows = Join-Path $root 'windows/build/Scribbly-Windows.zip'
$exe = Join-Path $root 'windows/build/Scribbly.exe'
$android = Join-Path $root 'app/build/outputs/apk/debug/app-debug.apk'
$metadata = Get-Content -LiteralPath (Join-Path (Split-Path $android) 'output-metadata.json') -Raw | ConvertFrom-Json
if ($metadata.applicationId -ne 'com.example.notes' -or $metadata.variantName -ne 'debug' -or
    $metadata.elements[0].outputFile -ne 'app-debug.apk') {
    throw 'Expected the Scribbly Android debug build.'
}

Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [IO.Compression.ZipFile]::OpenRead($windows)
try {
    if ($zip.Entries.Count -ne 1 -or $zip.Entries[0].FullName -ne 'Scribbly.exe') {
        throw 'Unexpected Windows ZIP contents.'
    }
    $stream = $zip.Entries[0].Open()
    try {
        if ((Get-FileHash -InputStream $stream).Hash -ne (Get-FileHash -LiteralPath $exe).Hash) {
            throw 'Windows ZIP is stale. Run windows/build.ps1 again.'
        }
    } finally { $stream.Dispose() }
} finally { $zip.Dispose() }
$apk = [IO.Compression.ZipFile]::OpenRead($android)
try {
    if (!$apk.GetEntry('AndroidManifest.xml') -or !$apk.GetEntry('classes.dex')) {
        throw 'Invalid Android package.'
    }
} finally { $apk.Dispose() }

$packages = [ordered]@{
    windows = @{ source = $windows; name = 'Scribbly-Windows-x64.zip' }
    android = @{ source = $android; name = 'Scribbly-Android-debug.apk' }
}
New-Item -ItemType Directory -Path $target -Force | Out-Null
$manifest = @{}
$checksums = foreach ($key in $packages.Keys) {
    $package = $packages[$key]
    $dest = Join-Path $target $package.name
    Copy-Item -LiteralPath $package.source -Destination $dest -Force
    $hash = (Get-FileHash -LiteralPath $dest -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($hash -ne (Get-FileHash -LiteralPath $package.source -Algorithm SHA256).Hash) {
        throw "Copy verification failed for $key."
    }
    $manifest[$key] = @{ file = $package.name; bytes = (Get-Item -LiteralPath $dest).Length; sha256 = $hash }
    "$hash  $($package.name)"
}
$manifest.android.version = $metadata.elements[0].versionName
$checksums | Set-Content -LiteralPath (Join-Path $target 'SHA256SUMS.txt') -Encoding ascii
$json = ConvertTo-Json $manifest -Depth 3 -Compress
Set-Content -LiteralPath (Join-Path $target 'packages.js') -Value "window.scribblyDownloads = $json;" -Encoding utf8
$checksums
