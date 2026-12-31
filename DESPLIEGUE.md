# Publicar Qatu con HTTPS

Necesitas un servidor **Linux** con Docker y un dominio que apunte a su IP, con los puertos 80 y 443 abiertos.
En Docker Desktop (Windows o Mac) funciona para probar, pero todos los usuarios aparecen con la misma IP.

1. En el `.env` del panel web pon `VITE_API_URL=https://tu-dominio` y ejecuta `npm run build`.
2. En el `.env` del backend define `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, `DOMINIO` y `WEB_DIST` (la carpeta `dist` del panel). Usa claves distintas a las de tu PC. Para recuperar contraseñas por correo, define también `QATU_CORREO_USUARIO` y `QATU_CORREO_CLAVE` (ver `.env.example`).
3. Copia la clave de Firebase en `secretos/`.
4. Elige cómo empieza la base:
   - **Vacía:** define `QATU_ADMIN_EMAIL` y `QATU_ADMIN_PASSWORD` en el `.env`. El backend crea las tablas, las categorías y ese administrador al iniciar.
   - **Con tus datos:** carga una copia antes de iniciar el backend:

   ```
   docker compose -f docker-compose.prod.yml up -d qatu-db
   docker compose -f docker-compose.prod.yml exec -T qatu-db pg_restore -U TU_DB_USER -d qatu_db --no-owner --clean --if-exists < copia.dump
   ```

5. Inicia todo: `docker compose -f docker-compose.prod.yml up -d --build`.
6. En el `.env` de la app móvil pon `API_URL=https://tu-dominio` y ejecuta `flutter build appbundle --dart-define-from-file=.env`.

Si delante de Caddy hay otro proxy (Cloudflare o el balanceador del proveedor), hay que indicarlo en
`trusted_proxies` del `Caddyfile`. Si no, el límite de intentos verá la IP de ese proxy y no la de cada usuario.

## Cambios en la base

Cada cambio de tablas es un archivo nuevo en `src/main/resources/db/migration`, por ejemplo `V3__descripcion.sql`.
Se aplica solo al iniciar el backend. No edites uno que ya se aplicó, y haz una copia antes de publicar.

## Copias de seguridad

`qatu-respaldos` guarda una copia al día en `RESPALDOS_DIR` (por defecto `../respaldos-bd`) y conserva las 14 últimas.
Comprueba su estado con `docker ps`: si dice `unhealthy`, pasaron más de 26 horas sin una copia nueva.
Las copias tienen datos personales y están en el mismo disco que la base: guarda también una fuera de ese equipo.

Para restaurar una, primero cárgala en una base aparte y revísala:

```
docker exec qatu-db createdb -U postgres qatu_revision
docker exec qatu-respaldos pg_restore -d qatu_revision --no-owner /respaldos/NOMBRE.dump
```
