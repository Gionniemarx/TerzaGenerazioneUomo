# Calcola la riga da incollare nella lista degli account abilitati (Gist
# abilitati-terza-generazione-uomo.txt) per una o piu' email.
#
#   .\strumenti\impronta-email.ps1 mario.rossi@gmail.com
#   .\strumenti\impronta-email.ps1            (chiede l'email)
#
# Deve dare lo stesso risultato di Abilitazione.impronta nell'app: non cambiare il prefisso.
param([Parameter(ValueFromRemainingArguments = $true)][string[]]$Email)

if (-not $Email) { $Email = @(Read-Host "Email da abilitare") }

$sha = [System.Security.Cryptography.SHA256]::Create()
foreach ($e in $Email) {
    $pulita = $e.Trim().ToLowerInvariant()
    if ($pulita -notmatch '^[^@\s]+@[^@\s]+\.[^@\s]+$') { Write-Warning "Email non valida: $e"; continue }
    $byte = $sha.ComputeHash([System.Text.Encoding]::UTF8.GetBytes("terza-generazione-uomo:$pulita"))
    $impronta = -join ($byte | ForEach-Object { $_.ToString("x2") })
    # il commento dopo # serve solo a te per riconoscere la riga: mettici un nome, non l'email
    "$impronta   # "
}
