"""Synthetic MCP peer for actual GeckoView instrumentation, no account or external data."""
import asyncio
import json
import re
from websockets.asyncio.server import serve
from websockets.exceptions import ConnectionClosed

async def peer(ws):
    origin = ws.request.headers.get("Origin", "")
    if ws.request.path != "/?token=" + "a" * 64 or not re.fullmatch(r"moz-extension://[a-z0-9-]{16,64}", origin):
        print("GECKO_PEER_ORIGIN_REJECTED", repr(origin), flush=True)
        await ws.close(code=1008)
        return
    print("GECKO_PEER_ORIGIN=PASS", flush=True)
    try:
        async for raw in ws:
            m = json.loads(raw)
            method = m.get("method")
            if method == "notifications/initialized":
                continue
            if method == "initialize":
                result = {"protocolVersion": "2025-03-26", "capabilities": {"tools": {}}, "serverInfo": {"name": "isolated-peer", "version": "1"}}
            elif method == "tools/list":
                result = {"tools": [{"name": n, "inputSchema": {"type": "object"}} for n in ("echo", "propose_device_action", "read_device_action_result", "read_request", "reply_request")]}
                print("GECKO_PEER_MCP=PASS", flush=True)
            else:
                await ws.close(code=1008)
                return
            await ws.send(json.dumps({"jsonrpc": "2.0", "id": m["id"], "result": result}))
    except ConnectionClosed:
        pass
    finally:
        print("GECKO_PEER_CLOSED", flush=True)

async def main():
    async with serve(peer, "127.0.0.1", 18765, max_size=8192):
        print("GECKO_PEER_READY", flush=True)
        await asyncio.Future()

if __name__ == "__main__":
    asyncio.run(main())
