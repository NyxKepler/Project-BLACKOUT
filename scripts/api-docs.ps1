param([string]$Repository = "$HOME\.m2\repository")
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path "$PSScriptRoot\..").Path
$cp = @("$Repository\com\google\code\gson\gson\2.13.2\gson-2.13.2.jar")
foreach ($module in @("base","controls","graphics")) {
    $cp += "$Repository\org\openjfx\javafx-$module\21.0.6\javafx-$module-21.0.6-win.jar"
}
& "$env:JAVA_HOME\bin\javadoc.exe" -quiet -notimestamp -encoding UTF-8 -docencoding UTF-8 -charset UTF-8 -Xdoclint:all,-missing -d "$root\target\api" -classpath ($cp -join ';') -sourcepath "$root\src\main\java" -subpackages et.edu.aau.blackout
if ($LASTEXITCODE -ne 0) { throw "Javadoc failed." }
