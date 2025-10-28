# Please use this script on Windows to start podman if the payment service notifications from keycloak are not working
$env:HOST_IP = (Get-NetIPAddress -AddressFamily IPv4 |
    Where-Object { $_.InterfaceAlias -Like '*WSL*' } |
    Select-Object -ExpandProperty IPAddress -ErrorAction SilentlyContinue)

if (-not $env:HOST_IP) {
    Write-Error 'WSL IPv4-Adresse nicht gefunden.'
    exit 1
}


Write 'Using HOST_IP: ' $env:HOST_IP
podman compose up -d