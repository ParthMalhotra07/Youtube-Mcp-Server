$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent $PSScriptRoot
$clientId = Read-Host "Paste the Google OAuth Web client ID"
$clientSecret = Read-Host "Paste the matching Google OAuth client secret (input is hidden)" -AsSecureString

try {
    $plainSecret = [System.Net.NetworkCredential]::new("", $clientSecret).Password
    if ([string]::IsNullOrWhiteSpace($clientId) -or [string]::IsNullOrWhiteSpace($plainSecret)) {
        throw "Both Google OAuth values are required."
    }
    $env:GOOGLE_CLIENT_ID = $clientId.Trim()
    $env:GOOGLE_CLIENT_SECRET = $plainSecret.Trim()
    $env:SERVER_PORT = "8081"
    $env:SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_REDIRECT_URI = "http://localhost:8081/login/oauth2/code/google"

    Push-Location $repoRoot
    try {
        & .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=youtube"
        if ($LASTEXITCODE -ne 0) {
            throw "The YouTube MCP server stopped with exit code $LASTEXITCODE."
        }
    }
    finally {
        Pop-Location
    }
}
finally {
    Remove-Item Env:GOOGLE_CLIENT_ID -ErrorAction SilentlyContinue
    Remove-Item Env:GOOGLE_CLIENT_SECRET -ErrorAction SilentlyContinue
    Remove-Item Env:SERVER_PORT -ErrorAction SilentlyContinue
    Remove-Item Env:SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GOOGLE_REDIRECT_URI -ErrorAction SilentlyContinue
    $plainSecret = $null
    $clientSecret.Dispose()
}
