# XIII en ligne avec Hamza (Odin 3, X1 BOX) : installe xemu pour Windows (l'officiel, plus le correctif System
# Link de l'Odin 3 : .github/workflows/xemu-win.yml), le règle sur le relais
# System Link public de xemu, ajoute « XIII en ligne » au Bureau et à Steam (manette de la Legion Go S).
# Le plus simple : double-cliquer XIII-en-ligne.exe (tools/odin3, qui télécharge ce script à jour et le lance).
# Sinon Win+R, en collant :
#   powershell -ExecutionPolicy Bypass -c "irm https://raw.githubusercontent.com/HamzaDevz/xemu/odin3/tools/odin3/xiii-en-ligne.ps1 | iex"
# Les réglages suivent la machine : console portable ou PC, carte graphique, écran, manette ou clavier.
# Il faut ses propres fichiers Xbox (sous copyright, pas fournis) : le MCPX (512 octets), le BIOS (.bin de
# 256 Ko ou 1 Mo) et le disque XIII (.iso). Le script les cherche dans Téléchargements, Bureau et Documents,
# sinon il demande où ils sont. Le disque dur Xbox est l'image vierge et libre de droits de xemu.
# Relancer le script met xemu à jour et refait les réglages. Variables pour les essais : XIII_DIR (dossier
# d'installation), XIII_FILES (dossiers des fichiers Xbox, séparés par ;), XIII_RELAY (hôte:port), XIII_NOSTEAM=1, XIII_NOLAUNCH=1.

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

$Name = 'XIII en ligne'
$Dir = if ($env:XIII_DIR) { $env:XIII_DIR } else { Join-Path $env:LOCALAPPDATA 'XIII-en-ligne' }
$Relay = if ($env:XIII_RELAY) { $env:XIII_RELAY } else { 'de-1.lan.xemu.app:9938' }
$Port = 9368
# xemu officiel 0.8.140 plus le correctif nvnet de l'Odin (sans lui, une console dont la file de réception se
# remplit pendant un chargement reste sourde : l'Odin ne voit pas la partie qu'elle héberge).
$XemuZip = 'https://github.com/HamzaDevz/xemu/releases/download/xemu-win-systemlink/xemu-win-x86_64-release.zip'
$HddZip = 'https://github.com/xemu-project/xemu-hdd-image/releases/latest/download/xbox_hdd.qcow2.zip'

function Say($msg) { Write-Host "== $msg" -ForegroundColor Green }
function Fail($msg) {
  Write-Host "!! $msg" -ForegroundColor Red
  if (-not ($env:XIII_NOLAUNCH -or $env:XIII_EXE)) { Read-Host 'Entrée pour fermer' | Out-Null }  # l'exe attend lui-même
  throw $msg
}

New-Item -ItemType Directory -Force -Path $Dir | Out-Null

# --- xemu (officiel + correctif System Link) -------------------------------------------------------------
Say 'Téléchargement de xemu (officiel + correctif System Link)'
$zip = Join-Path $Dir 'xemu.zip'
Invoke-WebRequest -UseBasicParsing -Uri $XemuZip -OutFile $zip
# Mise à jour pendant une partie : xemu tué de force perd ce que XIII n'a pas encore écrit sur le disque
# (profil, réglages), on attend donc que le joueur ferme le jeu.
$run = Get-Process xemu -ErrorAction SilentlyContinue | Where-Object { $_.Path -like "$Dir\*" }
if ($run) {
  Say 'XIII est ouvert : ferme-le pour finir la mise à jour (ta partie et ton profil sont gardés)'
  $run | Wait-Process
}
for ($i = 0; ; $i++) {  # xemu.exe peut rester verrouillé un instant après sa fermeture
  try { Expand-Archive -Path $zip -DestinationPath (Join-Path $Dir 'xemu') -Force -ErrorAction Stop; break }
  catch { if ($i -ge 20) { Fail "xemu.exe reste occupé : redémarre le PC puis relance l'installation" }; Start-Sleep 1 }
}
Remove-Item $zip
$Exe = Get-ChildItem -Path (Join-Path $Dir 'xemu') -Recurse -Filter xemu.exe | Select-Object -First 1
if (-not $Exe) { Fail "xemu.exe introuvable dans l'archive de xemu" }
$XemuDir = $Exe.DirectoryName

