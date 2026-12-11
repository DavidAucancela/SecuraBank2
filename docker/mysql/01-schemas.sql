-- Idempotente: se ejecuta en cada "docker compose up" (servicio mysql-esquemas), también sobre un volumen existente.
-- Credenciales solo de desarrollo (ver "Antes de producción" en el README).
CREATE DATABASE IF NOT EXISTS socios_db;
CREATE DATABASE IF NOT EXISTS creditos_db;
CREATE DATABASE IF NOT EXISTS auth_db;

CREATE USER IF NOT EXISTS 'coop'@'%' IDENTIFIED BY 'coop';
GRANT ALL PRIVILEGES ON socios_db.* TO 'coop'@'%';
GRANT ALL PRIVILEGES ON creditos_db.* TO 'coop'@'%';

-- Las credenciales de los usuarios van aparte: los servicios de negocio no pueden leerlas
CREATE USER IF NOT EXISTS 'auth'@'%' IDENTIFIED BY 'auth';
GRANT ALL PRIVILEGES ON auth_db.* TO 'auth'@'%';

FLUSH PRIVILEGES;
