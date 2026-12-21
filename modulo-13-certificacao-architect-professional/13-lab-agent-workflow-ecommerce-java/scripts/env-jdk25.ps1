# JDK 25 — alinhar com Eclipse (-vm Liberica 25) e Run/Debug Lab13
$Jdk25 = 'C:\Program Files\BellSoft\LibericaJDK-25'
if (-not (Test-Path "$Jdk25\bin\java.exe")) {
  $Jdk25 = 'C:\BEES\tools\openjdk-25.0.2\jdk-25.0.2'
}
if (-not (Test-Path "$Jdk25\bin\java.exe")) {
  throw "JDK 25 nao encontrado — edite scripts/env-jdk25.ps1"
}
$env:JAVA_HOME = $Jdk25
$env:PATH = "$Jdk25\bin;$env:PATH"
$env:JAVA_TOOL_OPTIONS = '-Djavax.net.ssl.trustStoreType=Windows-ROOT'
Write-Host "JAVA_HOME=$env:JAVA_HOME"
& java -version