#!/usr/bin/env python3
"""오픈소스·무료 피싱 도메인 목록을 받아 앱 내장 스냅샷과 배포용 JSON을 만든다.

무료 공개 소스(키 필요 없음)를 합쳐 도메인(호스트)만 저장한다.
- OpenPhish free feed: 한 줄에 의심 URL 하나 → 호스트만 뽑는다.
- URLhaus malicious domains (malware-filter 배포 미러, URLhaus 데이터 CC0): 한 줄에 도메인/주소 하나.
- Phishing Domains Blocklist (malware-filter 배포 미러: OpenPhish·PhishTank·IPThreat, 필터 CC BY-SA 4.0).

출력: app/src/main/assets/phishing.json, docs/phishing.json (schema brinworks.phishing/1)
앱은 이 스냅샷을 내장하고, 하루 한 번 GitHub Pages 미러(이 JSON)를 받아 갱신한다.
호스트 단위로만 저장한다(경로·쿼리·문자 내용은 저장하지 않는다).
"""
import argparse
import datetime
import json
import os
import sys
import urllib.parse
import urllib.request

SCHEMA = "brinworks.phishing/1"

# (key, 이름, 출처 페이지, 라이선스, 피드 URL, 형식)  형식: "url" = 한 줄 URL, "domain" = 한 줄 도메인
SOURCES = [
    {
        "key": "openphish",
        "name": "OpenPhish free feed",
        "url": "https://openphish.com/feed.txt",
        "license": "OpenPhish community feed (free public feed, no API key)",
        "feed_url": "https://openphish.com/feed.txt",
        "format": "url",
    },
    {
        "key": "urlhaus",
        "name": "URLhaus malicious domains (malware-filter mirror)",
        "url": "https://gitlab.com/malware-filter/urlhaus-filter",
        "license": "CC0-1.0 (URLhaus data) · CC0-1.0/MIT (malware-filter)",
        "feed_url": "https://malware-filter.gitlab.io/malware-filter/urlhaus-filter-domains.txt",
        "format": "domain",
    },
    {
        "key": "phishing-filter",
        "name": "Phishing Domains Blocklist (malware-filter: OpenPhish · PhishTank · IPThreat)",
        "url": "https://gitlab.com/malware-filter/phishing-filter",
        "license": "CC BY-SA 4.0 (malware-filter filter)",
        "feed_url": "https://malware-filter.gitlab.io/malware-filter/phishing-filter-domains.txt",
        "format": "domain",
    },
]

# 공동 호스팅 최상위 도메인. 피드에 이 이름만 단독으로 있으면 오탐 방지를 위해 버린다.
SHARED_HOSTING = {
    "pages.dev", "vercel.app", "web.app", "firebaseapp.com", "workers.dev", "github.io",
    "blogspot.com", "weebly.com", "wixsite.com", "netlify.app", "r2.dev", "glitch.me",
    "repl.co", "herokuapp.com", "azurewebsites.net", "000webhostapp.com", "cloudfront.net",
    "amazonaws.com", "duckdns.org", "cpanel.site", "sharepoint.com", "docs.google.com",
    "sites.google.com", "forms.gle", "onedrive.live.com",
}


def fetch(url: str, timeout: int = 30) -> str:
    req = urllib.request.Request(url, headers={"User-Agent": "brinworks-filecheck/2.0", "Accept": "*/*"})
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        if resp.status != 200:
            raise RuntimeError(f"HTTP {resp.status}")
        return resp.read().decode("utf-8", errors="replace")


def is_ipv4(h: str) -> bool:
    parts = h.split(".")
    if len(parts) != 4:
        return False
    return all(p.isdigit() and len(p) <= 3 and 0 <= int(p) <= 255 for p in parts)


