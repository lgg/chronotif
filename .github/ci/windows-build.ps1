# Run on a trusted Windows runner. Keep the unredacted log local and publish
# sanitized progress, compiler diagnostics and test failures to GitHub Actions.
$ErrorActionPreference = 'Stop'

$logDir = Join-Path $env:GRADLE_USER_HOME 'chronotif-ci-logs'
New-Item -ItemType Directory -Path $logDir -Force | Out-Null
$log = Join-Path $logDir "chronotif-build-$env:GITHUB_RUN_ID-$env:GITHUB_RUN_ATTEMPT.log"

# Longest path first, so project-relative filenames survive redaction.
$roots = [ordered]@{
    GITHUB_WORKSPACE = '<workspace>'
    RUNNER_TEMP = '<runner-temp>'
    RUNNER_TOOL_CACHE = '<runner-tools>'
    GRADLE_USER_HOME = '<gradle-home>'
    ANDROID_HOME = '<android-sdk>'
    ANDROID_SDK_ROOT = '<android-sdk>'
    ANDROID_USER_HOME = '<android-user>'
    JAVA_HOME = '<jdk>'
    LOCALAPPDATA = '<local-appdata>'
    APPDATA = '<appdata>'
    USERPROFILE = '<home>'
    HOME = '<home>'
    TEMP = '<temp>'
    TMP = '<temp>'
    CHRONOTIF_KEYSTORE = '<signing-key>'
}
$replacements = @{}
foreach ($name in $roots.Keys) {
    $value = [Environment]::GetEnvironmentVariable($name)
    if (-not $value) { continue }
    $value = $value.TrimEnd([char[]]@('\','/'))
    if ($value.Length -lt 3) { continue }
    $forward = $value.Replace('\','/')
    $variants = @($value, $forward, $forward.Replace(' ','%20'), $value.Replace('\','\\'))
    if ($forward -match '^[A-Za-z]:/') {
        $variants += "file:///$forward"
        $variants += ('file:///' + $forward.Replace(' ','%20'))
        $variants += "file:/$forward"
        $variants += ('file:/' + $forward.Replace(' ','%20'))
        try { $variants += ([Uri]$value).AbsoluteUri } catch {}
    }
    foreach ($variant in $variants) {
        if ($variant) { $replacements[$variant] = $roots[$name] }
    }
}
$orderedPaths = @($replacements.Keys | Sort-Object { $_.Length } -Descending)
$identities = @('USERNAME','COMPUTERNAME','USERDOMAIN','RUNNER_NAME') |
    ForEach-Object { [Environment]::GetEnvironmentVariable($_) } |
    Where-Object { $_ } | Sort-Object -Unique
$secretValues = @()
if ($env:CHRONOTIF_USE_LOCAL_DEBUG_KEY -ne 'true') {
    $secretValues = @('CHRONOTIF_KEYSTORE_PASSWORD','CHRONOTIF_KEY_ALIAS','CHRONOTIF_KEY_PASSWORD') |
        ForEach-Object { [Environment]::GetEnvironmentVariable($_) } |
        Where-Object { $_ } | Sort-Object { $_.Length } -Descending
}

function Protect-LogLine([string]$line) {
    foreach ($path in $orderedPaths) {
        $line = [regex]::Replace($line, [regex]::Escape($path), $replacements[$path], 'IgnoreCase')
    }
    foreach ($secret in $secretValues) {
        $line = $line.Replace($secret, '<secret>')
    }
    foreach ($identity in $identities) {
        $pattern = '(?<![\w])' + [regex]::Escape($identity) + '(?![\w])'
        $line = [regex]::Replace($line, $pattern, '<local-identity>', 'IgnoreCase')
    }
    # Unknown absolute paths (including UNC paths and file URIs) cannot safely
    # be assumed to be public. Omit those lines instead of leaking them.
    if ($line -match '(?i)(?:[A-Z]:[\\/]|\\\\[^\\\s]|(?<!:)//[^/\s]+/[^/\s]+|file:(?:/|\\)|(?<![\w:])/(?:home|Users|mnt|tmp)/)') {
        return '[diagnostic line omitted: unrecognized absolute path]'
    }
    return $line
}

$writer = [IO.StreamWriter]::new($log, $false, [Text.UTF8Encoding]::new($false))
$writer.AutoFlush = $true
$buildExit = 1
try {
    Write-Host 'Gradle output below is sanitized; full original output is retained only on the runner.'
    # cmd combines stderr with stdout before PowerShell receives it. Stream
    # each line immediately without exposing raw output to the Actions logger.
    & cmd.exe /d /c 'gradlew.bat --no-daemon --console=plain --stacktrace --continue --no-scan -Pandroid.builder.sdkDownload=false testDebugUnitTest lintDebug assembleRelease 2>&1' |
        ForEach-Object {
            $line = [string]$_
            $writer.WriteLine($line)
            # Prefix also prevents build output from becoming a workflow command.
            Write-Host ('| ' + (Protect-LogLine $line))
        }
    $buildExit = $LASTEXITCODE
} finally {
    $writer.Dispose()
}
exit $buildExit
