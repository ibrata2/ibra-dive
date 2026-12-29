; One small installer for this Windows account. It needs no administrator.
#define Version Trim(FileRead(FileOpen("..\Release\version.txt")))
[Setup]
AppId={{6B0E8B0A-6F1C-4C27-9C1A-1B1D3D1BE0D1}
AppName=Ibra Dive
AppVersion={#Version}
AppPublisher=Ibrahim Alkhazraji
AppPublisherURL=https://ibraprogram.netlify.app/
DefaultDirName={localappdata}\Programs\Ibra Dive
DisableProgramGroupPage=yes
DisableDirPage=yes
PrivilegesRequired=lowest
MinVersion=10.0.17763
ArchitecturesInstallIn64BitMode=x64compatible
SetupIconFile=app.ico
UninstallDisplayIcon={app}\IbraDive.exe
UninstallDisplayName=Ibra Dive
WizardStyle=modern
Compression=lzma2/max
SolidCompression=yes
OutputDir=..\build\windows
OutputBaseFilename=Ibra-Dive-Windows-Setup
CloseApplications=force
ShowLanguageDialog=auto
[Languages]
#if FileExists(CompilerPath + "\Languages\Arabic.isl")
Name: "ar"; MessagesFile: "compiler:Languages\Arabic.isl"
#endif
Name: "en"; MessagesFile: "compiler:Default.isl"
[Tasks]
Name: "desktop"; Description: "{cm:CreateDesktopIcon}"
[Files]
Source: "..\build\windows\IbraDive.exe"; DestDir: "{app}"; Flags: ignoreversion
Source: "..\LICENSE"; DestDir: "{app}"; DestName: "LICENSE.txt"
Source: "..\NOTICE"; DestDir: "{app}"; DestName: "NOTICE.txt"
[Icons]
Name: "{autoprograms}\Ibra Dive"; Filename: "{app}\IbraDive.exe"
Name: "{autodesktop}\Ibra Dive"; Filename: "{app}\IbraDive.exe"; Tasks: desktop
[Run]
Filename: "{app}\IbraDive.exe"; Description: "{cm:LaunchProgram,Ibra Dive}"; Flags: nowait postinstall skipifsilent
[UninstallRun]
Filename: "{cmd}"; Parameters: "/c taskkill /f /im IbraDive.exe"; Flags: runhidden; RunOnceId: "stop"
[UninstallDelete]
Type: files; Name: "{userappdata}\Ibra Dive\errors.txt"
