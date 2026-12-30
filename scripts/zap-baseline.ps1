# Starts PostgreSQL and the service, runs an OWASP ZAP baseline scan, and writes zap-report.html.
# Exit 0 when the scan finishes with pass or warnings. Exit 1 when ZAP reports a failure.
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")
New-Item -ItemType Directory -Force -Path "target" | Out-Null

docker compose up -d --wait
$app = Start-Process -FilePath ".\mvnw.cmd" -ArgumentList "-B","-DskipTests","spring-boot:run" -PassThru -WindowStyle Hidden -RedirectStandardOutput "target\zap-app.log" -RedirectStandardError "target\zap-app.err.log"

try {
    $ready = $false
    for ($i = 0; $i -lt 60; $i++) {
        try {
            $response = Invoke-WebRequest -Uri "http://localhost:8080/customers/1" -UseBasicParsing -TimeoutSec 5
            $ready = $true
            break
        } catch {
            $exception = $_.Exception
            if ($exception.Response -ne $null) {
                $ready = $true
                break
            }
        }
        Start-Sleep -Seconds 2
    }
    if (-not $ready) {
        Write-Error "The service did not start. See target\zap-app.log"
    }

    docker run --rm `
        --add-host=host.docker.internal:host-gateway `
        -v "${PWD}:/zap/wrk:rw" `
        ghcr.io/zaproxy/zaproxy:stable `
        zap-baseline.py -t http://host.docker.internal:8080 -r zap-report.html
    $zapCode = $LASTEXITCODE
    Write-Host "ZAP finished with code $zapCode. Review zap-report.html."
    Write-Host "Code 0 is a pass, code 2 is warnings, code 1 is a failure."
    if ($zapCode -eq 1) {
        exit 1
    }
    exit 0
} finally {
    if ($app -ne $null -and -not $app.HasExited) {
        Stop-Process -Id $app.Id -Force
    }
}
