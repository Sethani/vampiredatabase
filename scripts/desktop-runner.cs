using System;
using System.Diagnostics;
using System.IO;
using System.Runtime.InteropServices;
using System.Threading;
using System.Threading.Tasks;

public static class DesktopRunner
{
    [DllImport("kernel32.dll")] private static extern bool AttachConsole(uint processId);
    [DllImport("kernel32.dll")] private static extern bool FreeConsole();
    [DllImport("kernel32.dll")] private static extern IntPtr GetConsoleWindow();
    [DllImport("user32.dll")] private static extern bool ShowWindow(IntPtr window, int command);
    [STAThread]
    public static int Main()
    {
        string root = AppDomain.CurrentDomain.BaseDirectory;
        string logs = Path.Combine(root, "_diag");
        Directory.CreateDirectory(logs);
        try
        {
            while (true)
            {
                int result;
                using (var output = new FileStream(Path.Combine(logs, "desktop-runner.stdout.log"), FileMode.Append, FileAccess.Write, FileShare.ReadWrite))
                using (var error = new FileStream(Path.Combine(logs, "desktop-runner.stderr.log"), FileMode.Append, FileAccess.Write, FileShare.ReadWrite))
                using (var process = new Process())
                {
                    process.StartInfo = new ProcessStartInfo
                    {
                        FileName = Path.Combine(root, "bin", "Runner.Listener.exe"),
                        Arguments = "run",
                        WorkingDirectory = root,
                        UseShellExecute = false,
                        CreateNoWindow = true,
                        RedirectStandardOutput = true,
                        RedirectStandardError = true,
                        RedirectStandardInput = true
                    };
                    process.Start();
                    process.StandardInput.Close();
                    Task stdout = process.StandardOutput.BaseStream.CopyToAsync(output);
                    Task stderr = process.StandardError.BaseStream.CopyToAsync(error);
                    // The listener can allocate its own console after startup. Keep that
                    // specific console hidden, including when Windows Terminal delegates it.
                    bool attached = false;
                    while (!process.WaitForExit(250))
                    {
                        if (!attached) attached = AttachConsole((uint)process.Id);
                        if (attached)
                        {
                            IntPtr window = GetConsoleWindow();
                            if (window != IntPtr.Zero) ShowWindow(window, 0);
                        }
                    }
                    if (attached) FreeConsole();
                    Task.WaitAll(stdout, stderr);
                    result = process.ExitCode;
                }
                // Match run-helper.cmd's retry/update behavior without launching a console shell.
                if (result == 2) { Thread.Sleep(5000); continue; }
                if (result == 3 || result == 4)
                {
                    string updated = Path.Combine(root, "update.finished");
                    for (int attempt = 0; attempt < 30 && !File.Exists(updated); attempt++)
                        Thread.Sleep(1000);
                    if (File.Exists(updated)) File.Delete(updated);
                    continue;
                }
                return result;
            }
        }
        catch (Exception exception)
        {
            File.AppendAllText(Path.Combine(logs, "desktop-runner.stderr.log"), exception + Environment.NewLine);
            return 1;
        }
    }
}
