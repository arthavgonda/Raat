#!/bin/sh
# Builds both Lambda packages for arm64 without Docker.
set -eu
cd "$(dirname "$0")"
rm -rf build
mkdir -p build/light build/agent
cp -R src/raat build/light/
rm build/light/raat/agent.py
cp -R src/raat build/agent/
uv pip install -q --target build/agent --python-platform aarch64-manylinux2014 \
  --python-version 3.13 --only-binary :all: -r requirements-agent.txt
# The Lambda runtime already ships boto3; leaving it out halves the package.
rm -rf build/agent/boto3* build/agent/botocore* build/agent/s3transfer* build/agent/bin
find build -name __pycache__ -type d -prune -exec rm -rf {} +
python3 bundle_web.py
du -sh build/light build/agent build/site
