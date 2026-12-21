#!/usr/bin/env python3
"""오픈소스·무료 피싱 도메인 목록(OpenPhish free feed)을 받아 앱 내장 스냅샷과 배포용 JSON을 만든다.

- 입력: https://openphish.com/feed.txt (한 줄에 의심 URL 하나, API 키 불필요)
- 출력: app/src/main/assets/phishing.json, docs/phishing.json
- 앱은 이 스냅샷을 내장하고, 하루 한 번 같은 피드에서 직접 갱신한다.
- 호스트 단위로만 저장한다(경로·쿼리·문자 내용은 저장하지 않는다).
"""
import argparse
import datetime
import json
import sys
import urllib.parse
import urllib.request

FEED_URL = "https://openphish.com/feed.txt"
SCHEMA = "brinworks.phishing/1"
SOURCE = "OpenPhish free feed"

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
    if not h:
        return None
    h = h.strip().strip(".").lower()
    if not h or "." not in h or " " in h:
        return None
    if h in SHARED_HOSTING:
        return None
    return h


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default="docs/phishing.json")
    ap.add_argument("--assets", default="app/src/main/assets/phishing.json")
    ap.add_argument("--feed-file", default="", help="이미 받아 둔 피드 텍스트 파일(오프라인 테스트용)")
    args = ap.parse_args()

    if args.feed_file:
        text = open(args.feed_file, encoding="utf-8").read()
    else:
        text = fetch(FEED_URL)
    hosts = sorted({h for h in (host_of(l) for l in text.splitlines()) if h})
    if not hosts:
        print("feed에 유효한 호스트가 없습니다.", file=sys.stderr)
        return 1
    now = datetime.datetime.now(datetime.timezone.utc)
    kst = now.astimezone(datetime.timezone(datetime.timedelta(hours=9)))
    doc = {
        "schema": SCHEMA,
        "version": kst.strftime("%Y.%m.%d"),
        "generated_at": now.strftime("%Y-%m-%dT%H:%M:%SZ"),
        "source": SOURCE,
        "source_url": FEED_URL,
        "license": "OpenPhish community feed (free public feed, no API key)",
        "count": len(hosts),
        "hosts": hosts,
    }
    payload = json.dumps(doc, ensure_ascii=False, separators=(",", ":"))
    for path in (args.out, args.assets):
        if path:
            with open(path, "w", encoding="utf-8") as f:
                f.write(payload)
    print(f"phishing hosts: {len(hosts)} -> {args.out}, {args.assets}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
