#define AppName "Internet Download Manager"

[Setup]
AppId={{6208B2EE-35AB-49F0-B8D6-E73DF8637DBF}
AppName={#AppName}
AppVersion={#AppVersion}
DefaultDirName={localappdata}\Programs\{#AppName}
DisableDirPage=no
PrivilegesRequired=lowest
MinVersion=10.0.22000
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
SetupIconFile=..\icons\xdm.ico
LicenseFile=gpl-3.0.rtf
UninstallDisplayIcon={app}\xdm-app.exe
OutputBaseFilename=Internet-Download-Manager-Setup
SolidCompression=yes

[Files]
Source: "{#AppImage}\*"; DestDir: "{app}"; Excludes: ".jpackage.xml,xdm-app.cfg.zgc,xdm-zgc.jsa"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{autoprograms}\{#AppName}"; Filename: "{app}\xdm-app.exe"; WorkingDir: "{app}"

[Registry]
Root: HKCU; Subkey: "Software\Classes\xdm-app"; ValueType: string; ValueData: "URL:{#AppName} Protocol"; Flags: uninsdeletekey
Root: HKCU; Subkey: "Software\Classes\xdm-app"; ValueType: string; ValueName: "URL Protocol"
Root: HKCU; Subkey: "Software\Classes\xdm-app\shell\open\command"; ValueType: string; ValueData: """{app}\xdm-app.exe"" ""%1"""

[Run]
Filename: "{app}\xdm-app.exe"; WorkingDir: "{app}"; Description: "Launch {#AppName}"; Flags: postinstall nowait skipifsilent
