"""Public, read-only AbanTether quote connectivity check. No credentials or customer data.
A failure never authorizes substitute pricing. No persistent polling."""
import datetime
import decimal
import json
import urllib.request
import urllib.error
import sys
URL = "https://api.abantether.ir/api/v2/manager/coins"
LIMIT = 8 * 1024 * 1024
class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None
def check():
    req=urllib.request.Request(URL, headers={"Accept":"application/json","Cache-Control":"no-cache, no-store"})
    with urllib.request.build_opener(NoRedirect()).open(req, timeout=12) as res:
        if res.status != 200: raise ValueError("HTTP status")
        age=res.headers.get("Age")
        if age is not None and not 0 <= int(age) <= 120: raise ValueError("stale cache")
        raw=res.read(LIMIT+1)
        if len(raw)>LIMIT: raise ValueError("response size")
    rows=json.loads(raw)["data"]
    matches=[r for r in rows if r.get("symbol")=="USDT"]
    if len(matches)!=1: raise ValueError("ambiguous USDT")
    row=matches[0]
    if row.get("coin_type")!="COIN" or row.get("is_active") is not True or row.get("is_buy_active") is not True: raise ValueError("inactive USDT")
    ask=decimal.Decimal(str(row["price_buy"]));bid=decimal.Decimal(str(row["price_sell"]))
    if not ask.is_finite() or not bid.is_finite() or not 1<=bid<=ask<=1000000000 or ask*100!=(ask*100).to_integral_value() or bid*100!=(bid*100).to_integral_value(): raise ValueError("quote precision or direction")
    print("ABAN_PUBLIC_QUOTE=PASS; observed_utc="+datetime.datetime.now(datetime.timezone.utc).isoformat()+"; ask_toman="+str(ask)+"; bid_toman="+str(bid)+"; four_usdt_toman="+str((ask*4).to_integral_value(rounding=decimal.ROUND_CEILING)))
if __name__=="__main__":
    try: check()
    except Exception as e:
        print("ABAN_PUBLIC_QUOTE=UNAVAILABLE; "+type(e).__name__+(f"; http_status={e.code}" if isinstance(e,urllib.error.HTTPError) else ""))
        sys.exit(1)
