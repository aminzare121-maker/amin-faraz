package eventreview

import (
 "context"
 "encoding/base64"
 "encoding/json"
 "errors"
 "io"
 "net"
 "net/http"
 "net/netip"
 "strings"
 "testing"
 "time"
)
func fixtureSecret()string{return "whsec_"+base64.StdEncoding.EncodeToString([]byte("01234567890123456789012345678901"))}
func TestCallbackAddressRestrictions(t *testing.T){
 for _,raw:=range []string{"http://example.com/cb","https://user@example.com/cb","https://127.0.0.1/cb","https://[::1]/cb","https://example.com:8443/cb","https://example.com/cb#fragment","https://localhost/cb"}{
  if _,e:=parseCallback(raw);e==nil{t.Fatal("unsafe URL accepted",raw)}
 }
 if _,e:=parseCallback("https://example.com/callback");e!=nil{t.Fatal(e)}
 for _,raw:=range []string{"127.0.0.1","10.0.0.1","169.254.169.254","100.64.0.1","192.0.2.1","::1","fc00::1","::ffff:192.168.0.1","2001:db8::1","64:ff9b::a00:1"}{
  if publicIP(netip.MustParseAddr(raw)){t.Fatal("unsafe address accepted",raw)}
 }
 if !publicIP(netip.MustParseAddr("8.8.8.8")){t.Fatal("public address rejected")}
 called:=false
 dial:=func(context.Context,string,string)(net.Conn,error){called=true;return nil,errors.New("test only")}
 resolver:=func(context.Context,string,string)([]netip.Addr,error){return []netip.Addr{netip.MustParseAddr("8.8.8.8"),netip.MustParseAddr("127.0.0.1")},nil}
 if _,e:=validatedDial(resolver,dial)(context.Background(),"tcp","example.com:443");e==nil||called{t.Fatal("mixed DNS result allowed")}
 resolver=func(context.Context,string,string)([]netip.Addr,error){return []netip.Addr{netip.MustParseAddr("8.8.8.8")},nil}
 var actual string
 dial=func(_ context.Context,_ string,addr string)(net.Conn,error){actual=addr;return nil,errors.New("test only")}
 _,_=validatedDial(resolver,dial)(context.Background(),"tcp","example.com:443")
 if actual!="8.8.8.8:443"{t.Fatal("dial re-resolved hostname",actual)}
}
func TestSecretAndSignature(t *testing.T){
 for _,secret:=range []string{"", "whsec_","whsec_aA==","not-prefixed",fixtureSecret()+"\n"}{
  if _,e:=decodeSecret(secret);e==nil{t.Fatal("invalid secret accepted")}
 }
 now:=time.Unix(1700000000,0)
 h,e:=headers("evt_test","sub_test",fixtureSecret(),now,[]byte(`{"ok":true}`))
 if e!=nil||h.Get("webhook-timestamp")!="1700000000"||h.Get("X-MCP-Subscription-Id")!="sub_test"{t.Fatal("bad headers",e)}
 // Fixed vector independently computed from the documented HMAC format.
 if value:=h.Get("webhook-signature");value!="v1,KFJ0//PkXl7F76HwSaxKeZm6UlhqfsxvzUIN3ueSVWg="{t.Fatal("independent signature vector mismatch",value)}else{
  decoded,e:=base64.StdEncoding.Strict().DecodeString(strings.TrimPrefix(value,"v1,"))
  if e!=nil||len(decoded)!=32{t.Fatal("invalid HMAC output")}
  h2,e:=headers("evt_test","sub_test",fixtureSecret(),now,[]byte(`{"ok":false}`))
  if e!=nil||h2.Get("webhook-signature")==value{t.Fatal("body not bound to signature")}
 }
}
func TestVerificationAndEventContract(t *testing.T){
 now:=time.Unix(1700000000,0)
 sub:=Subscription{"sub_test","https://example.com/cb",fixtureSecret()}
 sender:=Sender{now:func()time.Time{return now}}
 var captured []byte
 sender.do=func(r *http.Request)(*http.Response,error){
  if r.Method!="POST"||r.URL.Hostname()!="example.com"||r.Header.Get("webhook-signature")==""{t.Fatal("invalid signed request")}
  raw,e:=io.ReadAll(r.Body);if e!=nil{t.Fatal(e)}
  var v map[string]any;if json.Unmarshal(raw,&v)!=nil{t.Fatal("invalid JSON")}
  captured=raw
  reply:="{}"
  if v["type"]=="verification"{b,_:=json.Marshal(map[string]any{"challenge":v["challenge"]});reply=string(b)}
  return &http.Response{StatusCode:200,Body:io.NopCloser(strings.NewReader(reply))},nil
 }
 verified,e:=sender.Verify(context.Background(),sub);if e!=nil{t.Fatal(e)}
 event,e:=NewTaskEvent("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa",now)
 if e!=nil{t.Fatal(e)}
 if e=sender.Send(context.Background(),verified,event,func()bool{return true});e!=nil{t.Fatal(e)}
 var got map[string]any;if json.Unmarshal(captured,&got)!=nil||got["name"]!=EventName{t.Fatal("event shape")}
 data,ok:=got["data"].(map[string]any);if !ok||len(data)!=1||data["task_id"]!=event.Data.TaskID{t.Fatal("unexpected data disclosure")}
 sender.do=func(*http.Request)(*http.Response,error){t.Fatal("revoked task sent");return nil,nil}
 if sender.Send(context.Background(),verified,event,func()bool{return false})==nil{t.Fatal("revoked task accepted")}
 sender.do=func(*http.Request)(*http.Response,error){return &http.Response{StatusCode:200,Body:io.NopCloser(strings.NewReader(`{"challenge":"wrong"}`))},nil}
 if _,e:=sender.Verify(context.Background(),sub);e==nil{t.Fatal("wrong verification accepted")}
 sender.do=func(*http.Request)(*http.Response,error){return &http.Response{StatusCode:302,Body:io.NopCloser(strings.NewReader(""))},nil}
 if _,e:=sender.Verify(context.Background(),sub);e==nil{t.Fatal("redirect accepted")}
 sender.do=func(*http.Request)(*http.Response,error){t.Fatal("unverified event attempted");return nil,nil}
 if sender.Send(context.Background(),nil,event,func()bool{return true})==nil{t.Fatal("unverified accepted")}
 other:=Sender{do:sender.do,now:sender.now}
 if other.Send(context.Background(),verified,event,func()bool{return true})==nil{t.Fatal("foreign sender accepted")}
 now=now.Add(5*time.Minute)
 if sender.Send(context.Background(),verified,event,func()bool{return true})==nil{t.Fatal("expired lease accepted")}
 verified.Revoke()
 if _,ok:=verified.current(&sender);ok{t.Fatal("revocation failed")}
}
