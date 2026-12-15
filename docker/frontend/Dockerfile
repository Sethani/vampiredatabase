FROM nginx:1.31-alpine@sha256:7fc0fb4af7bf006aeb31aea88069976060f8f0a0a86b667126742cc17f4e31ae
COPY frontend/ /usr/share/nginx/html/
RUN mkdir -p /var/lib/vampiredatabase/badges
COPY LICENSE NOTICE /usr/share/licenses/vampiredatabase/
COPY licenses/ /usr/share/licenses/vampiredatabase/licenses/
COPY docker/nginx/dev.conf /etc/nginx/conf.d/default.conf
