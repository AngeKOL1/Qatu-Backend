-- Último aviso de zona restringida enviado a cada vendedor, para no repetirlo mientras siga dentro.
-- aviso_zona_salida queda vacía mientras el vendedor permanece en esa zona.
ALTER TABLE vendedores
    ADD COLUMN aviso_zona_id integer,
    ADD COLUMN aviso_zona_salida timestamp(6);
