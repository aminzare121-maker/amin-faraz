// Package eventreview implements the outbound security primitives required by
// the documented MCP Events webhook protocol. Not wired to the live tunnel.
package eventreview

import (
 "bytes"
 "context"
 "crypto/hmac"
 "crypto/rand"
 "crypto/sha256"
 "crypto/subtle"
 "encoding/base64"
 "encoding/hex"
 "encoding/json"
 "errors"
 "io"
 "net"
 "net/http"
 "net/netip"
 "net/url"
 "regexp"
 "strconv"
 "strings"
 "sync"
 "time"
)

const EventName="jarvis.task.ready"
var taskID=regexp.MustCompile("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")
var tokenID=regexp.MustCompile("^[A-Za-z0-9_-]{1,128}$")
var hostPattern=regexp.MustCompile("^[a-z0-9](?:[a-z0-9.-]{0,251}[a-z0-9])?$")

// The event only identifies an approved, still-current task. Its private text,
// results, credentials, voice and file content stay behind the read tool.
type TaskEvent struct{
 EventID string `json:"eventId"`
 Name string `json:"name"`
 Timestamp string `json:"timestamp"`
 Data struct{ TaskID string `json:"task_id"` } `json:"data"`
 Cursor *string `json:"cursor"`
}
func NewTaskEvent(id string,occurred time.Time)(TaskEvent,error){
 var event TaskEvent
 if !taskID.MatchString(id)||occurred.IsZero(){return event,errors.New("invalid task event")}
 event.EventID="evt_"+id;event.Name=EventName;event.Timestamp=occurred.UTC().Format(time.RFC3339Nano);event.Data.TaskID=id
 return event,nil
}

type Subscription struct{ ID, URL, Secret string }
func parseCallback(raw string)(*url.URL,error){
 if len(raw)==0||len(raw)>2048{return nil,errors.New("invalid callback")}
 u,e:=url.Parse(raw)
 if e!=nil||u.Scheme!="https"||u.Host==""||u.Opaque!=""||u.User!=nil||u.Fragment!=""||strings.Contains(raw,"#")||u.Path==""||(u.Port()!=""&&u.Port()!="443"){return nil,errors.New("invalid callback")}
 host:=u.Hostname()
 if !hostPattern.MatchString(host)||!strings.Contains(host,".")||strings.Contains(host,".."){return nil,errors.New("invalid callback host")}
 if _,err:=netip.ParseAddr(host);err==nil{return nil,errors.New("literal callback IP forbidden")}
 return u,nil
}
func decodeSecret(secret string)([]byte,error){
 if !strings.HasPrefix(secret,"whsec_"){return nil,errors.New("invalid signing secret")}
 raw:=strings.TrimPrefix(secret,"whsec_")
 if len(raw)>88||strings.ContainsAny(raw,"\r\n\t "){return nil,errors.New("invalid signing secret")}
 key,e:=base64.StdEncoding.Strict().DecodeString(raw)
 if e!=nil||len(key)<24||len(key)>64{clear(key);return nil,errors.New("invalid signing secret")}
 return key,nil
}
func headers(id,subscriptionID,secret string,now time.Time,body []byte)(http.Header,error){
 if !tokenID.MatchString(id)||!tokenID.MatchString(subscriptionID)||len(body)==0||len(body)>256*1024||now.Unix()<=0{return nil,errors.New("invalid event")}
 key,e:=decodeSecret(secret);if e!=nil{return nil,e};defer clear(key)
 timestamp:=strconv.FormatInt(now.Unix(),10)
 mac:=hmac.New(sha256.New,key)
 mac.Write([]byte(id+"."+timestamp+"."));mac.Write(body)
 h:=make(http.Header)
 h.Set("Content-Type","application/json")
 h.Set("webhook-id",id);h.Set("webhook-timestamp",timestamp)
 h.Set("webhook-signature","v1,"+base64.StdEncoding.EncodeToString(mac.Sum(nil)))
 h.Set("X-MCP-Subscription-Id",subscriptionID)
 return h,nil
}
var blocked=[]netip.Prefix{
 netip.MustParsePrefix("0.0.0.0/8"),netip.MustParsePrefix("100.64.0.0/10"),
 netip.MustParsePrefix("192.0.0.0/24"),netip.MustParsePrefix("192.0.2.0/24"),
 netip.MustParsePrefix("192.88.99.0/24"),netip.MustParsePrefix("198.18.0.0/15"),
 netip.MustParsePrefix("198.51.100.0/24"),netip.MustParsePrefix("203.0.113.0/24"),
 netip.MustParsePrefix("240.0.0.0/4"),netip.MustParsePrefix("2001::/23"),
 netip.MustParsePrefix("2001:db8::/32"),netip.MustParsePrefix("2002::/16"),netip.MustParsePrefix("3fff::/20"),
}
func publicIP(ip netip.Addr)bool{
 ip=ip.Unmap()
 if !ip.IsValid()||ip.Zone()!=""||!ip.IsGlobalUnicast()||ip.IsPrivate()||ip.IsLoopback()||ip.IsLinkLocalUnicast(){return false}
 for _,prefix:=range blocked{if prefix.Contains(ip){return false}}
 return ip.Is4()||netip.MustParsePrefix("2000::/3").Contains(ip)
}
type lookupFn func(context.Context,string,string)([]netip.Addr,error)
type dialFn func(context.Context,string,string)(net.Conn,error)
func validatedDial(lookup lookupFn,dial dialFn)dialFn{
 return func(ctx context.Context,network,address string)(net.Conn,error){
  host,port,e:=net.SplitHostPort(address)
  if e!=nil||port!="443"{return nil,errors.New("callback port denied")}
  ips,e:=lookup(ctx,"ip",host)
  if e!=nil||len(ips)==0||len(ips)>32{return nil,errors.New("callback resolution failed")}
  for _,ip:=range ips{if !publicIP(ip){return nil,errors.New("nonpublic callback address")}}
  for _,ip:=range ips{
   if ctx.Err()!=nil{return nil,ctx.Err()}
   conn,e:=dial(ctx,network,net.JoinHostPort(ip.Unmap().String(),port))
   if e==nil{return conn,nil}
  }
  return nil,errors.New("callback connection failed")
 }
}
func client()*http.Client{
 return &http.Client{Timeout:10*time.Second,
  CheckRedirect:func(*http.Request,[]*http.Request)error{return http.ErrUseLastResponse},
  Transport:&http.Transport{Proxy:nil,DisableKeepAlives:true,MaxResponseHeaderBytes:16384,
   DialContext:validatedDial(net.DefaultResolver.LookupNetIP,(&net.Dialer{Timeout:5*time.Second}).DialContext),
   TLSHandshakeTimeout:5*time.Second,ResponseHeaderTimeout:5*time.Second},
 }
}

