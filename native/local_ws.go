package main

// Phone-local Web MCP Bridge compatible transport. No external listener,
// OpenAI credentials, browser session scraping, or automatic account access.
import (
 "bufio"
 "bytes"
 "encoding/json"
 "context"
 "crypto/subtle"
 "errors"
 "fmt"
 "io"
 "net"
 "net/http"
 "net/url"
 "regexp"
 "time"

 "github.com/gorilla/websocket"
 "github.com/modelcontextprotocol/go-sdk/mcp"
)

const localAddress="127.0.0.1:18765"
var localTokenPattern=regexp.MustCompile("^[0-9a-f]{64}$")
var localExtensionHost=regexp.MustCompile("^[a-z0-9-]{16,64}$")

func localOrigin(origin string)bool{
 u,e:=url.Parse(origin)
 return e==nil&&u!=nil&&(u.Scheme=="moz-extension"||u.Scheme=="chrome-extension")&&localExtensionHost.MatchString(u.Host)&&u.User==nil&&u.Path==""&&u.RawQuery==""&&u.Fragment==""
}

func localHandler(ctx context.Context,token,host string,alive func()bool)http.Handler{
 one:=make(chan struct{},1)
 return http.HandlerFunc(func(w http.ResponseWriter,r *http.Request){
  q,e:=url.ParseQuery(r.URL.RawQuery)
  if e!=nil||r.Method!="GET"||r.Host!=host||r.URL.Path!="/"||!localOrigin(r.Header.Get("Origin"))||
   len(q)!=1||len(q["token"])!=1||subtle.ConstantTimeCompare([]byte(q.Get("token")),[]byte(token))!=1||ctx.Err()!=nil||!alive(){
   http.Error(w,"not authorized",http.StatusForbidden);return
  }
  select{case one<-struct{}{}:defer func(){<-one}();default:http.Error(w,"busy",http.StatusConflict);return}
  up:=websocket.Upgrader{HandshakeTimeout:5*time.Second,CheckOrigin:func(r *http.Request)bool{return localOrigin(r.Header.Get("Origin"))}}
  ws,e:=up.Upgrade(w,r,nil);if e!=nil{return}
  defer ws.Close();ws.SetReadLimit(65536)
  fmt.Println("AMIN_LOCAL_PEER_CONNECTED")
  defer fmt.Println("AMIN_LOCAL_PEER_DISCONNECTED")
  session,cancel:=context.WithCancel(ctx);defer cancel()
  inputR,inputW:=io.Pipe();outputR,outputW:=io.Pipe()
  defer inputR.Close();defer inputW.Close();defer outputR.Close();defer outputW.Close()
  finish:=func(){cancel();ws.Close();inputR.Close();inputW.Close();outputR.Close();outputW.Close()}
  go func(){<-session.Done();finish()}()
  // The actual existing MCP server handles JSON-RPC, schemas and task gates.
  go func(){defer finish();_ = newReviewServerGuarded(func()bool{return session.Err()==nil&&alive()}).Run(session,&mcp.IOTransport{Reader:inputR,Writer:outputW})}()
  go func(){defer finish();sc:=bufio.NewScanner(outputR);sc.Buffer(make([]byte,4096),65536);for sc.Scan(){if session.Err()!=nil||!alive(){return};_ = ws.SetWriteDeadline(time.Now().Add(5*time.Second));if ws.WriteMessage(websocket.TextMessage,sc.Bytes())!=nil{return}}}()
  for session.Err()==nil&&alive(){
   kind,b,e:=ws.ReadMessage();if e!=nil{return}
   b=bytes.TrimSpace(b) // Standard WebSocket JSON encoders may append a newline.
   if kind!=websocket.TextMessage||len(b)==0||!jsonFrame(b){return}
   if _,e=inputW.Write(append(b,'\n'));e!=nil{return}
  }
 })
}

func jsonFrame(b []byte)bool{
 // One JSON-RPC object per frame; no batches or embedded newline framing.
 if len(b)==0||b[0]!='{'||b[len(b)-1]!='}'{return false}
 for _,c:=range b{if c=='\n'||c=='\r'{return false}}
 return json.Valid(b)
}

func runLocal(ctx context.Context,token string,alive func()bool)error{
 if !localTokenPattern.MatchString(token){return errors.New("invalid pairing token")}
 ln,e:=net.Listen("tcp4",localAddress);if e!=nil{return e}
 defer ln.Close()
 srv:=&http.Server{Handler:localHandler(ctx,token,localAddress,alive),ReadHeaderTimeout:5*time.Second,MaxHeaderBytes:8192}
 go func(){<-ctx.Done();_ = srv.Close()}()
 fmt.Println("AMIN_LOCAL_READY")
 e=srv.Serve(ln)
 if errors.Is(e,http.ErrServerClosed)&&ctx.Err()!=nil{return nil}
 return e
}
