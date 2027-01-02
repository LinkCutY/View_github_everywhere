; GitHubEverywhere Windows 安装包脚本（NSIS 3，Unicode）
;
; 用法：在仓库根目录先完成 Windows 构建（dist/GitHubEverywhere 为 jpackage 生成的 app-image），然后运行
;   makensis installer/GitHubEverywhere.nsi
; 生成 dist/GitHubEverywhere-Setup-2.0.0.exe。安装到当前用户目录，无需管理员权限。
;
; 脚本内的路径相对于本文件所在目录（installer/）。可选定义（makensis /D名称=值）：
;   APPIMAGE    应用目录，默认 ..\dist\GitHubEverywhere
;   OUTFILE     输出文件，默认 ..\dist\GitHubEverywhere-Setup-2.0.0.exe
;   ICONFILE    安装程序图标，默认 GitHubEverywhere.ico
;   LICENSEFILE 许可文本，默认 ..\LICENSE

Unicode true
!include "MUI2.nsh"
!include "FileFunc.nsh"
!include "StrFunc.nsh"
!ifdef Using:StrFunc
  ${Using:StrFunc} StrStr
  ${Using:StrFunc} UnStrStr
!else
  ${StrStr}
  ${UnStrStr}
!endif

!define APP_NAME "GitHubEverywhere"
!define APP_DISPLAY "GitHubEverywhere"
!define APP_VERSION "2.0.0"
!define APP_PUBLISHER "GitHubEverywhere"
!define APP_EXE "GitHubEverywhere.exe"
!define APP_URL "https://github.com/LinkCutY/GitHubEverywhere"
!define UNINST_KEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\GitHubEverywhere"

!ifndef APPIMAGE
  !define APPIMAGE "..\dist\GitHubEverywhere"
!endif
!ifndef OUTFILE
  !define OUTFILE "..\dist\GitHubEverywhere-Setup-${APP_VERSION}.exe"
!endif
!ifndef ICONFILE
  ; build/GitHubEverywhere.ico 只有一张 256 像素 PNG 图像，makensis 无法直接读取，这里用多尺寸图标
  !define ICONFILE "GitHubEverywhere.ico"
!endif
!ifndef LICENSEFILE
  !define LICENSEFILE "..\LICENSE"
!endif

Name "${APP_DISPLAY} ${APP_VERSION}"
OutFile "${OUTFILE}"
InstallDir "$LOCALAPPDATA\Programs\GitHubEverywhere"

RequestExecutionLevel user
SetCompressor /SOLID lzma

!define MUI_ICON "${ICONFILE}"
!define MUI_UNICON "${ICONFILE}"
!define MUI_ABORTWARNING

!define MUI_WELCOMEPAGE_TITLE_3LINES
!define MUI_WELCOMEPAGE_TITLE "欢迎安装 ${APP_DISPLAY} ${APP_VERSION}"
!define MUI_WELCOMEPAGE_TEXT "GitHubEverywhere是一款中文桌面应用，直接连接 GitHub，按兴趣标签和最近浏览记录推荐公开仓库，内置离线英译中翻译和可选的 DeepSeek 中文摘要。$\r$\n$\r$\n程序将安装到当前用户目录，不需要管理员权限，也不会安装后台服务。$\r$\n$\r$\n点“下一步”继续。"

!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_LICENSE "${LICENSEFILE}"
; 固定安装到当前用户的独立程序目录，避免覆盖其他目录。
!insertmacro MUI_PAGE_INSTFILES

!define MUI_FINISHPAGE_RUN "$INSTDIR\${APP_EXE}"
!define MUI_FINISHPAGE_RUN_TEXT "立即启动 ${APP_DISPLAY}"
!define MUI_FINISHPAGE_LINK "在 GitHub 上查看项目主页"
!define MUI_FINISHPAGE_LINK_LOCATION "${APP_URL}"
!define MUI_FINISHPAGE_NOREBOOTSUPPORT
!insertmacro MUI_PAGE_FINISH

!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "SimpChinese"

VIProductVersion "${APP_VERSION}.0"
VIAddVersionKey /LANG=${LANG_SIMPCHINESE} "ProductName" "${APP_DISPLAY}"
VIAddVersionKey /LANG=${LANG_SIMPCHINESE} "FileDescription" "${APP_DISPLAY} 安装程序"
VIAddVersionKey /LANG=${LANG_SIMPCHINESE} "FileVersion" "${APP_VERSION}"
VIAddVersionKey /LANG=${LANG_SIMPCHINESE} "ProductVersion" "${APP_VERSION}"
VIAddVersionKey /LANG=${LANG_SIMPCHINESE} "CompanyName" "${APP_PUBLISHER}"
VIAddVersionKey /LANG=${LANG_SIMPCHINESE} "LegalCopyright" "GNU AGPL-3.0"

