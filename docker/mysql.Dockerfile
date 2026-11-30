FROM mysql:8.4
COPY docker/migrations/V001__gateway_publication_and_access.sql /docker-entrypoint-initdb.d/
