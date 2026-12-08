param([string]$Phase = '1')
$ErrorActionPreference = 'Stop'
$base = 'http://localhost:8080'

# NOTE: keep this file ASCII-only. UTF-8 no-BOM Chinese comments break
# PowerShell 5.1 parsing (GBK decoder can swallow the newline after a comment).
# Header name must match sa-token.token-name in application.yml (currently: token).
function Call($method, $path, $body, $token) {
    $headers = @{}
    if ($token) { $headers['token'] = $token }
    try {
        if ($body) {
            return Invoke-RestMethod -Method $method -Uri "$base$path" -Headers $headers -ContentType 'application/json' -Body ($body | ConvertTo-Json)
        }
        return Invoke-RestMethod -Method $method -Uri "$base$path" -Headers $headers
    } catch {
        if ($_.ErrorDetails.Message) { return ($_.ErrorDetails.Message | ConvertFrom-Json) }
        throw
    }
}

if ($Phase -eq '1') {
    Write-Host '=== Phase 1: normal user (user role has NO admin permissions) ==='
    $r = Call 'POST' '/api/auth/register' @{username='permcheck01';password='123456'}
    Write-Host ("register code=" + $r.code)
    $myCode = $r.data.code
    $token = (Call 'POST' '/api/auth/login' @{username='permcheck01';password='123456'}).data

    $r = Call 'GET' '/api/role/list' $null $token
    Write-Host ("[expect 403] role:list code=" + $r.code)
    $r = Call 'GET' '/api/permission/list' $null $token
    Write-Host ("[expect 403] permission:list code=" + $r.code)
    $r = Call 'GET' '/api/user/list' $null $token
    Write-Host ("[expect 403] user:list code=" + $r.code)
    $r = Call 'PUT' '/api/user/profile' @{nickname='perm-check-nick'} $token
    Write-Host ("[expect 200] profile code=" + $r.code)
    $r = Call 'POST' "/api/user/$myCode/roles" @{roleCodes=@('admin')} $token
    Write-Host ("[expect 403] SELF-PRIVILEGE-ESCALATION code=" + $r.code)
    $r = Call 'PUT' "/api/user/$myCode" @{status=0} $token
    Write-Host ("[expect 403] user:update code=" + $r.code)
    $r = Call 'GET' '/api/role/list'
    Write-Host ("[expect 401] no-token code=" + $r.code)
} else {
    Write-Host '=== Phase 2: admin (granted admin role via SQL + restart) ==='
    $token = (Call 'POST' '/api/auth/login' @{username='permcheck01';password='123456'}).data
    $myCode = (Call 'GET' '/api/auth/info' $null $token).data.code

    $r = Call 'GET' '/api/role/list' $null $token
    Write-Host ("[expect 200] role:list code=" + $r.code + " count=" + $r.data.Count)
    $r = Call 'GET' '/api/permission/list' $null $token
    Write-Host ("[expect 200] permission:list code=" + $r.code + " count=" + $r.data.Count)
    $r = Call 'POST' "/api/user/$myCode/roles" @{roleCodes=@('admin','user')} $token
    Write-Host ("[expect 200] assignRoles(user:assign) code=" + $r.code)
    $r = Call 'POST' '/api/role' @{code='tmprole';name='TempRole';permissionCodes=@('user:view')} $token
    Write-Host ("[expect 200] role:create code=" + $r.code)
    $r = Call 'PUT' '/api/role/tmprole' @{code='tmprole2';name='TempRole2';permissionCodes=@('user:view','user:update')} $token
    Write-Host ("[expect 200] role:update code=" + $r.code + " newCode=" + $r.data.code)
    $r = Call 'DELETE' '/api/role/admin' $null $token
    Write-Host ("[expect biz-error] builtin-role-protected code=" + $r.code)
    $r = Call 'DELETE' '/api/role/tmprole2' $null $token
    Write-Host ("[expect 200] role:delete code=" + $r.code)
}
Write-Host ('PHASE ' + $Phase + ' DONE')