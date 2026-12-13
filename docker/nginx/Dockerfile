FROM nginx:1.27-alpine

RUN apk add --no-cache gettext

COPY docker/nginx/entrypoint.sh /opt/vampiredatabase/entrypoint.sh
COPY docker/nginx/prod.conf.template /opt/vampiredatabase/templates/prod.conf.template
COPY docker/nginx/prod-init.conf.template /opt/vampiredatabase/templates/prod-init.conf.template

RUN chmod +x /opt/vampiredatabase/entrypoint.sh

COPY LICENSE NOTICE /usr/share/licenses/vampiredatabase/
COPY licenses/ /usr/share/licenses/vampiredatabase/licenses/

ENTRYPOINT ["/opt/vampiredatabase/entrypoint.sh"]
