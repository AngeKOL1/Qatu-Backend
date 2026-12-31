#!/bin/sh
# Copia diaria de la base. Si la PC estuvo apagada, la hace al volver a encenderla.
umask 077
cd /respaldos || exit 1

while true; do
  if [ -z "$(find . -maxdepth 1 -name 'qatu_db-auto-*.dump' -mmin -1430)" ]; then
    copia="qatu_db-auto-$(date +%Y%m%d-%H%M).dump"
    # Solo cuenta como copia si se completó y se puede leer
    if pg_dump -Fc -f "$copia.parcial" && pg_restore -l "$copia.parcial" > /dev/null \
        && mv "$copia.parcial" "$copia"; then
      echo "Copia creada: $copia"
      # Las antiguas se borran solo después de crear una nueva
      ls -1 qatu_db-auto-*.dump | sort -r | tail -n +$((${COPIAS:-14} + 1)) | xargs -r rm -f --
    else
      rm -f "$copia.parcial"
      echo "ERROR: no se pudo crear la copia; se reintenta en 5 minutos" >&2
    fi
  fi
  sleep 300
done
