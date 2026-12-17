
$jdk = "$env:LOCALAPPDATA\Programs\Eclipse Adoptium\jdk-21.0.13.10002-hotspot"

if (!(Test-Path "$jdk\bin\java.exe")) {
    throw "Java 21 installation not found."
}

$env:JAVA_HOME = $jdk
$env:Path = "$jdk\bin;$env:Path"

# Use the PostgreSQL-compatible timezone
$env:JAVA_TOOL_OPTIONS = "-Duser.timezone=Asia/Kolkata"

Write-Host "LedgerCore is using Java 21" -ForegroundColor Green

java -version
$envFile = Join-Path $PSScriptRoot ".env"

if (Test-Path $envFile) {
    Get-Content $envFile | ForEach-Object {
        $line = $_.Trim()

        if ($line -and !$line.StartsWith("#")) {
            $parts = $line -split "=", 2

            if ($parts.Length -eq 2) {
                Set-Item -Path "Env:$($parts[0].Trim())" `
                    -Value $parts[1].Trim()
            }
        }
    }
}