#!/usr/bin/env bash
# Copy site/ to the VM. The site is plain files, so there is no build step.
#   deploy/deploy.sh [vm]
set -euo pipefail
VM="${1:-douroucouli}"; DEST="exedev@$VM.exe.xyz"; ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SSH="ssh -o StrictHostKeyChecking=accept-new -o UserKnownHostsFile=/dev/null -o LogLevel=ERROR -o ServerAliveInterval=5"
rsync -rtvh --delete -e "$SSH" "$ROOT/site/" "$DEST:/srv/site/"
echo "deployed to https://$VM.exe.xyz"
