import os
import sys
import shutil
import urllib.request
import urllib.error
from pathlib import Path
import time

# Configuração similar ao download_analyzer
REPO = "exteraSquad/plugins-pysdk-builds"
NETWORK_TIMEOUT_SECONDS = 30
NETWORK_RETRIES = 3
NETWORK_RETRY_DELAY_SECONDS = 2

def log(message):
    print(f"[Plugin-SDK-Downloader]: {message}", flush=True)

def get_latest_release():
    # Simplificado para pegar a última release que contém os zips necessários
    # URL para buscar releases: https://api.github.com/repos/exteraSquad/plugins-pysdk-builds/releases/latest
    # Como já vimos que a última release contém os zips, podemos usar a lógica do download_analyzer
    # Mas para este script, vamos buscar diretamente a última release.
    url = f"https://api.github.com/repos/{REPO}/releases/latest"
    request = urllib.request.Request(url, headers={"Accept": "application/vnd.github+json", "User-Agent": "hihigram-build-helper"})
    import json
    with urllib.request.urlopen(request) as response:
        return json.load(response)

def download_sdk(abi, output_path):
    release = get_latest_release()
    # Nome do asset para arm64-v8a: sdk-beta-arm64-v8a.zip
    # Nome do asset para armeabi-v7a: sdk-beta-armeabi-v7a.zip
    asset_name = f"sdk-beta-{abi}.zip"
    asset = next((a for a in release.get("assets", []) if a.get("name") == asset_name), None)
    if not asset:
        raise Exception(f"Asset {asset_name} not found in release {release.get('tag_name')}")
    
    url = asset.get("browser_download_url")
    log(f"Downloading {asset_name} from {url}")
    
    with urllib.request.urlopen(url) as response, open(output_path, "wb") as fw:
        shutil.copyfileobj(response, fw)
    log(f"Downloaded to {output_path}")

def main():
    if len(sys.argv) != 3:
        raise SystemExit("usage: download_sdk.py <abi> <output_dir>")
    abi, output_dir = sys.argv[1], Path(sys.argv[2])
    output_dir.mkdir(parents=True, exist_ok=True)
    download_sdk(abi, output_dir / f"sdk-{abi}.zip")

if __name__ == "__main__":
    main()
