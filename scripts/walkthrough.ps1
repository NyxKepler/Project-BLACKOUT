param([string]$Repository = "$HOME\.m2\repository")
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path "$PSScriptRoot\..").Path
$fx = (Get-ChildItem "$Repository\org\openjfx" -Recurse -Filter '*21.0.6-win.jar').FullName -join ';'
$cp = "$root\target\classes;$root\target\test-classes;$Repository\com\google\code\gson\gson\2.13.2\gson-2.13.2.jar"
& "$env:JAVA_HOME\bin\java.exe" --module-path $fx --add-modules javafx.controls -cp $cp et.edu.aau.blackout.ui.Walkthrough
if ($LASTEXITCODE -ne 0) { throw 'JavaFX walkthrough failed.' }
