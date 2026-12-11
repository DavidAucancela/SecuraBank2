#!/bin/sh
# Esquemas y usuarios de los tres servicios (misma separación que docker/mysql/01-schemas.sql, sin contraseñas fijas).
set -eu
: "${AUTH_DB_PASSWORD:?Falta AUTH_DB_PASSWORD}"
: "${COOP_DB_PASSWORD:?Falta COOP_DB_PASSWORD}"
mysql -uroot -p"$MYSQL_ROOT_PASSWORD" <<SQL
CREATE DATABASE IF NOT EXISTS socios_db;
CREATE DATABASE IF NOT EXISTS creditos_db;
CREATE DATABASE IF NOT EXISTS auth_db;
CREATE USER IF NOT EXISTS 'coop'@'%' IDENTIFIED BY '$COOP_DB_PASSWORD';
GRANT ALL PRIVILEGES ON socios_db.* TO 'coop'@'%';
GRANT ALL PRIVILEGES ON creditos_db.* TO 'coop'@'%';
-- Las credenciales de las personas van aparte: los servicios de negocio no pueden leerlas
CREATE USER IF NOT EXISTS 'auth'@'%' IDENTIFIED BY '$AUTH_DB_PASSWORD';
GRANT ALL PRIVILEGES ON auth_db.* TO 'auth'@'%';
FLUSH PRIVILEGES;
SQL