# --- disque dur Xbox vierge de xemu (libre de droits) ----------------------------------------------------
$Hdd = Join-Path $Dir 'xbox_hdd.qcow2'
if (-not (Test-Path $Hdd)) {
  Say 'Disque dur Xbox vierge (xemu-hdd-image)'
  $hz = Join-Path $Dir 'hdd.zip'
  Invoke-WebRequest -UseBasicParsing -Uri $HddZip -OutFile $hz
  Expand-Archive -Path $hz -DestinationPath $Dir -Force
  Remove-Item $hz
  if (-not (Test-Path $Hdd)) {
    $q = Get-ChildItem -Path $Dir -Filter *.qcow2 | Select-Object -First 1
    if ($q) { Move-Item $q.FullName $Hdd } else { Fail "Image de disque dur introuvable" }
  }
}

# --- fichiers Xbox du joueur : MCPX, BIOS, XIII -------------------------------------------------------
Add-Type -AssemblyName System.Windows.Forms
$roots = if ($env:XIII_FILES) { $env:XIII_FILES -split ';' } else {
  @([Environment]::GetFolderPath('UserProfile') + '\Downloads', [Environment]::GetFolderPath('Desktop'),
    [Environment]::GetFolderPath('MyDocuments'), $Dir)
}
$found = foreach ($r in $roots | Where-Object { $_ -and (Test-Path $_) }) {
  Get-ChildItem -Path $r -Recurse -Depth 3 -File -Include *.bin, *.iso -ErrorAction SilentlyContinue
}
$found = @($found)

function Pick($title, $filter) {
  $owner = New-Object System.Windows.Forms.Form -Property @{ TopMost = $true }
  $d = New-Object System.Windows.Forms.OpenFileDialog -Property @{ Title = $title; Filter = $filter }
  try { if ($d.ShowDialog($owner) -eq 'OK') { return $d.FileName } } finally { $owner.Dispose() }
  Fail "Fichier non choisi : $title"
}
function Best($files, $pattern) {
  $named = @($files | Where-Object { $_.Name -match $pattern })
  if ($named.Count) { return $named[0].FullName }
  if ($files.Count) { return $files[0].FullName }
  return $null
}

$Mcpx = Best @($found | Where-Object { $_.Extension -eq '.bin' -and $_.Length -eq 512 }) 'mcpx'
if (-not $Mcpx) { $Mcpx = Pick 'Où est le MCPX Xbox (mcpx_1.0.bin, 512 octets) ?' 'MCPX (*.bin)|*.bin' }
$Flash = Best @($found | Where-Object { $_.Extension -eq '.bin' -and ($_.Length -eq 262144 -or $_.Length -eq 1048576) }) 'complex|4627|5838|5713|4817|xbox|bios'
if (-not $Flash) { $Flash = Pick 'Où est le BIOS Xbox (Complex_4627.bin, 256 Ko ou 1 Mo) ?' 'BIOS (*.bin)|*.bin' }
$Iso = Best @($found | Where-Object { $_.Extension -eq '.iso' -and $_.Name -match 'XIII' }) 'usa|europe|fr'
if (-not $Iso) { $Iso = Pick 'Où est le disque de XIII (.iso) ?' 'Disque Xbox (*.iso)|*.iso' }

