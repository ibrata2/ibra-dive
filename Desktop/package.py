"""Package portable Windows and macOS launchers using Go 1.24 or later."""
from pathlib import Path
import os, subprocess, plistlib, struct, zipfile
root=Path(__file__).resolve().parent
out=root.parent/'build'/'desktop'
out.mkdir(parents=True,exist_ok=True)
for system,arch,device in [('windows','amd64','Windows-x64'),('windows','arm64','Windows-ARM64'),('darwin','amd64','MacBook-Intel'),('darwin','arm64','MacBook-AppleSilicon')]:
    win=system=='windows'
    flags='-s -w'+(' -H=windowsgui' if win else '')
    exe=out/('Ibra-Dive-'+device+('.exe' if win else ''))
    subprocess.run(['go','build','-trimpath','-ldflags',flags,'-o',exe,'main.go'],cwd=root,env=dict(os.environ,CGO_ENABLED='0',GOOS=system,GOARCH=arch),check=True)
    with zipfile.ZipFile(out/(exe.stem+'.zip'),'w',zipfile.ZIP_DEFLATED) as z:
        if win:
            z.write(exe,exe.name)
        else:
            app='Ibra Dive.app/Contents/'
            exe.chmod(0o755)
            z.write(exe,app+'MacOS/IbraDive')
            z.writestr(app+'Info.plist',plistlib.dumps(dict(CFBundleName='Ibra Dive',CFBundleExecutable='IbraDive',CFBundleIdentifier='io.github.ibrata2.ibradive.desktop',CFBundleIconFile='Dive.icns',CFBundlePackageType='APPL',CFBundleShortVersionString='1.1.0',CFBundleVersion='3',LSMinimumSystemVersion='11.0')))
            png=(root.parent/'iOS/App/Assets.xcassets/AppIcon.appiconset/Icon.png').read_bytes()
            z.writestr(app+'Resources/Dive.icns',struct.pack('>4sI4sI',b'icns',len(png)+16,b'ic10',len(png)+8)+png)
        for f in ['NOTICE','LICENSE']:
            z.write(root.parent/f,f)
        z.writestr('Readme.txt','Ibra Dive 1.1.0 | Open the launcher to start the local browser interface. Use the bottom button to exit. Speech depends on your browser and may use its online service. Unsigned test build.\n')
