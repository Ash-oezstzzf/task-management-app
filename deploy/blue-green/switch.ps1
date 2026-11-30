param([Parameter(Mandatory=$true)][ValidateSet('blue','green')][string]$Slot)
$ErrorActionPreference='Stop'
$service="api-$Slot"
$conf=Join-Path $PSScriptRoot 'active-backend.conf'
$compose=@('--env-file',(Join-Path $PSScriptRoot '.env'),'-f',(Join-Path $PSScriptRoot 'compose.yaml'))
docker compose @compose build $service
if($LASTEXITCODE -ne 0){throw 'Image build failed; active traffic was not changed.'}
docker compose @compose up -d $service
if($LASTEXITCODE -ne 0){throw 'New slot did not start; active traffic was not changed.'}
$healthy=$false
for($i=0;$i -lt 24;$i++){docker compose @compose exec -T $service wget -q -O - http://127.0.0.1:8080/actuator/health *> $null;if($LASTEXITCODE -eq 0){$healthy=$true;break};Start-Sleep -Seconds 5}
if(-not $healthy){throw "${service} failed its health check; active traffic was not changed."}
$old=Get-Content -Raw $conf
$new="upstream active_backend { server ${service}:8080; }`n"
Set-Content -NoNewline -Path $conf -Value $new
docker compose @compose exec -T web nginx -t *> $null
if($LASTEXITCODE -eq 0){docker compose @compose exec -T web nginx -s reload *> $null}
if($LASTEXITCODE -ne 0){Set-Content -NoNewline -Path $conf -Value $old;docker compose @compose exec -T web nginx -s reload *> $null;throw 'Traffic switch failed. Previous upstream restored.'}
$previous=if($old -match 'api-green'){'green'}else{'blue'}
Write-Host "Traffic now uses $service. Roll back with: .\switch.ps1 -Slot $previous"
