param(
    [string]$Repository = "$HOME\.m2\repository",
    [string]$Destination = "$PSScriptRoot\..\target\windows"
)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path "$PSScriptRoot\..").Path
$inputDir = "$root\target\package-input"
$javaDir = "$env:JAVA_HOME\bin"
if (!(Test-Path "$javaDir\jpackage.exe")) { throw "Set JAVA_HOME to a full JDK 21 or later." }
New-Item -ItemType Directory -Force -Path $inputDir,$Destination | Out-Null
Copy-Item "$root\target\blackout-2.0.jar" $inputDir
Copy-Item "$Repository\com\google\code\gson\gson\2.13.2\gson-2.13.2.jar" $inputDir
foreach ($module in @("base", "graphics", "controls")) {
    Copy-Item "$Repository\org\openjfx\javafx-$module\21.0.6\javafx-$module-21.0.6-win.jar" $inputDir
}
& "$javaDir\jpackage.exe" --type app-image --name BLACKOUT --app-version 2.0 --input $inputDir --dest $Destination --main-jar blackout-2.0.jar --main-class et.edu.aau.blackout.ui.Launcher --add-modules java.desktop,java.logging,java.prefs,java.xml,java.scripting,jdk.unsupported,jdk.unsupported.desktop,jdk.charsets,jdk.crypto.ec --java-options "--enable-native-access=ALL-UNNAMED"
if ($LASTEXITCODE -ne 0) { throw "jpackage failed." }
$folder = Join-Path $Destination 'BLACKOUT'
Copy-Item "$root\docs" -Destination "$folder\docs" -Recurse
Copy-Item "$root\README.md" $folder
Copy-Item "$root\examples" -Destination "$folder\examples" -Recurse
Write-Output "Created $folder\BLACKOUT.exe"
