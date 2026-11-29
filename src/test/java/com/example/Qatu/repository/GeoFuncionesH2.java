package com.example.Qatu.repository;

import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.PrecisionModel;

// Versiones simples de las funciones de PostGIS para los tests con H2 (ver geo-h2.sql)
public class GeoFuncionesH2 {

    private static final double METROS_POR_GRADO = 111320.0;
    private static final GeometryFactory FACTORY =
            new GeometryFactory(new PrecisionModel(), 4326);

    public static Geometry makePoint(double x, double y) {
        return FACTORY.createPoint(new Coordinate(x, y));
    }

    public static Geometry setSrid(Geometry g, int srid) {
        g.setSRID(srid);
        return g;
    }

    public static double x(Geometry g) {
        return g.getCoordinate().x;
    }

    public static double y(Geometry g) {
        return g.getCoordinate().y;
    }

    public static boolean within(Geometry a, Geometry b) {
        return a.within(b);
    }

    public static double distance(Geometry a, Geometry b) {
        return a.distance(b) * METROS_POR_GRADO;
    }

    public static boolean dWithin(Geometry a, Geometry b, double metros) {
        return distance(a, b) <= metros;
    }

    public static Geometry snapToGrid(Geometry g, double celda) {
        return makePoint(Math.rint(x(g) / celda) * celda, Math.rint(y(g) / celda) * celda);
    }
}
