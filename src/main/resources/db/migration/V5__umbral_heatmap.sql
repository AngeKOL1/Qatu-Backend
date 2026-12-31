-- Umbrales del mapa de calor (vendedores por celda). Una sola fila, con los valores iniciales.
CREATE TABLE umbral_heatmap (
    id integer PRIMARY KEY CONSTRAINT umbral_heatmap_unica_fila CHECK (id = 1),
    umbral_rojo integer NOT NULL,
    umbral_amarillo integer NOT NULL,
    actualizado_en timestamp(6),
    administrador_id integer,
    CONSTRAINT umbral_heatmap_orden CHECK (umbral_amarillo >= 1 AND umbral_amarillo < umbral_rojo),
    CONSTRAINT umbral_heatmap_administrador_fk FOREIGN KEY (administrador_id) REFERENCES administradores
);
INSERT INTO umbral_heatmap (id, umbral_rojo, umbral_amarillo) VALUES (1, 10, 5);
