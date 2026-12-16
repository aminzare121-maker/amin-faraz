package main
import ("context";"strings";"testing";"time")
func TestReview(t *testing.T){
 if !valid(Config{ID:"tunnel_"+strings.Repeat("a",32),Key:"not-a-real-test-key"}) {t.Fatal("valid format")}
 if valid(Config{ID:"wrong",Key:"not-a-real-test-key"})||valid(Config{ID:"tunnel_"+strings.Repeat("a",32),Key:"short"}){t.Fatal("accepted invalid")}
 _,r,e:=echo(context.Background(),nil,EchoArgs{"امین"});if e!=nil||r.Message!="امین"{t.Fatal("echo")}
 if _,_,e=echo(context.Background(),nil,EchoArgs{strings.Repeat("a",257)});e==nil{t.Fatal("limit")}
}

func TestTunnelDuration(t *testing.T){
 for _,n:=range []int{0,10,1440,-1,11,1441}{
  d,ok:=tunnelDuration(n)
  switch n{case 0,10:if !ok||d!=10*time.Minute{t.Fatal(n,d,ok)};case 1440:if !ok||d!=24*time.Hour{t.Fatal(n,d,ok)};default:if ok{t.Fatal("invalid duration",n)}}
 }
}

func TestLocalModeDuration(t *testing.T){
 for _,n:=range []int{0,10,1440,-1,11,1441}{
  c:=Config{Mode:"local_ws",Key:strings.Repeat("a",64),Minutes:n}
  want:=n==10||n==1440
  if validMode(c)!=want{t.Fatal("local duration",n)}
  c.ID="tunnel_"+strings.Repeat("b",32)
  if validMode(c){t.Fatal("local route accepted nonempty ID",n)}
  c.ID="";c.Key="bad"
  if validMode(c){t.Fatal("local route accepted bad key",n)}
 }
}
