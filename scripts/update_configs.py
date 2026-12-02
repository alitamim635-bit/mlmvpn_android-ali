#!/usr/bin/env python3
"""Mlmvpn ali - config aggregator."""
import base64, html, json, re, socket, sys, time, urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from urllib.parse import urlparse

ROOT = Path(__file__).resolve().parent.parent
SOURCES = ROOT / "configs" / "sources.txt"
OUT_B64 = ROOT / "configs" / "sub.txt"
OUT_PLAIN = ROOT / "configs" / "sub_plain.txt"
KEEP = 100
TIMEOUT = 3.0
WORKERS = 64
SCHEMES = ("vmess://", "vless://", "trojan://", "ss://")


def b64decode(s):
    s = s.strip().replace("-", "+").replace("_", "/")
    return base64.b64decode(s + "=" * (-len(s) % 4))


def fetch(url):
    req = urllib.request.Request(url, headers={"User-Agent": "mlmvpn-aggregator/1.0"})
    with urllib.request.urlopen(req, timeout=20) as r:
        return r.read().decode("utf-8", "ignore")


def extract(text):
    # Telegram public preview pages wrap message text in HTML. Decode entities
    # first, then collect complete share links from both plain feeds and HTML.
    text = html.unescape(text)
    found = re.findall(r"(?:vmess|vless|trojan|ss)://[^\\s<>\\\"']+", text)
    if found:
        return [link.rstrip("),.;]}") for link in found]
    try:
        decoded = b64decode(text).decode("utf-8", "ignore")
    except Exception:
        return []
    return [line.strip() for line in decoded.splitlines()
            if line.strip().startswith(SCHEMES)]


def host_port(link):
    try:
        if link.startswith("vmess://"):
            d = json.loads(b64decode(link[8:]))
            return str(d["add"]), int(d["port"])
        if link.startswith("ss://"):
            body = link[5:].split("#")[0].split("?")[0]
            if "@" not in body:
                body = b64decode(body).decode()
            tail = body.rsplit("@", 1)[1]
            host, port = tail.rsplit(":", 1)
            return host.strip("[]"), int(port.split("/")[0])
        u = urlparse(link)
        if u.hostname and u.port:
            return u.hostname, u.port
    except Exception:
        pass
    return None


def latency(link):
    hp = host_port(link)
    if not hp:
        return None
    t = time.time()
    try:
        with socket.create_connection(hp, timeout=TIMEOUT):
            return (time.time() - t) * 1000
    except Exception:
        return None


def main():
    urls = [l.strip() for l in SOURCES.read_text().splitlines()
            if l.strip() and not l.startswith("#")]
    links, seen = [], set()
    for u in urls:
        try:
            for c in extract(fetch(u)):
                key = c.split("#")[0]
                if host_port(c) and key not in seen:
                    seen.add(key)
                    links.append(c)
        except Exception as e:
            print(f"[skip] {u}: {e}", file=sys.stderr)
    print(f"collected {len(links)} unique configs")
    if not links:
        print("nothing collected, keeping old files")
        return 0

    with ThreadPoolExecutor(WORKERS) as ex:
        results = list(ex.map(latency, links))
    alive = sorted(((ms, l) for ms, l in zip(results, links) if ms is not None))
    best = [l for _, l in alive[:KEEP]]
    print(f"{len(alive)} alive, keeping {len(best)}")
    if not best:
        return 0

    plain = "\n".join(best) + "\n"
    OUT_PLAIN.write_text(plain)
    OUT_B64.write_text(base64.b64encode(plain.encode()).decode())
    return 0


if __name__ == "__main__":
    sys.exit(main())