FROM mysql:8.4
COPY docker/migrations/*.sql /docker-entrypoint-initdb.d/
