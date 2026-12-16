package main

import (
 "context"
 "os"
 "path/filepath"
 "os/exec"
 "strings"
 "testing"
 "time"
)

// Opt-in integration, using the actual local MCP WebSocket implementation.
// The subprocess uses public speech only. This does not connect a live account.
func TestSecretarySpeechBridge(t *testing.T) {
 script:=os.Getenv("JARVIS_SPEECH_BRIDGE_SCRIPT")
 if script==""{t.Skip("requires explicit offline speech integration environment")}
 script,err:=filepath.Abs(script);if err!=nil{t.Fatal(err)}
 work,err:=os.Getwd();if err!=nil{t.Fatal(err)}
 dir:=t.TempDir();t.Chdir(dir)
 ctx,cancel:=context.WithTimeout(context.Background(),90*time.Second);defer cancel()
 token:=strings.Repeat("a",64)
 done:=make(chan error,1)
 go func(){done<-runLocal(ctx,token,func()bool{return ctx.Err()==nil})}()
 cmd:=exec.CommandContext(ctx,"python",script)
 cmd.Dir=filepath.Dir(work)
 cmd.Env=append(os.Environ(),"JARVIS_SPEECH_BRIDGE_QUEUE="+dir,"JARVIS_SPEECH_BRIDGE_TOKEN="+token)
 out,err:=cmd.CombinedOutput()
 cancel()
 select{case e:=<-done:if e!=nil{t.Fatal(e)};case <-time.After(5*time.Second):t.Fatal("local server did not stop")}
 t.Log(string(out))
 if err!=nil{t.Fatal(err)}
 if !strings.Contains(string(out),"OFFLINE_CALL_TURN_MCP_PCM=PASS"){t.Fatal("missing integration evidence")}
}
