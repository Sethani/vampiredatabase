#!/bin/sh
set -eu

# Only the explicitly opted-in local Compose stacks generate keys. Production mounts its keys.
if [ "${APP_EPHEMERAL_JWT_KEYS:-false}" = true ]; then
  if [ -z "${JWT_PUBLIC_KEY_LOCATION:-}" ] && [ -z "${JWT_PRIVATE_KEY_LOCATION:-}" ]; then
    umask 077
    java -cp /opt/key-tools GenerateDevJwtKeys /tmp/vampire-jwt
    export JWT_PUBLIC_KEY_LOCATION=file:/tmp/vampire-jwt/publicKey.pem
    export JWT_PRIVATE_KEY_LOCATION=file:/tmp/vampire-jwt/privateKey.pem
  elif [ -z "${JWT_PUBLIC_KEY_LOCATION:-}" ] || [ -z "${JWT_PRIVATE_KEY_LOCATION:-}" ]; then
    echo 'Both JWT key locations must be supplied together' >&2
    exit 1
  fi
fi

exec java -jar /app/quarkus-run.jar "$@"
