package main
import (
 "context"
 "encoding/json"
 "errors"
 "fmt"
 "io"
 "log/slog"
 "os"
 "os/signal"
 "regexp"
 "strings"
 "syscall"
 "time"
 "unicode/utf8"
 "github.com/modelcontextprotocol/go-sdk/mcp"
 tunnelclient "github.com/openai/tunnel-client"
)
type Config struct { Mode string `json:"mode,omitempty"`; ID string `json:"id"`; Key string `json:"key"`; Minutes int `json:"minutes,omitempty"` }
type EchoArgs struct { Message string `json:"message"` }
type EchoResult struct { Message string `json:"message"` }
func valid(c Config) bool { return regexp.MustCompile("^tunnel_(?:[a-z0-9]{4}_|_)?[a-z0-9]{32}$").MatchString(c.ID)&&len(c.Key)>=10&&len(c.Key)<=512&&!strings.ContainsAny(c.Key,"\r\n") }
func validMode(c Config)bool{if c.Mode=="local_ws"{return c.ID==""&&localTokenPattern.MatchString(c.Key)&&(c.Minutes==10||c.Minutes==1440)};return c.Mode==""&&valid(c)}
func echo(_ context.Context,_ *mcp.CallToolRequest,a EchoArgs)(*mcp.CallToolResult,EchoResult,error) {
 if !utf8.ValidString(a.Message)||len(a.Message)>256 {return nil,EchoResult{},errors.New("message too long or invalid")}
 fmt.Println("AMIN_ECHO")
 return &mcp.CallToolResult{Content:[]mcp.Content{&mcp.TextContent{Text:a.Message}}},EchoResult{Message:a.Message},nil
}
func tunnelDuration(minutes int)(time.Duration,bool){
 switch minutes {case 0,10:return 10*time.Minute,true;case 1440:return 24*time.Hour,true;default:return 0,false}
}
func runMain(){
 slog.SetDefault(slog.New(slog.NewTextHandler(io.Discard,nil)))
 var c Config;dec:=json.NewDecoder(io.LimitReader(os.Stdin,2048));dec.DisallowUnknownFields()
 if dec.Decode(&c)!=nil||!validMode(c){fmt.Println("AMIN_CONFIG_ERROR");return}
 ctx,stop:=signal.NotifyContext(context.Background(),os.Interrupt,syscall.SIGTERM);defer stop()
 duration,ok:=tunnelDuration(c.Minutes);if !ok{fmt.Println("AMIN_CONFIG_ERROR");return}
 alive,err:=lifetimeGuard(bootNanos,duration);if err!=nil{fmt.Println("AMIN_CLOCK_ERROR");return}
 ctx,cancel:=context.WithTimeout(ctx,duration);defer cancel()
 go watchLifetime(ctx,cancel,alive)
 fmt.Println("AMIN_START")
 if c.Mode=="local_ws"{if runLocal(ctx,c.Key,alive)!=nil&&ctx.Err()==nil{fmt.Println("AMIN_CONNECT_ERROR")};if !alive(){fmt.Println("AMIN_EXPIRED")};return}
 if superviseTunnel(ctx,func(ctx context.Context)(bool,error){if !alive(){cancel();return false,context.Canceled};return run(ctx,c,alive)},waitRetry,resetDisconnectedTask,func(){fmt.Println("AMIN_RECONNECTING")})!=nil&&ctx.Err()==nil{fmt.Println("AMIN_CONNECT_ERROR")}
 if !alive(){fmt.Println("AMIN_EXPIRED")}
}
func newReviewServer()*mcp.Server{return newReviewServerGuarded(func()bool{return true})}
func newReviewServerGuarded(alive func()bool)*mcp.Server{
 server:=mcp.NewServer(&mcp.Implementation{Name:"amin-android-tunnel-review",Version:"0.1.17"},nil)
 mcp.AddTool(server,&mcp.Tool{Name:"echo",Description:"Echo a short message from the owner, on the Android tunnel review. No device access or other operations."},guardTool(alive,echo))
 mcp.AddTool(server,&mcp.Tool{Name:"read_request",Description:"Read one current owner-approved Jarvis text task. Does not start a chat. Use the ID to avoid duplicate execution. No photos, files, banking access, or unapproved data."},guardTool(alive,readRequestTool))
 mcp.AddTool(server,&mcp.Tool{Name:"reply_request",Description:"Return a short text response to the exact pending Jarvis request ID, only within the active session. Does not perform device actions."},guardTool(alive,replyRequestTool))
 mcp.AddTool(server,&mcp.Tool{Name:"propose_device_action",Description:"For an exact current owner-approved task ID, propose one action: status, battery, storage, connection, diagnose (read-only), or open_wifi_settings/open_jarvis_settings/open_chatgpt/open_github/store_chatgpt/store_github (explicit owner UI approval; opens only a fixed destination; no automatic install or setting changes). This tool does not execute or provide data."},guardTool(alive,proposeActionTool))
 mcp.AddTool(server,&mcp.Tool{Name:"read_device_action_result",Description:"Read a locally approved result for the exact current task ID. A pending/expired proposal is not an executed action. No files, screen, banking, or arbitrary commands."},guardTool(alive,readActionTool))
 return server
}
func run(ctx context.Context,c Config,alive func()bool)(bool,error){
 server:=newReviewServerGuarded(alive)
 st,ct:=mcp.NewInMemoryTransports()
 sctx,stop:=context.WithCancel(ctx);defer stop()
 done:=make(chan error,1);go func(){done<-server.Run(sctx,st)}()
 cli,err:=tunnelclient.New(tunnelclient.Config{TunnelID:c.ID,APIKey:c.Key,ControlPlaneBaseURL:"https://api.openai.com"},ct)
 if err!=nil{return false,err};if err=cli.Start(ctx);err!=nil{return false,err}
 defer func(){s,cancel:=context.WithTimeout(context.Background(),3*time.Second);defer cancel();_ = cli.Stop(s)}()
 ready,rcancel:=context.WithTimeout(ctx,45*time.Second);defer rcancel()
 if err=cli.WaitUntilReady(ready);err!=nil{return false,err}
 fmt.Println("AMIN_READY")
 select {case <-ctx.Done():return true,nil;case <-cli.Done():return true,errors.New("tunnel stopped");case err=<-done:if err==nil{err=errors.New("MCP server stopped")};return true,err}
}