Function .onInit
  ; 程序正在运行时文件会被占用，提醒先关闭
  nsExec::ExecToStack 'tasklist /FI "IMAGENAME eq ${APP_EXE}" /NH'
  Pop $0
  Pop $1
  ${StrStr} $1 $1 "${APP_EXE}"
  ${If} $1 != ""
    MessageBox MB_OK|MB_ICONEXCLAMATION "检测到GitHubEverywhere正在运行。$\r$\n$\r$\n请先关闭GitHubEverywhere窗口，再重新运行安装程序。"
    Abort
  ${EndIf}
FunctionEnd

Function un.onInit
  nsExec::ExecToStack 'tasklist /FI "IMAGENAME eq ${APP_EXE}" /NH'
  Pop $0
  Pop $1
  ${UnStrStr} $1 $1 "${APP_EXE}"
  ${If} $1 != ""
    MessageBox MB_OK|MB_ICONEXCLAMATION "检测到GitHubEverywhere正在运行。$\r$\n$\r$\n请先关闭GitHubEverywhere窗口，再重新卸载。"
    Abort
  ${EndIf}
FunctionEnd

Section "GitHubEverywhere" SecMain
  SectionIn RO
  SetOutPath "$INSTDIR"
  SetOverwrite on
  File /r "${APPIMAGE}\*"
  File "/ONAME=LICENSE.txt" "${LICENSEFILE}"

  WriteUninstaller "$INSTDIR\Uninstall.exe"

  CreateDirectory "$SMPROGRAMS\${APP_DISPLAY}"
  CreateShortCut "$SMPROGRAMS\${APP_DISPLAY}\${APP_DISPLAY}.lnk" "$INSTDIR\${APP_EXE}" "" "$INSTDIR\${APP_EXE}" 0
  CreateShortCut "$SMPROGRAMS\${APP_DISPLAY}\卸载 GitHubEverywhere.lnk" "$INSTDIR\Uninstall.exe"
  CreateShortCut "$DESKTOP\${APP_DISPLAY}.lnk" "$INSTDIR\${APP_EXE}" "" "$INSTDIR\${APP_EXE}" 0

  WriteRegStr HKCU "${UNINST_KEY}" "DisplayName" "${APP_DISPLAY}"
  WriteRegStr HKCU "${UNINST_KEY}" "DisplayIcon" "$INSTDIR\${APP_EXE}"
  WriteRegStr HKCU "${UNINST_KEY}" "DisplayVersion" "${APP_VERSION}"
  WriteRegStr HKCU "${UNINST_KEY}" "Publisher" "${APP_PUBLISHER}"
  WriteRegStr HKCU "${UNINST_KEY}" "URLInfoAbout" "${APP_URL}"
  WriteRegStr HKCU "${UNINST_KEY}" "InstallLocation" "$INSTDIR"
  WriteRegStr HKCU "${UNINST_KEY}" "UninstallString" '"$INSTDIR\Uninstall.exe"'
  WriteRegStr HKCU "${UNINST_KEY}" "QuietUninstallString" '"$INSTDIR\Uninstall.exe" /S'
  WriteRegDWORD HKCU "${UNINST_KEY}" "NoModify" 1
  WriteRegDWORD HKCU "${UNINST_KEY}" "NoRepair" 1
  ${GetSize} "$INSTDIR" "/S=0K" $0 $1 $2
  IntFmt $0 "0x%08X" $0
  WriteRegDWORD HKCU "${UNINST_KEY}" "EstimatedSize" "$0"
SectionEnd

Section "Uninstall"
  Delete "$DESKTOP\${APP_DISPLAY}.lnk"
  RMDir /r "$SMPROGRAMS\${APP_DISPLAY}"
  DeleteRegKey HKCU "${UNINST_KEY}"
  ; 收藏、历史、摘要缓存和密钥保存在 %LOCALAPPDATA%\GitHubEverywhere，不随卸载删除
  Delete "$INSTDIR\GitHubEverywhere.exe"
  Delete "$INSTDIR\LICENSE.txt"
  Delete "$INSTDIR\Uninstall.exe"
  RMDir /r "$INSTDIR\app"
  RMDir /r "$INSTDIR\runtime"
  RMDir "$INSTDIR"
SectionEnd
