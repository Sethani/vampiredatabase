#!/bin/sh
set -eu

if [ -z "${DOMAIN:-}" ]; then
  echo "DOMAIN is not set." >&2
  exit 1
fi

CERT_PATH="/etc/letsencrypt/live/$DOMAIN/fullchain.pem"
TARGET_CONF="/etc/nginx/conf.d/default.conf"
INIT_TEMPLATE="/opt/vampiredatabase/templates/prod-init.conf.template"
PROD_TEMPLATE="/opt/vampiredatabase/templates/prod.conf.template"

render_config() {
  if [ -f "$CERT_PATH" ]; then
    TEMPLATE="$PROD_TEMPLATE"
  else
    TEMPLATE="$INIT_TEMPLATE"
  fi

  envsubst '${DOMAIN}' < "$TEMPLATE" > "$TARGET_CONF"
}

watch_config() {
  last_mode=""

  while :; do
    if [ -f "$CERT_PATH" ]; then
      mode="prod"
    else
      mode="init"
    fi

    if [ "$mode" != "$last_mode" ]; then
      render_config
      if [ -n "$last_mode" ]; then
        nginx -s reload || true
      fi
      last_mode="$mode"
    fi

    sleep 15
  done
}

render_config
watch_config &

exec nginx -g 'daemon off;'
