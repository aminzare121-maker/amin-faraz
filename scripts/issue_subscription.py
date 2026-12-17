#!/usr/bin/env python3
"""Offline owner-authorized entitlement signing; NOT payment verification.
Requires an existing RSA issuer key outside this repository. No network or bank access.
The signed receipt ID must come from the owner's independent reconciled payment record.
"""
import argparse, base64, datetime, pathlib, subprocess, sys, uuid
DAY=86400000
def canonical(value):
    parsed=uuid.UUID(value)
    if str(parsed)!=value: raise ValueError("canonical UUID required")
    return value
def issue(args):
    customer=canonical(args.entitlement_id)
    installation=canonical(args.installation_id)
    count=args.days if args.days is not None else args.months
    if count is None or count<1 or args.starts_ms<0: raise ValueError("invalid term")
    daily=args.days is not None
    expires=args.starts_ms+count*(DAY if daily else 30*DAY)
    if expires>9223372036854775807: raise ValueError("term overflow")
    key=pathlib.Path(args.key).resolve()
    if not key.is_file(): raise ValueError("existing owner key required")
    if not args.receipt.strip(): raise ValueError("external reconciled receipt required")
    print("Owner must independently verify actual payment and quoted amount. This utility cannot verify either.",file=sys.stderr)
    print("Receipt reference: "+args.receipt+"\nEntitlement: "+customer+"\nInstallation: "+installation+"\n"+("Project days: " if daily else "30-day terms: ")+str(count),file=sys.stderr)
    print("Type PAYMENT VERIFIED to authorize this exact issuance: ",file=sys.stderr,end="",flush=True)
    if input()!="PAYMENT VERIFIED": raise ValueError("owner declined")
    scope="jarvis-project-v1" if daily else "jarvis-sub-v3"
    body=f"{scope}|{customer}|{args.starts_ms}|{expires}|{installation}".encode("utf-8")
    sig=subprocess.run(["openssl","dgst","-sha256","-sign",str(key)],input=body,stdout=subprocess.PIPE,check=True).stdout
    enc=lambda data:base64.urlsafe_b64encode(data).rstrip(b"=").decode("ascii")
    print(enc(body)+"."+enc(sig))
def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--key",required=True);p.add_argument("--entitlement-id",required=True)
    p.add_argument("--installation-id",required=True);p.add_argument("--starts-ms",required=True,type=int)
    term=p.add_mutually_exclusive_group(required=True);term.add_argument("--months",type=int);term.add_argument("--days",type=int)
    p.add_argument("--receipt",required=True)
    try:issue(p.parse_args())
    except (ValueError,OSError,subprocess.CalledProcessError,EOFError) as exc:
        print("NOT ISSUED: "+type(exc).__name__,file=sys.stderr);sys.exit(1)
if __name__=="__main__":main()
