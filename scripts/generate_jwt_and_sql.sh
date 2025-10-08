#!/bin/zsh
set -euo pipefail

# Simple script to generate an RS256 JWT and produce a SQL INSERT for the tokens table.
# Usage: ./scripts/generate_jwt_and_sql.sh [ISSUER] [AUDIENCE] [DAYS_VALID]

ISSUER=${1:-http://mock-issuer/}
AUD=${2:-your-gateway}
DAYS=${3:-30}
OUT_DIR="build/jwt"
mkdir -p "$OUT_DIR"

PRIVATE_KEY="$OUT_DIR/private.pem"
PUBLIC_KEY="$OUT_DIR/public.pem"

# Generate keypair if missing
if [ ! -f "$PRIVATE_KEY" ]; then
  echo "Generating RSA keypair..."
  openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out "$PRIVATE_KEY"
  openssl rsa -pubout -in "$PRIVATE_KEY" -out "$PUBLIC_KEY"
fi

# helper: base64url encode
b64u() {
  openssl base64 -A | tr '+/' '-_' | tr -d '='
}

HEADER_JSON='{"alg":"RS256","typ":"JWT"}'
now=$(date +%s)
exp=$(( now + DAYS * 24 * 60 * 60 ))

PAYLOAD_JSON=$(cat <<EOF
{"iss":"$ISSUER","aud":"$AUD","iat":$now,"exp":$exp}
EOF
)

header_b64=$(printf '%s' "$HEADER_JSON" | iconv -t utf8 | b64u)
payload_b64=$(printf '%s' "$PAYLOAD_JSON" | iconv -t utf8 | b64u)

unsigned="$header_b64.$payload_b64"
# Sign using RS256
signature=$(printf '%s' "$unsigned" | openssl dgst -sha256 -sign "$PRIVATE_KEY" | openssl base64 -A | tr '+/' '-_' | tr -d '=')

token="$unsigned.$signature"

SQL_FILE="$OUT_DIR/insert_token.sql"
cat > "$SQL_FILE" <<SQL
-- Insert generated JWT into tokens table (issuer: $ISSUER)
INSERT INTO tokens (token, issuer, expires_at, revoked)
VALUES (
  '$token',
  '$ISSUER',
  to_timestamp($exp),
  false
);
SQL

echo "Generated token saved to: $SQL_FILE"
echo "Public key: $PUBLIC_KEY"
echo
echo "TOKEN:\n$token"

# Also write the token to a small properties file for use by curl/testing
cat > "$OUT_DIR/token.txt" <<TXT
$token
TXT

chmod 644 "$SQL_FILE" "$OUT_DIR/token.txt"

exit 0
