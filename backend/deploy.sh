#!/bin/sh
# ./deploy.sh [alert-email]     Deploys Raat and points the Android app at it.
# EMAIL_CODES=on ./deploy.sh    Also asks volunteers and NGOs to confirm their email with a code. Remembered;
#                               EMAIL_CODES=off stops it.
set -eu
cd "$(dirname "$0")"
REGION=${REGION:-us-east-1}
STACK=raat
export AWS_PAGER=""
ACCOUNT=$(aws sts get-caller-identity --query Account --output text)
ARTIFACTS="raat-artifacts-$ACCOUNT-$REGION"
echo "Deploying to account $ACCOUNT in $REGION"

# Cheapest first: the first model this account can use judges the reports. MODELS="..." picks others.
# Prices per million tokens in/out: Nova Micro $0.035/$0.14, Nova Lite $0.06/$0.24,
# Claude Haiku 5.5 $0.10/$0.50, Claude Haiku 4.5 $1/$5.
for CANDIDATE in ${MODELS:-amazon.nova-micro-v1:0 amazon.nova-lite-v1:0 global.anthropic.claude-haiku-5-5 global.anthropic.claude-haiku-4-5-20251001-v1:0}; do
  aws bedrock-runtime converse --region "$REGION" --model-id "$CANDIDATE" \
    --messages '[{"role":"user","content":[{"text":"Reply OK"}]}]' \
    --inference-config '{"maxTokens":500}' --query stopReason --output text >/dev/null 2>&1 && READY=1 && break
done
PROFILE=$(printf %s "$CANDIDATE" | grep -oE '^(global|us)\.' || true)
MODEL=${CANDIDATE#"$PROFILE"}
[ -n "${READY:-}" ] && echo "AI model: $CANDIDATE" ||
  echo "No AI model answers for this account yet. Until one does, Raat runs on rules."

./build.sh

# The invite code stays on this machine; AWS only gets its hash.
[ -f .invite ] || python3 -c "import secrets; print(''.join(secrets.choice('ABCDEFGHJKMNPQRSTUVWXYZ23456789') for _ in range(10)))" > .invite
INVITE=$(tr -d '\n' < .invite)
# Remembered, so a later deploy without the address doesn't remove the alerts.
[ -z "${1:-}" ] || printf %s "$1" > .alert-email
EMAIL=$(cat .alert-email 2>/dev/null || true)
[ -n "$EMAIL" ] || echo "No email given: there will be no budget alerts. ./deploy.sh you@example.com adds them."
[ -z "${EMAIL_CODES:-}" ] || printf %s "$EMAIL_CODES" > .email-codes
CODES=$(cat .email-codes 2>/dev/null || echo off)
echo "Email codes for volunteers and NGOs: $CODES"
HASH=$(printf %s "$INVITE" | shasum -a 256 | cut -d' ' -f1)

aws s3api head-bucket --bucket "$ARTIFACTS" >/dev/null 2>&1 || {
  aws s3 mb "s3://$ARTIFACTS" --region "$REGION"
  aws s3api put-bucket-lifecycle-configuration --bucket "$ARTIFACTS" --lifecycle-configuration \
    '{"Rules":[{"ID":"tidy","Status":"Enabled","Filter":{},"Expiration":{"Days":7}}]}'
}
aws cloudformation package --region "$REGION" --template-file template.yaml \
  --s3-bucket "$ARTIFACTS" --output-template-file build/packaged.yaml >/dev/null
aws cloudformation deploy --region "$REGION" --stack-name $STACK \
  --template-file build/packaged.yaml --capabilities CAPABILITY_IAM CAPABILITY_AUTO_EXPAND \
  --no-fail-on-empty-changeset \
  --parameter-overrides "InviteSha256=$HASH" "AlertEmail=$EMAIL" "ModelId=$MODEL" "ModelProfile=$PROFILE" "EmailCodes=$CODES"

out() { aws cloudformation describe-stacks --region "$REGION" --stack-name $STACK \
  --query "Stacks[0].Outputs[?OutputKey=='$1'].OutputValue" --output text; }
URL=$(out ApiUrl)

PROPS=../local.properties
touch "$PROPS"
grep -v '^raat.apiUrl=' "$PROPS" > "$PROPS.tmp" || true
echo "raat.apiUrl=$URL" >> "$PROPS.tmp"
mv "$PROPS.tmp" "$PROPS"

echo
echo "Web app:      $URL"
echo "Android app:  uses the same address (saved to local.properties; rebuild the app)"
echo "Your invite code: $INVITE  (for you; volunteers join through an NGO)"
echo "Add an NGO:   .venv/bin/python ngo.py add \"Its name\"   (prints its coordinator's link; they add their shelters)"
