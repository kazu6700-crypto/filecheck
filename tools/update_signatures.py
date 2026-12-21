#!/usr/bin/env python3
"""signatures.json 생성기.

무료 공개 SHA-256 해시 피드 두 곳에서 목록을 받아 schema brinworks.signatures/1 JSON으로 만든다.
- malicious-hash (romainmarcoux): MIT 라이선스. abuse.ch MalwareBazaar·URLhaus, AlienVault OTX 집계. 매시간 갱신.
- TweetFeed SHA-256 blocklist: CC0-1.0. 최근 30일 창. 15분마다 갱신, API 키 불필요.

GitHub Actions에서 매일 실행된다. 사람 정보·파일 내용은 다루지 않는다.
"""
import argparse
import datetime
import json
import os
import re
import sys
import urllib.request

FEEDS = [
    {
        "name": "malicious-hash (romainmarcoux) — MalwareBazaar·URLhaus·AlienVault OTX 집계",
        "url": "https://raw.githubusercontent.com/romainmarcoux/malicious-hash/main/full-hash-sha256-aa.txt",
        "page": "https://github.com/romainmarcoux/malicious-hash",
        "license": "MIT",
    },
    {
        "name": "TweetFeed SHA-256 blocklist (최근 30일)",
        "url": "https://api.tweetfeed.live/v1/blocklist/sha256.txt",
        "page": "https://tweetfeed.live/feeds/",
        "license": "CC0-1.0",
    },
]

HEX64 = re.compile(r"^[0-9a-f]{64}$")
UA = "brinworks-filecheck-signature-updater/1.0 (+https://github.com/kazu6700-crypto/filecheck)"


def fetch(url, timeout=90):
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    with urllib.request.urlopen(req, timeout=timeout) as r:
        return r.read().decode("utf-8", errors="replace")


def parse_hashes(text):
    out = []
    for line in text.splitlines():
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        token = line.split(",")[0].split()[0].strip().lower()
        if HEX64.match(token):
            out.append(token)
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default="docs/signatures.json")
    ap.add_argument("--assets", default="", help="앱 assets로 복사할 경로(선택)")
    ap.add_argument("--min-count", type=int, default=1000)
    ap.add_argument("--max-count", type=int, default=200000)
    args = ap.parse_args()

    seen = set()
    ordered = []
    used = []
    feed_counts = {}
    for feed in FEEDS:
        try:
            text = fetch(feed["url"])
            hashes = parse_hashes(text)
        except Exception as e:  # 피드 하나가 죽어도 나머지로 계속
            print(f"[warn] feed failed: {feed['name']}: {e}", file=sys.stderr)
            continue
        if not hashes:
            print(f"[warn] feed returned no hashes: {feed['name']}", file=sys.stderr)
            continue
        added = 0
        for h in hashes:
            if h not in seen:
                seen.add(h)
                ordered.append(h)
                added += 1
        feed_counts[feed["name"]] = len(hashes)
        used.append({"name": feed["name"], "url": feed["page"], "license": feed["license"], "feed_url": feed["url"]})
        print(f"[ok] {feed['name']}: {len(hashes)} hashes, +{added} new")

    if not ordered:
        print("[error] no hashes fetched; keeping previous list", file=sys.stderr)
        sys.exit(1)

    prev = None
    if os.path.exists(args.out):
        try:
            with open(args.out, encoding="utf-8") as f:
                prev = json.load(f)
        except Exception:
            prev = None
    if isinstance(prev, dict) and isinstance(prev.get("count"), int):
        floor = max(args.min_count, prev["count"] // 2)
        if len(ordered) < floor:
            print(f"[error] new count {len(ordered)} < floor {floor} (prev {prev['count']}); keeping previous list", file=sys.stderr)
            sys.exit(2)

    if len(ordered) < args.min_count:
        print(f"[error] too few hashes: {len(ordered)} < {args.min_count}", file=sys.stderr)
        sys.exit(2)
    limited = len(ordered) > args.max_count
    ordered = ordered[: args.max_count]

    now = datetime.datetime.now(datetime.timezone.utc).replace(microsecond=0)
    doc = {
        "schema": "brinworks.signatures/1",
        "version": now.strftime("%Y.%m.%d"),
        "generated_at": now.strftime("%Y-%m-%dT%H:%M:%SZ"),
        "count": len(ordered),
        "hash_algorithm": "sha256",
        "scope": "full_file",
        "truncated": limited,
        "sha256": ordered,
        "sources": used,
        "feed_counts": feed_counts,
        "rules": {
            "match": "full_file_sha256_in_list",
            "ui_label": "알려진 위협 목록과 일치",
            "note": "목록 일치는 알려진 표본과 해시가 같다는 뜻입니다. 목록에 없다고 안전한 것은 아니며 미탐 가능이 있습니다.",
        },
        "notice": "Hash values only. No file content, path, or user data is collected by the app.",
    }
    text = json.dumps(doc, ensure_ascii=False, separators=(",", ":"))

    os.makedirs(os.path.dirname(os.path.abspath(args.out)), exist_ok=True)
    tmp = args.out + ".tmp"
    with open(tmp, "w", encoding="utf-8") as f:
        f.write(text)
    os.replace(tmp, args.out)
    print(f"[done] wrote {args.out}: count={len(ordered)}, bytes={len(text.encode('utf-8'))}")

    if args.assets:
        os.makedirs(os.path.dirname(os.path.abspath(args.assets)), exist_ok=True)
        with open(args.assets, "w", encoding="utf-8") as f:
            f.write(text)
        print(f"[done] wrote {args.assets}")


if __name__ == "__main__":
    main()
