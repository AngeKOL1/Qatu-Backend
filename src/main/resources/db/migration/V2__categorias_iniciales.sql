-- Categorías iniciales. Si ya existen con ese nombre, solo se actualiza su descripción.
CREATE TEMP TABLE iniciales (orden, nombre, descripcion, icono_url) ON COMMIT DROP AS VALUES
    (1, 'COMIDA', 'Venta de alimentos preparados, bebidas, frutas, verduras y otros productos de consumo.', 'icons/comida.png'),
    (2, 'ROPA', 'Venta de prendas de vestir, calzado, tejidos y accesorios.', 'icons/ropa.png'),
    (3, 'ELECTRONICA', 'Venta de accesorios para celulares, audífonos, cargadores y pequeños artículos electrónicos.', 'icons/electronica.png'),
    (4, 'SERVICIOS', 'Servicios al paso, como reparaciones, duplicado de llaves y lustrado de calzado.', 'icons/servicios.png'),
    (5, 'OTROS', 'Artesanías, juguetes, artículos para el hogar y productos no incluidos en otras categorías.', 'icons/otros.png');

UPDATE categorias c SET descripcion = i.descripcion
FROM iniciales i WHERE UPPER(c.nombre) = i.nombre;

INSERT INTO categorias (nombre, descripcion, icono_url)
SELECT i.nombre, i.descripcion, i.icono_url
FROM iniciales i
WHERE NOT EXISTS (SELECT 1 FROM categorias c WHERE UPPER(c.nombre) = i.nombre)
ORDER BY i.orden;
