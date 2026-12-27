#!/usr/bin/env python3
"""signatures.json 생성기.

무료 공개 SHA-256 해시 피드에서 목록을 받아 schema brinworks.signatures/1 JSON으로 만든다.
- malicious-hash (romainmarcoux): MIT 라이선스. abuse.ch MalwareBazaar·URLhaus, AlienVault OTX 집계.
  해시가 131,072개를 넘으면 full-hash-sha256-aa.txt, -ab.txt … 로 나뉘어 올라오므로
  aa부터 차례대로 받아 마지막(404)까지 모두 합친다. (README: "Each file must be implemented")
- blackpot.io threat feed: CC0-1.0. 허니팟이 최근 30일에 확인한 악성코드 SHA-256.
- TweetFeed SHA-256 blocklist: CC0-1.0. 최근 30일 창. 15분마다 갱신, API 키 불필요.

abuse.ch 공식 API·내보내기(MalwareBazaar·URLhaus·ThreatFox)와 ClamAV 서명 DB는
무료 Auth-Key 또는 freshclam 클라이언트가 필요해 여기서는 쓰지 않는다.
GitHub Actions에서 매일 실행된다. 사람 정보·파일 내용은 다루지 않는다.
"""
import argparse
import datetime
import json
import os
import re
import sys
import time
import urllib.error
import urllib.request

FEEDS = [
    {
        "name": "malicious-hash (romainmarcoux) — MalwareBazaar·URLhaus·AlienVault OTX 집계",
        "page": "https://github.com/romainmarcoux/malicious-hash",
        "license": "MIT",
        # aa, ab, ac … 2글자 부품. 없는 부품(404)에서 멈춘다.
        "url_pattern": "https://raw.githubusercontent.com/romainmarcoux/malicious-hash/main/full-hash-sha256-{part}.txt",
    },
    {
        "name": "blackpot.io threat feed — 허니팟 확인 악성코드 SHA-256 (최근 30일)",
        "page": "https://blackpot.io/threat-feed",
        "license": "CC0-1.0",
        "urls": ["https://blackpot.io/threat-feed/hashes.txt"],
    },
    {
        "name": "TweetFeed SHA-256 blocklist (최근 30일)",
        "page": "https://tweetfeed.live/feeds/",
        "license": "CC0-1.0",
        "urls": ["https://api.tweetfeed.live/v1/blocklist/sha256.txt"],
    },
]

HEX64 = re.compile(r"^[0-9a-f]{64}$")
UA = "brinworks-filecheck-signature-updater/1.0 (+https://github.com/kazu6700-crypto/filecheck)"
MAX_PARTS = 26 * 26


class PartNotFound(Exception):
    """다음 부품 파일이 없다(404). 다부품 피드의 끝."""


def fetch(url, timeout=90, attempts=3):
    """일시적인 5xx·429·네트워크 오류는 짧게 쉬었다 다시 시도한다.

    404는 다부품 피드의 끝(PartNotFound)이라 재시도하지 않는다.
    3번 모두 실패하면 마지막 오류를 올려, 상위에서 그 피드만 건너뛰게 한다.
    """
    last = None
    for i in range(attempts):
        req = urllib.request.Request(url, headers={"User-Agent": UA})
        try:
            with urllib.request.urlopen(req, timeout=timeout) as r:
                return r.read().decode("utf-8", errors="replace")
        except urllib.error.HTTPError as e:
            if e.code == 404:
                raise PartNotFound(url)
            if e.code < 500 and e.code != 429:
                raise
            last = e
        except Exception as e:  # 타임아웃·연결 오류
            last = e
        if i + 1 < attempts:
            time.sleep(1.5 * (i + 1))
    raise last


def part_suffixes():
    for i in range(MAX_PARTS):
        yield chr(ord("a") + i // 26) + chr(ord("a") + i % 26)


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
    # 최소 건수는 테스트(V69ContentTest)와 같은 계약이다. 단일 피드가 일시 장애(503)여도
    # malicious-hash 같은 주 피드 하나만으로는 넘어가지만, 절반 이하로 무너진 목록은 쓰지 않는다.
    ap.add_argument("--min-count", type=int, default=100000)
    ap.add_argument("--max-count", type=int, default=400000)
    args = ap.parse_args()

    seen = set()
    ordered = []
    used = []
    feed_counts = {}
    for feed in FEEDS:
        if "url_pattern" in feed:
            targets = (feed["url_pattern"].format(part=p) for p in part_suffixes())
            multipart = True
        else:
            targets = iter(feed["urls"])
            multipart = False
        total = 0
        added = 0
        parts_ok = 0
        first_url = None
        if "url_pattern" in feed:
            first_url = feed["url_pattern"].format(part="aa")
        else:
            first_url = feed["urls"][0]
        for url in targets:
            try:
                text = fetch(url)
            except PartNotFound:
                break
            except Exception as e:  # 피드 하나가 죽어도 나머지로 계속
                print(f"[warn] feed failed: {feed['name']}: {url}: {e}", file=sys.stderr)
                break
            hashes = parse_hashes(text)
            if not hashes:
                print(f"[warn] feed returned no hashes: {feed['name']}: {url}", file=sys.stderr)
                if multipart:
                    continue
                break
            parts_ok += 1
            total += len(hashes)
            for h in hashes:
                if h not in seen:
                    seen.add(h)
                    ordered.append(h)
                    added += 1
            if not multipart:
                break
        if total == 0:
            continue
        feed_counts[feed["name"]] = total
        used.append({
            "name": feed["name"],
            "url": feed["page"],
            "license": feed["license"],
            "feed_url": first_url,
        })
        suffix = f", {parts_ok} parts" if multipart else ""
        print(f"[ok] {feed['name']}: {total} hashes{suffix}, +{added} new")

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
