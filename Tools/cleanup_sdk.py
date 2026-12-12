import os
import shutil
from pathlib import Path

# Cấu hình đường dẫn
PLUGIN_ASSETS_DIR = Path("TMessagesProj/src/plugin/assets/plugins_pysdk")

def remove_sdk_files():
    """Loại bỏ các file SDK được tải xuống trước đó khỏi thư mục assets."""
    for file_name in ["sdk-arm64-v8a.zip", "sdk-armeabi-v7a.zip"]:
        file_path = PLUGIN_ASSETS_DIR / file_name
        if file_path.exists():
            print(f"Removing {file_path}")
            file_path.unlink()
        else:
            print(f"{file_path} does not exist, skipping.")

if __name__ == "__main__":
    remove_sdk_files()
