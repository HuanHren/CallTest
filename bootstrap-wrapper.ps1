$ErrorActionPreference = "Stop"
Write-Host "Generating Gradle 9.4.1 wrapper..."
gradle wrapper --gradle-version 9.4.1
Write-Host "Done. Next: .\\gradlew.bat assembleDebug"
