# 백업 파일(backups\*.dump)을 이 컴퓨터 밖(OneDrive 등 동기화 폴더)으로 복사한다.
# PC가 고장 나도 OneDrive에 사본이 남는다.
#
# 한 번 실행:      powershell -ExecutionPolicy Bypass -File scripts\offsite-backup.ps1
# 매일 자동 실행:  powershell -ExecutionPolicy Bypass -File scripts\offsite-backup.ps1 -Register
param(
    [string]$Target = (Join-Path $env:OneDrive 'godlog-backups'),
    [switch]$Register
)

$repo = Split-Path -Parent $PSScriptRoot
$source = Join-Path $repo 'backups'

if ($Register) {
    # 매일 04:00에 실행(백업은 03:30). 로그인한 사용자 권한으로만 돈다.
    $action = New-ScheduledTaskAction -Execute 'powershell.exe' `
        -Argument "-NoProfile -ExecutionPolicy Bypass -File `"$PSCommandPath`" -Target `"$Target`""
    $trigger = New-ScheduledTaskTrigger -Daily -At 4:00am
    $settings = New-ScheduledTaskSettingsSet -StartWhenAvailable
    Register-ScheduledTask -TaskName 'godlog-offsite-backup' -Action $action -Trigger $trigger -Settings $settings -Force | Out-Null
    Write-Output "매일 04:00에 $Target 로 복사하도록 등록했어요. (작업 이름: godlog-offsite-backup)"
    return
}

if (-not $env:OneDrive -and -not $PSBoundParameters.ContainsKey('Target')) {
    Write-Error 'OneDrive 폴더를 찾지 못했어요. -Target 으로 복사할 폴더를 지정해 주세요.'
    exit 1
}
if (-not (Test-Path $source)) {
    Write-Error "백업 폴더가 없어요: $source"
    exit 1
}
New-Item -ItemType Directory -Force -Path $Target | Out-Null

# 새 파일만 복사하고, 원본에서 지워진(7일 지난) 파일은 대상에서도 지운다.
robocopy $source $Target 'godlog-*.dump' 'last_backup.txt' /MIR /NJH /NJS /NP | Out-Null
if ($LASTEXITCODE -ge 8) {
    Write-Error "복사 실패 (robocopy 코드 $LASTEXITCODE)"
    exit 1
}
$count = (Get-ChildItem $Target -Filter 'godlog-*.dump').Count
Write-Output "백업 $count 개를 $Target 에 맞춰 두었어요."
