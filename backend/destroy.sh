#!/bin/sh
# Deletes everything deploy.sh created, after asking.
set -eu
REGION=${REGION:-us-east-1}
export AWS_PAGER=""
ACCOUNT=$(aws sts get-caller-identity --query Account --output text)
printf "Delete the raat stack and all its data in account %s (%s)? Type raat to confirm: " "$ACCOUNT" "$REGION"
read -r answer
[ "$answer" = raat ] || exit 1
BUCKET=$(aws cloudformation describe-stack-resource --region "$REGION" --stack-name raat \
  --logical-resource-id Audio --query StackResourceDetail.PhysicalResourceId --output text)
aws s3 rm "s3://$BUCKET" --recursive --region "$REGION"
aws cloudformation delete-stack --region "$REGION" --stack-name raat
aws cloudformation wait stack-delete-complete --region "$REGION" --stack-name raat
aws s3 rb "s3://raat-artifacts-$ACCOUNT-$REGION" --force --region "$REGION"
echo "Deleted."
