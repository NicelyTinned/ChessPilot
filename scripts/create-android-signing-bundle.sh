#!/usr/bin/env bash
set -euo pipefail

# Generate one durable upload key and a single JSON value for the GitHub secret.
# Requires: OpenSSL, JDK keytool, Python 3, and GitHub CLI only for optional upload.

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUTPUT_DIR="${1:-$ROOT_DIR/signing}"
KEY_ALIAS="chesspilot-upload"
KEYSTORE="$OUTPUT_DIR/chesspilot-upload-key.p12"
BUNDLE="$OUTPUT_DIR/android-signing-bundle.json"

mkdir -p "$OUTPUT_DIR"
chmod 700 "$OUTPUT_DIR"
if [[ -e "$KEYSTORE" || -e "$BUNDLE" ]]; then
  echo "Refusing to overwrite existing signing material in: $OUTPUT_DIR" >&2
  echo "Back it up or choose a new output directory." >&2
  exit 1
fi

command -v openssl >/dev/null || { echo "openssl is required" >&2; exit 1; }
command -v keytool >/dev/null || { echo "keytool from a JDK is required" >&2; exit 1; }
command -v python3 >/dev/null || { echo "python3 is required" >&2; exit 1; }

PASSWORD="$(openssl rand -base64 36 | tr -d '\n')"
umask 077
keytool -genkeypair -v \
  -keystore "$KEYSTORE" \
  -storetype PKCS12 \
  -storepass "$PASSWORD" \
  -keypass "$PASSWORD" \
  -alias "$KEY_ALIAS" \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -dname "CN=ChessPilot Upload, OU=Android, O=ChessPilot, C=PH"

KEYSTORE_BASE64="$(base64 < "$KEYSTORE" | tr -d '\n')" \
SIGNING_PASSWORD="$PASSWORD" \
python3 - "$BUNDLE" <<'PY'
import json
import os
import sys
from pathlib import Path

payload = {
    "keystoreBase64": os.environ["KEYSTORE_BASE64"],
    "password": os.environ["SIGNING_PASSWORD"],
}
path = Path(sys.argv[1])
path.write_text(json.dumps(payload, separators=(",", ":")), encoding="utf-8")
path.chmod(0o600)
PY

chmod 600 "$KEYSTORE" "$BUNDLE"
echo
echo "Created private signing files:"
echo "  Keystore: $KEYSTORE"
echo "  Secret bundle: $BUNDLE"
echo
echo "Add the single GitHub Actions repository secret with:"
echo "  gh secret set ANDROID_SIGNING_BUNDLE < \"$BUNDLE\""
echo
echo "Back up BOTH files securely. Never commit or upload them to a public location."
