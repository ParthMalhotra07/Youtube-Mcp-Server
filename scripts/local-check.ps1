$ErrorActionPreference = 'Stop'

$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$logDirectory = Join-Path $env:TEMP ('youtube-mcp-local-check-' + [Guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $logDirectory | Out-Null
$previousApiKey = $env:YOUTUBE_API_KEY
$env:YOUTUBE_API_KEY = 'test'
$server = $null
$result = 0

Push-Location $repoRoot
try {
    $build = Start-Process -FilePath $env:ComSpec `
        -ArgumentList @('/d', '/c', '.\mvnw.cmd -B -ntp clean package -DskipTests') `
        -PassThru -Wait -WindowStyle Hidden -WorkingDirectory $repoRoot `
        -RedirectStandardOutput (Join-Path $logDirectory 'build.log') `
        -RedirectStandardError (Join-Path $logDirectory 'build-error.log')
    if ($build.ExitCode -ne 0) {
        Write-Output "FAIL: Maven package (see $logDirectory\build.log)"
        Write-Output 'SKIP: automated tests, server startup, and read-only fetch'
        exit 1
    }
    Write-Output 'PASS: Maven package'

    $tests = Start-Process -FilePath $env:ComSpec `
        -ArgumentList @('/d', '/c', '.\mvnw.cmd -B -ntp test') `
        -PassThru -Wait -WindowStyle Hidden -WorkingDirectory $repoRoot `
        -RedirectStandardOutput (Join-Path $logDirectory 'tests.log') `
        -RedirectStandardError (Join-Path $logDirectory 'tests-error.log')
    if ($tests.ExitCode -ne 0) {
        Write-Output "FAIL: automated tests (see $logDirectory\tests.log)"
        $result = 1
    } else {
        Write-Output 'PASS: automated tests'
    }

    $jars = @(Get-ChildItem -LiteralPath (Join-Path $repoRoot 'target') -Filter '*.jar' -File)
    if ($jars.Count -ne 1) {
        Write-Output "FAIL: expected one packaged server JAR under target (found $($jars.Count))"
        Write-Output 'SKIP: read-only fetch'
        exit 1
    }

    $listener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback, 0)
    $listener.Start()
    $port = ([System.Net.IPEndPoint]$listener.LocalEndpoint).Port
    $listener.Stop()

    $arguments = "-jar `"$($jars[0].FullName)`" --spring.profiles.active=default --server.address=127.0.0.1 --server.port=$port"
    $server = Start-Process -FilePath 'java' -ArgumentList $arguments -PassThru -WindowStyle Hidden `
        -RedirectStandardOutput (Join-Path $logDirectory 'server.log') `
        -RedirectStandardError (Join-Path $logDirectory 'server-error.log')

    $started = $false
    for ($attempt = 0; $attempt -lt 45; $attempt++) {
        if ($server.HasExited) { break }
        $serverLog = Get-Content -Raw (Join-Path $logDirectory 'server.log') -ErrorAction SilentlyContinue
        if ($serverLog -match "Tomcat started on port $port") {
            $started = $true
            break
        }
        Start-Sleep -Seconds 1
    }

    if (-not $started) {
        Write-Output "FAIL: server startup (see $logDirectory\server.log)"
        Write-Output 'SKIP: read-only fetch'
        exit 1
    }
    Write-Output "PASS: server startup on loopback port $port"

    try {
        $health = Invoke-RestMethod -Uri "http://127.0.0.1:$port/actuator/health" -TimeoutSec 5
        if ($health.status -ne 'UP') { throw "health status was $($health.status)" }
        Write-Output 'PASS: read-only actuator health fetch returned UP'
    } catch {
        Write-Output "FAIL: read-only actuator health fetch (see $logDirectory\server.log)"
        $result = 1
    }

    Write-Output "Logs: $logDirectory"
    exit $result
} finally {
    if ($server -and -not $server.HasExited) {
        Stop-Process -Id $server.Id -Force
        $server.WaitForExit()
    }
    if ($null -eq $previousApiKey) {
        Remove-Item Env:YOUTUBE_API_KEY -ErrorAction SilentlyContinue
    } else {
        $env:YOUTUBE_API_KEY = $previousApiKey
    }
    Pop-Location
}
