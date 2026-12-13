#!/usr/bin/env python3
"""Collect public release metadata; changes are signals for review, not proof of incompatibility."""
import datetime as dt
import json
import os
import re
import subprocess
import sys
import urllib.request
from pathlib import Path

def get(url):
    headers = {"User-Agent": "EnderLink-ProtocolWatch", "Accept": "application/json"}
    if url.startswith("https://api.github.com/") and os.getenv("GH_TOKEN"):
        headers["Authorization"] = "Bearer " + os.environ["GH_TOKEN"]
    with urllib.request.urlopen(urllib.request.Request(url, headers=headers), timeout=30) as response:
        data = response.read(8_000_001)
    if len(data) > 8_000_000:
        raise ValueError("response too large")
    return json.loads(data)

def release(repo):
    return get("https://api.github.com/repos/" + repo + "/releases/latest")["tag_name"]

def java():
    return get("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json")["latest"]["release"]

def bedrock():
    # Official Mojang release notes; newest numbered stable Bedrock article, not a preview.
    url = "https://feedback.minecraft.net/api/v2/help_center/en-us/sections/360001186971/articles.json?sort_by=created_at&sort_order=desc"
    versions = []
    for article in get(url)["articles"]:
        title = article["title"]
        if re.search(r"preview|beta", title, re.I):
            continue
        match = re.search(r"Bedrock(?: Edition)?\s*[-: ]*\s*(\d+(?:\.\d+)+)", title, re.I)
        if match:
            versions.append(match.group(1))
    if not versions:
        raise ValueError("no matching Bedrock release notes")
    return max(versions, key=lambda s: tuple(map(int, s.split("."))))

def docs():
    releases = get("https://api.github.com/repos/Mojang/bedrock-protocol-docs/releases?per_page=30")
    tags = [r["tag_name"] for r in releases if not r["draft"] and re.fullmatch(r"v?\d+\.\d+\.\d+", r["tag_name"])]
    return max(tags, key=lambda s: tuple(map(int, s.lstrip("v").split("."))))

def geyser(project):
    data = get("https://download.geysermc.org/v2/projects/" + project + "/versions/latest/builds/latest")
    return str(data["version"]) + "-b" + str(data["build"])

def issue(title, body):
    # Deduplicate across open and closed issues; do not interpolate external text into shell.
    repo = os.environ["GITHUB_REPOSITORY"]
    matches = json.loads(subprocess.check_output(["gh", "issue", "list", "-R", repo, "--state", "all", "--search", title + " in:title", "--json", "title", "--limit", "100"], text=True))
    if not any(i["title"] == title for i in matches):
        subprocess.run(["gh", "issue", "create", "-R", repo, "--title", title, "--body", body], check=True)

def main():
    oldfile, findingsfile, output = map(Path, sys.argv[1:4])
    old = json.loads(oldfile.read_text()) if oldfile.exists() else {}
    old_sources = old.get("sources", {})
    sources = {}
    errors = []
    for name, fetch in [
        ("java", java), ("bedrock", bedrock), ("bedrock_schema", docs),
        ("nethernetproxy", lambda: release("FlowLabsWorks/NetherNetProxy")),
        ("geyser", lambda: geyser("geyser")), ("floodgate", lambda: geyser("floodgate")),
        ("viaversion", lambda: release("ViaVersion/ViaVersion"))
    ]:
        previous = old_sources.get(name, {}).get("value")
        try:
            value = fetch()
            if not isinstance(value, str) or not re.fullmatch(r"[A-Za-z0-9._+\-]{1,100}", value):
                raise ValueError("unexpected version format")
            sources[name] = {"value": value, "ok": True}
            if previous and previous != value:
                issue("[Protocol Watch] " + name + " " + value, "Versão observada anteriormente: " + previous + "\nNova versão observada: " + value + "\nRevisar compatibilidade. Este aviso não confirma incompatibilidade nem autoriza publicação automática.")
        except Exception as exc:
            sources[name] = {"value": previous or "", "ok": False}
            errors.append(name + ": " + str(exc))
    scan = "inconclusivo"
    if findingsfile.exists():
        findings = json.loads(findingsfile.read_text()) or []
        if not isinstance(findings, list):
            raise ValueError("invalid protocolwatch output")
        scan = "alteracoes_detectadas" if findings else "sem_alteracoes_detectadas"
        for f in findings:
            issue("[Protocol Watch] " + f["title"], f["body"] + "\n\nRevisar no EnderLink; resultado não substitui testes físicos.")
    else:
        errors.append("protocolwatch: comparação indisponível")
    if sources["nethernetproxy"]["ok"] and sources["nethernetproxy"]["value"] != "v0.2.1":
        issue("[Protocol Watch] motor " + sources["nethernetproxy"]["value"], "Motor fixado no EnderLink: v0.2.1. Revisar upstream, adaptar patches e testar antes de atualizar.")
    result = {"schema": 1, "checked_at": dt.datetime.now(dt.timezone.utc).isoformat(timespec="seconds"), "sources": sources, "packet_scan": scan, "errors": errors}
    output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n")
    for error in errors:
        print("Source unavailable:", error, file=sys.stderr)
if __name__ == "__main__":
    main()
