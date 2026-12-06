Option Explicit

Dim fso, shell, baseDir, launchScript, launchOptions, cmd, errLog, f, msg
Set fso = CreateObject("Scripting.FileSystemObject")
Set shell = CreateObject("WScript.Shell")

baseDir = fso.GetParentFolderName(WScript.ScriptFullName)
launchScript = fso.BuildPath(baseDir, "Launch.ps1")
launchOptions = " --review-launcher"
If Not fso.FileExists(launchScript) Then
    launchScript = fso.BuildPath(baseDir, "scripts\launch\Launch.ps1")
    launchOptions = launchOptions & " --repo-root"
End If

If Not fso.FileExists(launchScript) Then
    msg = "Launch.ps1 was not found in:" & vbCrLf & baseDir
    MsgBox msg, vbCritical, "Floor 1: The Sunken Ward - Review Scenarios"
    WScript.Quit 1
End If

cmd = "powershell.exe -NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File """ & launchScript & """" & launchOptions

On Error Resume Next
shell.Run cmd, 0, False
If Err.Number <> 0 Then
    msg = "Failed to start Review Scenario Launcher (" & Err.Number & "): " & Err.Description
    Err.Clear
    errLog = fso.BuildPath(baseDir, "launch-error.log")
    Set f = fso.OpenTextFile(errLog, 8, True)
    If Err.Number = 0 Then
        f.WriteLine Now & " [ReviewScenarios.vbs] " & msg
        f.Close
    End If
    MsgBox msg, vbCritical, "Floor 1: The Sunken Ward - Review Scenarios"
    WScript.Quit 1
End If