# Le MCPX et le BIOS sont recopiés dans le dossier du jeu ; l'ISO reste où elle est.
$Bios = Join-Path $Dir 'bios'
New-Item -ItemType Directory -Force -Path $Bios | Out-Null
if ((Split-Path $Mcpx) -ne $Bios) { Copy-Item $Mcpx (Join-Path $Bios 'mcpx.bin') -Force; $Mcpx = Join-Path $Bios 'mcpx.bin' }
if ((Split-Path $Flash) -ne $Bios) { Copy-Item $Flash (Join-Path $Bios 'flash.bin') -Force; $Flash = Join-Path $Bios 'flash.bin' }
Say "MCPX  : $Mcpx"
Say "BIOS  : $Flash"
Say "XIII  : $Iso"

# --- la machine : rendu, définition et commandes à sa mesure ----------------------------------------------
# Console portable (Legion Go S, ROG Ally, Steam Deck…) : ×2 et sa manette. PC avec carte graphique : une
# définition qui remplit l'écran (×3, ×4 en 4K). PC sans carte graphique : ×2, ou ×1 sur un vieil Intel. Vulkan
# si Windows l'a, sinon OpenGL. Sans manette, le clavier tient le port 1 (en AZERTY, la touche A fait A) ;
# relancer l'installation une fois la manette branchée la remet au port 1.
function Get-Setup($model, [string[]]$gpus, [int]$height, [bool]$pad, [bool]$vulkan, [bool]$azerty) {
  $handheld = $model -match 'Legion Go|ROG Ally|RC7[12]|Steam ?Deck|Jupiter|Galileo|Claw|AYANEO|ONEXPLAYER|GPD WIN'
  $gpu = $gpus -join ' / '
  $dgpu = $gpu -match 'GeForce|RTX|GTX|Quadro|Radeon RX|Radeon Pro|Arc\(TM\) A\d|Arc A\d'
  if ($handheld) { $scale = 2 }
  elseif ($dgpu) { $scale = [Math]::Max(2, [Math]::Min(4, [Math]::Ceiling($height / 480))) }
  elseif ($gpu -match 'Radeon|Iris|Arc') { $scale = 2 }
  else { $scale = 1 }
  [pscustomobject]@{
    Kind     = if ($handheld) { 'console portable' } elseif ($dgpu) { 'PC avec carte graphique' } else { 'PC sans carte graphique' }
    Renderer = if ($vulkan) { 'VULKAN' } else { 'OPENGL' }
    Scale    = [int]$scale
    Keyboard = -not ($handheld -or $pad)
    Azerty   = $azerty
  }
}

Add-Type -TypeDefinition @'
using System.Runtime.InteropServices;
public static class X1Manette {
  [DllImport("xinput1_4.dll")] static extern int XInputGetState(int user, byte[] state);
  public static bool Branchee() {
    byte[] s = new byte[16];
    try { for (int i = 0; i < 4; i++) if (XInputGetState(i, s) == 0) return true; } catch (System.Exception) { }
    return false;
  }
}
'@
$sys = Get-CimInstance Win32_ComputerSystem -ErrorAction SilentlyContinue
$prod = Get-CimInstance Win32_ComputerSystemProduct -ErrorAction SilentlyContinue
$model = "$($sys.Manufacturer) $($sys.Model) $($prod.Version)".Trim()
$vc = @(Get-CimInstance Win32_VideoController -ErrorAction SilentlyContinue)
$gpus = @($vc | Where-Object { $_.Name -notmatch 'Remote Display|Basic Render|Parsec|Virtual' } | ForEach-Object { $_.Name })
$height = [int](@($vc | ForEach-Object { [int]$_.CurrentVerticalResolution }) + 0 | Measure-Object -Maximum).Maximum
# Manette XInput branchée, ou manette HID (PlayStation…) ; pas les pilotes de manette virtuelle (ViGEm de Sunshine…).
$pad = [X1Manette]::Branchee() -or [bool](Get-CimInstance Win32_PnPEntity -Filter "Status='OK'" -ErrorAction SilentlyContinue |
  Where-Object { $_.PNPClass -in 'HIDClass', 'XnaComposite', 'XboxComposite' -and
    $_.Name -match 'game controller|contr.leur de jeu|gamepad|manette|DualSense|DualShock|Wireless Controller|XINPUT' })
