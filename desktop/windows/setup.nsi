; Installer for Windows. Installs for the current user only, so no administrator rights are asked for.
; Values given on the command line: VERSION, IMAGE (folder of the program), ICON, OUT.
Unicode true
ManifestDPIAware true
SetCompressor /SOLID lzma
!include MUI2.nsh

!define KEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\VisudoLauncher"

Name "Visudo Launcher"
OutFile "${OUT}"
InstallDir "$LOCALAPPDATA\Programs\VisudoLauncher"
RequestExecutionLevel user
; The size units of NSIS' Uzbek texts are damaged, so the sizes are not shown.
SpaceTexts none
VIProductVersion "${VERSION}.0"
VIAddVersionKey ProductName "Visudo Launcher"
VIAddVersionKey FileDescription "Visudo Launcher"
VIAddVersionKey LegalCopyright "MQAH"
VIAddVersionKey FileVersion "${VERSION}"
VIAddVersionKey ProductVersion "${VERSION}"

!define MUI_ICON "${ICON}"
!define MUI_UNICON "${ICON}"
!define MUI_FINISHPAGE_RUN "$INSTDIR\VisudoLauncher.exe"
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "Uzbek"

Section
  SetOutPath "$INSTDIR"
  ; Files of an older version must not stay next to the new ones.
  RMDir /r "$INSTDIR\app"
  RMDir /r "$INSTDIR\runtime"
  File /r "${IMAGE}/*"
  File "/oname=VisudoLauncher.ico" "${ICON}"
  WriteUninstaller "$INSTDIR\Uninstall.exe"
  CreateShortcut "$SMPROGRAMS\Visudo Launcher.lnk" "$INSTDIR\VisudoLauncher.exe" "" "$INSTDIR\VisudoLauncher.ico"
  CreateShortcut "$DESKTOP\Visudo Launcher.lnk" "$INSTDIR\VisudoLauncher.exe" "" "$INSTDIR\VisudoLauncher.ico"
  WriteRegStr HKCU "${KEY}" DisplayName "Visudo Launcher"
  WriteRegStr HKCU "${KEY}" DisplayVersion "${VERSION}"
  WriteRegStr HKCU "${KEY}" Publisher "MQAH"
  WriteRegStr HKCU "${KEY}" DisplayIcon "$INSTDIR\VisudoLauncher.ico"
  WriteRegStr HKCU "${KEY}" InstallLocation "$INSTDIR"
  WriteRegStr HKCU "${KEY}" UninstallString '"$INSTDIR\Uninstall.exe"'
  WriteRegDWORD HKCU "${KEY}" NoModify 1
  WriteRegDWORD HKCU "${KEY}" NoRepair 1
  ; Links of friends (a room, a set of mods) open the launcher.
  WriteRegStr HKCU "Software\Classes\visudo" "" "URL:Visudo Launcher"
  WriteRegStr HKCU "Software\Classes\visudo" "URL Protocol" ""
  WriteRegStr HKCU "Software\Classes\visudo\DefaultIcon" "" "$INSTDIR\VisudoLauncher.ico"
  WriteRegStr HKCU "Software\Classes\visudo\shell\open\command" "" '"$INSTDIR\VisudoLauncher.exe" "%1"'
SectionEnd

; Worlds and downloaded versions live in %APPDATA%\VisudoLauncher and are left alone.
Section Uninstall
  RMDir /r "$INSTDIR\app"
  RMDir /r "$INSTDIR\runtime"
  Delete "$INSTDIR\VisudoLauncher.exe"
  Delete "$INSTDIR\VisudoLauncher.ico"
  Delete "$INSTDIR\Uninstall.exe"
  RMDir "$INSTDIR"
  Delete "$SMPROGRAMS\Visudo Launcher.lnk"
  Delete "$DESKTOP\Visudo Launcher.lnk"
  DeleteRegKey HKCU "${KEY}"
  DeleteRegKey HKCU "Software\Classes\visudo"
SectionEnd
