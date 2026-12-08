ARG POSTGRES_IMAGE=postgres:17-alpine
FROM ${POSTGRES_IMAGE}

RUN mkdir -p /opt/vampiredatabase/backup /backups

COPY docker/backup/entrypoint.sh /opt/vampiredatabase/backup/entrypoint.sh
COPY docker/backup/run-backup.sh /opt/vampiredatabase/backup/run-backup.sh

RUN chmod +x /opt/vampiredatabase/backup/entrypoint.sh /opt/vampiredatabase/backup/run-backup.sh

ENTRYPOINT ["/opt/vampiredatabase/backup/entrypoint.sh"]
