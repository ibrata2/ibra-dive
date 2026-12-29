# Drives the app on a real Windows desktop and takes pictures of it.
$ErrorActionPreference = 'Continue'; New-Item shots -ItemType Directory -Force | Out-Null
Add-Type -AssemblyName System.Windows.Forms, System.Drawing, UIAutomationClient, UIAutomationTypes
function Shot($name) { $b = [Windows.Forms.Screen]::PrimaryScreen.Bounds; $i = New-Object Drawing.Bitmap $b.Width, $b.Height; $g = [Drawing.Graphics]::FromImage($i); $g.CopyFromScreen($b.Location, [Drawing.Point]::Empty, $b.Size); $i.Save("$pwd\shots\$name.png"); $g.Dispose(); $i.Dispose() }
New-Item HKLM:\SOFTWARE\Policies\Microsoft\Edge -Force | Out-Null; Set-ItemProperty HKLM:\SOFTWARE\Policies\Microsoft\Edge HideFirstRunExperience 1 -Type DWord
$data = "$env:APPDATA\Ibra Dive"; New-Item $data -ItemType Directory -Force | Out-Null
(Get-CimInstance Win32_OperatingSystem).Caption | Tee-Object shots\system.txt
(New-Object -ComObject Shell.Application).Windows() | ForEach-Object { $_.Quit() }; (New-Object -ComObject Shell.Application).MinimizeAll()
$no = Start-Process python -ArgumentList 'Tests/Windows/denied.py', 'shots' -PassThru -NoNewWindow; Start-Sleep 2
foreach ($p in 'denied', 'setup', 'home', 'settings', 'ai', 'help', 'about', 'call') {
  Set-Content "$data\settings.json" '{"lang":"ar","setup":"1"}'; $env:DIVE_PAGE = $p; $a = Start-Process build\windows-test\IbraDive.exe -PassThru; Start-Sleep 5; Shot "page-$p"
  if ($a.HasExited) { "PAGE $p CLOSED $($a.ExitCode)" | Tee-Object -Append shots\result.txt }; Stop-Process $a -Force -ErrorAction SilentlyContinue; Start-Sleep 1
}
Remove-Item env:DIVE_PAGE; Stop-Process $no -Force -ErrorAction SilentlyContinue; $key = (Get-Content shots\denied.log -ErrorAction SilentlyContinue | Select-Object -First 1) -eq 'Bearer AQ.Ab_c-1'; "KEY $(if ($key) { 'ok' } else { 'WRONG' })" | Tee-Object -Append shots\result.txt
# A sentence between two silences, spoken by Windows itself, goes through the same cutting as a microphone.
Add-Type -AssemblyName System.Speech; $v = New-Object Speech.Synthesis.SpeechSynthesizer; $f = New-Object Speech.AudioFormat.SpeechAudioFormatInfo 16000, Sixteen, Mono; $v.SetOutputToWaveFile("$pwd\shots\said.wav", $f)
$t = New-Object Speech.Synthesis.PromptBuilder; $t.AppendBreak([TimeSpan]::FromSeconds(1)); $t.AppendText('write a note and then try the calculator'); $t.AppendBreak([TimeSpan]::FromSeconds(2)); $v.Speak($t); $v.Dispose()
Set-Content "$data\settings.json" '{"lang":"ar","setup":"1","speak":"1"}'
$brain = Start-Process python -ArgumentList 'Tests/Windows/brain.py', 'shots' -PassThru -NoNewWindow; Start-Sleep 2
$env:DIVE_TEST = 'http://127.0.0.1:8099/v1'; $env:DIVE_WAV = "$pwd\shots\said.wav"; $a = Start-Process build\windows-test\IbraDive.exe -PassThru
$pressed = $false; $root = [Windows.Automation.AutomationElement]::RootElement
for ($i = 1; $i -le 130; $i++) {
  Start-Sleep 1; $l = Get-Content shots\brain.log -Raw -Encoding utf8 -ErrorAction SilentlyContinue
  if ($i % 6 -eq 0) { Shot "run-$('{0:d3}' -f $i)" }
  if (-not $pressed -and $l -match '--- turn 13') {
    Start-Sleep 2; Shot 'ask'
    $c = New-Object Windows.Automation.PropertyCondition ([Windows.Automation.AutomationElement]::NameProperty), 'Ibra Dive bar'; $w = $root.FindFirst('Children', $c)
    $k = New-Object Windows.Automation.PropertyCondition ([Windows.Automation.AutomationElement]::ControlTypeProperty), ([Windows.Automation.ControlType]::Button)
    $b = $w.FindAll('Descendants', $k) | Where-Object { $_.Current.BoundingRectangle.Width -gt 60 } | Sort-Object { $_.Current.BoundingRectangle.Right } | Select-Object -Last 1; $r = $b.Current.BoundingRectangle
    [Windows.Forms.Cursor]::Position = New-Object Drawing.Point ([int]($r.X + $r.Width / 2)), ([int]($r.Y + $r.Height / 2))
    Add-Type -Name M -Namespace W -MemberDefinition '[DllImport("user32.dll")] public static extern void mouse_event(int f,int x,int y,int d,int e);'; [W.M]::mouse_event(2,0,0,0,0); Start-Sleep -Milliseconds 80; [W.M]::mouse_event(4,0,0,0,0); $pressed = $true
  }
  if ($l -match 'END paired') { break }
}
Start-Sleep 2; Shot 'done'; Stop-Process $brain, $a -Force -ErrorAction SilentlyContinue; Copy-Item "$data\errors.txt" shots -ErrorAction SilentlyContinue
$l = Get-Content shots\brain.log -Raw -Encoding utf8; $l
if (Test-Path shots\errors.txt) { '== errors'; Get-Content shots\errors.txt }
# The installer as the owner uses it, then the installed app, then its removal.
Remove-Item env:DIVE_TEST, env:DIVE_WAV; Remove-Item "$data\settings.json" -Force
Start-Process build\windows\Ibra-Dive-Windows-Setup.exe -ArgumentList '/VERYSILENT', '/TASKS=desktop' -Wait; $exe = "$env:LOCALAPPDATA\Programs\Ibra Dive\IbraDive.exe"
$ok = Test-Path $exe; $a = Start-Process $exe -PassThru; Start-Sleep 5; Shot 'installed'; $ok = $ok -and -not $a.HasExited
Start-Process $exe; Start-Sleep 2; $ok = $ok -and @(Get-Process IbraDive).Count -eq 1
Start-Process "$env:LOCALAPPDATA\Programs\Ibra Dive\unins000.exe" -ArgumentList '/VERYSILENT' -Wait; Start-Sleep 2; $ok = $ok -and -not (Test-Path $exe)
"INSTALL $(if ($ok) { 'ok' } else { 'WRONG' })" | Tee-Object -Append shots\result.txt
if ($l -match 'WRONG' -or $l -notmatch 'CONFIRM ok' -or $l -notmatch 'END paired True kept True' -or $l -notmatch 'heard' -or -not $ok -or -not $key -or (Test-Path shots\errors.txt)) { exit 1 }
