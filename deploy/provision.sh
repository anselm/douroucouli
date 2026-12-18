#!/usr/bin/env bash
# Prepare an exe.dev VM to serve the static site: a systemd unit running Python's
# built-in file server on port 8000 over /srv/site. Nothing to install or build.
#   deploy/provision.sh [vm]
set -euo pipefail
VM="${1:-douroucouli}"; DEST="exedev@$VM.exe.xyz"
SSH="ssh -o StrictHostKeyChecking=accept-new -o UserKnownHostsFile=/dev/null -o LogLevel=ERROR -o ServerAliveInterval=5"
$SSH "$DEST" 'sudo mkdir -p /srv/site && sudo chown -R exedev:exedev /srv && command -v rsync >/dev/null || sudo apt-get install -y -q rsync'
$SSH "$DEST" 'sudo tee /etc/systemd/system/site.service >/dev/null' <<'UNIT'
[Unit]
Description=Douroucouli static site
After=network-online.target
StartLimitIntervalSec=0
[Service]
User=exedev
ExecStart=/usr/bin/python3 -m http.server 8000 --directory /srv/site
Restart=always
RestartSec=2
[Install]
WantedBy=multi-user.target
UNIT
$SSH "$DEST" 'sudo systemctl daemon-reload && sudo systemctl enable --now site'
echo "provisioned $VM"