$vulkan = Test-Path (Join-Path $env:SystemRoot 'System32\vulkan-1.dll')
$tip = @(@(Get-WinUserLanguageList -ErrorAction SilentlyContinue)[0].InputMethodTips)[0]
$azerty = "$tip" -match ':000[01]0[48]0C$'
$Setup = Get-Setup $model $gpus $height $pad $vulkan $azerty
$cmd = if ($Setup.Keyboard) { 'clavier au port 1 (Entrée = Start, flèches = croix, touches A B X Y)' } else { 'manette au port 1' }
Say "Machine : $model, $($gpus -join ' / ') ($($Setup.Kind)) : $($Setup.Renderer) ×$($Setup.Scale), $cmd"
$InputToml = ''
if ($Setup.Keyboard) {
  $InputToml = "`n[input.bindings]`nport1 = 'keyboard'`n"
  # SDL lit la position des touches (QWERTY) : en AZERTY, A et W sont à la place de Q et Z.
  if ($Setup.Azerty) { $InputToml += "`n[input.keyboard_controller_scancode_map]`na = 20`nltrigger = 29`n" }
}

# --- réglages xemu (mode portable : xemu.toml à côté de xemu.exe) -----------------------------------------
function T($s) { '"' + ($s -replace '\\', '\\' -replace '"', '\"') + '"' }
$toml = @"
[general]
show_welcome = false
skip_boot_anim = true

[general.updates]
check = false

[display]
renderer = '$($Setup.Renderer)'

[display.quality]
surface_scale = $($Setup.Scale)

[display.window]
fullscreen_on_startup = true
$InputToml
# System Link par Internet : chaque trame Ethernet de la console part en UDP vers le pont du lanceur, qui la
# passe au relais public de xemu, et lui aux autres consoles branchées dessus (l'Odin 3 de Hamza comprise).
[net]
enable = true
backend = 'udp'

[net.udp]
bind_addr = '127.0.0.1:$Port'
remote_addr = '127.0.0.1:$($Port + 1)'

[sys.files]
bootrom_path = $(T $Mcpx)
flashrom_path = $(T $Flash)
eeprom_path = $(T (Join-Path $Dir 'eeprom.bin'))
hdd_path = $(T $Hdd)
dvd_path = $(T $Iso)
"@
[IO.File]::WriteAllText((Join-Path $XemuDir 'xemu.toml'), $toml, (New-Object Text.UTF8Encoding $false))
Say "Réglages écrits (relais $Relay)"

# --- lanceur : xemu derrière un petit pont vers le relais -------------------------------------------------
# Le relais oublie une console muette au bout d'environ une minute (partie hébergée qui attend un joueur,
# long chargement) : les autres ne la voient plus. xemu parle donc à un pont local (127.0.0.1), qui passe ses
# trames au relais et inversement, et qui toutes les 15 s envoie au relais une trame Ethernet minimale vers une
# adresse MAC que personne n'a (toutes les consoles l'ignorent). Windows ne laisse pas un autre programme
# envoyer depuis le port de xemu, d'où le pont.
function Q1($s) { "'" + ($s -replace "'", "''") + "'" }
$RelayHost, $RelayPort = $Relay -split ':'
$Bridge = $Port + 1
$Launcher = Join-Path $Dir 'lancer.ps1'
$BridgeCs = Join-Path $Dir 'pont.cs'
$cs = @'
using System;
using System.Diagnostics;
using System.Net;
using System.Net.Sockets;
using System.Threading;

