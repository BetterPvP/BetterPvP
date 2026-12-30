#!/usr/bin/env bash
# Prints where the assets tool is, and downloads it first when the folder doesn't have this version yet.
#   assets-tool.sh <folder>
# Needs ASSETS_BUCKET, ASSETS_REGION, ASSETS_AWS_ACCESS_KEY_ID and ASSETS_AWS_SECRET_ACCESS_KEY.
set -euo pipefail
folder=${1:?usage: assets-tool.sh <folder>}
version=${ASSETS_VERSION:-v1.2.0}
tool=$folder/.assets-$version
if [[ ! -x $tool ]]; then
  download=$(mktemp "$folder/.download-XXXXXX")
  trap 'rm -f "$download"' EXIT
  curl -fsS --aws-sigv4 "aws:amz:$ASSETS_REGION:s3" --user "$ASSETS_AWS_ACCESS_KEY_ID:$ASSETS_AWS_SECRET_ACCESS_KEY" \
    -o "$download" "https://$ASSETS_BUCKET.s3.$ASSETS_REGION.amazonaws.com/tools/assets/$version/assets"
  chmod 755 "$download"
  # Written out and moved in whole, so neither a power cut nor another server's start finds half of it
  sync -f "$download"
  mv "$download" "$tool"
fi
echo "$tool"