def clean_host(h: str):
    h = (h or "").strip().strip(".").lower()
    if not h or "." not in h or " " in h or "/" in h:
        return None
    # V8.0: 앱의 LinkGuard가 IP 호스트 링크도 호스트·경로로 다룬다(http://203.0.113.10/login).
    # 올바른 IPv4만 받고, 숫자만 있는 그 밖의 호스트(버전 문자열 등)는 버린다.
    if not any(ch.isalpha() for ch in h) and not is_ipv4(h):
        return None
    if h in SHARED_HOSTING:
        return None
    return h


def host_of(line: str):
    s = line.strip()
    if not s or s.startswith("#"):
        return None
    if "://" not in s:
        s = "http://" + s
    try:
        h = urllib.parse.urlparse(s).hostname
    except Exception:
        return None
    return clean_host(h or "")


def domain_of(line: str):
    s = line.strip()
    if not s or s.startswith("#") or s.startswith("!"):
        return None
    # 방화벽 목록 형식(0.0.0.0 domain)이나 와일드카드 접두도 받아 준다.
    parts = s.split()
    token = parts[-1] if len(parts) > 1 else parts[0]
    token = token.lstrip("*.")
    return clean_host(token)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default="docs/phishing.json")
    ap.add_argument("--assets", default="app/src/main/assets/phishing.json")
    ap.add_argument("--feed-file", default="", help="이미 받아 둔 OpenPhish 피드 텍스트 파일(오프라인 테스트용)")
    args = ap.parse_args()

    hosts = set()
    used_sources = []
    source_counts = {}
    for src in SOURCES:
        try:
            if src["key"] == "openphish" and args.feed_file:
                text = open(args.feed_file, encoding="utf-8").read()
            else:
                text = fetch(src["feed_url"])
        except Exception as e:
            print(f"[warn] source failed: {src['name']}: {e}", file=sys.stderr)
            continue
        parse = host_of if src["format"] == "url" else domain_of
        got = {h for h in (parse(l) for l in text.splitlines()) if h}
        if not got:
            print(f"[warn] source returned no hosts: {src['name']}", file=sys.stderr)
            continue
        source_counts[src["key"]] = len(got)
        hosts |= got
        used_sources.append({
            "name": src["name"],
            "url": src["url"],
            "license": src["license"],
            "feed_url": src["feed_url"],
        })
        print(f"[ok] {src['name']}: {len(got)} hosts, total {len(hosts)}")

    if not hosts:
        print("feed에 유효한 호스트가 없습니다.", file=sys.stderr)
        return 1

    # 직전 목록의 절반 아래로 줄면 사고로 보고 쓰지 않는다.
    if os.path.exists(args.out):
        try:
            prev = json.load(open(args.out, encoding="utf-8"))
            prev_count = prev.get("count") if isinstance(prev, dict) else None
            if isinstance(prev_count, int) and len(hosts) < max(250, prev_count // 2):
                print(f"[error] new host count {len(hosts)} < floor (prev {prev_count}); keeping previous list", file=sys.stderr)
                return 2
        except Exception:
            pass

    now = datetime.datetime.now(datetime.timezone.utc)
    kst = now.astimezone(datetime.timezone(datetime.timedelta(hours=9)))
    doc = {
        "schema": SCHEMA,
        "version": kst.strftime("%Y.%m.%d"),
        "generated_at": now.strftime("%Y-%m-%dT%H:%M:%SZ"),
        "source": " + ".join(s["name"] for s in used_sources),
        "source_url": SOURCES[0]["url"],
        "license": " · ".join(s["license"] for s in used_sources),
        "count": len(hosts),
        "hosts": sorted(hosts),
        "sources": used_sources,
        "source_counts": source_counts,
    }
    payload = json.dumps(doc, ensure_ascii=False, separators=(",", ":"))
    for path in (args.out, args.assets):
        if path:
            os.makedirs(os.path.dirname(os.path.abspath(path)), exist_ok=True)
            tmp = path + ".tmp"
            with open(tmp, "w", encoding="utf-8") as f:
                f.write(payload)
            os.replace(tmp, path)
    print(f"phishing hosts: {len(hosts)}, bytes={len(payload.encode('utf-8'))} -> {args.out}, {args.assets}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