public static class X1Pont {
  public static void Run(int bridgePort, int xemuPort, string host, int port, string exe, string dir) {
    Socket lan = Udp(new IPEndPoint(IPAddress.Loopback, bridgePort));
    Socket wan = Udp(new IPEndPoint(IPAddress.Any, 0));
    IPEndPoint toXemu = new IPEndPoint(IPAddress.Loopback, xemuPort);
    IPEndPoint[] relay = new IPEndPoint[1];
    Pump(lan, delegate(byte[] b, int n) { IPEndPoint r = relay[0]; if (r != null) wan.SendTo(b, n, SocketFlags.None, r); });
    Pump(wan, delegate(byte[] b, int n) { lan.SendTo(b, n, SocketFlags.None, toXemu); });
    byte[] keep = new byte[60];
    byte[] head = { 2, 88, 49, 76, 0, 0, 2, 88, 49, 76, 0, 3, 0x88, 0xb5 };
    Buffer.BlockCopy(head, 0, keep, 0, head.Length);
    byte[] tag = System.Text.Encoding.ASCII.GetBytes("X1LAN-KEEPALIVE");
    Buffer.BlockCopy(tag, 0, keep, head.Length, tag.Length);
    ProcessStartInfo si = new ProcessStartInfo(exe);
    si.WorkingDirectory = dir;
    si.UseShellExecute = false;
    Process xemu = Process.Start(si);
    do {
      try {
        foreach (IPAddress a in Dns.GetHostAddresses(host)) {
          if (a.AddressFamily == AddressFamily.InterNetwork) { relay[0] = new IPEndPoint(a, port); break; }
        }
        if (relay[0] != null) wan.SendTo(keep, relay[0]);
      } catch (Exception) { }
    } while (!xemu.WaitForExit(15000));
  }

  static Socket Udp(IPEndPoint at) {
    Socket s = new Socket(AddressFamily.InterNetwork, SocketType.Dgram, ProtocolType.Udp);
    s.IOControl(-1744830452, new byte[] { 0 }, null);  // SIO_UDP_CONNRESET coupé : un ICMP ne casse pas la réception
    s.Bind(at);
    return s;
  }

  delegate void Sink(byte[] b, int n);

