// XIII en ligne : le programme à double-cliquer. Il télécharge le script d'installation à jour
// (tools/odin3/xiii-en-ligne.ps1 sur la branche odin3) et le lance : xemu officiel, réglages à la mesure de la
// machine, raccourcis Bureau et Steam, puis le jeu. Le relancer met tout à jour.
// Compilé avec le csc de .NET Framework 4, présent sur tout Windows 10 et 11 :
//   C:\Windows\Microsoft.NET\Framework64\v4.0.30319\csc.exe /nologo /codepage:65001 /out:XIII-en-ligne.exe xiii-en-ligne.cs
using System;
using System.Diagnostics;
using System.IO;
using System.Net;

static class XIIIEnLigne {
  const string Url = "https://raw.githubusercontent.com/HamzaDevz/xemu/odin3/tools/odin3/xiii-en-ligne.ps1";

  static int Main() {
    Console.Title = "XIII en ligne : installation";
    string ps1 = Path.Combine(Path.GetTempPath(), "xiii-en-ligne.ps1");
    try {
      ServicePointManager.SecurityProtocol = (SecurityProtocolType)3072;  // TLS 1.2
      byte[] script;
      using (WebClient web = new WebClient()) script = web.DownloadData(Url);
      using (FileStream f = File.Create(ps1)) {
        // Windows PowerShell lit un script sans BOM comme de l'ANSI : les accents casseraient.
        bool bom = script.Length >= 3 && script[0] == 0xEF && script[1] == 0xBB && script[2] == 0xBF;
        if (!bom) f.Write(new byte[] { 0xEF, 0xBB, 0xBF }, 0, 3);
        f.Write(script, 0, script.Length);
      }
    } catch (Exception e) {
      Console.WriteLine("Impossible de télécharger l'installation (Internet coupé ?) : " + e.Message);
      Console.WriteLine("Entrée pour fermer");
      Console.ReadLine();
      return 1;
    }
    string ps = Path.Combine(Environment.SystemDirectory, @"WindowsPowerShell\v1.0\powershell.exe");
    ProcessStartInfo si = new ProcessStartInfo(ps, "-NoProfile -ExecutionPolicy Bypass -File \"" + ps1 + "\"");
    si.UseShellExecute = false;
    si.EnvironmentVariables["XIII_EXE"] = "1";  // en cas d'échec, c'est l'exe qui attend Entrée
    Process p = Process.Start(si);
    p.WaitForExit();
    if (p.ExitCode != 0) {
      Console.WriteLine();
      Console.WriteLine("L'installation s'est arrêtée (message ci-dessus). Entrée pour fermer");
      Console.ReadLine();
    }
    return p.ExitCode;
  }
}
