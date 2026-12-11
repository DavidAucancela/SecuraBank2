# MySQL con poca memoria y los tres esquemas con sus usuarios. Las contraseñas llegan por variables de entorno
# (AUTH_DB_PASSWORD, COOP_DB_PASSWORD); el script solo corre la primera vez, cuando el volumen está vacío.
FROM mysql:8.4
COPY init.sh /docker-entrypoint-initdb.d/01-esquemas.sh
# performance_schema es lo que más memoria consume en reposo; el resto recorta búferes y conexiones.
CMD ["--performance-schema=OFF", "--innodb-buffer-pool-size=48M", "--innodb-log-buffer-size=8M", \
     "--max-connections=40", "--table-open-cache=64", "--key-buffer-size=4M", "--tmp-table-size=16M", \
     "--max-heap-table-size=16M", "--skip-name-resolve", "--disable-log-bin", "--character-set-server=utf8mb4"]
