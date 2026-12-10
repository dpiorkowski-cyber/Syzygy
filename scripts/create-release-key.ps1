# Tworzy klucz do podpisywania wersji release Syzygy (jednorazowo).
#
# Klucz i hasło zostają tylko na tym komputerze, w %USERPROFILE%\.syzygy\ (poza repozytorium).
# Ten sam klucz posłuży później do Google Play, więc:
#   - zrób kopię pliku syzygy-release.jks i zapamiętaj hasło (np. w menedżerze haseł),
#   - nie wysyłaj go nikomu i nie wrzucaj do gita.
#
# Uruchomienie (PowerShell, w katalogu projektu):
#   .\scripts\create-release-key.ps1

$ErrorActionPreference = 'Stop'

$dir = Join-Path $env:USERPROFILE '.syzygy'
$keystore = Join-Path $dir 'syzygy-release.jks'
$properties = Join-Path $dir 'keystore.properties'
$alias = 'syzygy'
$keytool = 'C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe'

if (Test-Path $keystore) {
    Write-Host "Klucz już istnieje: $keystore. Nic nie zmieniam." -ForegroundColor Yellow
    exit 1
}
New-Item -ItemType Directory -Force $dir | Out-Null

Write-Host 'Podaj hasło do klucza (min. 6 znaków). Nie będzie widoczne przy wpisywaniu.'
$secure = Read-Host 'Hasło' -AsSecureString
$again = Read-Host 'Powtórz hasło' -AsSecureString
$password = [Net.NetworkCredential]::new('', $secure).Password
if ($password -ne [Net.NetworkCredential]::new('', $again).Password) { throw 'Hasła się różnią.' }
if ($password.Length -lt 6) { throw 'Hasło musi mieć co najmniej 6 znaków.' }

$name = Read-Host 'Imię i nazwisko albo nazwa wydawcy (będzie w certyfikacie)'
$dname = "CN=$($name -replace '[,=+<>#;\\"]', ' '), C=PL"

# Hasło trafia do keytool przez zmienną środowiskową tylko tego procesu, nie przez wiersz poleceń.
$env:SYZYGY_KEY_PASSWORD = $password
try {
    & $keytool -genkeypair -keystore $keystore -alias $alias -keyalg RSA -keysize 4096 -validity 10000 `
        -dname $dname -storepass:env SYZYGY_KEY_PASSWORD -keypass:env SYZYGY_KEY_PASSWORD
    if ($LASTEXITCODE -ne 0) { throw 'keytool nie utworzył klucza.' }
} finally {
    Remove-Item Env:SYZYGY_KEY_PASSWORD
}

# Format .properties: Gradle czyta go jako ISO-8859-1, więc "\" i znaki spoza ASCII (np. polskie litery)
# trzeba zapisać jako sekwencje "\\" i "\uXXXX".
function ConvertTo-PropertyValue([string]$Value) {
    $sb = [Text.StringBuilder]::new()
    foreach ($ch in $Value.ToCharArray()) {
        if ($ch -eq '\') { [void]$sb.Append('\\') }
        elseif ([int]$ch -gt 126 -or [int]$ch -lt 32) { [void]$sb.Append(('\u{0:x4}' -f [int]$ch)) }
        else { [void]$sb.Append($ch) }
    }
    $text = $sb.ToString()
    if ($text.StartsWith(' ')) { $text = '\' + $text }
    return $text
}

$escaped = ConvertTo-PropertyValue $password
$content = "storeFile=$($keystore -replace '\\', '/')`nstorePassword=$escaped`nkeyAlias=$alias`nkeyPassword=$escaped`n"
[IO.File]::WriteAllText($properties, $content, [Text.UTF8Encoding]::new($false))

Write-Host ''
Write-Host "Gotowe. Klucz: $keystore" -ForegroundColor Green
Write-Host "Ustawienia podpisu: $properties"
Write-Host 'Zrób kopię pliku .jks i zapisz hasło w bezpiecznym miejscu.'