  static void Pump(Socket from, Sink to) {
    Thread t = new Thread(delegate() {
      byte[] b = new byte[65536];
      EndPoint any = new IPEndPoint(IPAddress.Any, 0);
      while (true) {
        int n;
        try { n = from.ReceiveFrom(b, ref any); } catch (Exception) { Thread.Sleep(10); continue; }
        try { to(b, n); } catch (Exception) { }
      }
    });
    t.IsBackground = true;
    t.Start();
  }
}
'@
[IO.File]::WriteAllText($BridgeCs, $cs, (New-Object Text.UTF8Encoding $false))
Add-Type -TypeDefinition $cs  # vérifie dès l'installation que le pont compile
$launch = @'
try {
  Add-Type -TypeDefinition ([IO.File]::ReadAllText(__CS__))
  [X1Pont]::Run(__BRIDGE__, __PORT__, __HOST__, __RPORT__, __EXE__, __DIR__)
} catch {
  "$(Get-Date) $_" | Out-File -Append -FilePath __LOG__
  if (-not (Get-Process xemu -ErrorAction SilentlyContinue)) { Start-Process -FilePath __EXE__ -WorkingDirectory __DIR__ }
}
'@
$launch = $launch.Replace('__CS__', (Q1 $BridgeCs)).Replace('__BRIDGE__', $Bridge).Replace('__PORT__', $Port).Replace('__HOST__', (Q1 $RelayHost)).Replace('__RPORT__', $RelayPort).Replace('__EXE__', (Q1 $Exe.FullName)).Replace('__DIR__', (Q1 $XemuDir)).Replace('__LOG__', (Q1 (Join-Path $Dir 'lancer.log')))
[IO.File]::WriteAllText($Launcher, $launch, (New-Object Text.UTF8Encoding $true))
$Ps = Join-Path $env:SystemRoot 'System32\WindowsPowerShell\v1.0\powershell.exe'
$PsArgs = "-NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -File `"$Launcher`""

# --- raccourci sur le Bureau -------------------------------------------------------------------------
$sh = New-Object -ComObject WScript.Shell
$lnk = $sh.CreateShortcut((Join-Path ([Environment]::GetFolderPath('Desktop')) "$Name.lnk"))
$lnk.TargetPath = $Ps
$lnk.Arguments = $PsArgs
$lnk.WorkingDirectory = $XemuDir
$lnk.IconLocation = $Exe.FullName
$lnk.WindowStyle = 7
$lnk.Save()
Say 'Raccourci « XIII en ligne » sur le Bureau'

# --- raccourci Steam (jeu non-Steam), pour Steam Input et le mode Big Picture -------------------------
function Crc32([byte[]]$data) {
  $crc = [long]4294967295
  foreach ($b in $data) {
    $crc = $crc -bxor $b
    for ($i = 0; $i -lt 8; $i++) {
      if ($crc -band 1) { $crc = ($crc -shr 1) -bxor 3988292384 } else { $crc = $crc -shr 1 }
    }
  }
  return $crc -bxor 4294967295
}
function Add-SteamShortcut($vdf, $exePath, $opts, $startDir, $icon) {
  $utf8 = New-Object Text.UTF8Encoding $false
  $L = [Text.Encoding]::GetEncoding(28591)
  $bytes = if (Test-Path $vdf) { [IO.File]::ReadAllBytes($vdf) } else { [byte[]](@(0) + $utf8.GetBytes('shortcuts') + @(0, 8, 8)) }
  $latin = $L.GetString($bytes)
  $exeQ = '"' + $exePath + '"'
  $dirQ = '"' + $startDir + '\"'
  $m = [regex]::Match($latin, "(?i)\x01appname\x00$([regex]::Escape($Name))\x00")
  if ($m.Success) {
    # Entrée d'une version précédente du script : elle prend le lanceur actuel, le reste ne bouge pas.
    $end = $latin.IndexOf("`0tags`0", $m.Index)
    if ($end -lt 0) { return 'fichier Steam inattendu, laissé tel quel' }
    $seg = $latin.Substring($m.Index, $end - $m.Index)
    foreach ($kv in @(@('exe', $exeQ), @('startdir', $dirQ), @('icon', $icon), @('launchoptions', $opts))) {
      $val = $L.GetString($utf8.GetBytes($kv[1])).Replace('$', '$$')
      $seg = [regex]::Replace($seg, "(?i)(\x01$($kv[0])\x00)[^\x00]*\x00", '${1}' + $val + "`0")
    }
    $new = $latin.Substring(0, $m.Index) + $seg + $latin.Substring($end)
    if ($new -eq $latin) { return 'déjà là' }
    if ($script:SteamDry) { return 'à écrire' }
    Copy-Item $vdf "$vdf.avant-xiii" -Force
    [IO.File]::WriteAllBytes($vdf, $L.GetBytes($new))
    return 'mis à jour'
  }
  if ($bytes.Length -lt 2 -or $bytes[-1] -ne 8 -or $bytes[-2] -ne 8) { return 'fichier Steam inattendu, laissé tel quel' }
  if ($script:SteamDry) { return 'à écrire' }
  $index = ([regex]::Matches($latin, '(?i)\x01appname\x00')).Count
  $appid = (Crc32 $utf8.GetBytes($exeQ + $Name)) -bor 2147483648
  $e = New-Object System.Collections.Generic.List[byte]
  function VdfKey([byte]$type, $k) { $e.Add($type); $e.AddRange($utf8.GetBytes($k)); $e.Add(0) }
  function VdfStr($k, $v) { VdfKey 1 $k; $e.AddRange($utf8.GetBytes($v)); $e.Add(0) }
  function VdfInt($k, [long]$v) { VdfKey 2 $k; $e.AddRange([BitConverter]::GetBytes([uint32]$v)) }
  VdfKey 0 "$index"
  VdfInt 'appid' $appid
  VdfStr 'AppName' $Name
  VdfStr 'Exe' $exeQ
  VdfStr 'StartDir' $dirQ
  VdfStr 'icon' $icon
  VdfStr 'ShortcutPath' ''
  VdfStr 'LaunchOptions' $opts
  VdfInt 'IsHidden' 0
  VdfInt 'AllowDesktopConfig' 1
  VdfInt 'AllowOverlay' 1
  VdfInt 'OpenVR' 0
  VdfInt 'Devkit' 0
  VdfStr 'DevkitGameID' ''
  VdfInt 'DevkitOverrideAppID' 0
  VdfInt 'LastPlayTime' 0
  VdfStr 'FlatpakAppID' ''
  VdfKey 0 'tags'; $e.Add(8)
  $e.Add(8)
  $out = New-Object System.Collections.Generic.List[byte]
  $out.AddRange([byte[]]$bytes[0..($bytes.Length - 3)])
  $out.AddRange($e)
  $out.Add(8); $out.Add(8)
  New-Item -ItemType Directory -Force -Path (Split-Path $vdf) | Out-Null
  if (Test-Path $vdf) { Copy-Item $vdf "$vdf.avant-xiii" -Force }
  [IO.File]::WriteAllBytes($vdf, $out.ToArray())
  return 'ajouté'
}

