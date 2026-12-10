ARG POSTGRES_IMAGE=postgres:17-alpine
FROM ${POSTGRES_IMAGE}

RUN apk add --no-cache curl ca-certificates && mkdir -p /opt/vampiredatabase/backup /backups

COPY docker/backup/entrypoint.sh /opt/vampiredatabase/backup/entrypoint.sh
COPY docker/backup/run-backup.sh /opt/vampiredatabase/backup/run-backup.sh
COPY docker/backup/send-heartbeat.sh /opt/vampiredatabase/backup/send-heartbeat.sh

RUN chmod +x /opt/vampiredatabase/backup/*.sh

ENTRYPOINT ["/opt/vampiredatabase/backup/entrypoint.sh"]
