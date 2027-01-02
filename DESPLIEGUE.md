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

## Verificación del DNI

El usuario puede confirmar su DNI con el DNI digital de RENIEC: la app abre Perú Pass, la persona acepta compartir
su número y el backend comprueba que es el de su cuenta. Es gratis para quien verifica y no usa clave.
No puede ser obligatoria: RENIEC prohíbe exigir el DNI digital como único medio. Quien no lo tenga sigue con la
revisión de un administrador. RENIEC da cerca de un minuto para responder; después hay que iniciar otra.

Empieza apagada. Para activarla:

1. Escribe a `identidaddigital@reniec.gob.pe`. Confirma que puedes usar `verify.inji-reniec.com` con usuarios reales
   (su portal se presenta como centro de pruebas) y pide el valor exacto del campo `iss` del DNI digital.
2. Pon ese valor en `QATU_DNI_DIGITAL_EMISOR` en el `.env` y reinicia el backend.
3. Prueba con tu propio DNI digital. Si sale `NO_VALIDA`, el registro del backend dice el motivo; si es
   "emisor distinto", muestra el que llegó. No lo copies sin confirmarlo con RENIEC: su servicio acepta la firma de
   cualquier emisor, y este valor es lo que impide usar un DNI falso.

La tabla `verificaciones_dni` es el registro que RENIEC exige conservar a quien verifica. No guarda el DNI recibido.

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