if (-not $env:XIII_NOSTEAM) {
  $steamKey = Get-ItemProperty 'HKCU:\Software\Valve\Steam' -ErrorAction SilentlyContinue
  if ($steamKey -and $steamKey.SteamPath -and (Test-Path ($steamKey.SteamPath + '\userdata'))) {
    $steamDir = $steamKey.SteamPath -replace '/', '\'
    $steamExe = Join-Path $steamDir 'steam.exe'
    # Steam réécrit shortcuts.vdf en se fermant : il faut le fermer pour écrire, mais seulement s'il y a à écrire
    # (une mise à jour ne change d'ordinaire rien au raccourci).
    $users = Get-ChildItem (Join-Path $steamDir 'userdata') -Directory | Where-Object { $_.Name -match '^\d+$' -and $_.Name -ne '0' }
    $script:SteamDry = $true
    $todo = @($users | Where-Object { (Add-SteamShortcut (Join-Path $_.FullName 'config\shortcuts.vdf') $Ps $PsArgs $XemuDir $Exe.FullName) -eq 'à écrire' })
    $script:SteamDry = $false
    if (-not $todo) {
      Say 'Steam : raccourci déjà à jour'
    } else {
      $wasRunning = [bool](Get-Process steam -ErrorAction SilentlyContinue)
      if ($wasRunning) {
        Say 'Steam se ferme le temps d''ajouter le jeu (il se rouvre ensuite)'
        Start-Process $steamExe -ArgumentList '-shutdown'
        for ($i = 0; $i -lt 60 -and (Get-Process steam -ErrorAction SilentlyContinue); $i++) { Start-Sleep 1 }
      }
      if (Get-Process steam -ErrorAction SilentlyContinue) {
        Write-Host "Steam ne s'est pas fermé : pas de raccourci Steam (le raccourci du Bureau suffit)."
      } else {
        foreach ($u in $todo) {
          $r = Add-SteamShortcut (Join-Path $u.FullName 'config\shortcuts.vdf') $Ps $PsArgs $XemuDir $Exe.FullName
          Say "Steam ($($u.Name)) : $r"
        }
        if ($wasRunning) { Start-Process $steamExe }
      }
    }
  } else {
    Write-Host 'Steam introuvable : seulement le raccourci du Bureau.'
  }
}

Write-Host ''
Write-Host 'Prêt. Dans XIII : Multijoueur > System Link, puis rejoindre la partie de Hamza (ou en créer une).' -ForegroundColor Cyan
Write-Host 'Si Windows demande l''accès réseau (xemu ou PowerShell), clique Autoriser. Ctrl+Alt+F : plein écran ou fenêtre.'
if (-not $env:XIII_NOLAUNCH) { Start-Process -FilePath $Ps -ArgumentList $PsArgs -WorkingDirectory $XemuDir }