// The only public constructor uses the validated, non-redirecting HTTPS client.
// The injected function is private and used only by local tests.
type Sender struct{ do func(*http.Request)(*http.Response,error); now func()time.Time }
func NewSender()*Sender{c:=client();return &Sender{do:c.Do,now:time.Now}}
func (s *Sender)post(ctx context.Context,sub Subscription,id string,body []byte)(*http.Response,error){
 target,e:=parseCallback(sub.URL);if e!=nil{return nil,e}
 h,e:=headers(id,sub.ID,sub.Secret,s.now(),body);if e!=nil{return nil,e}
 req,e:=http.NewRequestWithContext(ctx,http.MethodPost,target.String(),bytes.NewReader(body));if e!=nil{return nil,errors.New("invalid callback request")}
 req.Header=h
 r,e:=s.do(req)
 if e!=nil||r==nil{return nil,errors.New("callback failed")}
 if r.StatusCode<200||r.StatusCode>=300{r.Body.Close();return nil,errors.New("callback not accepted")}
 return r,nil
}

// Verify issues a fresh challenge. No event data is released at this stage.
// Caller must authenticate and authorize subscription before invoking Verify.
// Verified is an opaque, sender-bound, short-lived lease. It cannot be
// constructed by supplying a URL or secret to Send.
type Verified struct{
 mu sync.Mutex
 sender *Sender
 sub Subscription
 expires time.Time
 revoked bool
}
func (v *Verified)Revoke(){
 if v==nil{return}
 v.mu.Lock();defer v.mu.Unlock();v.revoked=true;v.sub=Subscription{}
}
func (v *Verified)current(s *Sender)(Subscription,bool){
 if v==nil{return Subscription{},false}
 v.mu.Lock();defer v.mu.Unlock()
 if v.revoked||v.sender!=s||!s.now().Before(v.expires){return Subscription{},false}
 return v.sub,true
}
func (s *Sender)Verify(ctx context.Context,sub Subscription)(*Verified,error){
 ctx,cancel:=context.WithTimeout(ctx,10*time.Second);defer cancel()
 var nonce [32]byte
 if _,e:=rand.Read(nonce[:]);e!=nil{return nil,errors.New("challenge unavailable")}
 challenge:=hex.EncodeToString(nonce[:])
 body,e:=json.Marshal(struct{Type string `json:"type"`;Challenge string `json:"challenge"` }{"verification",challenge});if e!=nil{return nil,e}
 r,e:=s.post(ctx,sub,"msg_verification_"+challenge,body);if e!=nil{return nil,e};defer r.Body.Close()
 raw,e:=io.ReadAll(io.LimitReader(r.Body,4097));if e!=nil||len(raw)>4096{return nil,errors.New("invalid verification response")}
 var answer struct{Challenge string `json:"challenge"`}
 if json.Unmarshal(raw,&answer)!=nil||subtle.ConstantTimeCompare([]byte(answer.Challenge),[]byte(challenge))!=1{return nil,errors.New("challenge failed")}
 return &Verified{sender:s,sub:sub,expires:s.now().Add(5*time.Minute)},nil
}

// Send requires an explicitly verified subscription and an active owner task.
// Subscription persistence and authentication are not implemented here; this
// package is not called by the production MCP server.
func (s *Sender)Send(ctx context.Context,verified *Verified,event TaskEvent,alive func()bool)error{
 sub,ok:=verified.current(s);if !ok{return errors.New("unverified or expired callback")}
 if alive==nil||!alive()||event.Name!=EventName||!taskID.MatchString(event.Data.TaskID)||event.EventID!="evt_"+event.Data.TaskID||event.Cursor!=nil{return errors.New("event rejected")}
 when,e:=time.Parse(time.RFC3339Nano,event.Timestamp)
 if e!=nil||when.After(s.now().Add(time.Second))||s.now().Sub(when)>5*time.Minute{return errors.New("stale event")}
 ctx,cancel:=context.WithTimeout(ctx,10*time.Second);defer cancel()
 body,e:=json.Marshal(event);if e!=nil{return e}
 if !alive(){return errors.New("event revoked")}
 if _,ok:=verified.current(s);!ok{return errors.New("subscription revoked")}
 r,e:=s.post(ctx,sub,event.EventID,body);if e!=nil{return e};r.Body.Close()
 if !alive(){return errors.New("event expired during delivery")}
 if _,ok:=verified.current(s);!ok{return errors.New("subscription expired during delivery")}
 return nil
}
